package com.lostf1sh.pixelplayeross.data.model

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize

@Immutable
@Parcelize
data class Song(
    val id: String,
    val title: String,
    /**
     * Legacy artist display string.
     * - With multi-artist parsing enabled by default, this typically contains only the primary artist for backward compatibility.
     * For accurate display of all artists, use the [artists] list and [displayArtist] property.
     */
    val artist: String,
    val artistId: Long,
    val artists: List<ArtistRef> = emptyList(),
    val album: String,
    val albumId: Long,
    val albumArtist: String? = null,
    val path: String,
    val contentUriString: String,
    val albumArtUriString: String?,
    val duration: Long,
    val genre: String? = null,
    val lyrics: String? = null,
    val isFavorite: Boolean = false,
    val trackNumber: Int = 0,
    val discNumber: Int? = null,
    val year: Int = 0,
    val dateAdded: Long = 0,
    val dateModified: Long = 0,
    val mimeType: String?,
    val bitrate: Int?,
    val sampleRate: Int?,
    val navidromeId: String? = null,
    val jellyfinId: String? = null,
) : Parcelable {
    /**
     * Returns the display string for artists.
     * If multiple artists exist (populated during sync), joins them with ", ".
     * Falls back to the raw artist field (splitting is done at sync time, not display time).
     */
    val displayArtist: String
        get() {
            if (artists.isNotEmpty()) {
                val joined = artists.sortedByDescending { it.isPrimary }.joinToString(", ") { it.name }
                if (!com.lostf1sh.pixelplayeross.data.media.MediaNameParser.isUnknown(joined)) {
                    return joined
                }
            }
            // No usable tag: recover the artist from the file name rather than showing nothing.
            return com.lostf1sh.pixelplayeross.data.media.MediaNameParser.resolveArtist(artist, fileName)
        }

    /** The file's own name, used when the tags carry nothing usable. */
    val fileName: String?
        get() = path.substringAfterLast('/').takeIf { it.isNotBlank() }

    /**
     * The title to show: the tagged title, or the file name with its separators resolved and the
     * artist half removed when the tags are missing.
     */
    val displayTitle: String
        get() = com.lostf1sh.pixelplayeross.data.media.MediaNameParser
            .resolveTitle(title, fileName, displayArtist)
            .ifEmpty { title }

    /**
     * Returns the primary artist from the artists list,
     * or creates one from the legacy artist field.
     */
    val primaryArtist: ArtistRef
        get() = artists.find { it.isPrimary }
            ?: artists.firstOrNull()
            ?: ArtistRef(id = artistId, name = artist, isPrimary = true)

    companion object {
        fun emptySong(): Song {
            return Song(
                id = "-1",
                title = "",
                artist = "",
                artistId = -1L,
                artists = emptyList(),
                album = "",
                albumId = -1L,
                albumArtist = null,
                path = "",
                contentUriString = "",
                albumArtUriString = null,
                duration = 0L,
                genre = null,
                lyrics = null,
                isFavorite = false,
                trackNumber = 0,
                discNumber = null,
                year = 0,
                dateAdded = 0,
                dateModified = 0,
                mimeType = "-",
                bitrate = 0,
                sampleRate = 0,
                navidromeId = null,
                jellyfinId = null
            )
        }
    }
}
