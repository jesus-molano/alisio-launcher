package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperAccentTest {
    private val background = 0xFF0B0C0E.toInt()
    private val palette = listOf(0xFF6FD6C6, 0xFF8FB4FF, 0xFFF2B872, 0xFFC9A7FF).map { it.toInt() }

    @Test
    fun `un fondo gris no da acento`() {
        assertNull(wallpaperAccent(listOf(0xFF808080.toInt(), 0xFF202020.toInt()), background))
        assertNull(wallpaperAccent(emptyList(), background))
    }

    @Test
    fun `un casi negro con un tinte no cuenta como color`() {
        assertNull(wallpaperAccent(listOf(0xFF101418.toInt()), background))
    }

    @Test
    fun `se salta el gris principal y toma el siguiente con color`() {
        val orange = 0xFFF2A050.toInt()
        assertEquals(orange, wallpaperAccent(listOf(0xFF7A7A7A.toInt(), orange), background))
    }

    @Test
    fun `un azul oscuro del fondo sale legible y con su tono`() {
        val navy = 0xFF1A3A8A.toInt()
        val accent = checkNotNull(wallpaperAccent(listOf(navy), background))
        assertTrue(contrastRatio(accent, background) >= ACCENT_MIN_CONTRAST)
        assertEquals(hsvOf(navy).hue, hsvOf(accent).hue, 2f)
    }

    @Test
    fun `el acento elegido cae en la paleta cuando falta su fuente`() {
        val wallpaper = 0xFFF2A050.toInt()
        assertEquals(wallpaper, chosenAccent(WALLPAPER_ACCENT, null, wallpaper, palette))
        assertEquals(palette[0], chosenAccent(WALLPAPER_ACCENT, null, null, palette))
        assertEquals(palette[0], chosenAccent(CUSTOM_ACCENT, null, wallpaper, palette))
        assertEquals(0xFF123456.toInt(), chosenAccent(CUSTOM_ACCENT, 0xFF123456.toInt(), wallpaper, palette))
        assertEquals(palette[2], chosenAccent(2, null, wallpaper, palette))
        assertEquals(palette[0], chosenAccent(9, null, wallpaper, palette))
    }

    @Test
    fun `la fuente del acento guardado`() {
        assertEquals(AccentOrigin.WALLPAPER, accentOrigin(WALLPAPER_ACCENT, null))
        assertEquals(AccentOrigin.CUSTOM, accentOrigin(CUSTOM_ACCENT, 0xFF123456.toInt()))
        assertEquals(AccentOrigin.PALETTE, accentOrigin(CUSTOM_ACCENT, null))
        assertEquals(AccentOrigin.PALETTE, accentOrigin(1, null))
    }
}
