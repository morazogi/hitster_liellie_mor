package com.hitstar.lielliemor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hitstar.lielliemor.audio.PlaybackState

/**
 * Horizontal row of playback control buttons for the Game Screen.
 *
 * Contains:
 * 1. **Play / Pause toggle** — filled icon button using the primary (gold) colour.
 *    Icon adapts to [playbackState]: shows Pause when [PlaybackState.Playing],
 *    Play icon in all other active states.
 * 2. **Re-scan button** — outlined icon button for returning to the Scan Screen.
 *
 * Both buttons are automatically disabled when Spotify is not yet connected
 * ([PlaybackState.Connecting] or [PlaybackState.Idle]).
 *
 * @param playbackState Current [PlaybackState] used to determine icon and enabled state.
 * @param onPlayPause   Callback for the play/pause toggle tap.
 * @param onReScan      Callback for the re-scan button tap.
 * @param modifier      Standard Compose modifier.
 */
@Composable
fun PlaybackControls(
    playbackState: PlaybackState,
    onPlayPause: () -> Unit,
    onReScan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isPlayPauseEnabled = playbackState is PlaybackState.Playing
        || playbackState is PlaybackState.Paused
        || playbackState is PlaybackState.Connected

    val isPlaying = playbackState is PlaybackState.Playing

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ── Play / Pause ──────────────────────────────────────────────────────
        FilledIconButton(
            onClick  = onPlayPause,
            enabled  = isPlayPauseEnabled,
            modifier = Modifier.size(64.dp),
            colors   = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor   = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                modifier = Modifier.size(32.dp),
            )
        }

        Spacer(Modifier.width(24.dp))

        // ── Re-scan ───────────────────────────────────────────────────────────
        OutlinedIconButton(
            onClick  = onReScan,
            modifier = Modifier.size(52.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.QrCodeScanner,
                contentDescription = "Scan next card",
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
