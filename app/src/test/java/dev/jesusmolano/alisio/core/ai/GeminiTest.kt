package dev.jesusmolano.alisio.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun `el texto lleva las instrucciones, el idioma y lo escrito al final`() {
        val answer = geminiPrompt(GeminiTask.ANSWER, "  hola  ", "es")
        assertTrue(answer.contains("'es'"))
        assertTrue(answer.endsWith("Question: hola"))
        val summary = geminiPrompt(GeminiTask.SUMMARY, "texto copiado", "en")
        assertTrue(summary.contains("'en'"))
        assertTrue(summary.endsWith("Text:\ntexto copiado"))
    }

    @Test
    fun `un texto enorme se recorta antes de mandarlo`() {
        val prompt = geminiPrompt(GeminiTask.SUMMARY, "a".repeat(50_000), "es")
        assertEquals(GEMINI_MAX_INPUT, prompt.substringAfter("Text:\n").length)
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
        // Salir de Alisio a mitad no es «no admite imágenes»: tiene su propio fallo, transitorio.
        assertEquals(NanoFailure.BACKGROUND, nanoFailure(30))
    }

    @Test
    fun `con lo encontrado en internet la pregunta lleva la fecha, los titulares y el articulo`() {
        val context =
            WebContext(
                today = "Saturday, 12 December 2026",
                wiki = WikiExtract("Torre Eiffel", "Mide 330 m."),
                headlines = listOf(Headline("El Madrid gana 2-1", "Marca"), Headline("Otra", null))
            )
        val prompt = geminiPrompt(GeminiTask.ANSWER, "torre eiffel", "es", context)
        assertTrue(prompt.contains("Today is Saturday, 12 December 2026."))
        assertTrue(prompt.contains("- El Madrid gana 2-1 (Marca)\n- Otra"))
        assertTrue(prompt.contains("\"Torre Eiffel\""))
        assertTrue(prompt.contains("Mide 330 m."))
        assertTrue(prompt.endsWith("Question: torre eiffel"))
        assertFalse(geminiPrompt(GeminiTask.ANSWER, "x", "es").contains("Today is"))
    }

    @Test
    fun `la busqueda de noticias va en el idioma y el pais del sistema`() {
        assertEquals(
            "https://news.google.com/rss/search?q=madrid+ayer&hl=es-ES&gl=ES&ceid=ES:es",
            newsUrl("madrid ayer", "es", "ES")
        )
        assertTrue(newsUrl("x", "?", "").endsWith("hl=en-US&gl=US&ceid=US:en"))
    }

    @Test
    fun `lee los titulares del RSS sin el medio repetido`() {
        val rss =
            """<rss><channel><title>Google News</title>
            <item><title>El Madrid gana 2-1 &amp; sigue líder - Marca</title><source url="x">Marca</source></item>
            <item><title><![CDATA[Sin medio]]></title></item>
            <item><title></title></item>
            </channel></rss>"""
        assertEquals(
            listOf(Headline("El Madrid gana 2-1 & sigue líder", "Marca"), Headline("Sin medio", null)),
            parseNewsRss(rss)
        )
        assertEquals(emptyList<Headline>(), parseNewsRss("<html>"))
    }

    @Test
    fun `la consulta a Wikipedia va en el idioma del sistema y codifica lo escrito`() {
        val url = wikiUrl("¿cuánto mide la torre eiffel?", "es")
        assertTrue(url.startsWith("https://es.wikipedia.org/w/api.php?"))
        assertTrue(url.contains("gsrsearch=%C2%BFcu%C3%A1nto+mide+la+torre+eiffel%3F"))
        assertTrue(wikiUrl("x", "zz-raro").startsWith("https://en.wikipedia.org/"))
    }

    @Test
    fun `lee el titulo y la entradilla del primer articulo`() {
        val body =
            """{"batchcomplete": true, "query": {"pages": [
               {"pageid": 1, "ns": 0, "title": "Torre Eiffel", "index": 1, "extract": " La torre mide 330 m. "}
            ]}}"""
        assertEquals(WikiExtract("Torre Eiffel", "La torre mide 330 m."), parseWikiExtract(body))
        assertEquals(null, parseWikiExtract("""{"batchcomplete": true}"""))
        assertEquals(null, parseWikiExtract("""{"query": {"pages": [{"title": "X", "extract": ""}]}}"""))
        assertEquals(null, parseWikiExtract("<html>"))
    }

    @Test
    fun `la barra pide como antes y lo que lee un programa va a temperatura 0`() {
        val bar = specOf(GeminiTask.ANSWER)
        assertEquals(Output.PLAIN, bar.output)
        assertEquals(GEMINI_MAX_OUTPUT_TOKENS, bar.maxOutputTokens)
        assertEquals(GEMINI_MAX_INPUT, bar.maxInputChars)
        assertEquals(bar, specOf(GeminiTask.SUMMARY))
        assertFalse(bar.yields)
        for (task in listOf(GeminiTask.INTENT, GeminiTask.FIND_APPS, GeminiTask.ZONES)) {
            assertEquals(Output.JSON, specOf(task).output)
            assertEquals(0f, specOf(task).temperature)
        }
        assertEquals(Output.VERBATIM, specOf(GeminiTask.FIX).output)
        assertEquals(Output.VERBATIM, specOf(GeminiTask.IMAGE_TEXT).output)
    }

    @Test
    fun `cede ante la barra solo el trabajo del Inicio y de Zonas`() {
        val yielding = GeminiTask.entries.filter { specOf(it).yields }
        assertEquals(
            listOf(GeminiTask.REPLY, GeminiTask.DIGEST, GeminiTask.DAY_BRIEF, GeminiTask.ZONES, GeminiTask.NOW_WHY),
            yielding
        )
        assertEquals(1, specOf(GeminiTask.ANSWER).busyRetries)
        assertEquals(5, specOf(GeminiTask.ZONES).busyRetries)
        assertEquals(0, specOf(GeminiTask.REPLY).busyRetries)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `las tareas sin texto de barra no se escriben aqui`() {
        geminiPrompt(GeminiTask.REPLY, "hola", "es")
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
        assertEquals("- uno\n- dos", nanoOutput("```\n- uno\n- dos\n```", Output.VERBATIM))
        assertEquals("- uno sin vallas", nanoOutput("  - uno sin vallas \n", Output.VERBATIM))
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
