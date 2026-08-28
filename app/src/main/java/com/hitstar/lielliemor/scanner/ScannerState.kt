package com.hitstar.lielliemor.scanner

/**
 * Represents every possible state of the QR scanning pipeline.
 *
 * State machine diagram:
 *
 *   Idle ──cameraReady──► Scanning ──qrDetected──► Processing
 *                             ▲                         │
 *                             │              ┌──────────┴──────────┐
 *                          reScan()     validSongId          invalidPayload
 *                             │              │                     │
 *                          Scanned ◄─────────┘            Scanning (debounce reset)
 *                             │
 *                       ScanError (on unrecoverable failure)
 *
 * Emitted by [QrAnalyzer] and consumed by the scan ViewModel to drive navigation.
 */
sealed interface ScannerState {

    /**
     * Initial state before the camera is started or after an explicit reset.
     * The viewfinder is not yet active.
     */
    data object Idle : ScannerState

    /**
     * The camera is live and actively searching for QR codes in the frame.
     * The viewfinder and scanning overlay are visible.
     */
    data object Scanning : ScannerState

    /**
     * A QR code has been detected in the frame and its payload is being validated.
     * This state is transient (milliseconds) — it exists to give the UI a brief
     * "found it" moment before confirming the ID is valid.
     */
    data object Processing : ScannerState

    /**
     * A valid song ID has been successfully extracted from the QR code.
     * Navigation to the Game Screen should be triggered immediately.
     *
     * @param songId The validated song identifier, e.g. "song_042".
     *               Guaranteed to match the pattern `song_\d+`.
     */
    data class Scanned(val songId: String) : ScannerState

    /**
     * An unrecoverable scanning error has occurred (e.g. camera initialization failure).
     * The UI should surface this message and offer a retry action.
     *
     * Note: An invalid QR payload is **not** a [ScanError] — it silently resets to
     * [Scanning] so the user can try another card without any visible error state.
     *
     * @param message Human-readable description of the failure.
     */
    data class ScanError(val message: String) : ScannerState
}
