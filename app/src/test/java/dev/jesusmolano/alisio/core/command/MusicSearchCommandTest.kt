package dev.jesusmolano.alisio.core.command

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicSearchCommandTest {
    @Test
    fun `con prefijo devuelve lo que hay que buscar`() {
        assertEquals("godsmack", parseMusicSearch("pon godsmack"))
        assertEquals("Godsmack", parseMusicSearch("play Godsmack"))
        assertEquals("godsmack", parseMusicSearch("poner godsmack"))
        assertEquals("godsmack", parseMusicSearch("escucha godsmack"))
        assertEquals("godsmack", parseMusicSearch("escuchar godsmack"))
        assertEquals("godsmack", parseMusicSearch("ponme godsmack"))
        assertEquals("Godsmack", parseMusicSearch("listen to Godsmack"))
        assertEquals("godsmack", parseMusicSearch("♪godsmack"))
    }

    @Test
    fun `el prefijo no distingue mayusculas`() {
        assertEquals("godsmack", parseMusicSearch("Pon godsmack"))
        assertEquals("godsmack", parseMusicSearch("PLAY godsmack"))
        assertEquals("godsmack", parseMusicSearch("Listen To godsmack"))
    }

    @Test
    fun `conserva las tildes y las mayusculas de la consulta`() {
        assertEquals("Héroes del Silencio", parseMusicSearch("♪ Héroes del Silencio"))
        assertEquals("canción de cuna", parseMusicSearch("pon canción de cuna"))
        assertEquals("Mägo de Oz", parseMusicSearch("pon Mägo de Oz"))
    }

    @Test
    fun `recorta y junta los espacios`() {
        assertEquals("the beatles", parseMusicSearch("  pon   the   beatles  "))
        assertEquals("godsmack", parseMusicSearch("listen   to godsmack"))
    }

    @Test
    fun `pon musica y play music siguen siendo reanudar`() {
        listOf("pon música", "pon musica", "play music", "Play  Music", "poner música", "♪ música", "escucha music")
            .forEach { assertNull(it, parseMusicSearch(it)) }
    }

    @Test
    fun `musica con algo detras si es una busqueda`() {
        assertEquals("música clásica", parseMusicSearch("pon música clásica"))
    }

    @Test
    fun `sin prefijo o sin nada detras no es una busqueda`() {
        listOf("godsmack", "", "   ", "pon", "pon ", "ponme", "play", "♪", "♪  ", "ponmegodsmack", "player", "playlist")
            .forEach { assertNull(it, parseMusicSearch(it)) }
    }

    @Test
    fun `el prefijo tiene que ir al principio`() {
        assertNull(parseMusicSearch("godsmack pon"))
        assertNull(parseMusicSearch("quiero play godsmack"))
    }

    @Test
    fun `pon alarma 7 es el reloj y no musica`() {
        listOf(
            "pon alarma 7",
            "pon alarma 7:30",
            "poner alarma a las 7",
            "pon la alarma a las 7",
            "pon alarma",
            "pon despertador 8",
            "pon temporizador 10",
            "pon el temporizador de 5 minutos",
            "play alarm 7",
            "play timer 10",
            "play the alarm"
        ).forEach { assertNull(it, parseMusicSearch(it)) }
    }

    @Test
    fun `pon wifi y pon linterna son el telefono y no musica`() {
        listOf(
            "pon wifi",
            "pon linterna",
            "pon la linterna",
            "poner wifi",
            "pon bluetooth",
            "pon modo avión",
            "pon no molestar",
            "pon brillo 40",
            "play wifi",
            "escucha linterna"
        ).forEach { assertNull(it, parseMusicSearch(it)) }
    }

    @Test
    fun `un artista que se parece a una orden sigue siendo musica`() {
        assertEquals("wifi analyzer", parseMusicSearch("pon wifi analyzer"))
        assertEquals("Alarma!", parseMusicSearch("pon Alarma!"))
        assertEquals("linterna verde", parseMusicSearch("pon linterna verde"))
    }

    @Test
    fun `una consulta que empieza por una palabra del reloj se cede al reloj`() {
        // Precio aceptado: un título que empiece por «alarma» no se puede buscar con prefijo; sí sin él.
        assertNull(parseMusicSearch("play the alarm clock"))
        assertNull(parseMusicSearch("pon alarma para dos"))
    }

    @Test
    fun `lo que se lee como otra orden no es musica`() {
        val agenda: (String) -> Boolean = { it.startsWith("mañana") }
        assertNull(parseMusicSearch("pon mañana 9 dentista", agenda))
        assertEquals("godsmack", parseMusicSearch("pon godsmack", agenda))
    }

    @Test
    fun `la otra orden recibe el resto sin el prefijo`() {
        var seen: String? = null
        parseMusicSearch("pon   Mañana  9") {
            seen = it
            false
        }
        assertEquals("Mañana 9", seen)
    }

    @Test
    fun `play store no gana a la app play store`() {
        assertEquals("Store", parseMusicSearch("Play Store"))
        assertFalse(musicSearchWins("Play Store", "Play Store"))
        assertFalse(musicSearchWins("play  store", "Play Store"))
        assertFalse(musicSearchWins("play música", "Play Música"))
    }

    @Test
    fun `mientras se escribe el nombre de la app Enter sigue siendo de la app`() {
        assertFalse(musicSearchWins("play sto", "Play Store"))
        assertFalse(musicSearchWins("play s", "Play Store"))
        assertFalse(musicSearchWins("Play  Gam", "Play Games"))
        assertFalse(musicSearchWins("play store", "Play Store Beta"))
    }

    @Test
    fun `la busqueda gana si el mejor resultado se llama distinto o no hay`() {
        assertTrue(musicSearchWins("pon godsmack", null))
        assertTrue(musicSearchWins("pon godsmack", "Godsmack Fan App"))
        assertTrue(musicSearchWins("pon godsmack", "Pon Pon"))
        assertTrue(musicSearchWins("play store beta", "Play Store"))
    }

    @Test
    fun `el prefijo se reconoce aunque la orden se ceda a otra parte`() {
        listOf("pon alarma 7", "pon alarma para dos", "play wifi", "ponme algo", "♪").forEach {
            assertTrue(it, hasMusicPrefix(it))
        }
        listOf("godsmack", "alarma 7", "player", "ponmegodsmack", "").forEach {
            assertFalse(it, hasMusicPrefix(it))
        }
    }
}
