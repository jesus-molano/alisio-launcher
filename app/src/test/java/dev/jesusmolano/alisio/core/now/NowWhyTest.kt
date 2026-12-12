package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.glance.CalendarEvent
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NowWhyTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val now = ZonedDateTime.of(2026, 12, 12, 9, 0, 0, 0, zone).toInstant().toEpochMilli()

    private val habit = WhySubject.Suggested(NowSuggestion(NowRule.HABIT, "app", evidence = 4), "Spotify")

    @Test
    fun `los hechos de la costumbre llevan la app y las cifras`() {
        val facts = whyFacts(habit, now, zone)
        assertTrue(facts.first().contains("\"Spotify\""))
        assertTrue(facts.first().contains("4 of the last $HABIT_DAYS"))
    }

    @Test
    fun `los hechos de la ruta llevan la hora en 24 h y el lugar`() {
        val begin = now + 90 * 60_000L
        val event = CalendarEvent(1, "Dentista", begin, begin + 3_600_000L, false, false, "Calle Mayor 3")
        val facts = whyFacts(WhySubject.Route(event), now, zone)
        assertTrue(facts.any { "10:30" in it })
        assertTrue(facts.any { "Calle Mayor 3" in it })
    }

    @Test
    fun `los hechos de lo en curso solo llevan la app`() {
        val facts = whyFacts(WhySubject.Live("Maps"), now, zone)
        assertTrue(facts.first().contains("\"Maps\""))
        assertTrue(facts.none { Regex("""\d""").containsMatchIn(it) })
    }

    @Test
    fun `los hechos del mensaje solo llevan la app, ni quien escribe ni el texto`() {
        val facts = whyFacts(WhySubject.Message("WhatsApp"), now, zone)
        assertTrue(facts.first().contains("\"WhatsApp\""))
        assertTrue(facts.none { Regex("""\d""").containsMatchIn(it) })
    }

    @Test
    fun `el prompt lleva el idioma y los hechos`() {
        val prompt = whyPrompt(listOf("Fact one.", "Fact two."), "es")
        assertTrue("'es'" in prompt)
        assertTrue(prompt.endsWith("- Fact one.\n- Fact two."))
    }

    @Test
    fun `una frase limpia vale tal cual`() {
        val facts = whyFacts(habit, now, zone)
        assertEquals(
            "La sueles abrir a esta hora 4 de los últimos 5 días.",
            validWhy("• «La sueles abrir a esta hora 4 de los últimos 5 días.»\n", facts)
        )
    }

    @Test
    fun `una cifra inventada, una pregunta o un texto largo no valen`() {
        val facts = whyFacts(habit, now, zone)
        assertNull(validWhy("La abres 7 días de cada 5.", facts))
        assertNull(validWhy("¿Quieres abrirla?", facts))
        assertNull(validWhy("palabra ".repeat(30), facts))
        assertNull(validWhy("   ", facts))
    }
}
