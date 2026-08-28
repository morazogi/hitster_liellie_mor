package com.hitstar.lielliemor.ui.scan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.hitstar.lielliemor.scanner.CameraPreview
import com.hitstar.lielliemor.ui.components.ScannerOverlay
import kotlinx.coroutines.flow.collectLatest

/**
 * Full-screen QR scanner screen.
 *
 * ## Responsibilities
 * - Requests `android.permission.CAMERA` via Accompanist Permissions.
 * - Renders [CameraPreview] as the full-screen background when permission is granted.
 * - Overlays [ScannerOverlay] (animated corner brackets + scrim) on top.
 * - Observes [ScanViewModel.navigateToGame] and calls [onNavigateToGame] exactly once
 *   per scan, then resets the event via [ScanViewModel.onNavigationConsumed].
 *
 * ## Permission flow
 * - First launch: requests permission; shows rationale snackbar if denied.
 * - Permanently denied: shows a persistent "Open Settings" guidance snackbar.
 * - Granted: camera starts immediately; [ScanViewModel.onCameraReady] is called.
 *
 * @param onNavigateToGame Called with the validated song ID to trigger navigation.
 * @param viewModel        Injected by the Compose ViewModel factory; scoped to this NavBackStackEntry.
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun ScanScreen(
    onNavigateToGame: (songId: String) -> Unit,
    viewModel: ScanViewModel = viewModel(),
) {
    val navigateToGame by viewModel.navigateToGame.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // ── One-shot navigation observer ──────────────────────────────────────────
    LaunchedEffect(navigateToGame) {
        navigateToGame?.let { songId ->
            viewModel.onNavigationConsumed()
            onNavigateToGame(songId)
        }
    }

    // ── Camera permission ─────────────────────────────────────────────────────
    val cameraPermission = rememberPermissionState(
        permission = android.Manifest.permission.CAMERA,
    ) { granted ->
        if (granted) viewModel.onCameraReady()
    }

    LaunchedEffect(Unit) {
        if (!cameraPermission.status.isGranted) {
            cameraPermission.launchPermissionRequest()
        } else {
            viewModel.onCameraReady()
        }
    }

    // ── Permission denial guidance ────────────────────────────────────────────
    LaunchedEffect(cameraPermission.status) {
        if (!cameraPermission.status.isGranted) {
            val message = if (cameraPermission.status.shouldShowRationale) {
                "Camera access is required to scan Hitstar cards."
            } else {
                "Camera permission denied. Enable it in App Settings."
            }
            snackbarHostState.showSnackbar(message)
        }
    }

    // ── UI ────────────────────────────────────────────────────────────────────
    Box(modifier = Modifier.fillMaxSize()) {
        if (cameraPermission.status.isGranted) {
            // ── Full-screen camera preview ────────────────────────────────────
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                onQrScanned = { songId -> viewModel.onQrScanned(songId) },
            )

            // ── Scanning overlay (corner brackets + scrim) ────────────────────
            ScannerOverlay(modifier = Modifier.fillMaxSize())

            // ── Instruction label ─────────────────────────────────────────────
            Text(
                text = "Point at a card's QR code",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .systemBarsPadding()
                    .padding(bottom = 48.dp),
            )
        } else {
            // ── Permission not granted placeholder ────────────────────────────
            Text(
                text = "Camera permission required",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // ── Snackbar ──────────────────────────────────────────────────────────
        SnackbarHost(
            hostState = snackbarHostState,
            modifier  = Modifier
                .align(Alignment.BottomCenter)
                .systemBarsPadding(),
        ) { data ->
            Snackbar(snackbarData = data)
        }
    }
}
