package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class SliderStepsTest {
    @Test
    fun `el tono se parte en tramos de 30 grados`() {
        assertEquals(0, sliderStep(0f, 0f, 360f, 12))
        assertEquals(0, sliderStep(29.9f, 0f, 360f, 12))
        assertEquals(1, sliderStep(30f, 0f, 360f, 12))
        assertEquals(6, sliderStep(185f, 0f, 360f, 12))
    }

    @Test
    fun `el tope cuenta como el ultimo tramo`() {
        assertEquals(11, sliderStep(360f, 0f, 360f, 12))
    }

    @Test
    fun `fuera del recorrido se queda en los extremos`() {
        assertEquals(0, sliderStep(-5f, 0f, 1f, 10))
        assertEquals(9, sliderStep(2f, 0f, 1f, 10))
    }

    @Test
    fun `sin tramos no hay pasos`() {
        assertEquals(0, sliderStep(0.7f, 0f, 1f, 0))
        assertEquals(0, sliderStep(0.7f, 1f, 1f, 10))
    }
}
