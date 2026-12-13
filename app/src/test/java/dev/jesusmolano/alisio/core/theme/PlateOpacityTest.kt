package dev.jesusmolano.alisio.core.theme

import dev.jesusmolano.alisio.core.wallpaper.veilStops
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateOpacityTest {
    private val text = 0xFFF2F3F5.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun `las opacidades bajan de una a otra y la de serie es la de siempre`() {
        assertEquals(0.86f, PlateOpacity.SOLID.fillAlpha)
        assertTrue(PlateOpacity.SOLID.fillAlpha > PlateOpacity.MEDIUM.fillAlpha)
        assertTrue(PlateOpacity.MEDIUM.fillAlpha > PlateOpacity.LOW.fillAlpha)
    }

    @Test
    fun `con la placa ligera el texto se lee sobre un fondo blanco con el velo de abajo mas fino`() {
        // El velo de abajo con «Poco» cae en su suelo: es el caso con menos velo.
        val bottom = veilStops(dim = 0.45f, lightWallpaper = true).bottom
        for (tone in SurfaceTone.entries) {
            val colors = surfaceColors(tone)
            val veiled = mixArgb(white, colors.background, bottom)
            val plate = mixArgb(veiled, colors.surface, PlateOpacity.LOW.fillAlpha)
            assertTrue(contrastRatio(text, plate) >= 4.5)
        }
    }

    @Test
    fun `en zonas solido es el de serie y medio y ligero se separan mas`() {
        assertEquals(PlateOpacity.SOLID.fillAlpha, PlateOpacity.SOLID.zonesFillAlpha)
        assertEquals(0.45f, PlateOpacity.MEDIUM.zonesFillAlpha)
        assertEquals(0.15f, PlateOpacity.LOW.zonesFillAlpha)
    }

    @Test
    fun `en zonas el texto y el gris de la isla se leen sobre un fondo blanco con su velo`() {
        // El velo de Zonas es el fondo al 0,70 (`AlisioSurfaces.zonesVeil`); el gris de la isla
        // translúcida es el texto al 80 % (`AlisioTokens.zonesPlate`).
        for (tone in SurfaceTone.entries) {
            val colors = surfaceColors(tone)
            val veiled = mixArgb(white, colors.background, 0.70f)
            for (opacity in PlateOpacity.entries) {
                val plate = mixArgb(veiled, colors.surface, opacity.zonesFillAlpha)
                assertTrue(contrastRatio(text, plate) >= 4.5)
                if (opacity != PlateOpacity.SOLID) {
                    val secondary = mixArgb(plate, text, 0.8f)
                    assertTrue(contrastRatio(secondary, plate) >= 4.5)
                }
            }
        }
    }
}
