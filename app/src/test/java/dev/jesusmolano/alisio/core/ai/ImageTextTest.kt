package dev.jesusmolano.alisio.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageTextTest {
    @Test
    fun `el texto de la imagen se queda tal cual, con sus saltos de linea`() {
        assertEquals("Café 2,10 €\n- Tostada 1,80 €", cleanTranscript("Café 2,10 €\n- Tostada 1,80 €"))
    }

    @Test
    fun `quita vallas y preambulo`() {
        assertEquals("Total 23,40 €", cleanTranscript("```\nTotal 23,40 €\n```"))
        assertEquals("Total 23,40 €", cleanTranscript("Here is the text in the image:\nTotal 23,40 €"))
        assertEquals("Total 23,40 €", cleanTranscript("Aquí tienes el texto de la imagen:\nTotal 23,40 €"))
        // Una primera línea del cartel con «:» que no es un preámbulo se queda.
        assertEquals("Horario:\n9 a 14", cleanTranscript("Horario:\n9 a 14"))
    }

    @Test
    fun `sin texto da null`() {
        assertNull(cleanTranscript(""))
        assertNull(cleanTranscript("   \n "))
        assertNull(cleanTranscript("There is no text in this image."))
        assertNull(cleanTranscript("No text"))
        assertNull(cleanTranscript("(No hay texto en la imagen)"))
        // Dentro de una transcripción larga, «No text» es del cartel.
        assertEquals("Aviso\nNo text messages", cleanTranscript("Aviso\nNo text messages"))
    }

    @Test
    fun `el prompt de cada tarea`() {
        assertTrue(imagePrompt(GeminiTask.IMAGE_DESCRIBE, "es").contains("'es'"))
        assertTrue(imagePrompt(GeminiTask.IMAGE_TEXT, "es").contains("exactly as written"))
        assertEquals(Output.VERBATIM, specOf(GeminiTask.IMAGE_TEXT).output)
        assertEquals(0f, specOf(GeminiTask.IMAGE_TEXT).temperature)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `otra tarea no es de imagen`() {
        imagePrompt(GeminiTask.ANSWER, "es")
    }

    @Test
    fun `tamano al reducir`() {
        assertEquals(1024 to 768, imageTarget(4000, 3000))
        assertEquals(473 to 1024, imageTarget(1080, 2340))
        // Ya pequeña, se queda igual.
        assertEquals(800 to 600, imageTarget(800, 600))
        // Muy estrecha: ningún lado baja de 1.
        assertEquals(1024 to 1, imageTarget(20000, 1))
        assertEquals(1 to 1, imageTarget(0, 0))
    }
}
