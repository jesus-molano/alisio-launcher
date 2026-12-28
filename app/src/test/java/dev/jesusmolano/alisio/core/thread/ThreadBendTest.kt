package dev.jesusmolano.alisio.core.thread

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadBendTest {
    @Test
    fun `se dobla del todo a la altura del dedo y nada lejos`() {
        assertEquals(1f, threadBend(0f, 30f), 0f)
        assertEquals(0f, threadBend(300f, 30f), 0.001f)
    }

    @Test
    fun `es igual hacia arriba que hacia abajo y siempre baja`() {
        assertEquals(threadBend(20f, 30f), threadBend(-20f, 30f), 0f)
        val values = (0..90 step 10).map { threadBend(it.toFloat(), 30f) }
        assertTrue(values.zipWithNext().all { (near, far) -> far < near })
    }

    @Test
    fun `sin alcance no se dobla`() {
        assertEquals(0f, threadBend(0f, 0f), 0f)
    }

    @Test
    fun `en los extremos no cede y en medio cede entera`() {
        assertEquals(0f, threadSlack(100f, 100f, 900f, 60f), 0f)
        assertEquals(0f, threadSlack(900f, 100f, 900f, 60f), 0f)
        assertEquals(1f, threadSlack(500f, 100f, 900f, 60f), 0f)
        assertTrue(threadSlack(130f, 100f, 900f, 60f) in 0.4f..0.6f)
    }

    @Test
    fun `fuera del hilo no hay curva`() {
        assertEquals(0f, threadSlack(20f, 100f, 900f, 60f), 0f)
    }
}
