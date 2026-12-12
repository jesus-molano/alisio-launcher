package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.rewriteFits
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.clip.copiedRecently
import dev.jesusmolano.alisio.core.clip.detectClip
import dev.jesusmolano.alisio.core.day.DAY_BRIEF_FROM_HOUR
import dev.jesusmolano.alisio.core.day.DayEvent
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.notes.noteAgenda
import dev.jesusmolano.alisio.core.scene.SceneKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Lo que puede ocupar el sitio de Ahora, de mayor a menor prioridad (docs/PLAN.md §8, N17): lo que
 * está en curso, un mensaje que contestar, la ruta al evento con el coche, la placa de la noche (la
 * alarma y la batería, solo en la escena Noche), lo copiado, Tu día y la costumbre ([suggest]). Solo
 * se ve una placa a la vez: el Inicio no se llena de tarjetas.
 */
enum class NowSlot { LIVE, REPLY, ROUTE, NIGHT, CLIP, DAY, HABIT }

/**
 * La placa que manda entre las que tienen algo que enseñar ([available]). En el coche no salen lo
 * copiado ni Tu día: al volante solo cuenta lo urgente y la ruta.
 */
fun focusSlot(available: Set<NowSlot>, scene: SceneKind? = null): NowSlot? {
    val allowed = if (scene == SceneKind.CAR) available - setOf(NowSlot.CLIP, NowSlot.DAY) else available
    return NowSlot.entries.firstOrNull { it in allowed }
}

/** Las franjas de Tu día: el resumen de la mañana, lo que queda por la tarde y lo de mañana por la noche. */
enum class DayPhase { MORNING, AFTERNOON, EVENING }

/** Desde esta hora Tu día cuenta lo que queda hoy en lugar del resumen de la mañana. */
const val AFTERNOON_FROM_HOUR = 12

/** Desde esta hora Tu día cuenta lo de mañana: el día ya está hecho. */
const val EVENING_FROM_HOUR = 20

/** La franja de [now], o `null` de madrugada (antes de las 6:00), cuando Tu día no sale. */
fun dayPhase(now: ZonedDateTime): DayPhase? = when {
    now.hour < DAY_BRIEF_FROM_HOUR -> null
    now.hour < AFTERNOON_FROM_HOUR -> DayPhase.MORNING
    now.hour < EVENING_FROM_HOUR -> DayPhase.AFTERNOON
    else -> DayPhase.EVENING
}

/** Un evento que empieza en este plazo lleva «en N min» en la placa de la tarde. */
const val DAY_SOON_MILLIS = 60 * 60_000L

/**
 * Tu día pasada la mañana, sin textos (`feature/home` lo escribe).
 *
 * @param first por la tarde, el próximo evento con hora que queda hoy; por la noche, el primero de mañana.
 * @param count cuántos eventos con hora cuenta la franja, [first] incluido.
 * @param alarmAt por la noche, la alarma del reloj de mañana; por la tarde no se nombra.
 */
data class DayLater(
    val phase: DayPhase,
    val date: LocalDate,
    val first: DayEvent?,
    val count: Int,
    val alarmAt: Long?
) {
    /** Lo que se guarda al cerrarla: no vuelve en esta franja de este día, sí en la siguiente. */
    val key: String get() = "$date:$phase"
}

/**
 * La placa de Tu día de la tarde o de la noche con lo leído al volver al Inicio, o `null` si no hay
 * nada que contar. La mañana es la placa guardada de siempre (`core/day/DayBrief.kt`).
 *
 * @param events los del calendario desde ahora hasta el final de mañana; vacía sin permiso.
 * @param alarmAt la próxima alarma del reloj, si la hay.
 */
