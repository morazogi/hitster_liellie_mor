package com.hitstar.lielliemor.ui.game

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.hitstar.lielliemor.HitstarApp
import com.hitstar.lielliemor.audio.PlaybackState
import com.hitstar.lielliemor.audio.SpotifyRemoteController
import com.hitstar.lielliemor.data.repository.SongRepository
import com.hitstar.lielliemor.ui.navigation.Screen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the Game Screen (blind playback + reveal flow).
 *
 * ## Responsibilities
 * 1. Reads the `songId` navigation argument from [SavedStateHandle].
 * 2. Fetches the matching [SongModel] from [SongRepository] on [Dispatchers.IO].
 * 3. Instructs [SpotifyRemoteController] to begin playback of the song's Spotify URI.
 * 4. Mirrors [SpotifyRemoteController.playbackState] into [GameUiState].
 * 5. Manages the answer reveal toggle ([isRevealed]).
 *
 * ## Manual DI
 * Dependencies ([SongRepository] and [SpotifyRemoteController]) are provided by
 * [HitstarApp] and injected via [GameViewModel.Factory], a [ViewModelProvider.Factory]
 * that reads them from the [Application] instance.
 *
 * @param savedStateHandle Navigation back-stack handle providing `songId`.
 * @param songRepository   Data layer for song lookup.
 * @param spotifyController Audio controller layer for Spotify playback.
 */
class GameViewModel(
    savedStateHandle: SavedStateHandle,
    private val songRepository: SongRepository,
    private val spotifyController: SpotifyRemoteController,
) : ViewModel() {

    /** Song ID received from the navigation argument. */
    private val songId: String = checkNotNull(savedStateHandle[Screen.Game.SONG_ID_ARG]) {
        "GameViewModel requires a non-null '${Screen.Game.SONG_ID_ARG}' navigation argument."
    }

    private val _uiState = MutableStateFlow(GameUiState(isLoading = true))

    /** Immutable UI state observed by [GameScreen]. */
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        observePlaybackState()
        loadSongAndPlay()
    }

    // ── Initialisation ────────────────────────────────────────────────────────

    /**
     * Subscribes to [SpotifyRemoteController.playbackState] and mirrors it
     * into [GameUiState.playbackState]. Also surfaces recoverable error messages.
     */
    private fun observePlaybackState() {
        viewModelScope.launch {
            spotifyController.playbackState.collectLatest { playbackState ->
                _uiState.update { current ->
                    current.copy(
                        playbackState = playbackState,
                        errorMessage  = if (playbackState is PlaybackState.Error) {
                            playbackState.message
                        } else {
                            current.errorMessage  // Preserve existing non-Spotify errors
                        },
                    )
                }
            }
        }
    }

    /**
     * Fetches the song from the repository, updates state, then triggers Spotify playback.
     *
     * Sequence:
     * 1. Emit [isLoading] = true.
     * 2. Collect the single emission from [SongRepository.getSongById].
     * 3. If found: update [currentSong], then call [SpotifyRemoteController.playUri].
     * 4. If not found: emit a user-facing error.
     */
    private fun loadSongAndPlay() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            songRepository.getSongById(songId).collectLatest { song ->
                if (song == null) {
                    _uiState.update {
                        it.copy(
                            isLoading    = false,
                            errorMessage = "Song \"$songId\" not found in the catalogue.",
                        )
                    }
                    return@collectLatest
                }

                _uiState.update { it.copy(currentSong = song, isLoading = false) }

                // Trigger Spotify playback
                spotifyController.playUri(song.spotifyUri)
            }
        }
    }

    // ── User actions ──────────────────────────────────────────────────────────

    /** Toggles Spotify play/pause. No-ops if not in a playable state. */
    fun togglePlayPause() {
        viewModelScope.launch { spotifyController.togglePlayPause() }
    }

    /** Flips the reveal flag. Each call toggles between revealed and hidden. */
    fun toggleReveal() {
        _uiState.update { it.copy(isRevealed = !it.isRevealed) }
    }

    /**
     * Clears the current [GameUiState.errorMessage] after the UI has displayed it.
     * Call this from the Snackbar dismiss callback.
     */
    fun onErrorConsumed() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCleared() {
        super.onCleared()
        // The SpotifyRemoteController lifecycle is managed by MainActivity (onStart/onStop).
        // We do NOT release it here — it must survive GameViewModel destruction for reconnect.
    }

    // ── Factory ───────────────────────────────────────────────────────────────

    /**
     * [ViewModelProvider.Factory] that constructs [GameViewModel] with its dependencies
     * sourced from [HitstarApp] (manual DI, no Hilt).
     *
     * Usage:
     * ```kotlin
     * val viewModel: GameViewModel = viewModel(factory = GameViewModel.Factory)
     * ```
     */
    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = checkNotNull(extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) as HitstarApp
                val savedStateHandle = extras.createSavedStateHandle()
                return GameViewModel(
                    savedStateHandle = savedStateHandle,
                    songRepository   = app.songRepository,
                    spotifyController = app.spotifyController,
                ) as T
            }
        }
    }
}
