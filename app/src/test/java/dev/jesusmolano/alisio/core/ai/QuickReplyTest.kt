package dev.jesusmolano.alisio.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickReplyTest {
    private val chat =
        listOf(
            ChatLine("Sam", "Hola"),
            ChatLine(null, "Dime", fromOwner = true),
            ChatLine("Sam", "¿Quedamos esta noche a las 9?")
        )

    @Test
    fun `quita numeracion, vinetas, etiquetas y comillas`() {
        assertEquals(
            listOf("Vale, a las 9", "Hoy no puedo", "¿Dónde?"),
            parseReplies("1. «Vale, a las 9»\n2) \"Hoy no puedo\"\n- Respuesta 3: ¿Dónde?", chat)
        )
        assertEquals(listOf("Vale", "Mejor mañana"), parseReplies("* Vale\n• Mejor mañana", chat))
    }

    @Test
    fun `quita la etiqueta de quien habla que copia del chat`() {
        assertEquals(
            listOf("¿Qué quieres saber?", "Vale, a las 9", "Ahora voy"),
            parseReplies("Me: ¿Qué quieres saber?\nYo: Vale, a las 9\nsam: Ahora voy", chat)
        )
        // Sin etiqueta de quién habla no se toca: «Nota: …» o una hora siguen igual.
        assertEquals(listOf("Ojo: llego tarde", "Vale"), parseReplies("Ojo: llego tarde\nVale", chat))
    }

    @Test
    fun `descarta el preambulo`() {
        assertEquals(
            listOf("Vale", "Hoy no puedo"),
            parseReplies("Here are three replies:\nVale\nHoy no puedo", chat)
        )
        assertEquals(listOf("Vale", "No puedo"), parseReplies("Aquí tienes unas respuestas\nVale\nNo puedo", chat))
    }

    @Test
    fun `nunca propone un codigo de un solo uso aunque este en la conversacion`() {
        val withCode = listOf(ChatLine("Banco", "Tu código es 482913"), ChatLine("Sam", "¿Me lo pasas?"))
        assertEquals(
            listOf("Ahora te lo paso", "Un momento"),
            parseReplies("Sí, 482913\nAhora te lo paso\nUn momento", withCode)
        )
    }

    @Test
    fun `descarta cifras que no estan en la conversacion`() {
        assertEquals(
            listOf("Vale, a las 9", "Mejor otro día"),
            parseReplies("Vale, a las 9\nMejor a las 10\nMejor otro día\nSon 20 euros", chat)
        )
    }

    @Test
    fun `descarta repetidas sin contar mayusculas, tildes ni signos`() {
        assertEquals(
            listOf("Vale", "¿Dónde?"),
            parseReplies("Vale\n¡vale!\n¿Dónde?\ndonde", chat)
        )
    }

    @Test
    fun `con menos de dos respuestas validas no da ninguna`() {
        assertEquals(emptyList<String>(), parseReplies("Vale\nVale.\nhttps://ejemplo.com", chat))
        assertEquals(emptyList<String>(), parseReplies("", chat))
    }

    @Test
    fun `como mucho tres y ninguna demasiado larga, con enlace o copia de un mensaje`() {
        val raw =
            "Hola\nVale\nEsta respuesta tiene muchas más palabras de las que caben\nEscríbeme a sam@x.es\n" +
                "Hoy no\n¿Dónde?\nPerfecto"
        assertEquals(listOf("Vale", "Hoy no", "¿Dónde?"), parseReplies(raw, chat))
    }

    @Test
    fun `el prompt marca al duenio, pide el idioma y se queda con los ultimos mensajes`() {
        val many = (1..8).map { ChatLine("Sam", "mensaje $it") }
        val prompt = replyPrompt(many + ChatLine(null, "ok", fromOwner = true), "es")
        assertTrue(prompt.contains("Me: ok"))
        assertTrue(prompt.contains("Sam: mensaje 8"))
        assertFalse(prompt.contains("mensaje 4"))
        assertTrue(prompt.contains("code 'es'"))
    }

    @Test
    fun `el prompt cabe en el tope de la tarea`() {
        val long = List(5) { ChatLine("Sam", "x".repeat(1_000)) }
        val prompt = replyPrompt(long, "en")
        val chatPart = prompt.substringAfter("Chat:\n")
        assertTrue(chatPart.length <= specOf(GeminiTask.REPLY).maxInputChars)
        assertTrue(chatPart.startsWith("Sam: "))
    }

    @Test
    fun `la cache caduca y guarda tambien una lista vacia`() {
        val cache = ReplyCache(ttlMillis = 1_000, size = 2)
        val a = ReplyKey("a", 1, 1)
        cache.put(a, emptyList(), now = 0)
        assertEquals(emptyList<String>(), cache.get(a, now = 999))
        assertNull(cache.get(a, now = 1_000))
        cache.put(ReplyKey("b", 1, 1), listOf("x"), 0)
        cache.put(ReplyKey("c", 1, 1), listOf("y"), 0)
        cache.put(ReplyKey("d", 1, 1), listOf("z"), 0)
        assertNull(cache.get(ReplyKey("b", 1, 1), 0))
        assertEquals(listOf("z"), cache.get(ReplyKey("d", 1, 1), 0))
    }
}
