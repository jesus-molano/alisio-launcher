package dev.jesusmolano.alisio.core.time

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockDigitsTest {
    @Test
    fun `con el mismo largo solo cambian las cifras distintas`() {
        assertEquals(setOf(3), changedDigits("9:41", "9:42"))
        assertEquals(setOf(0, 1, 3, 4), changedDigits("19:59", "20:00"))
        assertEquals(emptySet<Int>(), changedDigits("9:41", "9:41"))
    }

    @Test
    fun `si cambia el largo se funde todo`() {
        assertEquals(setOf(0, 1, 2, 3, 4), changedDigits("9:59", "10:00"))
        assertEquals(setOf(0, 1, 2, 3, 4), changedDigits("12:59", "1:00"))
    }
}
