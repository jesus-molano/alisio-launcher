package dev.jesusmolano.alisio.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewWindowTest {
    @Test
    fun `sin plegar no se desplaza`() {
        assertEquals(0f, previewOffset(400f, 100f, PreviewAnchor.BOTTOM, 0f), 0f)
        assertEquals(0f, previewOffset(400f, 100f, PreviewAnchor.TOP, 0f), 0f)
    }

    @Test
    fun `plegada del todo con BOTTOM enseña el final`() {
        assertEquals(300f, previewOffset(400f, 100f, PreviewAnchor.BOTTOM, 300f), 0f)
    }

    @Test
    fun `con TOP nunca se desplaza`() {
        assertEquals(0f, previewOffset(400f, 100f, PreviewAnchor.TOP, 300f), 0f)
    }

    @Test
    fun `un contenido más bajo que la ventana no se desplaza`() {
        assertEquals(0f, previewOffset(80f, 100f, PreviewAnchor.BOTTOM, 50f), 0f)
    }

    @Test
    fun `sin sitio para plegar no se desplaza`() {
        // Ventana igual a lo que queda a la vista: el pliegue máximo es 0.
        assertEquals(0f, previewOffset(100f, 100f, PreviewAnchor.BOTTOM, 40f), 0f)
    }

    @Test
    fun `sigue al pliegue sin saltos`() {
        assertEquals(150f, previewOffset(400f, 100f, PreviewAnchor.BOTTOM, 150f), 0f)
    }

    @Test
    fun `el valor queda entre 0 y lo que no cabe`() {
        listOf(-50f, 0f, 90f, 300f, 600f).forEach { collapse ->
            val offset = previewOffset(400f, 100f, PreviewAnchor.BOTTOM, collapse)
            assertTrue(offset in 0f..300f)
        }
    }
}
