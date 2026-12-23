package com.lostf1sh.pixelplayeross.data.media

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class MediaNameParserTest {

    @Test
    fun `underscores and the extension are removed from a file name`() {
        assertThat(MediaNameParser.cleanName("الشيخ_ابراهيم_الشعشاعي_-_سورة_يوسف.mp3"))
            .isEqualTo("الشيخ ابراهيم الشعشاعي - سورة يوسف")
    }

    @Test
    fun `a name with an explicit separator is split into artist and title`() {
        val (artist, title) = MediaNameParser.splitArtistAndTitle(
            "الشيخ_ابراهيم_الشعشاعي_-_سورة_يوسف"
        )
        assertThat(artist).isEqualTo("الشيخ ابراهيم الشعشاعي")
        assertThat(title).isEqualTo("سورة يوسف")
    }

    @Test
    fun `a recitation name without a separator still splits before the surah marker`() {
        val (artist, title) = MediaNameParser.splitArtistAndTitle("مشاري_العفاسي_سورة_الرحمن")
        assertThat(artist).isEqualTo("مشاري العفاسي")
        assertThat(title).isEqualTo("سورة الرحمن")
    }

    @Test
    fun `a tagged artist is kept exactly as it was written`() {
        assertThat(MediaNameParser.resolveArtist("مشاري العفاسي", "01_track.mp3"))
            .isEqualTo("مشاري العفاسي")
    }

    @Test
    fun `an unknown tagged artist is recovered from the file name`() {
        assertThat(MediaNameParser.resolveArtist("Unknown Artist", "الشيخ_الشعشاعي_-_سورة_يوسف.mp3"))
            .isEqualTo("الشيخ الشعشاعي")
    }

    @Test
    fun `an unrecoverable artist is left empty rather than called unknown`() {
        assertThat(MediaNameParser.resolveArtist("<unknown>", "track01.mp3")).isEmpty()
        assertThat(MediaNameParser.resolveArtist("", "01.mp3")).isEmpty()
    }

    @Test
    fun `a raw file name becomes the title without its artist half`() {
        val fileName = "الشيخ_الشعشاعي_-_سورة_يوسف.mp3"
        val artist = MediaNameParser.resolveArtist(null, fileName)
        assertThat(MediaNameParser.resolveTitle(fileName, fileName, artist))
            .isEqualTo("سورة يوسف")
    }

    @Test
    fun `a real tagged title is never rewritten`() {
        assertThat(MediaNameParser.resolveTitle("سورة يوسف", "01_track.mp3", "مشاري العفاسي"))
            .isEqualTo("سورة يوسف")
    }

    @Test
    fun `an artist without a separator keeps the whole name`() {
        assertThat(MediaNameParser.resolveArtist(null, "الشيخ_الشعشاعي_سورة_يوسف.mp3"))
            .isEqualTo("الشيخ الشعشاعي")
    }
}
