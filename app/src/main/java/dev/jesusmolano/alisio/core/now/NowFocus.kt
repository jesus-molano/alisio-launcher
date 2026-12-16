package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.clip.ClipContent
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

const val MAX_NOW_CARDS = 3

/**
 * Las placas que mandan entre las que tienen algo que enseñar ([available]), hasta [limit] tarjetas.
 * En el coche no salen lo copiado ni Tu día: al volante solo cuenta lo urgente y la ruta.
 */
fun focusSlots(available: Set<NowSlot>, scene: SceneKind? = null, limit: Int = MAX_NOW_CARDS): List<NowSlot> {
    val allowed = if (scene == SceneKind.CAR) available - setOf(NowSlot.CLIP, NowSlot.DAY) else available
    return NowSlot.entries.filter { it in allowed }.take(limit)
}

/** La placa prioritaria entre [available], equivalente a `focusSlots(..., limit = 1).firstOrNull()`. */
fun focusSlot(available: Set<NowSlot>, scene: SceneKind? = null): NowSlot? =
    focusSlots(available, scene, limit = 1).firstOrNull()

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

    /** Un importe copiado (p. ej. «14,50 €»): abre la app de gastos para anotarlo rápido. */
    data class Amount(val display: String, override val key: String) : ClipOffer
}

/** Más largo que esto no es una dirección ni una cita: es un texto para la barra. */
const val CLIP_OFFER_MAX_CHARS = 200

private const val AMOUNT_MAX_CHARS = 60

private val CURRENCY_BEFORE =
    Regex(
        """(?<!\p{L})([€$£]|EUR|USD|GBP)\s*(\d{1,6}(?:[.,\s]\d{3})*(?:[.,]\d{1,2})?)(?![\d.,\p{L}])""",
        RegexOption.IGNORE_CASE
    )
private val CURRENCY_AFTER =
    Regex(
        """(?<![\d.,\p{L}])(\d{1,6}(?:[.,\s]\d{3})*(?:[.,]\d{1,2})?)\s*([€$£]|EUR|USD|GBP)(?!\p{L})""",
        RegexOption.IGNORE_CASE
    )
private val HAS_URL_OR_EMAIL = Regex("""https?://|@|\bwww\.|\S+/\S+""", RegexOption.IGNORE_CASE)

/**
 * Extrae un importe claro con divisa (p. ej. `14,50 €`, `$12.00`, `45 EUR`) de un texto corto del
 * portapapeles; descarta URLs, correos o textos largos para evitar falsos positivos.
 */
fun detectAmount(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || trimmed.length > AMOUNT_MAX_CHARS || HAS_URL_OR_EMAIL.containsMatchIn(trimmed)) {
        return null
    }
    CURRENCY_AFTER.find(trimmed)?.let { after ->
        val (digits, symbolOrCode) = after.destructured
        val code = if (symbolOrCode.length > 1) symbolOrCode.uppercase() else symbolOrCode
        return "$digits $code"
    }
    CURRENCY_BEFORE.find(trimmed)?.let { before ->
        val (symbolOrCode, digits) = before.destructured
        val code = if (symbolOrCode.length > 1) symbolOrCode.uppercase() else symbolOrCode
        return if (code.length > 1) "$code $digits" else "$code$digits"
    }
    return null
}

/** Lo copiado se ofrece durante 5 minutos desde que el Inicio lo ve: después ya no es «lo de ahora». */
const val CLIP_OFFER_MILLIS = 5 * 60_000L

/**
 * Lo que Ahora ofrece por [text], lo copiado con la clave [key], o `null`. Una dirección se reconoce
 * con las reglas de la barra ([detectClip]); una fecha, con las de las notas ([noteAgenda]): hace
 * falta un día, una hora y un qué, y lo que ya pasó no se ofrece. Solo eventos: una alarma copiada
 * es rara y el reloj no la quiere con fecha. Un importe con divisa ofrece anotarlo en la app de gastos.
 *
 * @param places si se ofrecen la dirección, la fecha y el importe («Lo copiado»).
 * @param sensitive Android lo marca como sensible (una contraseña): nunca da nada.
 */
fun clipOffer(
    text: String,
    key: String,
    now: ZonedDateTime,
    places: Boolean = true,
    sensitive: Boolean = false
): ClipOffer? {
    val trimmed = text.trim()
    if (!places || sensitive || trimmed.isEmpty() || trimmed.length > CLIP_OFFER_MAX_CHARS) return null
    (detectClip(trimmed) as? ClipContent.Address)?.let { return ClipOffer.Place(it.text, key) }
    (noteAgenda(trimmed, now, now) as? AgendaCommand.Event)?.let { return ClipOffer.Event(it, key) }
    detectAmount(trimmed)?.let { return ClipOffer.Amount(it, key) }
    return null
}

/**
 * Si la oferta de [offer], vista por primera vez a la hora [seenAt], sigue en pie a la hora [now]:
 * no ha pasado [CLIP_OFFER_MILLIS] y no se ha usado ni descartado ([closed], por clave).
 */
fun clipOfferShown(offer: ClipOffer?, seenAt: Long, now: Long, closed: Set<String>): Boolean =
    offer != null && offer.key !in closed && now - seenAt in 0 until CLIP_OFFER_MILLIS
