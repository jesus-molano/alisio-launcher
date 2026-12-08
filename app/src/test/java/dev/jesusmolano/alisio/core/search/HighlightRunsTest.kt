package dev.jesusmolano.alisio.core.search

import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightRunsTest {
    @Test
    fun `las posiciones seguidas forman un tramo`() {
        assertEquals(listOf(7..10), highlightRuns(intArrayOf(7, 8, 9, 10), "Google Maps"))
        assertEquals(listOf(0..1), highlightRuns(intArrayOf(0, 1), "Spotify"))
    }

    @Test
    fun `las iniciales se pintan`() {
        assertEquals(listOf(0..0, 7..7), highlightRuns(intArrayOf(0, 7), "Google Maps"))
    }

    @Test
    fun `una letra suelta en medio de una palabra no se pinta`() {
        // «ytm»: se pintan la Y y la M, no la t de en medio.
        assertEquals(listOf(0..0, 8..8), highlightRuns(intArrayOf(0, 3, 8), "YouTube Music"))
        // «wapp»: la W y las dos pes seguidas.
        assertEquals(listOf(0..0, 6..7), highlightRuns(intArrayOf(0, 2, 6, 7), "WhatsApp"))
    }

    @Test
    fun `sin posiciones o fuera del titulo no hay tramos`() {
        assertEquals(emptyList<IntRange>(), highlightRuns(IntArray(0), "Spotify"))
        assertEquals(listOf(0..2), highlightRuns(intArrayOf(0, 1, 2, 3, 4), "abc"))
    }
}
