package com.hitstar.lielliemor.data.repository

import android.util.Log
import com.hitstar.lielliemor.data.datasource.AssetSongDataSource
import com.hitstar.lielliemor.data.model.SongModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val TAG = "SongRepositoryImpl"

/**
 * Production implementation of [SongRepository] backed by [AssetSongDataSource].
 *
 * ## Lookup strategy
 * [getSongById] builds a [HashMap] index keyed by [SongModel.songId] on first access,
 * giving O(1) song lookup regardless of catalogue size. The index is rebuilt lazily
 * alongside the source list — both share the same [AssetSongDataSource.loadSongs] call.
 *
 * ## Flow semantics
 * Both [getSongById] and [getAllSongs] return cold [Flow]s. Each new collector triggers
 * a fresh [AssetSongDataSource.loadSongs] call, which returns the in-memory cached list
 * after the first read — so collection is effectively instant on repeat calls.
 *
 * Flows emit exactly **one value** then complete. This is intentional: the dataset is
 * static at runtime, so continuous emission would be misleading. ViewModels should
 * convert these to [kotlinx.coroutines.flow.StateFlow] via `stateIn` to retain the
 * last value across recompositions.
 *
 * ## I/O dispatching
 * File I/O is handled inside [AssetSongDataSource.loadSongs] on [kotlinx.coroutines.Dispatchers.IO].
 * This class does not need to shift dispatchers itself.
 *
 * @param dataSource The [AssetSongDataSource] supplying the parsed song list.
 */
class SongRepositoryImpl(
    private val dataSource: AssetSongDataSource,
) : SongRepository {

    /**
     * Lazy index of all songs keyed by [SongModel.songId].
     * Built from [AssetSongDataSource.loadSongs] on the first [getSongById] call
     * and reused thereafter.
     */
    private var songIndex: Map<String, SongModel>? = null

    // ── SongRepository ────────────────────────────────────────────────────────

    /**
     * Emits the [SongModel] matching [id], or `null` if the ID is not in the catalogue.
     *
     * The lookup uses [songIndex] for O(1) performance. If the index has not been built
     * yet, [AssetSongDataSource.loadSongs] is called first (which returns the cached
     * list on all calls after the first).
     *
     * Example:
     * ```kotlin
     * viewModelScope.launch {
     *     repository.getSongById("song_042").collect { song ->
     *         // song is SongModel? — null if ID not found
     *     }
     * }
     * ```
     *
     * @param id Song identifier extracted from the scanned QR code, e.g. `"song_042"`.
     */
    override fun getSongById(id: String): Flow<SongModel?> = flow {
        val index = getOrBuildIndex()
        val song = index[id]

        if (song == null) {
            Log.w(TAG, "getSongById(\"$id\"): no matching song found in catalogue.")
        } else {
            Log.d(TAG, "getSongById(\"$id\"): found \"${song.title}\" by ${song.artist}.")
        }

        emit(song)
    }

    /**
     * Emits the complete ordered list of all songs in the catalogue.
     *
     * Order matches the array order in `assets/Hitstar_liellie_mor.json`.
     * Emits an empty list if the asset could not be read or parsed
     * (error already logged by [AssetSongDataSource]).
     *
     * Example:
     * ```kotlin
     * viewModelScope.launch {
     *     repository.getAllSongs().collect { songs ->
     *         // songs: List<SongModel>
     *     }
     * }
     * ```
     */
    override fun getAllSongs(): Flow<List<SongModel>> = flow {
        val songs = dataSource.loadSongs()
        Log.d(TAG, "getAllSongs(): emitting ${songs.size} songs.")
        emit(songs)
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    /**
     * Returns the song index, building it on first call.
     *
     * This function is called from within a [flow] builder that already runs on
     * [kotlinx.coroutines.Dispatchers.IO] (via [AssetSongDataSource.loadSongs]),
     * so no additional dispatcher shift is needed here.
     *
     * The index is stored as an instance variable rather than being rebuilt on every
     * [getSongById] call, capping the cost of repeated QR scans to a single map lookup.
     */
    private suspend fun getOrBuildIndex(): Map<String, SongModel> {
        songIndex?.let { return it }

        val songs = dataSource.loadSongs()
        val index = songs.associateBy { it.songId }

        Log.d(TAG, "Built song index with ${index.size} entries.")
        songIndex = index
        return index
    }
}
