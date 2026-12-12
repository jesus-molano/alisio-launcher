package dev.jesusmolano.alisio.core.notes

import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.agenda.agendaWords
import dev.jesusmolano.alisio.core.agenda.findDay
import dev.jesusmolano.alisio.core.agenda.findTimeOfDay
import dev.jesusmolano.alisio.core.agenda.isPast
import dev.jesusmolano.alisio.core.agenda.parseAgenda
import dev.jesusmolano.alisio.core.agenda.ringsOn
import dev.jesusmolano.alisio.core.agenda.startsWith
import dev.jesusmolano.alisio.core.ai.NanoIntent
import dev.jesusmolano.alisio.core.ai.parseNanoIntent
import java.time.LocalDate
import java.time.ZonedDateTime

// Palabras que suelen ir con una fecha o una hora que el lector local no saca: «por la mañana»,
// «la semana que viene», «el finde». Ya normalizadas (sin tildes, en minúsculas).
private val TIME_WORDS =
    setOf(
        "manana", "tarde", "noche", "madrugada", "mediodia", "semana", "finde", "morning", "afternoon",
        "evening", "tonight", "noon", "week", "weekend"
    )

// Plazos que no llevan día propio delante: «pagar antes del 20», «before the 5th».
private val DEADLINE_PHRASES = listOf(listOf("antes", "del"), listOf("antes", "de"), listOf("before", "the"))

/**
 * El evento o la alarma que se puede sacar de una nota del Inicio, o `null` si no lleva ninguno.
 * La fecha se lee desde [createdAt]: «dentista viernes 10» escrita el lunes es ese viernes, aunque
 * se mire el miércoles. Lo que ya pasó a [now] no se ofrece. Una nota con enlace no da nada, porque
 * su toque ya abre el enlace y el icono competiría con él.
 */
fun noteAgenda(text: String, createdAt: ZonedDateTime, now: ZonedDateTime): AgendaCommand? {
    if (noteLink(text) != null) return null
    return parseAgenda(text, createdAt)?.let { upcoming(it, createdAt, now) }
}

/**
 * Si una nota que [noteAgenda] no entiende parece llevar una fecha o una hora, y por eso merece
 * «Entender con Gemini». Basta un día o una hora marcada en alguna parte ([findDay], [findTimeOfDay])
 * o una palabra de franja o de plazo («por la mañana», «antes del 20»). Es barato y no gasta Nano:
 * solo decide si sale el icono. [today] es el día en que se escribió la nota.
 */
fun mightBeAgenda(text: String, today: LocalDate): Boolean {
    if (noteLink(text) != null) return false
    val words = agendaWords(text)
    // Hace falta algo más que la fecha: sin un qué no hay título para el evento.
    if (words.size < 2) return false
    return findDay(words, today) != null ||
        findTimeOfDay(words)?.time?.strong == true ||
        words.any { it in TIME_WORDS } ||
        words.indices.any { at -> DEADLINE_PHRASES.any { words.startsWith(it, at) } }
}

/**
 * Si una nota pide la estrella «Entender con Gemini»: el lector local no saca nada de ella, ni
 * siquiera algo ya pasado, y aun así parece llevar fecha ([mightBeAgenda]). Una cita que el lector
 * entiende pero que ya pasó no la lleva: Nano daría lo mismo y [noteNanoAgenda] lo volvería a quitar.
 */
fun needsGemini(text: String, createdAt: ZonedDateTime): Boolean =
    parseAgenda(text, createdAt) == null && mightBeAgenda(text, createdAt.toLocalDate())

/**
 * Lee la respuesta de Nano a `intentPrompt(text)` para una nota escrita en [createdAt]: la comprueba
 * contra la nota con [parseNanoIntent], que calcula el día desde que se escribió (Nano solo copia las
 * palabras del día), y quita lo que ya pasó a [now] con la misma regla que [noteAgenda]. `null` si
 * Nano no ve nada, si inventa o si llega tarde.
 */
fun noteNanoAgenda(raw: String, text: String, createdAt: ZonedDateTime, now: ZonedDateTime): AgendaCommand? {
    if (noteLink(text) != null) return null
    val intent = parseNanoIntent(raw, text, createdAt) as? NanoIntent.Agenda ?: return null
    return upcoming(intent.command, createdAt, now)
}

/** [command] si aún no ha pasado a [now]; la alarma sin día era para la próxima vez tras [createdAt]. */
private fun upcoming(command: AgendaCommand, createdAt: ZonedDateTime, now: ZonedDateTime): AgendaCommand? =
    when (command) {
        is AgendaCommand.Event -> command.takeUnless { it.isPast(now) }

        is AgendaCommand.Alarm -> {
            // Una alarma sin día era para la próxima vez que llegaba esa hora al escribirla. Si esa
            // hora ya pasó, el reloj la pondría otro día que la nota no pide.
            val day = command.date ?: command.ringsOn(createdAt)
            val rings = day.atTime(command.hour, command.minute).atZone(now.zone)
            command.takeIf { rings.isAfter(now) }
        }
    }
