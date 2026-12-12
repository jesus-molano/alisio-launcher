package dev.jesusmolano.alisio.core.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayStoreTest {
    @Test
    fun `solo una app instalada desde Play tiene ficha`() {
        assertTrue(hasPlayListing("com.android.vending"))
    }

    @Test
    fun `instalada a mano, desde otra tienda o sin saberlo no tiene ficha`() {
        assertFalse(hasPlayListing(null))
        assertFalse(hasPlayListing("com.sec.android.app.samsungapps"))
        assertFalse(hasPlayListing("com.google.android.packageinstaller"))
    }

    @Test
    fun `el enlace es la ficha web de la app`() {
        assertEquals(
            "https://play.google.com/store/apps/details?id=org.example.app",
            playStoreLink("org.example.app")
        )
    }
}
