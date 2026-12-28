package dev.jesusmolano.alisio.core.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageSwipeTest {
    private val slop = 20f

    @Test
    fun `un desplazamiento vertical torcido no pasa de pagina`() {
        assertEquals(false, turnsPage(dx = 25f, dy = 30f, slop = slop))
        assertEquals(false, turnsPage(dx = -40f, dy = 30f, slop = slop))
    }

    @Test
    fun `un toque que tiembla no decide nada`() {
        assertNull(turnsPage(dx = 12f, dy = 9f, slop = slop))
        assertNull(turnsPage(dx = 30f, dy = 4f, slop = slop))
    }

    @Test
    fun `un gesto claro de lado pasa de pagina en los dos sentidos`() {
        assertEquals(true, turnsPage(dx = 45f, dy = 10f, slop = slop))
        assertEquals(true, turnsPage(dx = -45f, dy = -10f, slop = slop))
    }

    @Test
    fun `al soltar pronto vuelve y al soltar lejos pasa`() {
        assertEquals(1, settled(place = 1.2f))
        assertEquals(2, settled(place = 1.4f))
        assertEquals(0, settled(place = 0.6f))
    }

    @Test
    fun `lanzar el dedo basta y lanzarlo de vuelta lo deja donde estaba`() {
        assertEquals(2, settled(place = 1.1f, velocity = 900f))
        assertEquals(1, settled(place = 1.5f, velocity = -900f))
        assertEquals(0, settled(place = 0.9f, velocity = -900f))
    }

    @Test
    fun `no se sale por los extremos`() {
        assertEquals(3, settledPage(from = 3, place = 3.5f, velocity = 900f, fling = 400f, last = 3))
        assertEquals(0, settledPage(from = 0, place = -0.5f, velocity = -900f, fling = 400f, last = 3))
    }

    private fun settled(place: Float, velocity: Float = 0f) =
        settledPage(from = 1, place = place, velocity = velocity, fling = 400f, last = 3)
}
