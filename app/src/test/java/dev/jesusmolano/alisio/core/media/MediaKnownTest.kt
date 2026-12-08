package dev.jesusmolano.alisio.core.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaKnownTest {
    @Test
    fun `sin leer las preferencias no se sabe nada`() {
        assertFalse(mediaKnown(prefsLoaded = false, wanted = false, watching = false, failed = false))
    }

    @Test
    fun `si hay que escuchar se espera a escuchar`() {
        assertFalse(mediaKnown(prefsLoaded = true, wanted = true, watching = false, failed = false))
        assertTrue(mediaKnown(prefsLoaded = true, wanted = true, watching = true, failed = false))
    }

    @Test
    fun `sin escucha que hacer o con la escucha rechazada no se espera`() {
        assertTrue(mediaKnown(prefsLoaded = true, wanted = false, watching = false, failed = false))
        assertTrue(mediaKnown(prefsLoaded = true, wanted = true, watching = false, failed = true))
    }
}
