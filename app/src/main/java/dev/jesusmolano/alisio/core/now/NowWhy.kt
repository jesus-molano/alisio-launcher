package dev.jesusmolano.alisio.core.now

import dev.jesusmolano.alisio.core.ai.plainText
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.scene.NightNow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * De qué placa se explica el porqué. Cada una da sus hechos ([whyFacts]): lo único que Gemini Nano
 * puede decir al explicarla. Sin Nano, la hoja dice el motivo de la regla con sus propios textos.
 */
sealed interface WhySubject {
    /** Una sugerencia de Ahora; [name] es la app, el sitio o la persona que nombra la placa. */
    data class Suggested(val suggestion: NowSuggestion, val name: String) : WhySubject

    /** La ruta al evento con el coche conectado. */
    data class Route(val event: CalendarEvent) : WhySubject

    /** Lo copiado. */
    data class Clip(val offer: ClipOffer) : WhySubject

    /** Tu día: la placa de la mañana ([later] `null`) o la de la tarde o la noche. */
    data class Day(val later: DayLater?) : WhySubject

    /** Lo que está en curso; [name] es la app que lo publica (o «App oculta» con el candado). */
    data class Live(val name: String) : WhySubject

    /** Un mensaje sin contestar con sus respuestas; [name] es la app por la que llegó. */
    data class Message(val name: String) : WhySubject

    /** La placa de la escena Noche: la próxima alarma y la batería. */
    data class Night(val night: NightNow) : WhySubject
}

private val FactTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

// Lo que escribió el dueño va corto al prompt: el contexto de Nano es pequeño y la frase no lo copia.
private const val FACT_TEXT_CHARS = 40

/**
 * Los hechos de [subject] en inglés, uno por renglón, para [whyPrompt] y [validWhy]. Las horas van en
 * 24 h y las cifras tal como las dice la placa: lo que Nano no ve aquí no puede decirlo.
 */
fun whyFacts(subject: WhySubject, now: Long, zone: ZoneId): List<String> = when (subject) {
    is WhySubject.Suggested -> suggestionFacts(subject.suggestion, short(subject.name), now)

    is WhySubject.Route -> listOf(
        "The car is connected to the phone.",
        "Calendar event \"${short(subject.event.title)}\" starts at ${time(subject.event.begin, zone)}.",
        "The event has a place: ${short(subject.event.location)}."
    )

    is WhySubject.Clip -> when (val offer = subject.offer) {
        is ClipOffer.Place -> listOf("The owner just copied an address: ${short(offer.address)}.")

        is ClipOffer.Event -> listOf("The owner just copied text with a date: \"${short(offer.event.title)}\".")

        // Sin lo copiado: para decir por qué sale basta saber que es un texto, y así no viaja al prompt.
        is ClipOffer.Text -> listOf(
            "The owner just copied some text. Gemini on the phone can fix, translate or shorten it."
        )

        is ClipOffer.Image -> listOf(
            "The owner just copied an image. Gemini on the phone can describe it or read its text."
        )
    }

    is WhySubject.Day -> {
        val later = subject.later
        when (later?.phase) {
            null, DayPhase.MORNING -> listOf(
                "It is morning: this is the summary of today's calendar, weather and alarm."
            )

            DayPhase.AFTERNOON -> listOfNotNull(
                "It is afternoon: this shows what is left today.",
                later.first?.let { "Next event: \"${short(it.title)}\" at ${time(it.begin, zone)}." }
            )

            DayPhase.EVENING -> listOfNotNull(
                "It is evening: this shows tomorrow.",
                later.alarmAt?.let { "Alarm tomorrow at ${time(it, zone)}." },
                later.first?.let { "First event tomorrow: \"${short(it.title)}\" at ${time(it.begin, zone)}." }
            )
        }
    }

    // Sin el título ni el texto del aviso: para decir por qué sale basta la app y la regla.
    is WhySubject.Live -> listOf(
        "\"${short(subject.name)}\" shows a notification of something in progress right now.",
        "Something in progress goes before any suggestion."
    )

    // Ni quién escribe ni qué dice: el mensaje no viaja al prompt, basta la app y la regla.
    is WhySubject.Message -> listOf(
        "A message from \"${short(subject.name)}\" has not been answered yet.",
        "A message that can be answered goes before routes and suggestions."
    )

    is WhySubject.Night -> listOfNotNull(
        "It is night time on the phone's home screen.",
        subject.night.alarmAt?.let { "The next clock alarm rings at ${time(it, zone)}." },
        subject.night.chargePercent?.let { "The battery is at $it% and it is not charging." }
    )
}

