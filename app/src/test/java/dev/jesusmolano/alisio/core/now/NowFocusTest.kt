package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.scene.SceneKind
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NowFocusTest {
    private val zone = ZoneId.of("Europe/Madrid")

    // El sábado 12 de diciembre de 2026.
    private fun at(hour: Int, minute: Int = 0, day: Int = 12) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)

    private fun millis(time: ZonedDateTime) = time.toInstant().toEpochMilli()

    private fun event(
        title: String,
        begin: ZonedDateTime,
        id: Long = 1,
        location: String = "",
        declined: Boolean = false,
        allDay: Boolean = false
    ) = CalendarEvent(id, title, millis(begin), millis(begin.plusHours(1)), allDay, declined, location)

    @Test
    fun `manda la placa de más prioridad`() {
        val all = NowSlot.entries.toSet()
        assertEquals(NowSlot.LIVE, focusSlot(all))
        assertEquals(NowSlot.REPLY, focusSlot(all - NowSlot.LIVE))
        assertEquals(NowSlot.ROUTE, focusSlot(setOf(NowSlot.ROUTE, NowSlot.CLIP, NowSlot.DAY, NowSlot.HABIT)))
        assertEquals(NowSlot.NIGHT, focusSlot(setOf(NowSlot.NIGHT, NowSlot.CLIP, NowSlot.DAY, NowSlot.HABIT)))
        assertEquals(NowSlot.CLIP, focusSlot(setOf(NowSlot.CLIP, NowSlot.DAY, NowSlot.HABIT)))
        assertEquals(NowSlot.DAY, focusSlot(setOf(NowSlot.DAY, NowSlot.HABIT)))
        assertEquals(NowSlot.HABIT, focusSlot(setOf(NowSlot.HABIT)))
        assertNull(focusSlot(emptySet()))
    }

    @Test
    fun `en el coche no salen lo copiado ni Tu día`() {
        assertEquals(NowSlot.HABIT, focusSlot(setOf(NowSlot.CLIP, NowSlot.DAY, NowSlot.HABIT), SceneKind.CAR))
        assertNull(focusSlot(setOf(NowSlot.CLIP, NowSlot.DAY), SceneKind.CAR))
        assertEquals(NowSlot.CLIP, focusSlot(setOf(NowSlot.CLIP, NowSlot.DAY), SceneKind.NIGHT))
    }

    @Test
    fun `las franjas del día`() {
        assertNull(dayPhase(at(5, 59)))
        assertEquals(DayPhase.MORNING, dayPhase(at(6)))
        assertEquals(DayPhase.MORNING, dayPhase(at(11, 59)))
        assertEquals(DayPhase.AFTERNOON, dayPhase(at(12)))
        assertEquals(DayPhase.AFTERNOON, dayPhase(at(19, 59)))
        assertEquals(DayPhase.EVENING, dayPhase(at(20)))
        assertEquals(DayPhase.EVENING, dayPhase(at(23, 59)))
    }

    @Test
    fun `por la tarde cuenta lo que queda hoy`() {
        val events =
            listOf(
                event("Pasado", at(13)),
                event("Rechazado", at(18), declined = true),
                event("Gimnasio", at(19)),
                event("Cena", at(21, 30)),
                event("Mañana", at(9, day = 13))
            )
        val later = dayLater(DayPhase.AFTERNOON, events, null, millis(at(18, 40)), zone)!!
        assertEquals("Gimnasio", later.first?.title)
        assertEquals(2, later.count)
        assertNull(later.alarmAt)
        assertEquals("2026-12-12:AFTERNOON", later.key)
    }

    @Test
    fun `por la tarde sin nada que quede no hay placa`() {
        assertNull(dayLater(DayPhase.AFTERNOON, listOf(event("Pasado", at(13))), null, millis(at(18)), zone))
        assertNull(dayLater(DayPhase.MORNING, listOf(event("Luego", at(19))), null, millis(at(9)), zone))
    }

    @Test
    fun `por la noche cuenta la alarma y lo de mañana`() {
        val events =
            listOf(event("Cena", at(21, 30)), event("Dentista", at(10, day = 13)), event("Comida", at(14, day = 13)))
        val alarm = millis(at(7, 20, day = 13))
        val later = dayLater(DayPhase.EVENING, events, alarm, millis(at(21)), zone)!!
        assertEquals("Dentista", later.first?.title)
        assertEquals(2, later.count)
        assertEquals(alarm, later.alarmAt)
    }

    @Test
    fun `por la noche una alarma de hoy o de pasado mañana no es la de mañana`() {
        val tonight = millis(at(23))
        assertNull(dayLater(DayPhase.EVENING, emptyList(), tonight, millis(at(21)), zone))
        val later = millis(at(7, day = 14))
        assertNull(dayLater(DayPhase.EVENING, emptyList(), later, millis(at(21)), zone))
        val tomorrow = dayLater(DayPhase.EVENING, emptyList(), millis(at(7, day = 13)), millis(at(21)), zone)!!
        assertNull(tomorrow.first)
        assertEquals(0, tomorrow.count)
    }

    @Test
    fun `la ruta va al primer evento con lugar de las próximas tres horas`() {
        val now = millis(at(9))
        val events =
            listOf(
                event("Sin lugar", at(9, 30), id = 1),
                event("Dentista", at(10), id = 2, location = "Calle Mayor 3"),
                event("Lejos", at(12, 30), id = 3, location = "Aeropuerto"),
                event("Rechazado", at(9, 45), id = 4, location = "Oficina", declined = true),
                event("Todo el día", at(0), id = 5, location = "Playa", allDay = true)
            )
        assertEquals("Dentista", routeEvent(events, now, emptySet())?.title)
        // Descartada esa repetición, no hay otra dentro del plazo.
        assertNull(routeEvent(events, now, setOf(routeKey(events[1]))))
    }

    @Test
    fun `la ruta vale un rato después de empezar`() {
        val event = event("Dentista", at(10), location = "Calle Mayor 3")
        assertEquals(event, routeEvent(listOf(event), millis(at(10, 15)), emptySet()))
        assertNull(routeEvent(listOf(event), millis(at(10, 16)), emptySet()))
        assertNull(routeEvent(listOf(event), millis(at(6, 59)), emptySet()))
    }

    @Test
    fun `lo copiado ofrece una dirección o una fecha`() {
        val now = at(10)
        val place = clipOffer("Calle Mayor 5, Madrid", "k1", now)
        assertTrue(place is ClipOffer.Place)
        assertEquals("k1", place?.key)
        val event = clipOffer("cena con Ana mañana a las 21:00", "k2", now) as ClipOffer.Event
        assertEquals(now.toLocalDate().plusDays(1), event.event.date)
        assertEquals(LocalTime.of(21, 0), event.event.time)
    }

    @Test
    fun `lo copiado sin dirección ni fecha, largo o ya pasado no se ofrece`() {
        val now = at(10)
        assertNull(clipOffer("hola, ¿qué tal?", "k", now))
        assertNull(clipOffer("   ", "k", now))
        assertNull(clipOffer("Calle Mayor 5 ".repeat(20), "k", now))
        assertNull(clipOffer("https://example.com", "k", now))
        assertNull(clipOffer("dentista hoy a las 9:00", "k", now))
    }

    // Lo copiado para los chips de Nano: con su opción y copiado hace un minuto (reloj de elapsedRealtime).
    private fun textOffer(
        text: String,
        copiedAgo: Long = 60_000L,
        places: Boolean = false,
        sensitive: Boolean = false
    ) = clipOffer(
        text,
        "k",
        at(10),
        places = places,
        tools = true,
        copiedAt = 1_000_000L - copiedAgo,
        clockNow = 1_000_000L,
        sensitive = sensitive
    )

    @Test
    fun `una frase da Text`() {
        val offer = textOffer("q tal mñn voy a las diez") as ClipOffer.Text
        assertEquals(ClipTextKind.SENTENCE, offer.kind)
        assertEquals("q tal mñn voy a las diez", offer.preview)
        assertTrue(offer.fits)
        assertEquals("k", offer.key)
    }

    @Test
    fun `un texto largo da Text con el principio en un renglón`() {
        val long = "Hola a todos,\nos escribo para contaros que la reunión del lunes se pasa al martes por la tarde."
        val offer = textOffer(long) as ClipOffer.Text
        assertEquals(ClipTextKind.LONG, offer.kind)
        assertEquals(CLIP_PREVIEW_CHARS + 1, offer.preview.length)
        assertFalse('\n' in offer.preview)
        assertTrue(offer.preview.endsWith("…"))
    }

    @Test
    fun `un texto que no cabe en las tareas de arreglar solo sirve para resumir`() {
        val huge = "Una frase larga con muchas palabras para resumir. ".repeat(80)
        assertFalse((textOffer(huge) as ClipOffer.Text).fits)
    }

    @Test
    fun `un codigo de un solo uso no da nada`() {
        assertNull(textOffer("482913"))
        assertNull(textOffer("Tu código es 482913"))
        assertNull(textOffer("clave aB3xY9kLm2 para entrar"))
    }

    @Test
    fun `un enlace no da Text`() {
        assertNull(textOffer("mira esto https://example.com/articulo"))
        assertNull(textOffer("+34 600 123 456"))
    }

    @Test
    fun `lo sensible no da nada`() {
        assertNull(textOffer("q tal mñn voy a las diez", sensitive = true))
        assertNull(textOffer("Calle Mayor 5, Madrid", places = true, sensitive = true))
        assertNull(imageClipOffer("img", images = true, copiedAt = 0L, clockNow = 1L, sensitive = true))
    }

    @Test
    fun `una copia de hace mas de 10 minutos no da nada`() {
        assertNull(textOffer("q tal mñn voy a las diez", copiedAgo = 10 * 60_000L + 1))
        assertNull(clipOffer("q tal mñn voy a las diez", "k", at(10), places = false, tools = true, copiedAt = null))
        assertNull(imageClipOffer("img", images = true, copiedAt = 0L, clockNow = 10 * 60_000L + 1))
    }

    @Test
    fun `una direccion gana a Text`() {
        assertTrue(textOffer("Calle Mayor 5, Madrid", places = true) is ClipOffer.Place)
        assertTrue(textOffer("cena con Ana mañana a las 21:00", places = true) is ClipOffer.Event)
        // Sin «Lo copiado», la fecha es una frase más y la dirección no da nada.
        assertTrue(textOffer("cena con Ana mañana a las 21:00") is ClipOffer.Text)
        assertNull(textOffer("Calle Mayor 5, Madrid"))
    }

    @Test
    fun `sin los chips de Nano lo copiado solo da dirección o fecha`() {
        assertNull(clipOffer("q tal mñn voy a las diez", "k", at(10), copiedAt = 0L, clockNow = 1L))
    }

    @Test
    fun `una imagen copiada hace poco da Image con su opción`() {
        assertEquals(ClipOffer.Image("img"), imageClipOffer("img", images = true, copiedAt = 0L, clockNow = 60_000L))
        assertNull(imageClipOffer("img", images = false, copiedAt = 0L, clockNow = 60_000L))
    }

    @Test
    fun `lo copiado caduca, y usado o descartado no vuelve`() {
        val offer = ClipOffer.Place("Calle Mayor 5", "k")
        val seen = millis(at(10))
        assertTrue(clipOfferShown(offer, seen, seen, emptySet()))
        assertTrue(clipOfferShown(offer, seen, seen + CLIP_OFFER_MILLIS - 1, emptySet()))
        assertFalse(clipOfferShown(offer, seen, seen + CLIP_OFFER_MILLIS, emptySet()))
        assertFalse(clipOfferShown(offer, seen, seen, setOf("k")))
        assertFalse(clipOfferShown(null, seen, seen, emptySet()))
    }
}
