package dev.jesusmolano.alisio.core.notes

import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteAgendaTest {
    private val zone = ZoneId.of("Europe/Madrid")

    // El lunes 7 de diciembre de 2026.
    private fun at(day: Int, hour: Int, minute: Int = 0) = ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)

    private val monday = at(7, 9)

    @Test
    fun `el dia se lee desde cuando se escribio`() {
        val command = noteAgenda("dentista viernes 10", monday, now = at(9, 18))
        assertEquals(AgendaCommand.Event(LocalDate.of(2026, 12, 11), LocalTime.of(10, 0), "Dentista", false), command)
    }

    @Test
    fun `lo que ya paso no se ofrece`() {
        assertNull(noteAgenda("dentista viernes 10", monday, now = at(12, 9)))
    }

    @Test
    fun `una nota sin fecha no da nada`() {
        assertNull(noteAgenda("comprar pan", monday, now = monday))
    }

    @Test
    fun `una nota con enlace no da nada`() {
        assertNull(noteAgenda("dentista viernes 10 https://example.com", monday, now = monday))
    }

    @Test
    fun `una alarma sin dia vale hasta que suena`() {
        val written = at(7, 20)
        val alarm = AgendaCommand.Alarm(7, 30, "Gimnasio")
        assertEquals(alarm, noteAgenda("alarma 7:30 gimnasio", written, now = at(7, 22)))
        assertNull(noteAgenda("alarma 7:30 gimnasio", written, now = at(8, 8)))
    }

    @Test
    fun `una franja que el lector no saca pide Gemini`() {
        val text = "dentista el viernes por la mañana"
        assertNull(noteAgenda(text, monday, now = monday))
        assertTrue(mightBeAgenda(text, monday.toLocalDate()))
        assertTrue(mightBeAgenda("pagar el alquiler antes del 20", monday.toLocalDate()))
    }

    @Test
    fun `una cita que el lector entiende no pide Gemini aunque ya haya pasado`() {
        // Pasado el viernes, noteAgenda ya no la ofrece, pero la estrella tampoco sale: Nano daría lo mismo.
        assertNull(noteAgenda("dentista viernes 10", monday, now = at(12, 9)))
        assertFalse(needsGemini("dentista viernes 10", monday))
        assertTrue(needsGemini("dentista el viernes por la mañana", monday))
        assertFalse(needsGemini("comprar pan", monday))
    }

    @Test
    fun `una nota sin fecha no pide Gemini`() {
        assertFalse(mightBeAgenda("comprar pan", monday.toLocalDate()))
        assertFalse(mightBeAgenda("viernes", monday.toLocalDate()))
        assertFalse(mightBeAgenda("dentista viernes https://example.com", monday.toLocalDate()))
    }

    @Test
    fun `Gemini lee el dia desde cuando se escribio la nota`() {
        val raw = """{"type":"event","title":"Dentista","day":"el viernes","time":""}"""
        val command = noteNanoAgenda(raw, "dentista el viernes por la mañana", monday, now = at(9, 18))
        assertEquals(AgendaCommand.Event(LocalDate.of(2026, 12, 11), null, "Dentista", true), command)
    }

    @Test
    fun `un titulo inventado por Gemini se rechaza`() {
        val raw = """{"type":"event","title":"Reunión con Pedro","day":"el viernes","time":""}"""
        assertNull(noteNanoAgenda(raw, "dentista el viernes por la mañana", monday, now = monday))
    }

    @Test
    fun `lo que Gemini entiende y ya paso no se ofrece`() {
        val raw = """{"type":"event","title":"Dentista","day":"el viernes","time":""}"""
        assertNull(noteNanoAgenda(raw, "dentista el viernes por la mañana", monday, now = at(12, 9)))
    }

    @Test
    fun `Gemini sin accion o con basura no da nada`() {
        val text = "dentista el viernes por la mañana"
        assertNull(noteNanoAgenda("""{"type":"none","title":"","day":"","time":""}""", text, monday, monday))
        assertNull(noteNanoAgenda("no lo sé", text, monday, monday))
    }
}
