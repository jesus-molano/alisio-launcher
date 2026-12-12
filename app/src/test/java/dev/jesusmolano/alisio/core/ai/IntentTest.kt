package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.agenda.AgendaCommand.Alarm
import dev.jesusmolano.alisio.core.agenda.AgendaCommand.Event
import dev.jesusmolano.alisio.core.people.Channel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentTest {
    // Martes 8 de diciembre de 2026 a las 10:00.
    private val now = ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, ZoneId.of("Europe/Madrid"))
    private val today = now.toLocalDate()

    private fun json(type: String, title: String = "", day: String = "", time: String = "") =
        """{"type":"$type","title":"$title","day":"$day","time":"$time"}"""

    private fun parse(raw: String, query: String) = (parseNanoIntent(raw, query, now) as? NanoIntent.Agenda)?.command

    @Test
    fun `vallas y texto alrededor del JSON`() {
        val query = "despiértame a las siete menos cuarto"
        val expected = Alarm(6, 45, "", null)
        assertEquals(expected, parse("```json\n${json("alarm", time = "06:45")}\n```", query))
        assertEquals(expected, parse("Here it is: ${json("alarm", time = "06:45")} Done.", query))
    }

    @Test
    fun `JSON mal formado o sin tipo`() {
        assertNull(parse("no sé", "despiértame a las siete"))
        assertNull(parse("{\"type\": \"alarm\", ", "despiértame a las siete"))
        assertNull(parse("""{"title":"pan"}""", "recuérdame comprar pan a las 9"))
    }

    @Test
    fun `tipo desconocido o ninguno`() {
        assertNull(parseNanoIntent(json("fly", title = "Laura"), "llama a Laura mañana a las 9", now))
        assertNull(parseNanoIntent(json("none"), "recuérdame comprar pan a las 9", now))
    }

    private fun action(type: String, contact: String = "", text: String = "", app: String = "") =
        """{"type":"$type","title":"","day":"","time":"","contact":"$contact","text":"$text","app":"$app"}"""

    @Test
    fun `llamar, escribir y abrir salen de lo escrito`() {
        assertEquals(
            NanoIntent.Call("Laura"),
            parseNanoIntent(action("call", contact = "a Laura"), "llama a Laura", now)
        )
        assertEquals(
            NanoIntent.Call("mamá", Channel.WHATSAPP_CALL),
            parseNanoIntent(action("call", contact = "mamá"), "llama a mamá por WhatsApp", now)
        )
        assertEquals(
            NanoIntent.Message("Laura", null, "llego tarde"),
            parseNanoIntent(
                action("message", contact = "Laura", text = "que llego tarde"),
                "escribe a Laura que llego tarde",
                now
            )
        )
        assertEquals(
            NanoIntent.OpenApp("Spotify"),
            parseNanoIntent(action("open_app", app = "la app de Spotify"), "abre la app de spotify", now)
        )
    }

    @Test
    fun `un nombre o un texto inventados no pasan`() {
        // «Marta» no está en lo escrito: no se llama a nadie.
        assertNull(parseNanoIntent(action("call", contact = "Marta"), "llama a Laura", now))
        assertNull(parseNanoIntent(action("open_app", app = "Spotify"), "abre la música", now))
        // Un texto que no sale de lo escrito se queda vacío, pero el mensaje sigue siendo a Laura.
        assertEquals(
            NanoIntent.Message("Laura", null, ""),
            parseNanoIntent(
                action("message", contact = "Laura", text = "I'll be late"),
                "escribe a Laura que llego tarde",
                now
            )
        )
    }

    @Test
    fun `el canal sale de lo escrito y no de Nano`() {
        val raw = """{"type":"message","contact":"Laura","channel":"whatsapp","text":"llego tarde"}"""
        assertEquals(
            NanoIntent.Message("Laura", null, "llego tarde"),
            parseNanoIntent(raw, "escribe a Laura llego tarde", now)
        )
        assertEquals(
            NanoIntent.Message("Laura", Channel.SMS, "llego tarde"),
            parseNanoIntent(raw, "sms a Laura llego tarde", now)
        )
        assertEquals(
            NanoIntent.Message("Laura", Channel.WHATSAPP_CHAT, "llego tarde"),
            parseNanoIntent(raw, "manda un whatsapp a Laura llego tarde", now)
        )
    }

    @Test
    fun `un nombre ambiguo da una lista y uno único da uno`() {
        val people =
            listOf(Named(listOf("Laura García"), 1), Named(listOf("Laura Pérez"), 2), Named(listOf("Pablo"), 3))
        assertEquals(listOf(1, 2), resolveName("Laura", people))
        assertEquals(listOf(3), resolveName("pablo", people))
        assertEquals(listOf(2), resolveName("laura perez", people))
        // El nombre entero gana a los que solo empiezan igual.
        assertEquals(listOf(4), resolveName("Laura", people + Named(listOf("Laura"), 4)))
        // Sin coincidencia fuerte no se adivina: ni letras sueltas ni erratas.
        assertEquals(emptyList<Int>(), resolveName("lgr", people))
        assertEquals(emptyList<Int>(), resolveName("", people))
    }

    @Test
    fun `una app oculta nunca se resuelve`() {
        val apps = listOf(Named(listOf("Tinder"), "tinder", visible = false), Named(listOf("Telegram"), "telegram"))
        assertEquals(emptyList<String>(), resolveName("Tinder", apps))
        assertEquals(listOf("telegram"), resolveName("telegram", apps))
        // Una renombrada se encuentra también por su nombre de siempre.
        assertEquals(listOf("music"), resolveName("spotify", listOf(Named(listOf("Música", "Spotify"), "music"))))
    }

    @Test
    fun `un recordatorio para el viernes es un evento`() {
        val query = "avísame de llamar a mamá el viernes por la tarde"
        val raw = json("reminder", title = "llamar a mamá", day = "el viernes", time = "18:00")
        assertEquals(Event(LocalDate.of(2026, 12, 11), LocalTime.of(18, 0), "Llamar a mamá", true), parse(raw, query))
    }

    @Test
    fun `un día inventado se descarta`() {
        // «el lunes» no está en lo escrito: queda un recordatorio sin día, que es una alarma.
        val query = "recuérdame comprar pan a las 9"
        val raw = json("reminder", title = "comprar pan", day = "el lunes", time = "09:00")
        assertEquals(Alarm(9, 0, "Comprar pan", null), parse(raw, query))
    }

    @Test
    fun `una hora que no está entre las cifras se descarta`() {
        // Lo escrito dice 7 y Nano dice 8; sin otra hora marcada no queda alarma.
        assertNull(parse(json("alarm", time = "08:00"), "despiértame 7 mañana"))
        // «a las 7» sí es una hora marcada: vale la que se escribió, y el día lo lee la agenda.
        assertEquals(
            Alarm(7, 0, "", LocalDate.of(2026, 12, 9)),
            parse(json("alarm", time = "08:00"), "despiértame mañana a las 7")
        )
        // Las 19:00 son las 7 de la tarde: su hora de 12 sí está en lo escrito.
        assertEquals(
            Alarm(19, 0, "Gimnasio", null),
            parse(json("alarm", title = "gimnasio", time = "19:00"), "pon una alarma a las 7 para el gimnasio")
        )
    }

    @Test
    fun `si lo escrito da los minutos Nano no los cambia`() {
        val query = "despiértame a las 7:30"
        assertEquals(Alarm(7, 30, "", null), parse(json("alarm", time = "07:30"), query))
        assertTrue(parse(json("alarm", time = "07:45"), query) != Alarm(7, 45, "", null))
        assertTrue(parse(json("alarm", time = "07:45"), "despiértame a las 7 y media") != Alarm(7, 45, "", null))
    }

    @Test
    fun `las cifras del día no cuentan como hora`() {
        val raw = json("event", title = "ITV", day = "el 12", time = "17:00")
        assertEquals(
            Event(LocalDate.of(2026, 12, 12), LocalTime.of(17, 0), "ITV", true),
            parse(raw, "pon la ITV el 12 a las cinco de la tarde")
        )
    }

    @Test
    fun `una alarma para pasado mañana no da nada`() {
        assertNull(parse(json("alarm", day = "pasado mañana", time = "07:00"), "despiértame pasado mañana a las 7"))
    }

    @Test
    fun `un evento sin título o con título inventado no da nada`() {
        assertNull(parse(json("event", day = "mañana", time = "09:00"), "crea un evento mañana a las 9"))
        assertNull(
            parse(
                json("event", title = "reunión de equipo", day = "mañana", time = "09:00"),
                "crea cita mañana a las 9"
            )
        )
    }

    @Test
    fun `el título pierde el verbo y se lee sin tildes ni mayúsculas`() {
        val query = "RECUERDAME COMPRAR PAN MANANA A LAS 9"
        val raw = json("reminder", title = "Recuérdame comprar pan", day = "MAÑANA", time = "09:00")
        assertEquals(Alarm(9, 0, "Comprar pan", LocalDate.of(2026, 12, 9)), parse(raw, query))
    }

    @Test
    fun `cuándo parece una orden`() {
        assertFalse(looksLikeCommand("la casa de papel 3", today))
        assertTrue(looksLikeCommand("despiértame a las 7", today))
        assertTrue(looksLikeCommand("dentista el viernes por la mañana", today))
        assertTrue(looksLikeCommand("cena con Ana a las 21:30", today))
        assertFalse(looksLikeCommand("despiértame mañana", today))
        assertFalse(looksLikeCommand("¿qué tiempo hará mañana?", today))
        assertFalse(looksLikeCommand("receta de tortilla de patatas", today))
        assertTrue(looksLikeCommand("llama a mamá", today))
        assertTrue(looksLikeCommand("escribe a Laura que llego tarde", today))
        assertTrue(looksLikeCommand("abre la cámara", today))
        assertFalse(looksLikeCommand("abre spotify", today))
    }

    @Test
    fun `el prompt de la barra pide también llamar, escribir y abrir`() {
        assertTrue(intentPrompt("llama a mamá", actions = true).contains("open_app"))
        assertFalse(intentPrompt("dentista el viernes").contains("open_app"))
    }

    @Test
    fun `el prompt lleva lo escrito recortado`() {
        val prompt = intentPrompt("  despiértame a las 7  ")
        assertTrue(prompt.endsWith("Instruction: despiértame a las 7"))
        val long = "a".repeat(2_000)
        assertTrue(intentPrompt(long).length < 2_000)
    }
}
