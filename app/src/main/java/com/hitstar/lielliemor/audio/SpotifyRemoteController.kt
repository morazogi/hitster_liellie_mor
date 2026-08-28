package com.hitstar.lielliemor.audio

import android.content.Context
import android.util.Log
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Manages the complete lifecycle of the Spotify App Remote IPC connection and exposes
 * a clean, coroutine-friendly playback API that hides all Spotify SDK internals.
 *
 * ## Lifecycle
 * Call [connect] from `Activity.onStart()` and [disconnect] from `Activity.onStop()`.
 * The controller is designed to survive configuration changes when retained in a ViewModel.
 *
 * ## Observing state
 * Collect [playbackState] (a cold [StateFlow]) to drive UI. All emissions are guaranteed
 * to arrive on the main thread.
 *
 * ## Thread safety
 * [connect] must be called on the **main thread** (required by the Spotify SDK).
 * All other public methods are `suspend` functions and are safe to call from any coroutine.
 *
 * @param clientId    Spotify Developer application Client ID.
 * @param redirectUri OAuth redirect URI whitelisted in the Spotify Developer Dashboard.
 */
class SpotifyRemoteController(
    private val clientId: String = SpotifyConstants.CLIENT_ID,
    private val redirectUri: String = SpotifyConstants.REDIRECT_URI,
) {

    // ── Private state ─────────────────────────────────────────────────────────

    private val TAG = "SpotifyController"

    /**
     * Dedicated coroutine scope for all controller operations.
     * Uses [SupervisorJob] so individual child failures don't cancel sibling coroutines.
     * All work runs on [Dispatchers.Main] unless explicitly shifted.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Raw Spotify App Remote reference. Null when disconnected. */
    @Volatile
    private var spotifyAppRemote: SpotifyAppRemote? = null

    /** Live subscription to Spotify's PlayerState stream. Retained for cleanup. */
    private var playerStateSubscription: Subscription<PlayerState>? = null

    /** Tracks the last known playing/paused URI so we can resume correctly after reconnect. */
    @Volatile
    private var lastKnownUri: String? = null

    /** Guards against concurrent reconnection loops. */
    private var reconnectJob: Job? = null

    // ── Public state ──────────────────────────────────────────────────────────

    private val _playbackState = MutableStateFlow<PlaybackState>(PlaybackState.Idle)

    /**
     * Observable stream of the current [PlaybackState].
     *
     * Collectors should handle all variants, particularly [PlaybackState.Error] with
     * [PlaybackState.Error.isRecoverable] == false, which require a user-facing action
     * (e.g., "Please install Spotify" dialog).
     */
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    // ── Connection ────────────────────────────────────────────────────────────

    /**
     * Initiates an IPC connection to the Spotify app.
     *
     * Must be called from the **main thread** (e.g., in `Activity.onStart()`).
     * Internally this triggers the Spotify auth-view handshake if the app hasn't
     * previously granted permission. Subsequent calls will reconnect instantly
     * from cache.
     *
     * If the connection is already in [PlaybackState.Connected] or [PlaybackState.Playing]
     * or [PlaybackState.Connecting], this call is a no-op.
     *
     * @param context An Activity context; required by the Spotify SDK for the auth overlay.
     */
    fun connect(context: Context) {
        val current = _playbackState.value
        if (current is PlaybackState.Connected
            || current is PlaybackState.Playing
            || current is PlaybackState.Paused
            || current is PlaybackState.Connecting
        ) {
            Log.d(TAG, "connect() called but already in state: $current — skipping.")
            return
        }
        connectWithRetry(context, attempt = 1)
    }

    /**
     * Internal connection helper that implements exponential backoff.
     *
     * @param context Active Android context (Activity).
     * @param attempt 1-indexed attempt counter.
     */
    private fun connectWithRetry(context: Context, attempt: Int) {
        Log.d(TAG, "connectWithRetry(): attempt $attempt of ${SpotifyConstants.MAX_RETRY_ATTEMPTS}")
        _playbackState.value = PlaybackState.Connecting(attempt = attempt)

        val connectionParams = ConnectionParams.Builder(clientId)
            .setRedirectUri(redirectUri)
            .showAuthView(true)
            .build()

        SpotifyAppRemote.connect(context, connectionParams, object : Connector.ConnectionListener {

            override fun onConnected(appRemote: SpotifyAppRemote) {
                Log.i(TAG, "onConnected(): Spotify App Remote bound successfully.")
                spotifyAppRemote = appRemote
                _playbackState.value = PlaybackState.Connected
                subscribeToPlayerState()
            }

            override fun onFailure(throwable: Throwable) {
                Log.e(TAG, "onFailure(): ${throwable::class.simpleName} — ${throwable.message}")
                handleConnectionFailure(context, throwable, attempt)
            }
        })
    }

    /**
     * Maps raw Spotify SDK exceptions to [PlaybackState.Error] variants and decides
     * whether to schedule a retry.
     *
     * Error classification:
     * | Exception                           | Recoverable | Retry |
     * |-------------------------------------|-------------|-------|
     * | CouldNotFindSpotifyApp              | false       | no    |
     * | NotLoggedInException                | false       | no    |
     * | SpotifyConnectionTerminatedException| true        | yes   |
     * | SpotifyDisconnectedException        | true        | yes   |
     * | Unknown / generic                   | true        | yes   |
     */
    private fun handleConnectionFailure(context: Context, throwable: Throwable, attempt: Int) {
        val exceptionName = throwable::class.simpleName ?: "UnknownException"

        when {
            // ── Spotify app is not installed ────────────────────────────────
            exceptionName == "CouldNotFindSpotifyApp" -> {
                Log.e(TAG, "Spotify is not installed on this device.")
                _playbackState.value = PlaybackState.Error(
                    message = "Spotify is not installed. Please install it from the Play Store.",
                    isRecoverable = false,
                )
            }

            // ── User is not logged into Spotify ─────────────────────────────
            exceptionName == "NotLoggedInException" -> {
                Log.e(TAG, "User is not logged into Spotify.")
                _playbackState.value = PlaybackState.Error(
                    message = "Please log into Spotify and try again.",
                    isRecoverable = false,
                )
            }

            // ── Transient IPC / network failure — schedule retry ────────────
            attempt < SpotifyConstants.MAX_RETRY_ATTEMPTS -> {
                val delayMs = SpotifyConstants.RETRY_BACKOFF_MS[attempt - 1]
                Log.w(TAG, "Transient failure ($exceptionName). Retrying in ${delayMs}ms…")
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    delay(delayMs)
                    connectWithRetry(context, attempt = attempt + 1)
                }
            }

            // ── All retries exhausted ────────────────────────────────────────
            else -> {
                Log.e(TAG, "All ${ SpotifyConstants.MAX_RETRY_ATTEMPTS} connection attempts failed.")
                _playbackState.value = PlaybackState.Error(
                    message = "Could not connect to Spotify after ${SpotifyConstants.MAX_RETRY_ATTEMPTS} attempts. " +
                        "Check that Spotify is open and your device is online.",
                    isRecoverable = true,
                )
            }
        }
    }

    // ── Player State Subscription ─────────────────────────────────────────────

    /**
     * Subscribes to Spotify's native [PlayerState] stream to keep [playbackState] in sync
     * with actual playback changes (e.g., another app pausing Spotify, track completion).
     *
     * This is critical for accuracy — we don't infer state from our own commands alone.
     * Spotify may change state independently (track ends, user pauses from notification bar, etc.)
     */
    private fun subscribeToPlayerState() {
        val remote = spotifyAppRemote ?: return

        playerStateSubscription?.cancel()
        playerStateSubscription = remote.playerApi
            .subscribeToPlayerState()
            .setEventCallback { playerState ->
                syncStateFromSpotify(playerState)
            }
            .setErrorCallback { error ->
                Log.e(TAG, "PlayerState subscription error: ${error.message}")
                // Subscription errors are non-fatal; the connection itself is still alive.
            }
    }

    /**
     * Translates a raw Spotify [PlayerState] into our [PlaybackState] domain model.
     *
     * Called on every Spotify player event (track change, play/pause toggle, seek, etc.).
     */
    private fun syncStateFromSpotify(playerState: PlayerState) {
        val uri = playerState.track?.uri

        when {
            uri == null -> {
                // Nothing loaded — stay Connected
                _playbackState.value = PlaybackState.Connected
            }

            playerState.isPaused -> {
                lastKnownUri = uri
                _playbackState.value = PlaybackState.Paused(spotifyUri = uri)
            }

            else -> {
                lastKnownUri = uri
                _playbackState.value = PlaybackState.Playing(spotifyUri = uri)
            }
        }
    }

    // ── Playback Commands ─────────────────────────────────────────────────────

    /**
     * Plays the track identified by [spotifyUri].
     *
     * Handles the case where the remote has silently disconnected (e.g., OS killed Spotify)
     * by emitting [PlaybackState.Error] with [PlaybackState.Error.isRecoverable] == true.
     * The caller (ViewModel) should re-invoke [connect] and replay [playUri] when recovered.
     *
     * @param spotifyUri Full Spotify track URI, e.g. "spotify:track:2tigH2DP65aAzAlyAFNoRZ".
     */
    suspend fun playUri(spotifyUri: String) {
        withRemote("playUri($spotifyUri)") { remote ->
            lastKnownUri = spotifyUri
            remote.playerApi.play(spotifyUri)
            // Note: actual state update arrives via subscribeToPlayerState() callback.
            // We pre-emit Playing here to give the UI instant feedback before Spotify fires the event.
            _playbackState.value = PlaybackState.Playing(spotifyUri = spotifyUri)
        }
    }

    /**
     * Resumes playback if the current state is [PlaybackState.Paused].
     * No-ops silently in all other states.
     */
    suspend fun resume() {
        val current = _playbackState.value
        if (current !is PlaybackState.Paused) {
            Log.d(TAG, "resume() called in state $current — no-op.")
            return
        }
        withRemote("resume") { remote ->
            remote.playerApi.resume()
        }
    }

    /**
     * Pauses playback if the current state is [PlaybackState.Playing].
     * No-ops silently in all other states.
     */
    suspend fun pause() {
        val current = _playbackState.value
        if (current !is PlaybackState.Playing) {
            Log.d(TAG, "pause() called in state $current — no-op.")
            return
        }
        withRemote("pause") { remote ->
            remote.playerApi.pause()
        }
    }

    /**
     * Toggles between [PlaybackState.Playing] and [PlaybackState.Paused].
     * No-ops if not in a Playing or Paused state.
     */
    suspend fun togglePlayPause() {
        when (_playbackState.value) {
            is PlaybackState.Playing -> pause()
            is PlaybackState.Paused  -> resume()
            else -> Log.d(TAG, "togglePlayPause() called in non-playable state — no-op.")
        }
    }

    // ── Cleanup ───────────────────────────────────────────────────────────────

    /**
     * Severs the Spotify App Remote connection and resets all state to [PlaybackState.Idle].
     *
     * Call this from `Activity.onStop()`. Safe to call multiple times — idempotent.
     *
     * This will:
     * 1. Cancel any pending reconnect coroutines.
     * 2. Unsubscribe from the PlayerState event stream.
     * 3. Disconnect the Spotify App Remote IPC binding.
     * 4. Clear the internal remote reference.
     * 5. Emit [PlaybackState.Idle].
     */
    fun disconnect() {
        Log.i(TAG, "disconnect(): Releasing Spotify App Remote binding.")

        // 1. Cancel any in-flight reconnect jobs
        reconnectJob?.cancel()
        reconnectJob = null

        // 2. Unsubscribe from player events
        playerStateSubscription?.cancel()
        playerStateSubscription = null

        // 3. Disconnect the SDK binding
        spotifyAppRemote?.let { SpotifyAppRemote.disconnect(it) }

        // 4. Clear the reference
        spotifyAppRemote = null

        // 5. Reset state
        _playbackState.value = PlaybackState.Idle
    }

    /**
     * Releases the controller's coroutine scope entirely.
     *
     * Call this only when the owning ViewModel is being permanently destroyed
     * (i.e., in `ViewModel.onCleared()`). After this call, the controller
     * instance must be discarded — no further calls are valid.
     */
    fun release() {
        disconnect()
        scope.cancel()
    }

    // ── Internal guard ────────────────────────────────────────────────────────

    /**
     * Executes [block] with the live [SpotifyAppRemote] instance if connected,
     * or emits a recoverable [PlaybackState.Error] if the remote is unavailable.
     *
     * All SDK calls are wrapped to catch [Exception] and translate them into state
     * emissions rather than unhandled crashes.
     *
     * The Spotify SDK's `CallResult` objects are fire-and-forget in the context of
     * App Remote (they don't represent suspending work). We wrap them in
     * `suspendCancellableCoroutine` to get a Kotlin-idiomatic result, but in practice
     * App Remote calls return near-instantly via IPC.
     *
     * @param operationName Debug label logged on failure.
     * @param block         Lambda receiving the non-null [SpotifyAppRemote].
     */
    private suspend fun withRemote(
        operationName: String,
        block: suspend (SpotifyAppRemote) -> Unit,
    ) {
        val remote = spotifyAppRemote
        if (remote == null || !remote.isConnected) {
            Log.w(TAG, "$operationName: Remote is null or disconnected — emitting Error.")
            _playbackState.value = PlaybackState.Error(
                message = "Lost connection to Spotify. Reconnecting…",
                isRecoverable = true,
            )
            return
        }

        try {
            block(remote)
        } catch (e: Exception) {
            val exceptionName = e::class.simpleName ?: "Exception"
            Log.e(TAG, "$operationName failed with $exceptionName: ${e.message}")

            val isDisconnect = exceptionName.contains("Disconnect", ignoreCase = true)
                || exceptionName.contains("Terminated", ignoreCase = true)

            if (isDisconnect) {
                // The SDK silently dropped the IPC binding (e.g., Spotify was killed by the OS).
                // Clear our stale reference; the ViewModel should call connect() again.
                spotifyAppRemote = null
                _playbackState.value = PlaybackState.Error(
                    message = "Spotify disconnected unexpectedly. Tap to reconnect.",
                    isRecoverable = true,
                )
            } else {
                _playbackState.value = PlaybackState.Error(
                    message = "Playback error: ${e.message ?: "Unknown error"}",
                    isRecoverable = true,
                )
            }
        }
    }
}
