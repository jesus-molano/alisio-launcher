package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatcherTest {
    private fun quality(query: String, name: String) = match(query, name)?.quality

    @Test
    fun `cada regla da su calidad`() {
        assertEquals(QUALITY_EXACT, quality("maps", "maps"))
        assertEquals(QUALITY_PREFIX, quality("you", "youtube"))
        assertEquals(QUALITY_WORD_START, quality("maps", "google maps"))
        assertEquals(QUALITY_INITIALS, quality("gm", "google maps"))
        assertEquals(QUALITY_SUBSEQUENCE, quality("ytb", "youtube"))
        assertEquals(QUALITY_TYPO, quality("spotufy", "spotify music"))
    }

    @Test
    fun `las letras en orden empiezan en un inicio de palabra`() {
        assertNull(match("tube", "youtube"))
        assertNull(match("spo", "las perdomo y compania"))
        assertNull(match("spo", "losbros #privado"))
        assertEquals(QUALITY_PREFIX, quality("spo", "spotify"))
    }

    @Test
    fun `dentro de una palabra el tramo mide como mucho dos veces y media`() {
        // s…p…o en «subscriptions» ocupa 11 letras, más que 3 × 2,5.
        assertNull(match("spo", "subscriptions"))
        assertEquals(QUALITY_SUBSEQUENCE, quality("wapp", "whatsapp"))
        assertEquals(QUALITY_SUBSEQUENCE, quality("wa", "whatsapp"))
    }

    @Test
    fun `pasar a otra palabra solo vale en su inicio`() {
        assertEquals(QUALITY_SUBSEQUENCE, quality("ytm", "youtube music"))
        assertArrayEquals(intArrayOf(0, 3, 8), match("ytm", "youtube music")!!.positions)
        assertEquals(QUALITY_SUBSEQUENCE, quality("gmaps", "google maps"))
        // La «s» solo está dentro de «music», no en su inicio.
        assertNull(match("yus", "you music"))
    }

    @Test
    fun `sin letras en orden solo valen las reglas fuertes`() {
        assertNull(match("wifi", "pull down notifications", letters = false))
        assertNull(match("wapp", "whatsapp", letters = false))
        assertEquals(QUALITY_PREFIX, match("wi", "wifi", letters = false)?.quality)
        assertEquals(QUALITY_INITIALS, match("am", "airplane mode", letters = false)?.quality)
    }

    @Test
    fun `gana la regla mas estricta`() {
        // «ss» es a la vez prefijo y secuencia de «ssh server».
        assertEquals(QUALITY_PREFIX, quality("ss", "ssh server"))
    }

    @Test
    fun `sin coincidencia devuelve null`() {
        assertNull(match("zzz", "youtube"))
        assertNull(match("", "youtube"))
    }

    @Test
    fun `la errata solo cuenta con cuatro letras o mas`() {
        assertNull(match("spx", "spotify"))
        assertEquals(QUALITY_TYPO, quality("sptoify", "spotify"))
        assertEquals(QUALITY_TYPO, quality("whatsaap", "whatsapp business"))
        assertEquals(QUALITY_TYPO, quality("mapz", "google maps"))
    }

    @Test
    fun `dos erratas no cuentan`() {
        assertNull(match("spxtxfy", "spotify"))
    }

    @Test
    fun `las posiciones marcan lo que coincide`() {
        assertArrayEquals(intArrayOf(7, 8, 9, 10), match("maps", "google maps")!!.positions)
        assertArrayEquals(intArrayOf(0, 7), match("gm", "google maps")!!.positions)
        assertArrayEquals(intArrayOf(0, 3, 5), match("ytb", "youtube")!!.positions)
        assertTrue(match("spotufy", "spotify")!!.positions.isEmpty())
    }

    @Test
    fun `una edicion de distancia`() {
        assertTrue(withinOneEdit("casa", "cosa"))
        assertTrue(withinOneEdit("casa", "cas"))
        assertTrue(withinOneEdit("casa", "casas"))
        assertTrue(withinOneEdit("casa", "caas"))
        assertTrue(withinOneEdit("casa", "casa"))
        assertTrue(!withinOneEdit("casa", "coso"))
        assertTrue(!withinOneEdit("casa", "ca"))
    }
}
