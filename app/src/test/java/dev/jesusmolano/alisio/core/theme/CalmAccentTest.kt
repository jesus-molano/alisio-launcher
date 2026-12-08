package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalmAccentTest {
    private val background = 0xFF0B0C0E.toInt()
    private val amber = 0xFFF2B872.toInt()
    private val darkBlue = 0xFF1A3A8F.toInt()

    @Test
    fun `la calma quita saturacion y conserva el tono`() {
        val calm = hsvOf(calmAccent(amber, background))
        val original = hsvOf(amber)
        assertTrue(calm.saturation < original.saturation * 0.5f)
        assertEquals(original.hue, calm.hue, 3f)
    }

    @Test
    fun `el texto oscuro se lee sobre el acento en calma, tambien con un tono oscuro`() {
        assertTrue(isLegibleAccent(calmAccent(amber, background), background))
        assertTrue(isLegibleAccent(calmAccent(darkBlue, background), background))
    }

    @Test
    fun `no es un gris, le queda algo de color`() {
        assertTrue(hsvOf(calmAccent(amber, background)).saturation > 0.05f)
    }
}
