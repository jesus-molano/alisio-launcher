package dev.jesusmolano.alisio.core.day

import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.glance.WeatherReading
import dev.jesusmolano.alisio.core.glance.weatherKind
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayBriefTest {
    private val zone = ZoneId.of("Europe/Madrid")

    // El sábado 12 de diciembre de 2026.
    private fun at(hour: Int, minute: Int = 0, day: Int = 12, month: Int = 12) =
        ZonedDateTime.of(2026, month, day, hour, minute, 0, 0, zone)

    private fun millis(time: ZonedDateTime) = time.toInstant().toEpochMilli()

    private val today = LocalDate.of(2026, 12, 12)

    private fun event(title: String, begin: ZonedDateTime, declined: Boolean = false) = CalendarEvent(
        id = 1,
        title = title,
        begin = millis(begin),
        end = millis(begin.plusHours(1)),
        allDay = false,
        declined = declined
    )

    // Los de todo el día van de medianoche a medianoche en UTC.
    private fun allDay(title: String, date: LocalDate) = CalendarEvent(
        id = 2,
        title = title,
        begin = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        end = date.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        allDay = true,
        declined = false
    )

    private fun weather(at: ZonedDateTime, max: Double? = 14.4, min: Double? = 7.6) = WeatherReading(
        temperature = 10.0,
        code = 61,
        day = true,
        max = max,
        min = min,
        at = millis(at),
        latitude = 40.4,
        longitude = -3.7
    )

    private fun brief(createdAt: ZonedDateTime) =
        DayBrief(createdAt.toLocalDate(), millis(createdAt), DayFacts(emptyList(), 0, null, null, true))

    @Test
    fun `a las 5 59 aun no se construye y a las 6 00 si`() {
        assertFalse(shouldBuildDayBrief(at(5, 59), lastBuilt = null))
        assertTrue(shouldBuildDayBrief(at(6, 0), lastBuilt = null))
    }

    @Test
    fun `la segunda vuelta del dia no la rehace y la del dia siguiente si`() {
        assertFalse(shouldBuildDayBrief(at(9), lastBuilt = today))
        assertTrue(shouldBuildDayBrief(at(6, 0, day = 13), lastBuilt = today))
    }

    @Test
    fun `con el cambio de hora cuenta la fecha local y no 24 horas`() {
        // El 29 de marzo de 2026 dura 23 h en Madrid: a las 6:00 han pasado 21 h desde las 8:00 de ayer.
        val built = at(8, day = 28, month = 3)
        val next = at(6, day = 29, month = 3)
        assertTrue(shouldBuildDayBrief(next, lastBuilt = built.toLocalDate()))
        assertFalse(dayBriefVisible(next, brief(built), dismissedOn = null))
        // El 25 de octubre dura 25 h: a las 23:30 sigue siendo el mismo día.
        val autumn = at(6, day = 25, month = 10)
        assertFalse(shouldBuildDayBrief(at(23, 30, day = 25, month = 10), lastBuilt = autumn.toLocalDate()))
        // Creada a las 11:00 del día de 23 h, se ve hasta las 13:00 de reloj.
        val spring = brief(at(11, day = 29, month = 3))
        assertEquals(millis(at(13, day = 29, month = 3)), dayBriefUntil(spring, zone))
    }

    @Test
    fun `por la manana se ve hasta mediodia`() {
        val morning = brief(at(7))
        assertTrue(dayBriefVisible(at(11, 59), morning, dismissedOn = null))
        assertFalse(dayBriefVisible(at(12, 0), morning, dismissedOn = null))
    }

    @Test
    fun `creada a las 14 00 se ve hasta las 16 00`() {
        val late = brief(at(14))
        assertTrue(dayBriefVisible(at(15, 59), late, dismissedOn = null))
        assertFalse(dayBriefVisible(at(16, 0), late, dismissedOn = null))
    }

    @Test
    fun `la de ayer ya no se ve a la 1 00`() {
        val lateNight = brief(at(23, 30, day = 11))
        assertFalse(dayBriefVisible(at(1, 0), lateNight, dismissedOn = null))
    }

    @Test
    fun `cerrada hoy no se ve`() {
        assertFalse(dayBriefVisible(at(9), brief(at(7)), dismissedOn = today))
        assertTrue(dayBriefVisible(at(9), brief(at(7)), dismissedOn = today.minusDays(1)))
    }

    @Test
    fun `quita rechazados, pasados y los de manana, y ordena`() {
        val facts =
            dayFacts(
                events =
                    listOf(
                        event("Cena con Laura", at(18, 30)),
                        event("Dentista", at(10)),
                        event("Desayuno", at(7)),
                        event("Reunión rechazada", at(11), declined = true),
                        event("Mañana", at(9, day = 13)),
                        allDay("Cumpleaños de Ana", today),
                        allDay("Ayer", today.minusDays(1))
                    ),
                now = millis(at(8)),
                zone = zone,
                weather = null,
                alarmAt = null,
                calendarRead = true
            )
        assertEquals(listOf("Cumpleaños de Ana", "Dentista", "Cena con Laura"), facts.events.map { it.title })
        assertEquals(2, facts.timedCount)
        val parts = dayBriefParts(facts)!!
        assertEquals("Dentista", parts.first?.title)
        assertEquals("Cumpleaños de Ana", parts.allDay)
        assertFalse(parts.emptyCalendar)
    }

    @Test
    fun `cuenta todos los eventos aunque guarde cinco`() {
        val events = (9..16).map { event("Cita $it", at(it)) }
        val facts = dayFacts(events, millis(at(8)), zone, null, null, calendarRead = true)
        assertEquals(5, facts.events.size)
        assertEquals(8, facts.timedCount)
    }

    @Test
    fun `sin nada que contar no hay placa`() {
        val facts = dayFacts(emptyList(), millis(at(8)), zone, null, null, calendarRead = true)
        assertNull(dayBriefParts(facts))
    }

    @Test
    fun `nada en el calendario solo acompana a otra cosa y solo si se leyo`() {
        val alarm = millis(at(7, day = 13))
        val read = dayBriefParts(dayFacts(emptyList(), millis(at(8)), zone, null, alarm, calendarRead = true))
        assertTrue(read!!.emptyCalendar)
        val unread = dayBriefParts(dayFacts(emptyList(), millis(at(8)), zone, null, alarm, calendarRead = false))
        assertFalse(unread!!.emptyCalendar)
    }

    @Test
    fun `el tiempo de hoy se redondea y el de ayer no se nombra`() {
        val fresh = dayFacts(emptyList(), millis(at(8)), zone, weather(at(7, 50)), null, calendarRead = false)
        assertEquals(DayWeather(weatherKind(61), max = 14, min = 8), fresh.weather)
        val stale = dayFacts(emptyList(), millis(at(8)), zone, weather(at(21, day = 11)), null, calendarRead = false)
        assertNull(stale.weather)
        val noRange = dayFacts(emptyList(), millis(at(8)), zone, weather(at(7, 50), max = null), null, false)
        assertNull(noRange.weather)
    }

    @Test
    fun `la alarma cuenta si suena en las proximas 24 horas`() {
        val now = millis(at(8))
        assertNotNull(dayFacts(emptyList(), now, zone, null, millis(at(7, day = 13)), false).alarmAt)
        assertNull(dayFacts(emptyList(), now, zone, null, millis(at(9, day = 13)), false).alarmAt)
        assertNull(dayFacts(emptyList(), now, zone, null, millis(at(7)), false).alarmAt)
    }

    @Test
    fun `se guarda y se vuelve a leer igual`() {
        val facts =
            dayFacts(
                listOf(event("Dentista \"Sonrisas\"", at(10)), allDay("Cumpleaños", today)),
                millis(at(8)),
                zone,
                weather(at(7, 50)),
                millis(at(7, day = 13)),
                calendarRead = true
            )
        val stored = DayBrief(today, millis(at(8)), facts)
        assertEquals(stored, dayBriefFromJson(dayBriefToJson(stored)))
    }

    @Test
    fun `un texto roto no se lee`() {
        assertNull(dayBriefFromJson("{"))
        assertNull(dayBriefFromJson("""{"date": "ayer", "createdAt": 1}"""))
        assertNull(dayBriefFromJson("[]"))
    }

    // Dentista a las 10:00 y cena a las 18:30, lluvia entre 8 y 14 y alarma mañana a las 7:00.
    private fun fullDay() = dayFacts(
        listOf(event("Dentista", at(10)), event("Cena con Laura", at(18, 30)), allDay("Cumpleaños de Ana", today)),
        millis(at(8)),
        zone,
        weather(at(7, 50)),
        millis(at(7, day = 13)),
        calendarRead = true
    )

    @Test
    fun `la frase guardada se vuelve a leer igual`() {
        val stored = DayBrief(today, millis(at(8)), fullDay(), line = "Dentista a las 10:00.", lineTries = 1)
        assertEquals(stored, dayBriefFromJson(dayBriefToJson(stored)))
    }

    @Test
    fun `el prompt lleva solo los hechos`() {
        val prompt = dayBriefPrompt(fullDay(), today, zone, "es")
        assertTrue(prompt.contains("language with code 'es'"))
        assertTrue(prompt.contains("- Today: Saturday 12 December"))
        assertTrue(prompt.contains("- Events: all day: Cumpleaños de Ana; 10:00 Dentista; 18:30 Cena con Laura"))
        assertTrue(prompt.contains("- Weather: rain, max 14, min 8"))
        assertTrue(prompt.contains("- Next alarm: tomorrow 07:00"))
    }

    @Test
    fun `sin eventos dice none y sin calendario no habla de eventos`() {
        val empty = dayFacts(emptyList(), millis(at(8)), zone, weather(at(7, 50)), null, calendarRead = true)
        assertTrue(dayBriefPrompt(empty, today, zone, "es").contains("- Events: none"))
        val unread = empty.copy(calendarRead = false)
        assertFalse(dayBriefPrompt(unread, today, zone, "es").contains("Events"))
    }

    @Test
    fun `sin tiempo el prompt no lo nombra`() {
        val facts = fullDay().copy(weather = null)
        assertFalse(dayBriefPrompt(facts, today, zone, "es").contains("Weather"))
    }

    @Test
    fun `una frase con los hechos vale`() {
        val text = "Dentista a las 10:00 y cena con Laura a las 18:30; lluvia, entre 8 y 14 grados."
        assertEquals(text, validDayLine(text, fullDay(), today, zone))
    }

    @Test
    fun `una hora sin el cero de delante vale`() {
        val text = "Lluvia y alarma mañana a las 7:00."
        assertEquals(text, validDayLine(text, fullDay(), today, zone))
    }

    @Test
    fun `una hora que no esta en los hechos se rechaza`() {
        assertNull(validDayLine("Dentista a las 11:00.", fullDay(), today, zone))
    }

    @Test
    fun `una temperatura inventada se rechaza`() {
        assertNull(validDayLine("Dentista a las 10:00; lluvia, hasta 16 grados.", fullDay(), today, zone))
        // El día del mes (hoy es 12) no cuenta como cifra conocida.
        assertNull(validDayLine("Dentista a las 10:00; lluvia, hasta 12 grados.", fullDay(), today, zone))
    }

    @Test
    fun `una pregunta, una frase vacia o demasiado larga se rechazan`() {
        assertNull(validDayLine("¿Listo para el dentista a las 10:00?", fullDay(), today, zone))
        assertNull(validDayLine("   \n  ", fullDay(), today, zone))
        assertNull(validDayLine("Dentista. ".repeat(20), fullDay(), today, zone))
    }

    @Test
    fun `solo cuenta el primer renglon, sin vinieta ni comillas`() {
        val text = "- \"Dentista a las 10:00.\"\nY además 99 cosas inventadas."
        assertEquals("Dentista a las 10:00.", validDayLine(text, fullDay(), today, zone))
    }

    @Test
    fun `la frase se pide hasta tenerla o agotar los intentos`() {
        val brief = DayBrief(today, millis(at(8)), fullDay())
        assertTrue(wantsDayLine(brief))
        assertFalse(wantsDayLine(brief.copy(line = "Dentista a las 10:00.")))
        assertFalse(wantsDayLine(brief.copy(lineTries = MAX_DAY_LINE_TRIES)))
        val nothing = DayBrief(today, millis(at(8)), DayFacts(emptyList(), 0, null, null, false))
        assertFalse(wantsDayLine(nothing))
    }
}
