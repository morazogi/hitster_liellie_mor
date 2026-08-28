package com.hitstar.lielliemor.audio

/**
 * Compile-time constants governing the Spotify App Remote connection.
 *
 * SETUP REQUIRED:
 * ───────────────
 * 1. Register your app at https://developer.spotify.com/dashboard
 * 2. Add your Android package name (com.hitstar.lielliemor) and the SHA-1
 *    fingerprint of your debug/release keystore in the Developer Dashboard settings.
 * 3. Whitelist [REDIRECT_URI] under "Redirect URIs" in the same dashboard.
 * 4. Replace [CLIENT_ID] below with the Client ID shown in your dashboard app.
 *
 * NOTE: These constants are intentionally defined here rather than in BuildConfig
 * to keep the setup self-contained for a single-device deployment. For multi-user
 * distribution, migrate CLIENT_ID to a secrets-manager / BuildConfig field.
 */
object SpotifyConstants {

    /**
     * Your Spotify Developer application Client ID.
     * Replace this placeholder before running the app.
     */
    const val CLIENT_ID: String = "cb4ed743b2ef48b3a8c7a18dae70f7da"

    /**
     * The OAuth redirect URI whitelisted in your Spotify Developer Dashboard.
     * This must exactly match the entry in the dashboard (case-sensitive).
     * The App Remote SDK uses this URI during the auth-view authorization handshake.
     */
    const val REDIRECT_URI: String = "com.hitstar.lielliemor://callback"

    // ── Retry / Backoff Configuration ────────────────────────────────────────

    /** Maximum number of connection attempts before emitting a permanent [PlaybackState.Error]. */
    const val MAX_RETRY_ATTEMPTS: Int = 3

    /**
     * Delay (in milliseconds) before each successive retry attempt.
     * Index 0 → 1st retry, index 1 → 2nd retry, index 2 → 3rd retry.
     * Implements a simple exponential backoff: 1s → 2s → 4s.
     */
    val RETRY_BACKOFF_MS: LongArray = longArrayOf(1_000L, 2_000L, 4_000L)

    // ── Debounce ──────────────────────────────────────────────────────────────

    /**
     * Minimum time (in milliseconds) between successive QR-triggered [SpotifyRemoteController.playUri]
     * calls. Guards against playing the same track multiple times if the scanner fires repeatedly.
     */
    const val PLAY_DEBOUNCE_MS: Long = 2_000L
}
