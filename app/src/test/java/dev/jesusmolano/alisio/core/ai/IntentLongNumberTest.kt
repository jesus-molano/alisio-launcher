package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.agenda.AgendaCommand.Alarm
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** Una tira de cifras que no cabe en Int (un teléfono) junto a una hora cerraba la app en el hilo principal. */
class IntentLongNumberTest {
    private val now = ZonedDateTime.of(2026, 12, 8, 10, 0, 0, 0, ZoneId.of("Europe/Madrid"))

    @Test
    fun `un teléfono largo en lo escrito no rompe la hora`() {
        val raw = """{"type":"alarm","title":"","day":"","time":"07:00"}"""
        val command = (
            parseNanoIntent(
                raw,
                "despiértame a las 7 y llama al 34600123456",
                now
            ) as? NanoIntent.Agenda
            )?.command
        assertEquals(7, (command as? Alarm)?.hour)
    }
}
