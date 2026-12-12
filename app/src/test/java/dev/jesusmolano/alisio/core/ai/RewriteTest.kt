package dev.jesusmolano.alisio.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RewriteTest {
    private val input = "q tal, mñn voy a las 10 y te llevo el libro"

    @Test
    fun `quita un preambulo en espanol y en ingles`() {
        assertEquals(
            RewriteResult.Ok("¿Qué tal? Mañana voy a las 10 y te llevo el libro."),
            cleanRewrite(
                GeminiTask.FIX,
                input,
                "Aquí tienes el texto corregido:\n¿Qué tal? Mañana voy a las 10 y te llevo el libro."
            )
        )
        assertEquals(
            RewriteResult.Ok("How are you? I'll come at 10 tomorrow and bring you the book."),
            cleanRewrite(
                GeminiTask.TRANSLATE,
                input,
                "Here is the translation:\nHow are you? I'll come at 10 tomorrow and bring you the book."
            )
        )
    }

    @Test
    fun `una primera linea del dueno con dos puntos se queda`() {
        val list = "Lista de la compra:\n- pan\n- leche"
        val result = cleanRewrite(GeminiTask.FIX, "lista dela compra:\n- pan\n- leche", list)
        assertEquals(RewriteResult.Ok(list), result)
    }

    @Test
    fun `quita vallas y comillas que envuelven todo`() {
        assertEquals(
            RewriteResult.Ok("¿Qué tal? Mañana voy a las 10."),
            cleanRewrite(GeminiTask.FIX, "q tal mñn voy a las 10", "```\n\"¿Qué tal? Mañana voy a las 10.\"\n```")
        )
        assertEquals(
            RewriteResult.Ok("Mañana voy a las 10."),
            cleanRewrite(GeminiTask.FIX, "mñn voy a las 10", "«Mañana voy a las 10.»")
        )
    }

    @Test
    fun `no pasa por plainText - los guiones del dueno se quedan`() {
        val result = cleanRewrite(GeminiTask.FIX, "- pan\n- lehce\n- **huevos**", "- pan\n- leche\n- **huevos**")
        assertEquals(RewriteResult.Ok("- pan\n- leche\n- **huevos**"), result)
    }

    @Test
    fun `una salida vacia o disparada de larga no vale`() {
        assertEquals(RewriteResult.Rejected, cleanRewrite(GeminiTask.FIX, input, "   "))
        assertEquals(RewriteResult.Rejected, cleanRewrite(GeminiTask.FIX, input, "```\n```"))
        val long = "Qué tal. ".repeat(20)
        assertEquals(RewriteResult.Rejected, cleanRewrite(GeminiTask.FIX, input, long))
        // Al traducir se admite más: otro idioma puede ocupar más.
        val translated = "How are you doing today? I'm coming at 10 tomorrow morning and I'll bring the book"
        assertTrue(cleanRewrite(GeminiTask.TRANSLATE, input, translated) is RewriteResult.Ok)
    }

    @Test
    fun `una cifra cambiada pide revisar`() {
        val result = cleanRewrite(GeminiTask.FIX, input, "¿Qué tal? Mañana voy a las 11 y te llevo el libro.")
        assertEquals(RewriteResult.Ok("¿Qué tal? Mañana voy a las 11 y te llevo el libro.", check = true), result)
    }

    @Test
    fun `mas corto que no acorta no vale`() {
        val text = "Mañana voy a las 10."
        assertEquals(
            RewriteResult.Rejected,
            cleanRewrite(GeminiTask.REWRITE_SHORT, text, "Mañana iré a las 10 en punto.")
        )
        assertEquals(RewriteResult.Ok("Voy mañana."), cleanRewrite(GeminiTask.REWRITE_SHORT, text, "Voy mañana."))
    }

    @Test
    fun `igual salvo espacios es Unchanged`() {
        val text = "Mañana voy a las 10."
        assertEquals(RewriteResult.Unchanged, cleanRewrite(GeminiTask.FIX, text, "Mañana  voy a las 10.\n"))
        assertEquals(RewriteResult.Unchanged, cleanRewrite(GeminiTask.REWRITE_FORMAL, text, "\"$text\""))
    }

    @Test
    fun `enlaces, correos y cifras de lo copiado`() {
        assertTrue(keepsTokens("ver https://a.es/x, o ana@b.es a las 10", "Mira https://a.es/x o ana@b.es a las 10."))
        assertFalse(keepsTokens("ver https://a.es/x", "Mira https://a.es/y"))
        assertFalse(keepsTokens("escribe a ana@b.es", "escribe a ana@c.es"))
        // El separador decimal o de miles cambia al traducir; la cifra no.
        assertTrue(keepsTokens("cuesta 1,5 €", "it costs €1.5"))
        assertTrue(keepsTokens("1.000 personas", "1,000 people"))
        // Cada cifra cuenta tantas veces como sale.
        assertFalse(keepsTokens("5 y 5", "5 and five"))
    }

    @Test
    fun `idioma de destino de Traducir`() {
        assertEquals("en", translateTarget("es", ""))
        assertEquals("es", translateTarget("en", ""))
        assertEquals("fr", translateTarget("es", "fr"))
        // El elegido no puede ser el del sistema: vuelve a Automático.
        assertEquals("es", translateTarget("en", "en"))
        assertEquals("en", translateTarget("es", "basura!"))
    }

    @Test
    fun `el texto de cada tarea lleva su idioma y lo copiado al final`() {
        val translate = rewritePrompt(GeminiTask.TRANSLATE, "  hola  ", "es", "fr")
        assertTrue(translate.startsWith("Translate the text below into French."))
        assertTrue(translate.endsWith("Text:\nhola"))
        assertTrue(rewritePrompt(GeminiTask.TRANSLATE, "hola", "es", "").contains("into Spanish."))
        assertTrue(rewritePrompt(GeminiTask.FIX, "hola", "es", "en").startsWith("Correct"))
        assertTrue(rewritePrompt(GeminiTask.REWRITE_SHORT, "hola", "es", "en").contains("half"))
    }

    @Test
    fun `traducir prueba primero el idioma del sistema y despues el otro`() {
        assertEquals(listOf("en", "es"), translateSteps("en", "es"))
        assertEquals(listOf("es", "en"), translateSteps("ES", "en"))
        assertEquals(listOf("es"), translateSteps("es", "es"))
    }

    @Test
    fun `por encima del tope no cabe`() {
        assertTrue(rewriteFits(GeminiTask.FIX, "a".repeat(1_500)))
        assertFalse(rewriteFits(GeminiTask.FIX, "a".repeat(1_501)))
    }
}
