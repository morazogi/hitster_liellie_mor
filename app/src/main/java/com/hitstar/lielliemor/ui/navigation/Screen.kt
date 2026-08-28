package com.hitstar.lielliemor.ui.navigation

/**
 * Sealed class representing every navigable destination in the app.
 *
 * Using sealed class + companion object constants keeps route strings typed
 * and co-located with their argument key definitions, preventing typo mismatches
 * between the NavHost route definition and the navigate() call sites.
 */
sealed class Screen(val route: String) {

    /** Full-screen QR camera scanner. Entry point of the app. */
    data object Scan : Screen("scan")

    /**
     * Blind-mode game screen for a specific song.
     *
     * @param songId The [SONG_ID_ARG] value embedded in the route, e.g. `"song_042"`.
     */
    data object Game : Screen("game/{$SONG_ID_ARG}") {
        /** Named navigation argument key for the song ID. */
        const val SONG_ID_ARG = "songId"

        /** Builds the concrete route string with the given [songId] for navigation. */
        fun routeFor(songId: String) = "game/$songId"
    }

    companion object {
        private const val SONG_ID_ARG = "songId"
    }
}
