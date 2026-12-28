package dev.jesusmolano.alisio.core.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewWindowTest {
    @Test
    fun `arriba se ve la hora, esté como esté la ventana`() {
        assertEquals(0f, previewOffset(700f, 300f, 0f), 0f)
        assertEquals(0f, previewOffset(700f, 100f, 0f), 0f)
    }

    @Test
    fun `abajo se ve el final`() {
        assertEquals(400f, previewOffset(700f, 300f, 1f), 0f)
    }

    @Test
    fun `al plegar, el pie sube lo mismo que la ventana`() {
        val before = previewOffset(700f, 300f, 1f)
        assertEquals(before + 60f, previewOffset(700f, 240f, 1f), 0f)
    }

    @Test
    fun `entre las dos partes pasa por el medio`() {
        assertEquals(200f, previewOffset(700f, 300f, 0.5f), 0f)
    }

    @Test
    fun `lo que cabe entero no se mueve`() {
        assertEquals(0f, previewOffset(200f, 300f, 1f), 0f)
    }

    @Test
    fun `un ancla que rebasa no enseña más allá de los extremos`() {
        assertEquals(0f, previewOffset(700f, 300f, -0.2f), 0f)
        assertEquals(400f, previewOffset(700f, 300f, 1.2f), 0f)
    }
}
