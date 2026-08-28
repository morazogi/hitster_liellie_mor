package com.hitstar.lielliemor.data.datasource

import android.content.Context
import android.util.Log
import com.hitstar.lielliemor.data.model.SongModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

/** Name of the JSON asset file bundled in `app/src/main/assets/`. */
private const val ASSET_FILE_NAME = "Hitstar_liellie_mor.json"
private const val TAG = "AssetSongDataSource"

/**
 * Reads and deserialises the Hitstar song catalogue from the application's bundled
 * asset file (`assets/Hitstar_liellie_mor.json`) into a list of [SongModel] objects.
 *
 * ## Caching
 * The JSON file is read and parsed exactly **once** per application session. The
 * resulting list is held in [cachedSongs]. All subsequent calls to [loadSongs] return
 * the cached reference without touching the filesystem again.
 *
 * ## Error handling
 * - [IOException] on asset open/read failure → returns empty list, logs error.
 * - [SerializationException] on malformed JSON → returns empty list, logs error.
 * Both failures are treated as non-fatal because the game can surface a graceful
 * empty-catalogue UI rather than crashing.
 *
 * ## Threading
 * [loadSongs] switches to [Dispatchers.IO] internally for the file read. Callers
 * do not need to manage dispatcher themselves, but must call from a coroutine scope.
 *
 * @param context Application context used to open the assets stream.
 *                Pass the Application context (not Activity) to avoid leaks when
 *                this class is held as a long-lived singleton.
 */
class AssetSongDataSource(private val context: Context) {

    /**
     * Lenient [Json] instance for deserialisation.
     *
     * - `ignoreUnknownKeys = true`: Future JSON fields added to the asset won't break
     *   existing builds — important for a game that may add metadata without a full
     *   app update.
     * - `isLenient = false`: Strict string quoting is enforced to catch authoring errors
     *   early (e.g. unquoted string values in the JSON).
     */
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    /**
     * In-memory cache of the parsed song catalogue.
     *
     * `null` means the file has not yet been read. An empty list means the file was
     * read but could not be parsed (error already logged). The distinction allows
     * consumers to differentiate "not yet loaded" from "loaded but empty/errored".
     *
     * Marked `@Volatile` so the cached reference is visible across coroutines on
     * different threads without requiring a full `synchronized` block.
     */
    @Volatile
    private var cachedSongs: List<SongModel>? = null

    /**
     * Returns the complete song catalogue as a [List] of [SongModel].
     *
     * On the first call: opens `assets/Hitstar_liellie_mor.json`, reads its contents,
     * deserialises it, populates [cachedSongs], and returns the list.
     * On subsequent calls: returns [cachedSongs] immediately without any I/O.
     *
     * **Must be called from a coroutine.** Internally dispatches file I/O to
     * [Dispatchers.IO]; the coroutine will resume on the caller's dispatcher afterwards.
     *
     * @return Parsed list of songs, or an empty list on any read/parse failure.
     */
    suspend fun loadSongs(): List<SongModel> {
        // Fast path: return cached result if already loaded
        cachedSongs?.let { return it }

        return withContext(Dispatchers.IO) {
            parseSongsFromAsset().also { parsed ->
                cachedSongs = parsed
            }
        }
    }

    /**
     * Performs the actual file read and JSON deserialisation.
     *
     * Called on [Dispatchers.IO] by [loadSongs]. All exceptions are caught and
     * converted to an empty list to uphold the non-throwing contract.
     */
    private fun parseSongsFromAsset(): List<SongModel> {
        return try {
            val jsonString = context.assets
                .open(ASSET_FILE_NAME)
                .bufferedReader()
                .use { it.readText() }

            val songs = json.decodeFromString<List<SongModel>>(jsonString)
            Log.i(TAG, "Successfully parsed ${songs.size} songs from $ASSET_FILE_NAME.")
            songs
        } catch (e: IOException) {
            Log.e(TAG, "Failed to open asset '$ASSET_FILE_NAME': ${e.message}", e)
            emptyList()
        } catch (e: SerializationException) {
            Log.e(TAG, "Failed to parse '$ASSET_FILE_NAME' — invalid JSON: ${e.message}", e)
            emptyList()
        } catch (e: IllegalArgumentException) {
            // Thrown by kotlinx.serialization for type mismatches (e.g. String where Int expected)
            Log.e(TAG, "Type mismatch while parsing '$ASSET_FILE_NAME': ${e.message}", e)
            emptyList()
        }
    }

    /**
     * Clears the in-memory cache, forcing the next [loadSongs] call to re-read the
     * asset file.
     *
     * Exposed for testing purposes only. There is no production use case for cache
     * invalidation since the asset file is immutable at runtime.
     */
    internal fun clearCache() {
        cachedSongs = null
    }
}
