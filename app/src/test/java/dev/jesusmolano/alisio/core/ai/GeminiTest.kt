package dev.jesusmolano.alisio.core.ai

import org.junit.Assert.assertEquals
import org.junit.Test

class GeminiTest {
    @Test
    fun `lo que lee un programa va a temperatura 0`() {
        for (task in listOf(GeminiTask.INTENT, GeminiTask.ZONES)) {
            assertEquals(Output.JSON, specOf(task).output)
            assertEquals(0f, specOf(task).temperature)
        }
    }

    @Test
    fun `cede ante la barra solo el trabajo del Inicio y de Zonas`() {
        val yielding = GeminiTask.entries.filter { specOf(it).yields }
        assertEquals(listOf(GeminiTask.DAY_BRIEF, GeminiTask.PLAYLISTS, GeminiTask.ZONES), yielding)
        assertEquals(1, specOf(GeminiTask.INTENT).busyRetries)
        assertEquals(5, specOf(GeminiTask.ZONES).busyRetries)
    }

    @Test
    fun `los codigos de ML Kit dicen por que no ha respondido`() {
        assertEquals(NanoFailure.BUSY, nanoFailure(9))
        assertEquals(NanoFailure.QUOTA, nanoFailure(27))
        assertEquals(NanoFailure.NOT_READY, nanoFailure(606))
        assertEquals(NanoFailure.NOT_READY, nanoFailure(8))
        assertEquals(NanoFailure.TOO_LARGE, nanoFailure(12))
        assertEquals(NanoFailure.NO_ANSWER, nanoFailure(15))
        assertEquals(NanoFailure.OTHER, nanoFailure(12345))
        assertEquals(NanoFailure.BACKGROUND, nanoFailure(30))
    }

    @Test
    fun `con BUSY se espera lo que pide AICore o cada vez el doble`() {
        assertEquals(1_500L, nanoBackoff(NanoFailure.BUSY, retryDelayMillis = 500, now = 1_000))
        assertEquals(2_000L, nanoBackoff(NanoFailure.BUSY, retryDelayMillis = 0, now = 1_000))
        assertEquals(5_000L, nanoBackoff(NanoFailure.BUSY, retryDelayMillis = 0, now = 1_000, attempt = 2))
        assertEquals(33_000L, nanoBackoff(NanoFailure.BUSY, retryDelayMillis = 0, now = 1_000, attempt = 40))
    }

    @Test
    fun `con la cuota agotada se espera su plazo o una hora`() {
        assertEquals(61_000L, nanoBackoff(NanoFailure.QUOTA, retryDelayMillis = 60_000, now = 1_000))
        assertEquals(3_601_000L, nanoBackoff(NanoFailure.QUOTA, retryDelayMillis = 0, now = 1_000))
    }

    @Test
    fun `los demas fallos no se repiten`() {
        for (failure in NanoFailure.entries - setOf(NanoFailure.BUSY, NanoFailure.QUOTA)) {
            assertEquals(null, nanoBackoff(failure, retryDelayMillis = 1_000, now = 0))
        }
    }

    @Test
    fun `solo el texto para leer pierde el markdown`() {
        val raw = "```json\n{\"type\": \"alarm\", \"note\": \"- `x`\"}\n```"
        assertEquals("{\"type\": \"alarm\", \"note\": \"- `x`\"}", nanoOutput(raw, Output.JSON))
        assertEquals("• uno\n• dos", nanoOutput("- uno\n- **dos**", Output.PLAIN))
    }

    @Test
    fun `el codigo de AICore dice por que no esta el modelo`() {
        assertEquals(NanoReason.NOT_NOW, nanoReason(null))
        assertEquals(NanoReason.NO_AICORE, nanoReason(8))
        assertEquals(NanoReason.UPDATE_NEEDED, nanoReason(604))
        assertEquals(NanoReason.UPDATE_NEEDED, nanoReason(-101))
        assertEquals(NanoReason.NOT_SUPPORTED, nanoReason(606))
        assertEquals(NanoReason.NO_SPACE, nanoReason(501))
        assertEquals(NanoReason.QUOTA, nanoReason(27))
        assertEquals(NanoReason.BACKGROUND, nanoReason(30))
        assertEquals(NanoReason.OTHER, nanoReason(12345))
    }

    @Test
    fun `quita el markdown y deja las vinetas`() {
        val text = "## Título\n\n\n\n* **Uno**: el `primero`\n- _dos_ y [enlace](https://x.org)\nUn *matiz* y 2*3*4"
        assertEquals("Título\n\n• Uno: el primero\n• _dos_ y enlace\nUn matiz y 2*3*4", plainText(text))
    }
}
