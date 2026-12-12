package dev.jesusmolano.alisio.core.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackFallbackTest {
    @Test
    fun `lo guardado desconocido conserva los iconos originales`() {
        assertEquals(PackFallback.ORIGINAL, PackFallback.parse(null))
        assertEquals(PackFallback.ORIGINAL, PackFallback.parse("otra"))
        assertEquals(PackFallback.PACK, PackFallback.parse("pack"))
    }

    @Test
    fun `junta fondos, mascara, capa superior y escala`() {
        val theme =
            AppFilterTheme.Builder().apply {
                tag("item", mapOf("component" to "ComponentInfo{a/b}", "drawable" to "a"))
                tag("iconback", mapOf("img2" to "back2", "img1" to "back1"))
                tag("iconmask", mapOf("img1" to "mask"))
                tag("iconupon", mapOf("img1" to "upon"))
                tag("scale", mapOf("factor" to "0.8"))
            }.build()
        assertEquals(listOf("back1", "back2"), theme.backs)
        assertEquals("mask", theme.mask)
        assertEquals("upon", theme.upon)
        assertEquals(0.8f, theme.scale, 0.0001f)
        assertFalse(theme.isEmpty)
    }

    @Test
    fun `sin capas no hay con que vestir`() {
        val theme = AppFilterTheme.Builder().apply { tag("scale", mapOf("factor" to "0.7")) }.build()
        assertTrue(theme.isEmpty)
        assertNull(theme.backFor("a/b"))
    }

    @Test
    fun `cada app se queda siempre con el mismo fondo`() {
        val theme = AppFilterTheme(backs = listOf("b1", "b2", "b3"))
        val first = theme.backFor("com.whatsapp/.Main")
        repeat(3) { assertEquals(first, theme.backFor("com.whatsapp/.Main")) }
        assertTrue(first in theme.backs)
    }

    @Test
    fun `una escala ilegible o absurda deja el icono a su tamano`() {
        assertEquals(1f, packScale(null), 0f)
        assertEquals(1f, packScale("abc"), 0f)
        assertEquals(1f, packScale("0"), 0f)
        assertEquals(1f, packScale("-0.5"), 0f)
        assertEquals(1f, packScale("NaN"), 0f)
        assertEquals(1f, packScale("4"), 0f)
        assertEquals(0.75f, packScale(" 0.75 "), 0f)
    }

    @Test
    fun `el margen centra el icono encogido`() {
        assertEquals(0, packInset(160, 1f))
        assertEquals(16, packInset(160, 0.8f))
        assertEquals(-8, packInset(160, 1.1f))
    }
}
