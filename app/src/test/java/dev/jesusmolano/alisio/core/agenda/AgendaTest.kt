package dev.jesusmolano.alisio.core.agenda

import dev.jesusmolano.alisio.core.agenda.AgendaCommand.Alarm
import dev.jesusmolano.alisio.core.agenda.AgendaCommand.Event
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgendaTest {
    private val madrid = ZoneId.of("Europe/Madrid")

    // Martes 8 de diciembre de 2026 a las 10:00.
    private val now = ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, madrid)

    private fun parse(text: String) = parseAgenda(text, now)

    private fun date(month: Int, day: Int, year: Int = 2026) = LocalDate.of(year, month, day)

    private fun at(hour: Int, minute: Int = 0) = LocalTime.of(hour, minute)

    @Test
    fun `fecha hora y título sin verbo`() {
        assertEquals(Event(date(12, 9), at(9), "Dentista", strong = false), parse("mañana 9 dentista"))
        assertEquals(Event(date(12, 9), at(9, 30), "Dentista", strong = true), parse("dentista mañana a las 9:30"))
        assertEquals(Event(date(12, 9), at(9), "Dentist", strong = true), parse("tomorrow 9am dentist"))
        assertEquals(Event(date(12, 14), at(18), "Cena con Ana", strong = true), parse("lunes 18h cena con Ana"))
        assertEquals(Event(date(12, 12), at(17), "ITV", strong = true), parse("el 12 a las 17 ITV"))
        assertEquals(Event(date(12, 14), at(9, 30), "Dentista", strong = true), parse("dentista el lunes a las 9:30"))
    }

    @Test
    fun `palabras escritas sin tilde`() {
        assertEquals(Event(date(12, 9), at(9), "Dentista", strong = false), parse("manana 9 dentista"))
        assertEquals(Event(date(12, 10), at(9), "Dentista", strong = false), parse("pasado manana 9 dentista"))
        assertEquals(Event(date(12, 9), at(18), "Yoga", strong = true), parse("miercoles 18h yoga"))
        assertEquals(Event(date(12, 12), at(11), "Mercado", strong = true), parse("sabado a las 11 mercado"))
    }

    @Test
    fun `de la mañana es la hora y mañana es el día`() {
        assertEquals(Event(date(12, 9), at(9), "Dentista", strong = true), parse("mañana 9 de la mañana dentista"))
        assertEquals(Event(date(12, 9), at(18), "Cena", strong = true), parse("cena mañana 6 de la tarde"))
    }

    @Test
    fun `el título respeta lo escrito y pone mayúscula`() {
        assertEquals("Cena con Ana", (parse("lunes 18h cena con Ana") as Event).title)
        assertEquals("ITV", (parse("el 12 a las 17 ITV") as Event).title)
        assertEquals("Café con Luis", (parse("mañana 9:00 café con Luis") as Event).title)
        assertEquals("Dentista", (parse("mañana, 9:30, dentista") as Event).title)
    }

    @Test
    fun `hoy a una hora pasada sigue siendo hoy`() {
        val event = parse("hoy 9 reunión") as Event
        assertEquals(Event(date(12, 8), at(9), "Reunión", strong = false), event)
        assertTrue(event.isPast(now))
    }

    @Test
    fun `un número suelto da un evento débil`() {
        assertEquals(Event(date(12, 9), at(3), "Doors down", strong = false), parse("tomorrow 3 doors down"))
        assertFalse((parse("lunes 2 temporada") as Event).strong)
    }

    @Test
    fun `alarma con etiqueta`() {
        assertEquals(Alarm(7, 30, "Gimnasio"), parse("alarma 7:30 gimnasio"))
        assertEquals(Alarm(7, 0, "Gimnasio"), parse("alarma gimnasio a las 7"))
        assertEquals(Alarm(6, 45, "Tren"), parse("despertador 6:45 tren"))
        assertEquals(Alarm(7, 0, "Run"), parse("alarm 7am run"))
        // La «h» suelta es parte de la hora, no de la etiqueta.
        assertEquals(Alarm(7, 30, "Gimnasio"), parse("alarma 7 h 30 gimnasio"))
        assertNull(parse("alarma 7 h 30"))
    }

    @Test
    fun `alarma para otro día no es un evento`() {
        // Martes a las 10:00: el lunes a las 7 no es la próxima vez que llegan las 7.
        assertNull(parse("alarma lunes 7 gimnasio"))
        assertNull(parse("alarma pasado mañana 7:30"))
        assertEquals(Alarm(7, 0, "Gimnasio", date(12, 9)), parse("alarma mañana 7 gimnasio"))
    }

    @Test
    fun `alarma con día y sin etiqueta`() {
        assertEquals(Alarm(7, 30, "", date(12, 9)), parse("alarma mañana 7:30"))
    }

    @Test
    fun `un evento débil cede Enter si hay resultados`() {
        assertTrue(agendaTakesEnter(strong = true, hasResults = true))
        assertTrue(agendaTakesEnter(strong = false, hasResults = false))
        assertFalse(agendaTakesEnter(strong = false, hasResults = true))
    }

    @Test
    fun `la alarma suena la próxima vez que llega su hora`() {
        // A las 10:00, las 7:30 ya han pasado y las 18:00 no.
        assertEquals(date(12, 9), Alarm(7, 30, "Gimnasio").ringsOn(now))
        assertEquals(date(12, 8), Alarm(18, 0, "Pan").ringsOn(now))
        assertEquals(date(12, 9), Alarm(10, 0, "Justo ahora").ringsOn(now))
    }

    @Test
    fun `recordatorio a una hora es una alarma`() {
        assertEquals(Alarm(18, 0, "Bread"), parse("remind me bread at 6pm"))
        assertEquals(Alarm(18, 0, "Buy bread"), parse("remind me to buy bread at 6pm"))
        assertEquals(Alarm(18, 0, "Pan"), parse("recordar pan a las 18"))
        assertEquals(Alarm(18, 0, "Compre pan"), parse("recuérdame que compre pan a las 18"))
        assertEquals(Alarm(18, 0, "Compre pan"), parse("recuerdame que compre pan a las 18"))
        assertEquals(Alarm(20, 0, "Llamar a mamá"), parse("recordatorio llamar a mamá a las 20"))
    }

    @Test
    fun `recordatorio con el día en que suena la hora sigue siendo alarma`() {
        assertEquals(Alarm(9, 0, "Pan", date(12, 9)), parse("recordar pan mañana a las 9"))
        assertEquals(Alarm(18, 0, "Pan", date(12, 8)), parse("recordar pan hoy a las 18"))
    }

    @Test
    fun `recordatorio para otro día pasa a evento`() {
        assertEquals(Event(date(12, 10), at(18), "Pan", strong = true), parse("recordar pan pasado mañana a las 18"))
        assertEquals(Event(date(12, 9), at(18), "Pan", strong = true), parse("recordar pan mañana a las 18"))
        assertEquals(Event(date(12, 14), at(9), "Ana", strong = true), parse("remind me Ana monday 9am"))
    }

    @Test
    fun `recordatorio con día y sin hora es de todo el día`() {
        assertEquals(Event(date(12, 9), null, "Pan", strong = true), parse("recordar pan mañana"))
    }

    @Test
    fun `evento con verbo`() {
        assertEquals(Event(date(1, 12, 2027), null, "Boda", strong = true), parse("evento boda 12 de enero"))
        assertEquals(Event(date(12, 9), at(10), "Cita", strong = true), parse("cita mañana a las 10"))
        assertEquals(Event(date(12, 9), at(10), "Cita médico", strong = true), parse("cita médico mañana 10"))
        assertEquals(Event(date(12, 11), at(16), "Demo", strong = true), parse("crear evento demo viernes 16h"))
        assertEquals(Event(date(12, 9), null, "Meeting", strong = true), parse("meeting tomorrow"))
    }

    @Test
    fun `evento con verbo y sin día va a la próxima vez de esa hora`() {
        assertEquals(Event(date(12, 9), at(9), "Dentista", strong = true), parse("evento dentista a las 9"))
        assertEquals(Event(date(12, 8), at(11), "Dentista", strong = true), parse("evento dentista a las 11"))
    }

    @Test
    fun `negativos sin fecha hora o título`() {
        for (
        text in
        listOf(
            "", "   ", "mañana", "manana", "lunes", "spotify", "9 dentista", "el 12", "tomorrow",
            "alarma", "25*4", "12 café", "la casa de papel 3", "mañana es otro día", "9 to 5",
            "calle 12", "wa laura", "hoy 9", "mañana 9", "lunes 18h"
        )
        ) {
            assertNull(text, parse(text))
        }
    }

    @Test
    fun `negativos que son respuestas en línea`() {
        assertNull(parse("días hasta 25 dic"))
        assertNull(parse("dias hasta 25 dic"))
        assertNull(parse("days until dec 25"))
        assertNull(parse("hora en tokio"))
        assertNull(parse("time in tokyo"))
        assertNull(parse("días hasta el lunes 9 cena"))
    }

    @Test
    fun `negativos con verbo`() {
        // Sin etiqueta la alarma es de parseClockCommand, no de la agenda.
        assertNull(parse("alarma 7:30"))
        assertNull(parse("alarma mañana gimnasio"))
        assertNull(parse("recordar pan"))
        assertNull(parse("recordar a las 18"))
        assertNull(parse("evento mañana"))
        assertNull(parse("evento dentista"))
        assertNull(parse("remind me"))
    }

    @Test
    fun `día relativo`() {
        val today = date(12, 8)
        assertEquals(RelativeDay.Today, relativeDay(today, today))
        assertEquals(RelativeDay.Tomorrow, relativeDay(date(12, 9), today))
        assertEquals(RelativeDay.DayAfterTomorrow, relativeDay(date(12, 10), today))
        assertNull(relativeDay(date(12, 11), today))
        assertNull(relativeDay(date(12, 7), today))
        assertEquals(RelativeDay.Tomorrow, relativeDay(date(1, 1, 2027), date(12, 31)))
    }

    @Test
    fun `inicio y fin con el cambio de hora`() {
        val event = parse("el 29 de marzo a las 9 revisión") as Event
        assertEquals(date(3, 29, 2027), event.date)
        val begin = event.begin(madrid)
        assertEquals(at(9), begin.toLocalTime())
        assertEquals(ZoneOffset.ofHours(2), begin.offset)
        assertEquals(begin.plusHours(1), event.end(madrid))
        // El 28 de marzo de 2027 las 2:00 pasan a ser las 3:00: una hora desde la 1:30 acaba a las 3:30.
        val night = Event(date(3, 28, 2027), at(1, 30), "Guardia", strong = true)
        assertEquals(at(3, 30), night.end(madrid).toLocalTime())
    }

    @Test
    fun `evento de todo el día`() {
        val event = Event(date(12, 9), null, "Pan", strong = true)
        assertEquals(ZonedDateTime.of(2026, 12, 9, 0, 0, 0, 0, madrid), event.begin(madrid))
        assertEquals(ZonedDateTime.of(2026, 12, 10, 0, 0, 0, 0, madrid), event.end(madrid))
        assertFalse(event.isPast(now))
        assertFalse(Event(date(12, 8), null, "Hoy", strong = true).isPast(now))
        assertTrue(Event(date(12, 7), null, "Ayer", strong = true).isPast(now))
    }

    private fun time(hour: Int, minute: Int = 0) = TimeOfDay(hour, minute, strong = true)

    @Test
    fun `agendaFor pasa a evento un recordatorio para otro día`() {
        assertEquals(
            Event(date(12, 11), at(9), "Dentista", strong = true),
            agendaFor(AgendaKind.Reminder, date(12, 11), time(9), "Dentista", now)
        )
        // Mañana a las 9 es la próxima vez que llegan las 9: el reloj sí puede cumplirlo.
        assertEquals(
            Alarm(9, 0, "Dentista", date(12, 9)),
            agendaFor(AgendaKind.Reminder, date(12, 9), time(9), "Dentista", now)
        )
        assertEquals(Alarm(18, 0, "Pan", null), agendaFor(AgendaKind.Reminder, null, time(18), "Pan", now))
        assertEquals(
            Event(date(12, 11), null, "Pan", strong = true),
            agendaFor(AgendaKind.Reminder, date(12, 11), null, "Pan", now)
        )
        assertNull(agendaFor(AgendaKind.Reminder, date(12, 11), time(9), null, now))
    }

    @Test
    fun `agendaFor no da alarma para un día lejano`() {
        assertNull(agendaFor(AgendaKind.Alarm, date(12, 15), time(7), "Gimnasio", now))
        assertNull(agendaFor(AgendaKind.Alarm, date(12, 9), null, "Gimnasio", now))
        assertEquals(
            Alarm(7, 0, "Gimnasio", date(12, 9)),
            agendaFor(AgendaKind.Alarm, date(12, 9), time(7), "Gimnasio", now)
        )
        // Por otra vía que la barra (Nano), una alarma sin etiqueta ni día sí vale.
        assertEquals(Alarm(7, 0, "", null), agendaFor(AgendaKind.Alarm, null, time(7), null, now))
    }

    @Test
    fun `agendaFor con evento`() {
        assertEquals(
            Event(date(12, 9), at(9), "Cena", strong = true),
            agendaFor(AgendaKind.Event, null, time(9), "Cena", now)
        )
        assertEquals(
            Event(date(12, 8), at(21), "Cena", strong = true),
            agendaFor(AgendaKind.Event, null, time(21), "Cena", now)
        )
        assertNull(agendaFor(AgendaKind.Event, null, null, "Cena", now))
        assertNull(agendaFor(AgendaKind.Event, date(12, 9), time(9), null, now))
    }

    @Test
    fun `evento futuro no ha pasado`() {
        assertFalse(Event(date(12, 8), at(11), "Luego", strong = true).isPast(now))
        assertTrue(Event(date(12, 8), at(9, 59), "Antes", strong = true).isPast(now))
    }
}
