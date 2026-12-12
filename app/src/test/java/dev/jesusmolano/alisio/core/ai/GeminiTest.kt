package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.json.parseJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiTest {
    @Test
    fun `sin resultados siempre se ofrece Gemini`() {
        assertTrue(offersGemini("xkcd", fallback = true))
        assertFalse(offersGemini("x", fallback = true))
        assertFalse(offersGemini("   ", fallback = true))
    }

    @Test
    fun `con resultados solo si parece una pregunta`() {
        assertFalse(offersGemini("spotify", fallback = false))
        assertFalse(offersGemini("google maps", fallback = false))
        assertTrue(offersGemini("cuánto mide la torre eiffel", fallback = false))
        assertTrue(offersGemini("¿madrid", fallback = false))
        assertTrue(offersGemini("weather?", fallback = false))
    }

    @Test
    fun `el cuerpo lleva instrucciones, lo escrito y la busqueda solo al responder`() {
        val answer = parseJson(geminiRequestBody(GeminiTask.ANSWER, "hola", "es", search = true)) as Map<*, *>
        val text = (((answer["contents"] as List<*>)[0] as Map<*, *>)["parts"] as List<*>)[0] as Map<*, *>
        assertEquals("hola", text["text"])
        assertEquals(listOf(mapOf("google_search" to emptyMap<String, Any?>())), answer["tools"])
        assertTrue(answer["systemInstruction"].toString().contains("'es'"))

        val summary = parseJson(geminiRequestBody(GeminiTask.SUMMARY, "texto", "en", search = true)) as Map<*, *>
        assertNull(summary["tools"])
        val off = parseJson(geminiRequestBody(GeminiTask.ANSWER, "hola", "es", search = false)) as Map<*, *>
        assertNull(off["tools"])
    }

    @Test
    fun `un texto enorme se recorta antes de mandarlo`() {
        val body = parseJson(geminiRequestBody(GeminiTask.SUMMARY, "a".repeat(50_000), "es", false)) as Map<*, *>
        val text = (((body["contents"] as List<*>)[0] as Map<*, *>)["parts"] as List<*>)[0] as Map<*, *>
        assertEquals(GEMINI_MAX_INPUT, (text["text"] as String).length)
    }

    @Test
    fun `lee el texto, salta los pensamientos y toma las fuentes`() {
        val body =
            """
            {"candidates": [{"content": {"parts": [
                {"text": "pensando", "thought": true},
                {"text": "La torre mide **330 m**."}
              ]},
              "groundingMetadata": {"groundingChunks": [
                {"web": {"uri": "https://example.org/a", "title": "example.org"}},
                {"web": {"uri": "https://example.org/b", "title": "example.org"}},
                {"web": {"uri": "https://www.toureiffel.paris/es", "title": ""}}
              ]}
            }]}
            """.trimIndent()
        val answer = parseGeminiAnswer(body)!!
        assertEquals("La torre mide 330 m.", answer.text)
        assertEquals(listOf("example.org", "toureiffel.paris"), answer.sources.map { it.title })
    }

    @Test
    fun `sin texto o con JSON roto no hay respuesta`() {
        assertNull(parseGeminiAnswer("""{"candidates": [{"finishReason": "SAFETY"}]}"""))
        assertNull(parseGeminiAnswer("""{"promptFeedback": {}}"""))
        assertNull(parseGeminiAnswer("no es json"))
    }

    @Test
    fun `lee el mensaje de error de la API`() {
        assertEquals(
            "API key not valid. Please pass a valid API key.",
            parseGeminiError(
                """{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key."}}"""
            )
        )
        assertNull(parseGeminiError("<html>"))
        assertNull(parseGeminiError(null))
    }

    @Test
    fun `quita el markdown y deja las vinetas`() {
        val text = "## Título\n\n\n\n* **Uno**: el `primero`\n- _dos_ y [enlace](https://x.org)\nUn *matiz* y 2*3*4"
        assertEquals("Título\n\n• Uno: el primero\n• _dos_ y enlace\nUn matiz y 2*3*4", plainText(text))
    }

    @Test
    fun `el modelo se lee por su id y cae en flash`() {
        assertEquals(GeminiModel.PRO, GeminiModel.parse("pro"))
        assertEquals(GeminiModel.FLASH, GeminiModel.parse("otro"))
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-pro-latest:generateContent",
            geminiUrl(GeminiModel.PRO)
        )
    }
}
