package com.hitstar.lielliemor.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Domain model representing a single song entry in the Hitstar Liellie & Mor game.
 *
 * This class is the single canonical representation of a song throughout the entire
 * application — from JSON deserialisation in [AssetSongDataSource] all the way through
 * to the UI reveal card. No separate DTO or entity class is needed given the app's
 * fully-offline, read-only data access pattern.
 *
 * JSON schema (source: `assets/Hitstar_liellie_mor.json`):
 * ```json
 * {
 *   "song_id":     "song_042",
 *   "title":       "Song Name",
 *   "artist":      "Artist Name",
 *   "sender":      "Mor",
 *   "rating":      9,
 *   "spotify_uri": "spotify:track:2tigH2DP65aAzAlyAFNoRZ"
 * }
 * ```
 *
 * @property songId     Unique identifier used as the QR code payload (e.g. `"song_042"`).
 *                      Matches the pattern `song_\d+`. This is the key used by
 *                      [SongRepository.getSongById] for O(1) lookup after initial parse.
 * @property title      Human-readable song title, revealed on-screen only after the player
 *                      triggers the "Reveal Answer" toggle.
 * @property artist     Human-readable artist name, revealed alongside [title].
 * @property sender     The person who sent this song during the pre-game exchange.
 *                      Expected values: `"Mor"` or `"Liellie"`.
 * @property rating     The rating (1–10) given to this song by the recipient during the
 *                      pre-game exchange. Displayed as "Rating: X / 10" on the reveal card.
 * @property spotifyUri Full Spotify track URI used to trigger playback via the App Remote SDK.
 *                      Format: `"spotify:track:<22-char-base62-id>"`.
 */
@Serializable
data class SongModel(
    @SerialName("song_id")
    val songId: String,

    val title: String,

    val artist: String,

    val sender: String,

    val rating: Int,

    @SerialName("spotify_uri")
    val spotifyUri: String,
)
