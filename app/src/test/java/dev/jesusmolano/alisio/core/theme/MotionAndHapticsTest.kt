package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionAndHapticsTest {
    @Test
    fun `sin valor guardado el movimiento es Sereno y la vibración Normal`() {
        assertEquals(MotionStyle.SERENE, MotionStyle.parse(null))
        assertEquals(MotionStyle.SERENE, MotionStyle.parse("otro"))
        assertEquals(MotionStyle.EXPRESSIVE, MotionStyle.parse("expressive"))
        assertEquals(HapticLevel.NORMAL, HapticLevel.parse(null))
        assertEquals(HapticLevel.STRONG, HapticLevel.parse("strong"))
    }

    @Test
    fun `Sereno conserva la subida y el pulsado de siempre`() {
        assertEquals(12, MotionStyle.SERENE.enterRiseDp)
        assertEquals(0.94f, MotionStyle.SERENE.pressedScale)
        assertTrue(MotionStyle.EXPRESSIVE.enterRiseDp > MotionStyle.SERENE.enterRiseDp)
        assertTrue(MotionStyle.EXPRESSIVE.pressedScale < MotionStyle.SERENE.pressedScale)
        assertEquals(1f, MotionStyle.SERENE.enterScale)
    }

    @Test
    fun `Expresivo se distingue a simple vista`() {
        assertEquals(24, MotionStyle.EXPRESSIVE.enterRiseDp)
        assertEquals(0.88f, MotionStyle.EXPRESSIVE.pressedScale)
        assertEquals(0.94f, MotionStyle.EXPRESSIVE.enterScale)
    }

    @Test
    fun `apagada no vibra nada y Normal y Fuerte vibran todo`() {
        HapticKind.entries.forEach { kind ->
            assertFalse(HapticLevel.OFF.allows(kind))
            assertTrue(HapticLevel.NORMAL.allows(kind))
            assertTrue(HapticLevel.STRONG.allows(kind))
        }
    }

    @Test
    fun `Suave solo confirma toques`() {
        assertTrue(HapticLevel.SOFT.allows(HapticKind.SELECT))
        assertTrue(HapticLevel.SOFT.allows(HapticKind.TOGGLE))
        assertTrue(HapticLevel.SOFT.allows(HapticKind.STEP))
        assertTrue(HapticLevel.SOFT.allows(HapticKind.DONE))
        assertFalse(HapticLevel.SOFT.allows(HapticKind.LIMIT))
        assertFalse(HapticLevel.SOFT.allows(HapticKind.THRESHOLD))
        assertFalse(HapticLevel.SOFT.allows(HapticKind.DRAG_START))
        assertFalse(HapticLevel.SOFT.allows(HapticKind.HOLD))
    }

    @Test
    fun `solo Fuerte usa el tic firme y solo Suave el fino`() {
        assertEquals(listOf(HapticLevel.STRONG), HapticLevel.entries.filter { it.firmTicks })
        assertEquals(listOf(HapticLevel.SOFT), HapticLevel.entries.filter { it.lightTicks })
    }
}
