package com.hitstar.lielliemor

import android.app.Application
import com.hitstar.lielliemor.audio.SpotifyRemoteController
import com.hitstar.lielliemor.data.datasource.AssetSongDataSource
import com.hitstar.lielliemor.data.repository.SongRepository
import com.hitstar.lielliemor.data.repository.SongRepositoryImpl

/**
 * Custom [Application] class serving as the manual dependency injection root
 * for app-scoped singletons.
 *
 * ## Singletons hosted here
 * - [AssetSongDataSource] — reads `assets/Hitstar_liellie_mor.json` once and caches it.
 * - [songRepository] ([SongRepositoryImpl]) — exposes [getSongById] and [getAllSongs] flows.
 * - [spotifyController] ([SpotifyRemoteController]) — manages the Spotify App Remote IPC binding.
 *
 * ## Why manual DI?
 * This is a single-device, single-user hobby app with ~15 source files. Hilt or Koin
 * would add meaningful build complexity without benefit. [GameViewModel.Factory] reads
 * these singletons from `(application as HitstarApp)` via the [CreationExtras] API.
 *
 * ## Lifecycle
 * [spotifyController] is connected in [MainActivity.onStart] and disconnected in
 * [MainActivity.onStop]. It must NOT be released here — it survives across rotations
 * via the ViewModel and is only permanently released when the Activity is finished.
 */
class HitstarApp : Application() {

    /** Reads and deserialises the bundled JSON asset. Caches the result in memory. */
    private val assetDataSource: AssetSongDataSource by lazy {
        AssetSongDataSource(applicationContext)
    }

    /** Repository providing song lookup by ID and full catalogue access. */
    val songRepository: SongRepository by lazy {
        SongRepositoryImpl(assetDataSource)
    }

    /**
     * Spotify App Remote controller.
     *
     * Connection lifecycle managed by [MainActivity]:
     * - Connect: `onStart()` → `spotifyController.connect(this)`
     * - Disconnect: `onStop()` → `spotifyController.disconnect()`
     * - Release: `onDestroy()` → `spotifyController.release()`
     */
    val spotifyController: SpotifyRemoteController by lazy {
        SpotifyRemoteController()
    }

    override fun onCreate() {
        super.onCreate()
        // Singletons are lazily initialised — no eager work here
    }
}
