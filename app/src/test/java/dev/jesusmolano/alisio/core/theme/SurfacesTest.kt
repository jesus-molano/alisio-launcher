package dev.jesusmolano.alisio.core.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfacesTest {
    private val palette = listOf(0xFF62D8C9, 0xFF8AB4FF, 0xFFF2B468, 0xFFC8A6FF).map { it.toInt() }
    private val text = 0xFFEEF1F6.toInt()
    private val textSecondary = 0xFF9BA5B4.toInt()

    @Test
    fun graphiteKeepsTheBaseColors() {
        assertEquals(SurfaceColors(GRAPHITE_BACKGROUND, GRAPHITE_SURFACE), surfaceColors(SurfaceTone.GRAPHITE))
    }

    @Test
    fun blackIsPureBlackEvenWhenTinted() {
        assertEquals(0xFF000000.toInt(), surfaceColors(SurfaceTone.BLACK).background)
        assertEquals(0xFF000000.toInt(), surfaceColors(SurfaceTone.BLACK, palette[0]).background)
        assertNotEquals(surfaceColors(SurfaceTone.BLACK).surface, surfaceColors(SurfaceTone.BLACK, palette[0]).surface)
    }

    @Test
    fun blackSurfaceIsDarkerThanGraphite() {
        val black = surfaceColors(SurfaceTone.BLACK).surface
        assertTrue(relativeLuminance(black) < relativeLuminance(GRAPHITE_SURFACE))
    }

    @Test
    fun secondaryTextStaysReadableOnEverySurface() {
        for (tone in SurfaceTone.entries) {
            for (accent in palette + listOf<Int?>(null)) {
                val colors = surfaceColors(tone, accent)
                assertTrue(contrastRatio(textSecondary, colors.surface) >= 4.5)
                assertTrue(contrastRatio(textSecondary, colors.background) >= 4.5)
                assertTrue(contrastRatio(text, colors.surface) >= 7.0)
            }
        }
    }

    @Test
    fun textReadsOnTheTintedSheetWithEveryAccent() {
        for (tone in SurfaceTone.entries) {
            for (accent in palette) {
                val sheet = surfaceColors(tone, accent).surface
                assertTrue(contrastRatio(text, sheet) >= 4.5)
                assertTrue(contrastRatio(textSecondary, sheet) >= 4.5)
            }
        }
    }

    @Test
    fun tintIsVisibleOnGraphite() {
        // Con el tinte, la hoja y el fondo se separan del Grafito liso: si no, la opción no se nota.
        for (accent in palette) {
            val tinted = surfaceColors(SurfaceTone.GRAPHITE, accent)
            assertNotEquals(GRAPHITE_SURFACE, tinted.surface)
            assertNotEquals(GRAPHITE_BACKGROUND, tinted.background)
        }
    }

    @Test
    fun searchVeilKeepsTextReadableOverAWhiteWallpaper() {
        val white = 0xFFFFFFFF.toInt()
        for (tone in SurfaceTone.entries) {
            for (accent in palette + listOf<Int?>(null)) {
                val veiled = searchVeilOver(white, surfaceColors(tone, accent).background)
                assertTrue(contrastRatio(textSecondary, veiled) >= 4.5)
                assertTrue(contrastRatio(text, veiled) >= 7.0)
            }
        }
    }

    @Test
    fun searchVeilLetsTheWallpaperShowThrough() {
        val white = 0xFFFFFFFF.toInt()
        assertNotEquals(GRAPHITE_BACKGROUND, searchVeilOver(white, GRAPHITE_BACKGROUND))
    }

    @Test
    fun lightMonochromeIsTheClassicOne() {
        assertEquals(MonoColors(text, MONO_SURFACE), monoColors(MonoTint.LIGHT, palette[1]))
    }

    @Test
    fun accentMonochromeReadsOnItsSurface() {
        for (accent in palette) {
            val colors = monoColors(MonoTint.ACCENT, accent)
            assertEquals(accent, colors.tint)
            assertTrue(contrastRatio(colors.tint, colors.surface) >= 4.5)
        }
    }

    @Test
    fun mixGoesFromOneColorToTheOther() {
        assertEquals(0xFF000000.toInt(), mixArgb(0xFF000000.toInt(), -1, 0f))
        assertEquals(-1, mixArgb(0xFF000000.toInt(), -1, 1f))
        assertEquals(0xFF808080.toInt(), mixArgb(0xFF000000.toInt(), -1, 0.5f))
    }

    @Test
    fun unknownIdsFallBackToTheDefaults() {
        assertEquals(SurfaceTone.GRAPHITE, SurfaceTone.parse(null))
        assertEquals(SurfaceTone.BLACK, SurfaceTone.parse("black"))
        assertEquals(MonoTint.LIGHT, MonoTint.parse("x"))
        assertEquals(MonoTint.ACCENT, MonoTint.parse("accent"))
    }
}
