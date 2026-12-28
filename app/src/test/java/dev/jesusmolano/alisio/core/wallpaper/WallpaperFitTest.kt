package dev.jesusmolano.alisio.core.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperFitTest {
    @Test
    fun `una foto apaisada enseña su centro`() {
        assertEquals(WallpaperFit(3120, 2340, 1020, 0, 1080, 2340), fitWallpaper(4000, 3000, 1080, 2340))
    }

    @Test
    fun `una foto más alta que la pantalla se recorta por arriba y por abajo`() {
        assertEquals(WallpaperFit(1080, 3240, 0, 450, 1080, 2340), fitWallpaper(2160, 6480, 1080, 2340))
    }

    @Test
    fun `una captura del mismo tamaño queda igual`() {
        assertEquals(WallpaperFit(1080, 2340, 0, 0, 1080, 2340), fitWallpaper(1080, 2340, 1080, 2340))
    }

    @Test
    fun `una imagen pequeña no se amplía y toma la proporción de la pantalla`() {
        assertEquals(WallpaperFit(600, 468, 192, 0, 216, 468), fitWallpaper(600, 468, 1080, 2340))
    }

    @Test
    fun `una imagen de un píxel no se queda sin tamaño`() {
        assertEquals(WallpaperFit(1, 1, 0, 0, 1, 1), fitWallpaper(1, 1, 1080, 2340))
    }
}