fun dayLater(phase: DayPhase, events: List<CalendarEvent>, alarmAt: Long?, now: Long, zone: ZoneId): DayLater? {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val tomorrow = today.plusDays(1)
    val tomorrowStart = tomorrow.atStartOfDay(zone).toInstant().toEpochMilli()
    val tomorrowEnd = tomorrow.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val timed = events.filter { !it.allDay && !it.declined }.sortedBy { it.begin }
    return when (phase) {
        DayPhase.MORNING -> null

        DayPhase.AFTERNOON -> {
            val left = timed.filter { it.begin >= now && it.begin < tomorrowStart }
            val first = left.firstOrNull() ?: return null
            DayLater(phase, today, first.toDayEvent(), left.size, alarmAt = null)
        }

        DayPhase.EVENING -> {
            val next = timed.filter { it.begin in tomorrowStart until tomorrowEnd }
            // La alarma de mañana: la de esta misma noche (una siesta) no es «lo de mañana».
            val alarm = alarmAt?.takeIf { it > now && it in tomorrowStart until tomorrowEnd }
            if (next.isEmpty() && alarm == null) return null
            DayLater(phase, today, next.firstOrNull()?.toDayEvent(), next.size, alarm)
        }
    }
}

private fun CalendarEvent.toDayEvent() = DayEvent(title.trim(), begin, allDay = false)

/** La ruta se ofrece para un evento que empieza en este plazo… */
const val ROUTE_AHEAD_MILLIS = 3 * 60 * 60_000L

/** …o que empezó hace menos de esto: se llega tarde, pero aún se va. */
const val ROUTE_LATE_MILLIS = 15 * 60_000L

/**
 * El evento al que ofrecer la ruta con el coche conectado, o `null`: el primero con hora y con lugar
 * que empieza en las próximas tres horas (o hace menos de quince minutos), sin rechazar y sin
 * descartar ([dismissed], por [routeKey]). Quien llama ya ha comprobado que el coche está conectado.
 */
fun routeEvent(events: List<CalendarEvent>, now: Long, dismissed: Set<String>): CalendarEvent? = events
    .filter { event ->
        !event.allDay &&
            !event.declined &&
            event.location.isNotBlank() &&
            event.begin - now in -ROUTE_LATE_MILLIS..ROUTE_AHEAD_MILLIS &&
            routeKey(event) !in dismissed
    }
    .minByOrNull { it.begin }

/** Cada repetición de un evento por separado: descartar la ruta del lunes no quita la del martes. */
fun routeKey(event: CalendarEvent): String = "${event.id}@${event.begin}"

/** Lo copiado que Ahora ofrece sin abrir la barra. [key] identifica la copia (su hora), no su texto. */
sealed interface ClipOffer {
    val key: String

    /** Una dirección: «Ir a…» la abre en el mapa. */
    data class Place(val address: String, override val key: String) : ClipOffer

    /** Una fecha con algo que hacer: «Crear evento» abre el editor del calendario ya relleno. */
    data class Event(val event: AgendaCommand.Event, override val key: String) : ClipOffer

    /**
     * Una frase o un texto copiados, para los chips de Gemini Nano: cada uno abre la barra con su tarea.
     * Solo guarda el principio ([preview]): la barra vuelve a leer lo copiado al abrirse.
     *
     * @param fits si cabe en las tareas de arreglar (`rewriteFits`); si no, solo queda «Resumir».
     */
    data class Text(val kind: ClipTextKind, val preview: String, val fits: Boolean, override val key: String) :
        ClipOffer

    /** Una imagen copiada, conocida solo por su descripción: «Describir» y «Sacar texto» la leen en la barra. */
    data class Image(override val key: String) : ClipOffer
}

/** Qué clase de texto es [ClipOffer.Text]: una frase corta (`ClipContent.Sentence`) o un texto largo. */
enum class ClipTextKind { SENTENCE, LONG }

/** Más largo que esto no es una dirección ni una cita: es un texto para la barra. */
const val CLIP_OFFER_MAX_CHARS = 200

