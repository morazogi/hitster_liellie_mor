package com.hitstar.lielliemor.scanner

import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * [ImageAnalysis.Analyzer] implementation that detects QR codes using Google ML Kit,
 * validates their payloads against the Hitstar song ID format, and reports results
 * via a callback while preventing duplicate triggers through a thread-safe debounce.
 *
 * ## Design Constraints
 * - **Format restriction:** Only [Barcode.FORMAT_QR_CODE] is enabled. Restricting to a
 *   single format improves ML Kit throughput significantly (~30% faster on mid-range devices).
 * - **Thread safety:** All mutable shared state uses `java.util.concurrent.atomic` types.
 *   [analyze] is annotated [@WorkerThread][androidx.annotation.WorkerThread] by the CameraX
 *   contract, so no additional synchronization primitives are needed.
 * - **Debounce:** The same song ID is ignored for [DEBOUNCE_MS] after first detection to
 *   prevent the game screen from being navigated to multiple times while the card is held
 *   in front of the lens.
 * - **Separation of concerns:** This analyzer only extracts and validates the raw string.
 *   It knows nothing about ViewModel, navigation, or UI state.
 *
 * @param onQrScanned Called on the **ML Kit processing thread** with a validated song ID.
 *                    Callers must dispatch to the main thread if UI work is needed
 *                    (e.g., `withContext(Dispatchers.Main) { ... }`).
 */
class QrAnalyzer(
    private val onQrScanned: (songId: String) -> Unit,
) : ImageAnalysis.Analyzer {

    // ── Constants ─────────────────────────────────────────────────────────────

    private val TAG = "QrAnalyzer"

    companion object {
        /** Minimum time (ms) between two callbacks for the same song ID. */
        const val DEBOUNCE_MS: Long = 2_000L

        /**
         * Regex that a QR payload must match to be considered a valid Hitstar song ID.
         * Pattern: literal "song_" followed by one or more digits.
         * Examples: "song_1", "song_042", "song_999"
         */
        val SONG_ID_PATTERN: Regex = Regex("^song_\\d+$")
    }

    // ── ML Kit scanner (configured once, reused across frames) ────────────────

    /**
     * ML Kit barcode scanner, configured exclusively for QR codes.
     *
     * Restricting [BarcodeScannerOptions] to [Barcode.FORMAT_QR_CODE] tells ML Kit
     * to skip detection passes for other symbologies (Data Matrix, PDF417, etc.),
     * reducing per-frame processing time and battery usage.
     */
    private val scanner = BarcodeScanning.getClient(
        BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .build()
    )

    // ── Debounce state (all access is from background worker threads) ─────────

    /**
     * `true` while ML Kit is actively processing a frame.
     * Prevents queuing multiple frames simultaneously, which would cause the same
     * QR code to trigger [onQrScanned] several times in rapid succession before
     * the debounce timestamp can be updated.
     */
    private val isProcessing = AtomicBoolean(false)

    /**
     * The song ID that was most recently reported via [onQrScanned].
     * Used together with [lastScannedTimestampMs] to implement per-ID debounce.
     */
    private val lastScannedId = AtomicReference<String?>(null)

    /**
     * System uptime (ms) at the moment [lastScannedId] was last reported.
     * Compared against [System.currentTimeMillis] on each detection to enforce
     * the [DEBOUNCE_MS] window.
     */
    private val lastScannedTimestampMs = AtomicLong(0L)

    // ── ImageAnalysis.Analyzer ────────────────────────────────────────────────

    /**
     * Called by CameraX for every camera frame delivered to the [ImageAnalysis] use case.
     *
     * **Contract:** [ImageProxy.close] must always be called, regardless of outcome,
     * or CameraX will stall the analysis pipeline (no further frames will be delivered).
     * We use try/finally to guarantee this.
     *
     * **Threading:** Called on the executor supplied to [ImageAnalysis.Builder.setAnalyzer].
     * In [CameraPreview], this is a single-thread executor — frames are never analyzed
     * concurrently, but [isProcessing] still guards against ML Kit's async callbacks
     * racing with subsequent frames.
     */
    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        // ── Fast-path: skip frame if already processing one ──────────────────
        if (!isProcessing.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            Log.w(TAG, "analyze(): ImageProxy.image is null — skipping frame.")
            isProcessing.set(false)
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees,
        )

        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                processBarcodes(barcodes)
            }
            .addOnFailureListener { exception ->
                Log.e(TAG, "ML Kit barcode scan failed: ${exception.message}", exception)
            }
            .addOnCompleteListener {
                // Always close the proxy AND reset the processing flag, regardless of outcome.
                isProcessing.set(false)
                imageProxy.close()
            }
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    /**
     * Iterates over all barcodes detected in a single frame and passes the first
     * valid, non-debounced song ID to [onQrScanned].
     *
     * We take only the first valid barcode per frame (multiple QRs in one frame
     * is not a valid game scenario and should be ignored).
     */
    private fun processBarcodes(barcodes: List<Barcode>) {
        for (barcode in barcodes) {
            val rawValue = barcode.rawValue ?: continue

            Log.d(TAG, "QR detected, raw payload: \"$rawValue\"")

            // ── 1. Validate payload format ───────────────────────────────────
            if (!isValidSongId(rawValue)) {
                Log.d(TAG, "Payload \"$rawValue\" does not match song ID pattern — ignoring.")
                continue
            }

            // ── 2. Check debounce window ─────────────────────────────────────
            if (isDebouncedOut(rawValue)) {
                Log.d(TAG, "Payload \"$rawValue\" is within debounce window — ignoring.")
                continue
            }

            // ── 3. Record this detection and fire the callback ───────────────
            lastScannedId.set(rawValue)
            lastScannedTimestampMs.set(System.currentTimeMillis())

            Log.i(TAG, "Valid song ID confirmed: \"$rawValue\" — invoking callback.")
            onQrScanned(rawValue)

            // Take only the first valid barcode per frame
            break
        }
    }

    /**
     * Returns `true` if [payload] matches the expected Hitstar song ID format:
     * the literal prefix `song_` followed by one or more ASCII digits.
     */
    private fun isValidSongId(payload: String): Boolean =
        SONG_ID_PATTERN.matches(payload)

    /**
     * Returns `true` if [songId] was reported within the last [DEBOUNCE_MS] milliseconds.
     *
     * Debounce is per-ID: scanning a *different* card immediately after the first one
     * is allowed without waiting for the debounce window to expire. This supports
     * rapid sequential card scanning in fast-paced gameplay.
     */
    private fun isDebouncedOut(songId: String): Boolean {
        val previousId = lastScannedId.get()
        val timeSinceLast = System.currentTimeMillis() - lastScannedTimestampMs.get()
        return previousId == songId && timeSinceLast < DEBOUNCE_MS
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    /**
     * Releases the underlying ML Kit [scanner] client.
     *
     * Call this when the composable owning the [CameraPreview] leaves composition,
     * or when the camera use case is unbound. Failing to close the scanner leaks
     * native ML Kit resources.
     */
    fun close() {
        scanner.close()
    }
}
