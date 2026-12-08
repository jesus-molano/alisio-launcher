package dev.jesusmolano.alisio.core.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSearchTest {
    private val ytMusic = "com.google.android.apps.youtube.music"
    private val ytMusicRevanced = "app.revanced.android.apps.youtube.music"
    private val spotify = "com.spotify.music"
    private val youtube = "com.google.android.youtube"
    private val youtubeRevanced = "app.revanced.android.youtube"

    private fun dest(target: MusicSearchTarget, pkg: String) = MusicSearchDestination(target, pkg)

    @Test
    fun `sin app elegida los destinos van en el orden del enum`() {
        assertEquals(
            listOf(
                dest(MusicSearchTarget.YT_MUSIC, ytMusic),
                dest(MusicSearchTarget.SPOTIFY, spotify),
                dest(MusicSearchTarget.YOUTUBE, youtube)
            ),
            searchTargets(setOf(youtube, spotify, ytMusic), musicApp = null)
        )
    }

    @Test
    fun `la app de musica elegida va delante`() {
        assertEquals(
            listOf(
                dest(MusicSearchTarget.SPOTIFY, spotify),
                dest(MusicSearchTarget.YT_MUSIC, ytMusic),
                dest(MusicSearchTarget.YOUTUBE, youtube)
            ),
            searchTargets(setOf(youtube, spotify, ytMusic), musicApp = spotify)
        )
    }

    @Test
    fun `una app elegida que no es destino no cambia el orden`() {
        assertEquals(
            listOf(dest(MusicSearchTarget.YT_MUSIC, ytMusic), dest(MusicSearchTarget.SPOTIFY, spotify)),
            searchTargets(setOf(spotify, ytMusic, "deezer.android.app"), musicApp = "deezer.android.app")
        )
    }

    @Test
    fun `una app elegida sin instalar no cuenta`() {
        assertEquals(
            listOf(dest(MusicSearchTarget.YT_MUSIC, ytMusic)),
            searchTargets(setOf(ytMusic), musicApp = spotify)
        )
    }

    @Test
    fun `solo salen los destinos instalados`() {
        assertEquals(listOf(dest(MusicSearchTarget.SPOTIFY, spotify)), searchTargets(setOf(spotify), null))
        assertTrue(searchTargets(emptySet(), null).isEmpty())
        assertTrue(searchTargets(setOf("com.whatsapp"), "com.whatsapp").isEmpty())
    }

    @Test
    fun `la version revanced se usa si es la unica instalada`() {
        assertEquals(
            listOf(
                dest(MusicSearchTarget.YT_MUSIC, ytMusicRevanced),
                dest(MusicSearchTarget.YOUTUBE, youtubeRevanced)
            ),
            searchTargets(setOf(ytMusicRevanced, youtubeRevanced), musicApp = null)
        )
    }

    @Test
    fun `la revanced elegida va delante y con su paquete`() {
        assertEquals(
            listOf(
                dest(MusicSearchTarget.YT_MUSIC, ytMusicRevanced),
                dest(MusicSearchTarget.SPOTIFY, spotify)
            ),
            searchTargets(setOf(spotify, ytMusic, ytMusicRevanced), musicApp = ytMusicRevanced)
        )
    }

    @Test
    fun `con las dos versiones y nada elegido gana la oficial`() {
        assertEquals(
            listOf(
                dest(MusicSearchTarget.YT_MUSIC, ytMusic),
                dest(MusicSearchTarget.YOUTUBE, youtube)
            ),
            searchTargets(setOf(ytMusicRevanced, ytMusic, youtubeRevanced, youtube), musicApp = null)
        )
    }

    @Test
    fun `las direcciones de cada destino`() {
        assertEquals("https://music.youtube.com/search?q=godsmack", searchUrl(MusicSearchTarget.YT_MUSIC, "godsmack"))
        assertEquals("https://open.spotify.com/search/godsmack", searchUrl(MusicSearchTarget.SPOTIFY, "godsmack"))
        assertEquals(
            "https://www.youtube.com/results?search_query=godsmack",
            searchUrl(MusicSearchTarget.YOUTUBE, "godsmack")
        )
    }

    @Test
    fun `los espacios van con mas en la consulta y con por ciento 20 en spotify`() {
        assertEquals(
            "https://music.youtube.com/search?q=the+beatles",
            searchUrl(MusicSearchTarget.YT_MUSIC, "the beatles")
        )
        assertEquals(
            "https://open.spotify.com/search/the%20beatles",
            searchUrl(MusicSearchTarget.SPOTIFY, "the beatles")
        )
        assertEquals(
            "https://www.youtube.com/results?search_query=the+beatles",
            searchUrl(MusicSearchTarget.YOUTUBE, "the beatles")
        )
    }

    @Test
    fun `codifica el ampersand las tildes y el mas`() {
        assertEquals(
            "https://music.youtube.com/search?q=simon+%26+garfunkel",
            searchUrl(MusicSearchTarget.YT_MUSIC, "simon & garfunkel")
        )
        assertEquals(
            "https://music.youtube.com/search?q=h%C3%A9roes+del+silencio",
            searchUrl(MusicSearchTarget.YT_MUSIC, "héroes del silencio")
        )
        assertEquals(
            "https://open.spotify.com/search/h%C3%A9roes%20%26%20c%2B%2B",
            searchUrl(MusicSearchTarget.SPOTIFY, "héroes & c++")
        )
        assertEquals(
            "https://www.youtube.com/results?search_query=a%3Fb%3Dc%23d%2Fe",
            searchUrl(MusicSearchTarget.YOUTUBE, "a?b=c#d/e")
        )
    }

    @Test
    fun `la consulta va recortada`() {
        assertEquals("https://open.spotify.com/search/godsmack", searchUrl(MusicSearchTarget.SPOTIFY, "  godsmack "))
    }

    @Test
    fun `se ofrece la musica sin resultados y con tres letras`() {
        assertEquals("godsmack", musicOffer("godsmack", enabled = true, nothingElse = true, hasDestination = true))
        assertEquals("abc", musicOffer("abc", enabled = true, nothingElse = true, hasDestination = true))
        assertEquals("a b c", musicOffer("  a  b c ", enabled = true, nothingElse = true, hasDestination = true))
        assertEquals("ñúü", musicOffer("ñúü", enabled = true, nothingElse = true, hasDestination = true))
        assertEquals("u2 one", musicOffer("u2 one", enabled = true, nothingElse = true, hasDestination = true))
    }

    @Test
    fun `menos de tres letras no se ofrece`() {
        listOf("", "  ", "g", "go", "u2", "2+2", "1984", "...", "a 1 b", "!? ¿").forEach {
            assertNull(it, musicOffer(it, enabled = true, nothingElse = true, hasDestination = true))
        }
    }

    @Test
    fun `no se ofrece con la opcion apagada otros resultados o sin destino`() {
        assertNull(musicOffer("godsmack", enabled = false, nothingElse = true, hasDestination = true))
        assertNull(musicOffer("godsmack", enabled = true, nothingElse = false, hasDestination = true))
        assertNull(musicOffer("godsmack", enabled = true, nothingElse = true, hasDestination = false))
    }
}