/** Lo copiado se ofrece durante este rato desde que el Inicio lo ve: después ya no es «lo de ahora». */
const val CLIP_OFFER_MILLIS = 30 * 60_000L

/** Lo que enseña la placa de un texto copiado: el principio, en un renglón. */
const val CLIP_PREVIEW_CHARS = 40

private val CLIP_WHITESPACE = Regex("""\s+""")

/**
 * Lo que Ahora ofrece por [text], lo copiado con la clave [key], o `null`. Una dirección se reconoce
 * con las reglas de la barra ([detectClip]); una fecha, con las de las notas ([noteAgenda]): hace
 * falta un día, una hora y un qué, y lo que ya pasó no se ofrece. Solo eventos: una alarma copiada
 * es rara y el reloj no la quiere con fecha. La dirección y la fecha ganan al texto.
 *
 * @param places si se ofrecen la dirección y la fecha («Lo copiado»).
 * @param tools si se ofrece una frase o un texto para los chips de Nano («Lo copiado en el Inicio»):
 *   solo lo que [detectClip] da por frase o texto largo, así un enlace, un teléfono o un código de un
 *   solo uso nunca salen; y solo si se copió hace poco ([copiedRecently] con [copiedAt] y [clockNow],
 *   los dos en el reloj de `ClipDescription.getTimestamp`, que es `System.currentTimeMillis`).
 * @param sensitive Android lo marca como sensible (una contraseña): nunca da nada.
 */
fun clipOffer(
    text: String,
    key: String,
    now: ZonedDateTime,
    places: Boolean = true,
    tools: Boolean = false,
    copiedAt: Long? = null,
    clockNow: Long = 0L,
    sensitive: Boolean = false
): ClipOffer? {
    val trimmed = text.trim()
    if (sensitive || trimmed.isEmpty()) return null
    if (places && trimmed.length <= CLIP_OFFER_MAX_CHARS) {
        (detectClip(trimmed) as? ClipContent.Address)?.let { return ClipOffer.Place(it.text, key) }
        (noteAgenda(trimmed, now, now) as? AgendaCommand.Event)?.let { return ClipOffer.Event(it, key) }
    }
    if (!tools || !copiedRecently(copiedAt, clockNow)) return null
    val kind =
        when (detectClip(trimmed, sentences = true)) {
            is ClipContent.Sentence -> ClipTextKind.SENTENCE
            is ClipContent.LongText -> ClipTextKind.LONG
            else -> return null
        }
    return ClipOffer.Text(kind, clipPreview(trimmed), rewriteFits(GeminiTask.FIX, trimmed), key)
}

/**
 * La oferta de una imagen copiada con la clave [key], o `null`: con «Imágenes copiadas» ([images]),
 * sin la marca de sensible y copiada hace poco, como el texto de [clipOffer].
 */
fun imageClipOffer(key: String, images: Boolean, copiedAt: Long?, clockNow: Long, sensitive: Boolean = false) =
    ClipOffer.Image(key).takeIf { images && !sensitive && copiedRecently(copiedAt, clockNow) }

/** El principio de [text] en un renglón, cortado en [CLIP_PREVIEW_CHARS] con puntos suspensivos. */
fun clipPreview(text: String): String {
    val line = text.replace(CLIP_WHITESPACE, " ").trim()
    return if (line.length <= CLIP_PREVIEW_CHARS) line else line.take(CLIP_PREVIEW_CHARS).trimEnd() + "…"
}

/**
 * Si la oferta de [offer], vista por primera vez a la hora [seenAt], sigue en pie a la hora [now]:
 * no ha pasado [CLIP_OFFER_MILLIS] y no se ha usado ni descartado ([closed], por clave).
 */
fun clipOfferShown(offer: ClipOffer?, seenAt: Long, now: Long, closed: Set<String>): Boolean =
    offer != null && offer.key !in closed && now - seenAt in 0 until CLIP_OFFER_MILLIS
