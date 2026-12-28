package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverInksTest {
    private val white = 0xFFFFFFFF.toInt()
    private val accents = listOf(0xFF62D8C9, 0xFF8AB4FF, 0xFFF1D65E, 0xFFD9D1C3, 0xFF808080, 0xFF0000FF).map {
        it.toInt()
    }

    @Test
    fun `el blanco se lee en todas, sea cual sea el acento`() {
        accents.forEach { accent ->
            coverInks(accent).forEach { assertTrue(contrastRatio(it, white) >= ACCENT_MIN_CONTRAST) }
        }
    }

    @Test
    fun `son cuatro distintas`() {
        accents.forEach { assertEquals(4, coverInks(it).toSet().size) }
    }

    @Test
    fun `siguen el tono del acento`() {
        val hue = hsvOf(accents[1]).hue
        coverInks(accents[1]).forEach { assertEquals(hue, hsvOf(it).hue, 14f) }
    }
}
