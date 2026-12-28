package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LineLookTest {
    private val white = 0xFFEDF1F7.toInt()
    private val accent = 0xFF7FD1C7.toInt()

    @Test
    fun `lo guardado que no se conoce vale lo de serie`() {
        LineTint.entries.forEach { assertEquals(it, LineTint.parse(it.id)) }
        LineWidth.entries.forEach { assertEquals(it, LineWidth.parse(it.id)) }
        assertEquals(LineTint.WHITE, LineTint.parse("otro"))
        assertEquals(LineWidth.MEDIUM, LineWidth.parse(null))
    }

    @Test
    fun `sin color propio la línea sigue blanca`() {
        assertEquals(white, lineColor(LineTint.CUSTOM, null, white, GRAPHITE_BACKGROUND, accent))
        assertEquals(accent, lineColor(LineTint.ACCENT, null, white, GRAPHITE_BACKGROUND, accent))
    }

    @Test
    fun `solo los colores oscuros piden texto oscuro`() {
        assertTrue(isDarkLine(GRAPHITE_BACKGROUND))
        assertTrue(isDarkLine(0xFF14213D.toInt()))
        assertFalse(isDarkLine(white))
        assertFalse(isDarkLine(accent))
        assertFalse(isDarkLine(0xFFE4572E.toInt()))
    }
}
