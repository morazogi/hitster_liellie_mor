package com.hitstar.lielliemor.ui.game

import com.hitstar.lielliemor.audio.PlaybackState
import com.hitstar.lielliemor.data.model.SongModel
import com.hitstar.lielliemor.scanner.ScannerState

/**
 * Immutable snapshot of everything the Game Screen needs to render.
 *
 * Follows strict UDF (Unidirectional Data Flow): [GameViewModel] is the sole
 * producer of [GameUiState]; [GameScreen] is the sole consumer. No state is
 * stored inside composables.
 *
 * @property playbackState  Current Spotify App Remote state. Drives vinyl animation,
 *                          play/pause button icon, and connection error display.
 * @property currentSong    The [SongModel] loaded from the repository for the scanned ID.
 *                          `null` while the song is being fetched or if the ID is invalid.
 * @property isRevealed     When `false` (default), no song metadata is rendered.
 *                          When `true`, [RevealCard] expands to show sender, rating,
 *                          title, and artist.
 * @property errorMessage   Non-null when a recoverable error needs surfacing to the user
 *                          (e.g. Spotify disconnected). Cleared after display.
 * @property isLoading      `true` while the song is being fetched from [SongRepository].
 */
data class GameUiState(
    val playbackState: PlaybackState     = PlaybackState.Idle,
    val currentSong:   SongModel?        = null,
    val isRevealed:    Boolean           = false,
    val errorMessage:  String?           = null,
    val isLoading:     Boolean           = false,
)
