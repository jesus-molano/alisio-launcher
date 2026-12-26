package dev.jesusmolano.alisio.core.zones

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinchTest {
    @Test
    fun `pellizco hacia dentro y hacia fuera`() {
        assertEquals(Pinch.IN, pinchOf(startDistance = 400f, distance = 280f, minDistance = 100f))
        assertEquals(Pinch.OUT, pinchOf(startDistance = 200f, distance = 300f, minDistance = 100f))
        assertNull(pinchOf(startDistance = 400f, distance = 360f, minDistance = 100f))
    }

    @Test
    fun `con los dedos casi juntos al empezar no hay pellizco`() {
        assertNull(pinchOf(startDistance = 40f, distance = 10f, minDistance = 100f))
        assertNull(pinchOf(startDistance = 0f, distance = 500f, minDistance = 0f))
    }
}
