package dev.jesusmolano.alisio.core.now

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveTest {
    private fun signals(
        key: String = "k",
        ongoing: Boolean = true,
        promoted: Boolean = false,
        category: String? = "navigation",
        progress: Boolean = false,
        chronometer: Boolean = false,
        media: Boolean = false,
        at: Long = 0,
        packageName: String = "com.app",
        launchable: Boolean = true
    ) = LiveSignals(key, packageName, ongoing, promoted, category, progress, chronometer, media, at) { launchable }

    @Test
    fun `lo que no se puede abrir o es del sistema no cuenta aunque este promocionado`() {
        assertFalse(isLive(signals(promoted = true, launchable = false)))
        assertFalse(isLive(signals(promoted = true, packageName = "com.android.systemui")))
        assertFalse(isLive(signals(promoted = true, packageName = "android")))
    }

    @Test
    fun `lo ocultado y las apps calladas dejan paso a lo siguiente`() {
        val items = listOf(
            signals("a", progress = true, at = 1),
            signals("b", progress = true, at = 5, packageName = "com.other")
        )
        assertEquals("a", chooseLive(items, hiddenKeys = setOf("b")) { it }?.key)
        assertEquals("a", chooseLive(items, mutedPackages = setOf("com.other")) { it }?.key)
        assertNull(chooseLive(items, setOf("a"), setOf("com.other")) { it })
    }

    @Test
    fun `la marca de Live Update vale siempre`() {
        assertTrue(isLive(signals(promoted = true, ongoing = false, category = null)))
    }

    @Test
    fun `sin la marca hace falta categoria, permanencia y algo que avance`() {
        assertTrue(isLive(signals(progress = true)))
        assertTrue(isLive(signals(category = "stopwatch", chronometer = true)))
        assertFalse(isLive(signals()))
        assertFalse(isLive(signals(category = "msg", progress = true)))
        assertFalse(isLive(signals(ongoing = false, progress = true)))
    }

    @Test
    fun `una llamada en curso cuenta, la que aun suena no`() {
        assertTrue(isLive(signals(category = "call", chronometer = true)))
        assertFalse(isLive(signals(category = "call")))
    }

    @Test
    fun `la llamada en curso cuenta aunque su paquete no tenga icono de inicio`() {
        // En One UI la publica com.samsung.android.incallui, sin actividad de inicio.
        val call = signals(category = "call", chronometer = true, launchable = false)
        assertTrue(isLive(call))
        assertFalse(isLive(signals(category = "call", chronometer = true, launchable = false, ongoing = false)))
        assertFalse(isLive(signals(progress = true, launchable = false)))
    }

    @Test
    fun `no mira si se puede abrir lo que ya no cuenta por lo demas`() {
        var asked = 0
        val plain = LiveSignals("k", "com.chat", false, false, "msg", false, false, false, 0) {
            asked++
            true
        }
        assertFalse(isLive(plain))
        assertEquals(0, asked)
    }

    @Test
    fun `elige pidiendo las senales una sola vez por aviso`() {
        var calls = 0
        val items = listOf(signals("a", progress = true, at = 1), signals("b", progress = true, at = 5))
        val chosen = chooseLive(items) {
            calls++
            it
        }
        assertEquals("b", chosen?.key)
        assertEquals(2, calls)
    }

    @Test
    fun `un reproductor no es algo en curso`() {
        assertFalse(isLive(signals(promoted = true, media = true)))
    }

    @Test
    fun `gana lo ultimo publicado`() {
        val items =
            listOf(signals("a", progress = true, at = 1), signals("b", progress = true, at = 5), signals("c", at = 9))
        assertEquals("b", chooseLive(items) { it }?.key)
        assertNull(chooseLive(listOf(signals())) { it })
    }
}
