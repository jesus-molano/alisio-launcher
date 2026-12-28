package dev.jesusmolano.alisio.core.wallpaper

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperGeometryTest {
    private val landscape = WallpaperGeometry(4000, 3000, 1080, 2340)

    private fun assertCovers(geometry: WallpaperGeometry, frame: WallpaperFrame) {
        val place = geometry.place(frame)
        assertTrue("hueco a la izquierda: $place", place.left <= SLACK)
        assertTrue("hueco arriba: $place", place.top <= SLACK)
        assertTrue("hueco a la derecha: $place", place.left + place.width >= geometry.screenWidth - SLACK)
        assertTrue("hueco abajo: $place", place.top + place.height >= geometry.screenHeight - SLACK)
    }

    /** El punto de la imagen, de 0 a 1, que hay en la x [x] de la pantalla. */
    private fun WallpaperGeometry.imageXAt(frame: WallpaperFrame, x: Float): Float =
        place(frame).let { (x - it.left) / it.width }

    @Test
    fun `empieza centrada y cubriendo la pantalla justa`() {
        val place = landscape.place(WallpaperFrame())
        assertEquals(WallpaperPlacement(-1020f, 0f, 3120f, 2340f), place)
    }

    @Test
    fun `la foto sigue al dedo`() {
        val moved = landscape.drag(WallpaperFrame(), panX = 200f, panY = 0f)
        assertEquals(-820f, landscape.place(moved).left, SLACK)
    }

    @Test
    fun `por mucho que se arrastre no asoma ningún hueco`() {
        for (pan in listOf(-9_000f, 9_000f)) {
            for (zoom in listOf(1f, 2.5f)) {
                assertCovers(landscape, landscape.drag(WallpaperFrame(zoom), pan, pan))
            }
        }
        assertEquals(0f, landscape.place(landscape.drag(WallpaperFrame(), 9_000f, 0f)).left, SLACK)
    }

    @Test
    fun `alejar no pasa de cubrir la pantalla y ampliar tiene tope`() {
        assertEquals(1f, landscape.drag(WallpaperFrame(2f), 0f, 0f, zoomBy = 0.1f).zoom, 0f)
        assertEquals(MAX_WALLPAPER_ZOOM, landscape.drag(WallpaperFrame(2f), 0f, 0f, zoomBy = 50f).zoom, 0f)
    }

    @Test
    fun `alejar desde una esquina no deja huecos`() {
        val corner = landscape.drag(WallpaperFrame(4f), 90_000f, 90_000f)
        assertCovers(landscape, landscape.drag(corner, 0f, 0f, zoomBy = 0.25f))
    }

    @Test
    fun `lo que hay entre los dedos no se mueve al ampliar`() {
        val from = WallpaperFrame(1.5f, 0.4f, 0.5f)
        val to = landscape.drag(from, 0f, 0f, zoomBy = 1.6f, focusX = 300f, focusY = 1_900f)
        assertEquals(landscape.imageXAt(from, 300f), landscape.imageXAt(to, 300f), 0.0005f)
    }

    @Test
    fun `se pone justo lo que se ve`() {
        val images = listOf(4000 to 3000, 6120 to 8160, 600 to 468, 12_000 to 2_500, 1080 to 2340)
        val frames =
            listOf(
                WallpaperFrame(),
                WallpaperFrame(1.7f, 0.1f, 0.9f),
                WallpaperFrame(3f, 0.62f, 0.31f),
                WallpaperFrame(4f, 1f, 0f)
            )
        for ((width, height) in images) {
            val geometry = WallpaperGeometry(width, height, 1080, 2340)
            for (frame in frames) {
                val place = geometry.place(frame)
                val fit = geometry.fit(frame)
                // Un píxel de la imagen puesta, que en una pequeña ocupa varios de pantalla.
                val pixel = place.width / fit.width
                assertTrue(abs(-place.left - fit.left * pixel) <= pixel + SLACK)
                assertTrue(abs(-place.top - fit.top * pixel) <= pixel + SLACK)
                assertTrue(abs(1080 - fit.cropWidth * pixel) <= pixel + SLACK)
                assertTrue(abs(2340 - fit.cropHeight * pixel) <= pixel + SLACK)
                assertTrue(fit.left + fit.cropWidth <= fit.width && fit.top + fit.cropHeight <= fit.height)
            }
        }
    }

    @Test
    fun `con lo que amplía el sistema se ve lo encuadrado`() {
        val zoom = 1.1f
        val geometry = WallpaperGeometry(4000, 3000, 1080, 2340, zoom)
        for (frame in listOf(WallpaperFrame(), WallpaperFrame(2f, 0f, 1f), WallpaperFrame(1.4f, 0.7f, 0.4f))) {
            assertCovers(geometry, frame)
            val place = geometry.place(frame)
            val fit = geometry.fit(frame)
            val pixel = place.width / fit.width
            // El sistema enseña solo el centro de lo puesto: 1 / zoom de cada lado.
            val shownLeft = fit.left + fit.cropWidth * (1f - 1f / zoom) / 2f
            val shownTop = fit.top + fit.cropHeight * (1f - 1f / zoom) / 2f
            assertEquals(-place.left, shownLeft * pixel, pixel + SLACK)
            assertEquals(-place.top, shownTop * pixel, pixel + SLACK)
            assertEquals(1080f, fit.cropWidth / zoom * pixel, pixel + SLACK)
        }
    }

    @Test
    fun `un encuadre guardado se corrige si cambia la pantalla`() {
        val edge = landscape.drag(WallpaperFrame(), 9_000f, 0f)
        assertCovers(WallpaperGeometry(4000, 3000, 1440, 2340), edge)
    }

    @Test
    fun `la foto que se enseña cabe en memoria`() {
        for ((width, height) in listOf(8160 to 6120, 12_000 to 9_000, 30_000 to 1_000, 1080 to 2340, 200 to 300)) {
            val scale = WallpaperGeometry(width, height, 1080, 2340).previewScale()
            assertTrue(scale <= 1f)
            assertTrue(width * scale * height * scale <= 12_100_000f)
            assertTrue(maxOf(width, height) * scale <= 8_193f)
        }
    }

    private companion object {
        const val SLACK = 1f
    }
}
