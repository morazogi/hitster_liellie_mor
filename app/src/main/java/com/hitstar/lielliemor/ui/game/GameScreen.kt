package com.hitstar.lielliemor.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hitstar.lielliemor.audio.PlaybackState
import com.hitstar.lielliemor.ui.components.PlaybackControls
import com.hitstar.lielliemor.ui.components.RevealCard
import com.hitstar.lielliemor.ui.components.VinylAnimation
import com.hitstar.lielliemor.ui.theme.DeepSlate
import com.hitstar.lielliemor.ui.theme.DeepViolet
import com.hitstar.lielliemor.ui.theme.TextSecondary

/**
 * Blind-mode game screen displayed after a QR code is scanned.
 *
 * ## Blind Mode Guarantee
 * Song [title] and [artist] are **never rendered** until [GameUiState.isRevealed] is `true`.
 * The [RevealCard] component enforces this via [AnimatedVisibility] — the metadata is
 * not present in the Compose tree while hidden.
 *
 * ## Screen layout (top → bottom)
 * 1. Playback status label ("Playing…" / "Paused" / "Connecting…" / error)
 * 2. [VinylAnimation] — spinning or frozen based on [PlaybackState]
 * 3. [PlaybackControls] — play/pause + re-scan
 * 4. [RevealCard] — expandable answer section
 *
 * @param onReScan         Callback to navigate back to the Scan Screen.
 * @param viewModel        [GameViewModel] scoped to this NavBackStackEntry, constructed via [GameViewModel.Factory].
 */
@Composable
fun GameScreen(
    onReScan: () -> Unit,
    viewModel: GameViewModel = viewModel(factory = GameViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // ── Error snackbar ────────────────────────────────────────────────────────
    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.onErrorConsumed()
        }
    }

    // ── Full-screen gradient background ───────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepSlate, DeepViolet.copy(alpha = 0.3f), DeepSlate),
                )
            ),
    ) {
        // ── Loading indicator ─────────────────────────────────────────────────
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color    = MaterialTheme.colorScheme.primary,
            )
        } else {
            // ── Main scrollable content column ────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Spacer(Modifier.height(32.dp))

                // ── Playback status label ─────────────────────────────────────
                PlaybackStatusLabel(playbackState = uiState.playbackState)

                Spacer(Modifier.height(40.dp))

                // ── Vinyl animation — spins while playing ─────────────────────
                VinylAnimation(
                    isPlaying = uiState.playbackState is PlaybackState.Playing,
                    size      = 240.dp,
                )

                Spacer(Modifier.height(40.dp))

                // ── Play/Pause + Re-scan controls ─────────────────────────────
                PlaybackControls(
                    playbackState = uiState.playbackState,
                    onPlayPause   = viewModel::togglePlayPause,
                    onReScan      = onReScan,
                )

                Spacer(Modifier.height(40.dp))

                // ── Reveal card (answer section) ──────────────────────────────
                // BLIND MODE: currentSong data is passed but RevealCard renders
                // none of it until isRevealed = true.
                RevealCard(
                    song           = uiState.currentSong,
                    isRevealed     = uiState.isRevealed,
                    onRevealToggle = viewModel::toggleReveal,
                    modifier       = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(32.dp))
            }
        }

        // ── Snackbar (error messages) ─────────────────────────────────────────
        SnackbarHost(
            hostState = snackbarHostState,
            modifier  = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) { data ->
            Snackbar(snackbarData = data)
        }
    }
}

// ── Private sub-composables ───────────────────────────────────────────────────

/**
 * Small status label beneath the title bar showing the current playback phase.
 *
 * Deliberately avoids revealing song identity — it only describes the connection
 * or playback phase, never the track name.
 */
@Composable
private fun PlaybackStatusLabel(playbackState: PlaybackState) {
    val (text, color) = when (playbackState) {
        is PlaybackState.Playing    -> "Playing ♪" to MaterialTheme.colorScheme.primary
        is PlaybackState.Paused     -> "Paused" to TextSecondary
        is PlaybackState.Connecting -> "Connecting to Spotify…" to TextSecondary
        is PlaybackState.Connected  -> "Ready" to TextSecondary
        is PlaybackState.Error      -> "Connection error" to MaterialTheme.colorScheme.error
        is PlaybackState.Idle       -> "Tap play to start" to TextSecondary
    }

    Text(
        text      = text,
        style     = MaterialTheme.typography.labelLarge,
        color     = color,
        textAlign = TextAlign.Center,
    )
}
