package com.hitstar.lielliemor.ui.scan

import androidx.lifecycle.ViewModel
import com.hitstar.lielliemor.scanner.ScannerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * ViewModel for the Scan Screen.
 *
 * Manages the [ScannerState] lifecycle and acts as the intermediary between
 * [QrAnalyzer]'s raw callback and the navigation event that moves the user
 * to the Game Screen.
 *
 * State flow:
 * ```
 * Idle → Scanning (camera ready) → Scanned(songId) → navigation triggers
 *                                     ↑
 *                             reScan() resets here
 * ```
 *
 * Navigation is event-driven: the screen observes [navigateToGame] and consumes
 * it after navigation fires, preventing double-navigation on recomposition.
 */
class ScanViewModel : ViewModel() {

    private val _scannerState = MutableStateFlow<ScannerState>(ScannerState.Idle)

    /** Current state of the QR scanner pipeline. */
    val scannerState: StateFlow<ScannerState> = _scannerState.asStateFlow()

    /**
     * One-shot navigation event. Set to the validated song ID when a QR code is
     * successfully scanned. Reset to `null` immediately after [ScanScreen] consumes it.
     */
    private val _navigateToGame = MutableStateFlow<String?>(null)
    val navigateToGame: StateFlow<String?> = _navigateToGame.asStateFlow()

    // ── Called by the composable when the camera is live ──────────────────────

    /** Transitions scanner to active scanning state. Called from [ScanScreen] on resume. */
    fun onCameraReady() {
        _scannerState.value = ScannerState.Scanning
    }

    // ── Called by QrAnalyzer callback ─────────────────────────────────────────

    /**
     * Invoked (on the ML Kit thread) when [QrAnalyzer] confirms a valid song ID.
     * Transitions state to [ScannerState.Scanned] and triggers navigation.
     *
     * @param songId Validated song identifier, e.g. "song_042".
     */
    fun onQrScanned(songId: String) {
        _scannerState.value = ScannerState.Scanned(songId)
        _navigateToGame.value = songId
    }

    // ── Called by the screen after navigation fires ───────────────────────────

    /** Clears the one-shot navigation event to prevent repeat navigation on recomposition. */
    fun onNavigationConsumed() {
        _navigateToGame.value = null
    }

    // ── Called when the user taps "Scan Next Card" from Game Screen ───────────

    /** Resets state back to [ScannerState.Scanning] for the next card. */
    fun reScan() {
        _scannerState.value = ScannerState.Scanning
    }
}
