package dev.jesusmolano.alisio.core.thread

import org.junit.Assert.assertEquals
import org.junit.Test

class WordRailTest {
    private val widths = listOf(50f, 60f, 70f)

    @Test
    fun `reparte de filo a filo si cabe`() {
        val rail = wordRail(widths, listOf(1f, 0f, 0f), available = 400f, margin = 10f)
        assertEquals(10f, rail.starts.first(), 0f)
        assertEquals(390f, rail.starts.last() + widths.last(), 0.01f)
        assertEquals(400f, rail.width, 0f)
    }

    @Test
    fun `si no cabe van seguidas y la fila es más ancha`() {
        val rail = wordRail(widths, listOf(1f, 0f, 0f), available = 100f, margin = 10f)
        assertEquals(listOf(10f, 60f, 120f), rail.starts)
        assertEquals(200f, rail.width, 0f)
    }

    @Test
    fun `se hunde justo bajo la elegida`() {
        val rail = wordRail(widths, listOf(0f, 1f, 0f), available = 100f, margin = 10f)
        assertEquals(60f, rail.left, 0f)
        assertEquals(120f, rail.right, 0f)
        assertEquals(1f, rail.depth, 0f)
    }

    @Test
    fun `a medio cambio queda entre las dos sin levantarse`() {
        val rail = wordRail(widths, listOf(0.5f, 0.5f, 0f), available = 100f, margin = 10f)
        assertEquals(35f, rail.left, 0.01f)
        assertEquals(90f, rail.right, 0.01f)
        assertEquals(1f, rail.depth, 0f)
    }

    @Test
    fun `sin elegida el hilo va recto`() {
        assertEquals(0f, wordRail(widths, listOf(0f, 0f, 0f), 400f, 10f).depth, 0f)
        assertEquals(0f, wordRail(emptyList(), emptyList(), 400f, 10f).depth, 0f)
    }

    @Test
    fun `una sola palabra empieza en el filo`() {
        assertEquals(10f, wordRail(listOf(50f), listOf(1f), 400f, 10f).starts.single(), 0f)
    }
}
