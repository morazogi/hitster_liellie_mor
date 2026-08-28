package com.hitstar.lielliemor.scanner

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val TAG = "CameraPreview"

/**
 * Jetpack Compose wrapper that embeds a CameraX live viewfinder and wires up
 * QR code analysis via [QrAnalyzer].
 *
 * ## Responsibilities
 * - Inflates a [PreviewView] inside an [AndroidView] composable.
 * - Obtains a [ProcessCameraProvider] and binds [Preview] + [ImageAnalysis] use cases
 *   to the composable's [LocalLifecycleOwner].
 * - Routes camera frames to [QrAnalyzer] on a dedicated background [ExecutorService].
 * - Tears down the camera binding and background executor cleanly when this composable
 *   leaves the composition via [DisposableEffect].
 *
 * ## Preconditions
 * This composable assumes `android.permission.CAMERA` has already been granted.
 * Permission handling is intentionally left to the parent [ScanScreen] composable
 * (via Accompanist Permissions) to maintain separation of concerns.
 *
 * ## Threading model
 * ```
 * Main thread      → Compose recomposition, AndroidView setup, CameraProvider binding
 * cameraExecutor   → QrAnalyzer.analyze() calls (single-thread dedicated executor)
 * ML Kit thread    → Barcode scanning (managed internally by ML Kit)
 * onQrScanned      → Called on ML Kit thread; caller must dispatch to Main if needed
 * ```
 *
 * @param modifier     Standard Compose modifier for sizing and positioning.
 * @param onQrScanned  Invoked with a validated song ID (e.g. "song_042") when a
 *                     Hitstar QR code is successfully detected and passes debounce.
 *                     Called on the ML Kit processing thread — wrap in
 *                     `LaunchedEffect` or `withContext(Dispatchers.Main)` for UI work.
 */
@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    onQrScanned: (songId: String) -> Unit,
) {
    val context       = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // ── Background executor for image analysis ────────────────────────────────
    //
    // A single-thread executor ensures frames are analyzed serially.
    // QrAnalyzer's AtomicBoolean guard works correctly in a single-thread context
    // but is kept atomic to be safe should the executor ever be swapped.
    val cameraExecutor: ExecutorService = remember {
        Executors.newSingleThreadExecutor()
    }

    // ── QrAnalyzer instance ────────────────────────────────────────────────────
    //
    // Remembered across recompositions. onQrScanned is captured via lambda;
    // if its reference changes (unusual for a game app) the analyzer's debounce
    // state is preserved, which is the desired behaviour.
    val qrAnalyzer: QrAnalyzer = remember {
        QrAnalyzer(onQrScanned = onQrScanned)
    }

    // ── CameraProvider future ──────────────────────────────────────────────────
    //
    // Remembered so we don't re-request the provider on every recomposition.
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    // ── DisposableEffect: camera teardown ──────────────────────────────────────
    //
    // Fires when this composable permanently leaves the composition tree.
    // Unbinds all use cases, shuts down the executor, and releases ML Kit resources.
    // lifecycleOwner is the key: if it changes (unlikely in a single-activity app)
    // the effect re-runs, cleanly re-initializing the camera binding.
    DisposableEffect(lifecycleOwner) {
        onDispose {
            Log.d(TAG, "DisposableEffect: disposing camera resources.")
            cameraProvider?.unbindAll()
            qrAnalyzer.close()
            cameraExecutor.shutdown()
        }
    }

    // ── AndroidView: PreviewView ───────────────────────────────────────────────
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            // factory runs once on the main thread when the view is first created.
            PreviewView(ctx).also { previewView ->
                // Improve preview start-up latency by pre-warming the surface.
                previewView.implementationMode = PreviewView.ImplementationMode.PERFORMANCE

                // Obtain the ProcessCameraProvider asynchronously.
                // The ListenableFuture resolves on the main thread executor.
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener(
                    {
                        val provider = cameraProviderFuture.get()
                        cameraProvider = provider

                        bindCameraUseCases(
                            cameraProvider   = provider,
                            previewView      = previewView,
                            lifecycleOwner   = lifecycleOwner,
                            qrAnalyzer       = qrAnalyzer,
                            cameraExecutor   = cameraExecutor,
                        )
                    },
                    // Listener runs on the main thread
                    ContextCompat.getMainExecutor(ctx),
                )
            }
        },
        // update is called on recomposition if the View reference already exists.
        // We have no dynamic properties to sync here, so it's intentionally empty.
        update = { /* no-op */ },
    )
}

// ── Private helpers ───────────────────────────────────────────────────────────

/**
 * Constructs and binds the [Preview] and [ImageAnalysis] CameraX use cases.
 *
 * Called once from the [ProcessCameraProvider] listener on the main thread.
 * Any previous bindings are unbound first to handle re-entrance safely.
 *
 * Use-case configuration:
 * - [Preview]: Renders frames into [PreviewView]. No modifications applied.
 * - [ImageAnalysis]: Delivers frames to [QrAnalyzer] in STRATEGY_KEEP_ONLY_LATEST
 *   mode — if the analyzer is busy, the oldest pending frame is dropped rather than
 *   queuing, preventing a growing backlog during slow ML Kit processing.
 *
 * @param cameraProvider  Resolved [ProcessCameraProvider] instance.
 * @param previewView     Surface into which the camera preview is rendered.
 * @param lifecycleOwner  Lifecycle that governs camera start/stop.
 * @param qrAnalyzer      Analyzer instance to attach to the ImageAnalysis use case.
 * @param cameraExecutor  Single-thread executor on which [QrAnalyzer.analyze] is called.
 */
private fun bindCameraUseCases(
    cameraProvider: ProcessCameraProvider,
    previewView: PreviewView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    qrAnalyzer: QrAnalyzer,
    cameraExecutor: ExecutorService,
) {
    Log.d(TAG, "bindCameraUseCases(): binding Preview + ImageAnalysis.")

    // ── Preview use case ─────────────────────────────────────────────────────
    val preview = Preview.Builder()
        .build()
        .also { it.setSurfaceProvider(previewView.surfaceProvider) }

    // ── ImageAnalysis use case ───────────────────────────────────────────────
    val imageAnalysis = ImageAnalysis.Builder()
        // STRATEGY_KEEP_ONLY_LATEST: drops frames if the analyzer is busy.
        // This is the correct strategy for real-time QR detection — we want the
        // freshest frame, not a queue of stale ones.
        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
        .build()
        .also { analysis ->
            analysis.setAnalyzer(cameraExecutor, qrAnalyzer)
        }

    // ── Camera selector ──────────────────────────────────────────────────────
    // Always use the rear-facing camera. Hitstar cards are physical objects
    // held in front of the device — front-camera scanning is not applicable.
    val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

    try {
        // Unbind any previously bound use cases before rebinding.
        cameraProvider.unbindAll()

        // Bind both use cases to the lifecycle. CameraX will automatically
        // start/stop the camera stream as the lifecycle moves through
        // ON_START / ON_STOP events.
        cameraProvider.bindToLifecycle(
            lifecycleOwner,
            cameraSelector,
            preview,
            imageAnalysis,
        )

        Log.i(TAG, "Camera use cases bound successfully.")
    } catch (exception: Exception) {
        Log.e(TAG, "Failed to bind camera use cases: ${exception.message}", exception)
    }
}
