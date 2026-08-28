package com.hitstar.lielliemor.audio

/**
 * Represents the complete lifecycle of the Spotify App Remote playback session.
 *
 * State transitions:
 *
 *   Idle ──connect()──► Connecting ──onConnected()──► Connected ──playUri()──► Playing
 *                            │                                                      │
 *                            └──onFailure()──► Error                     pause() ◄─┘
 *                                                │                          │
 *                                           retry() ──► Connecting      resume() ──► Playing
 *
 * All state changes are emitted via [SpotifyRemoteController.playbackState].
 */
sealed interface PlaybackState {

    /**
     * Initial state. No Spotify connection has been attempted.
     * Also the terminal state after an explicit [SpotifyRemoteController.disconnect] call.
     */
    data object Idle : PlaybackState

    /**
     * A connection attempt to the Spotify App Remote is in progress.
     * The UI should display a non-interactive loading indicator in this state.
     *
     * @param attempt The current retry attempt number (1-indexed).
     *                Useful for surfacing "Reconnecting (2/3)…" to the user.
     */
    data class Connecting(val attempt: Int = 1) : PlaybackState

    /**
     * The Spotify App Remote IPC binding is established and the SDK is ready
     * to accept playback commands. No track is actively playing.
     */
    data object Connected : PlaybackState

    /**
     * A track is actively streaming. Spotify is outputting audio.
     *
     * @param spotifyUri The Spotify track URI currently playing (e.g. "spotify:track:2tigH2DP…").
     */
    data class Playing(val spotifyUri: String) : PlaybackState

    /**
     * A track is loaded but audio output is paused.
     *
     * @param spotifyUri The Spotify track URI that is paused and ready to resume.
     */
    data class Paused(val spotifyUri: String) : PlaybackState

    /**
     * A terminal or transient error state.
     *
     * @param message     Human-readable description of the failure, safe for UI display.
     * @param isRecoverable When `true`, the controller will automatically attempt to reconnect.
     *                      When `false` (e.g. Spotify not installed), user intervention is required.
     */
    data class Error(
        val message: String,
        val isRecoverable: Boolean = true,
    ) : PlaybackState
}
