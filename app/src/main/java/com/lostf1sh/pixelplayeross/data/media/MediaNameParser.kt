package com.lostf1sh.pixelplayeross.data.media

/**
 * Turns what a file actually carries into something a person can read.
 *
 * A tagged file needs none of this: its title and artist are already the words the release used.
 * The work here is for the other case, a file whose tags are missing or empty, where the only
 * information left is the file name: `الشيخ_ابراهيم_الشعشاعي_-_سورة_يوسف.mp3` is not a title, it is
 * a file name with its separators intact.
 */
object MediaNameParser {

    /** Values that mean "we do not know", which must never reach the screen. */
    private val UNKNOWN_VALUES = setOf(
        "unknown", "unknown artist", "unknown album", "<unknown>", "null", "none", "n/a",
        "غير معروف", "فنان غير معروف",
    )

    private val SEPARATORS = listOf(" - ", " – ", " — ", " _ ", "_", "|", "｜")

    /** Markers that begin the title half in a recitation library, when the artist comes first. */
    private val TITLE_MARKERS = listOf("سورة", "سوره", "surah", "surat", "جزء", "juz")

    private val HONORIFICS = listOf("الشيخ", "القارئ", "الدكتور", "الشيخ الدكتور", "sheikh", "shaykh")

    /** True when a stored value carries no usable information. */
    fun isUnknown(value: String?): Boolean {
        val trimmed = value?.trim().orEmpty()
        return trimmed.isEmpty() || UNKNOWN_VALUES.contains(trimmed.lowercase())
    }

    /** Underscores, dots used as separators and stray spacing become one readable string. */
    fun cleanName(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val withoutExtension = raw.substringBeforeLast('.', raw)
        val spaced = withoutExtension
            .replace('_', ' ')
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        return spaced
    }

    /**
     * Splits a cleaned name into artist and title where the name carries both, and otherwise
     * returns an empty artist rather than inventing one.
     */
    fun splitArtistAndTitle(name: String): Pair<String, String> {
        val cleaned = cleanName(name)
        if (cleaned.isEmpty()) return "" to ""

        // An explicit separator is the clearest signal there is.
        for (separator in SEPARATORS) {
            val index = cleaned.indexOf(separator)
            if (index > 0) {
                val left = cleaned.substring(0, index).trim()
                val right = cleaned.substring(index + separator.length).trim()
                if (left.isNotEmpty() && right.isNotEmpty()) {
                    return left to right
                }
            }
        }

        // A recitation name usually reads "<reciter> سورة <surah>", sometimes behind a honorific.
        val lower = cleaned.lowercase()
        val markerIndex = TITLE_MARKERS
            .map { marker -> lower.indexOf(marker) }
            .filter { it > 0 }
            .minOrNull()
        if (markerIndex != null) {
            val artist = cleaned.substring(0, markerIndex).trim().trim('-', '–', '—', ',', ':')
            val title = cleaned.substring(markerIndex).trim()
            if (artist.isNotEmpty() && title.isNotEmpty()) {
                return artist to title
            }
        }
        return "" to cleaned
    }

    /**
     * The artist to show for a song: the tagged one when it exists, otherwise one recovered from
     * the file name, otherwise empty so nothing claims to be an unknown artist.
     */
    fun resolveArtist(taggedArtist: String?, fileName: String?): String {
        if (!isUnknown(taggedArtist)) return taggedArtist!!.trim()
        val (fromName, _) = splitArtistAndTitle(fileName ?: return "")
        if (!isUnknown(fromName)) return fromName
        // A name that starts with a honorific is an artist even without a separator.
        val cleaned = cleanName(fileName)
        val firstWord = cleaned.split(' ').firstOrNull().orEmpty()
        if (HONORIFICS.any { it.equals(firstWord, ignoreCase = true) } && cleaned.split(' ').size >= 2) {
            return cleaned
        }
        return ""
    }

    /**
     * The title to show for a song: the tagged one when it exists, otherwise the file name with its
     * separators resolved and any artist half removed.
     */
    fun resolveTitle(taggedTitle: String?, fileName: String?, artist: String): String {
        val cleanedTag = cleanName(taggedTitle)
        val cleanedFile = cleanName(fileName)
        val titleIsRawFileName = cleanedTag.isEmpty() ||
            cleanedTag.equals(cleanedFile, ignoreCase = true) ||
            (taggedTitle?.contains('_') == true)
        if (!titleIsRawFileName) return cleanedTag

        val (_, fromName) = splitArtistAndTitle(fileName ?: return cleanedTag)
        if (fromName.isNotEmpty()) return fromName

        // Nothing to split on: drop a leading artist that was recovered from the same name.
        if (artist.isNotEmpty() && cleanedFile.startsWith(artist, ignoreCase = true)) {
            val remainder = cleanedFile.substring(artist.length).trim().trim('-', '–', '—')
            if (remainder.isNotEmpty()) return remainder
        }
        return cleanedFile
    }
}