private fun suggestionFacts(suggestion: NowSuggestion, name: String, now: Long): List<String> {
    val evidence = suggestion.evidence
    return when (suggestion.rule) {
        NowRule.NEW_VERSION -> {
            val hours = ((now - suggestion.since) / (60 * 60_000L)).coerceAtLeast(0)
            listOf("\"$name\" was installed or updated $hours hours ago and has not been opened since.")
        }

        NowRule.BLUETOOTH ->
            listOf(
                "The owner opened \"$name\" right after connecting \"${suggestion.device.orEmpty()}\" $evidence times."
            )

        NowRule.MUSIC ->
            suggestion.device?.let { listOf("Headphones \"$it\" were just connected; \"$name\" plays music.") }
                ?: listOf(
                    "The owner started music in \"$name\" around this time on $evidence of the last $HABIT_DAYS similar days."
                )

        NowRule.HABIT -> listOf(
            "The owner opened \"$name\" around this time on $evidence of the last $HABIT_DAYS similar days.",
            "It has not been opened today."
        )

        NowRule.PLACE ->
            listOf("The owner opened \"$name\" near this place on $evidence of the last $PLACE_HABIT_DAYS days.")

        NowRule.NEARBY -> {
            val what =
                if (suggestion.appKey == NearbyKind.FUEL.id) "The car is connected" else "It is meal time"
            listOfNotNull(
                "$what.",
                suggestion.spot?.let { "\"${short(it.name)}\" is ${it.meters} metres away." }
            )
        }

        NowRule.CALL_BACK -> {
            val minutes = ((now - suggestion.since) / 60_000L).coerceAtLeast(0)
            listOf(
                "\"$name\" called ${evidence.coerceAtLeast(1)} times without an answer.",
                "The last call was $minutes minutes ago."
            )
        }
    }
}

private fun short(text: String): String = text.replace(Regex("""\s+"""), " ").trim().take(FACT_TEXT_CHARS)

private fun time(at: Long, zone: ZoneId): String = Instant.ofEpochMilli(at).atZone(zone).format(FactTime)

// La frase cabe en dos renglones de la hoja; más larga, Nano se ha ido del encargo.
private const val WHY_MAX_CHARS = 160
private const val WHY_MAX_WORDS = 20

private val Digits = Regex("""\d+""")

/**
 * El prompt del porqué: una frase en [language], de tú, que solo usa [facts]. Se pide al mantener la
 * placa, nunca sola; lo que vuelve pasa por [validWhy] antes de enseñarse.
 */
fun whyPrompt(facts: List<String>, language: String): String = buildString {
    append("A phone's home screen suggests something to its owner. In one short sentence (max ")
    append(WHY_MAX_WORDS)
    append(" words) in the language with code '")
    append(language)
    append("', tell the owner why, speaking to them as 'you'. Use only the facts below; add nothing else. ")
    append("Write times and numbers exactly as given. No greeting, no question, no emoji, no markdown.\n")
    append("Facts:\n")
    append(facts.joinToString("\n") { "- $it" })
}

/**
 * La frase de Nano lista para la hoja, o `null` si no vale y basta el motivo de la regla: vacía, de
 * más de 160 caracteres, con una pregunta o con una cifra que no sale en [facts]. Se queda con el
 * primer renglón útil, sin viñeta ni comillas, como `validDayLine`.
 */
fun validWhy(text: String, facts: List<String>): String? {
    val line =
        plainText(text).lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }
            ?.removePrefix("• ")?.trim()?.trim('"', '«', '»', '“', '”')?.trim()
    if (line.isNullOrEmpty() || line.length > WHY_MAX_CHARS || '?' in line || '¿' in line) return null
    val known = Digits.findAll(facts.joinToString("\n")).map { numberKey(it.value) }.toSet()
    if (Digits.findAll(line).any { numberKey(it.value) !in known }) return null
    return line
}

private fun numberKey(digits: String): String = digits.trimStart('0').ifEmpty { "0" }
