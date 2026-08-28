package com.hitstar.lielliemor.data.repository

import com.hitstar.lielliemor.data.model.SongModel
import kotlinx.coroutines.flow.Flow

/**
 * Contract for accessing the Hitstar song catalogue.
 *
 * The repository is the single entry-point for all song data access in the application.
 * It abstracts the underlying data source ([AssetSongDataSource]) from callers (ViewModels),
 * keeping the presentation layer decoupled from I/O and serialisation details.
 *
 * ## Data characteristics
 * - **Offline-only:** All data is bundled in `assets/Hitstar_liellie_mor.json`.
 *   No network requests are ever made.
 * - **Read-only:** There is no write path. The dataset is authored at build time.
 * - **Effectively static:** The JSON file does not change at runtime, so [Flow] emissions
 *   are single-shot (one value per collector). The [Flow] return type is used for
 *   consistency with Android architecture conventions and to allow ViewModels to
 *   collect via `stateIn` without special-casing.
 *
 * ## Error semantics
 * If the JSON asset is missing or malformed, implementations emit an empty result
 * (`null` or empty list) rather than throwing, and log the error. The UI layer should
 * handle the empty-result case gracefully (e.g. show an error state).
 */
interface SongRepository {

    /**
     * Emits the [SongModel] whose [SongModel.songId] exactly matches [id],
     * or `null` if no such song exists in the catalogue.
     *
     * Lookup is O(1) after the initial asset parse (backed by a `HashMap`).
     *
     * @param id The song identifier extracted from a scanned QR code, e.g. `"song_042"`.
     */
    fun getSongById(id: String): Flow<SongModel?>

    /**
     * Emits the complete list of all [SongModel] entries in the catalogue,
     * in the order they appear in the JSON asset file.
     *
     * Emits an empty list if the asset is unavailable or unparseable.
     */
    fun getAllSongs(): Flow<List<SongModel>>
}
