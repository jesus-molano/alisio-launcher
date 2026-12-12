package dev.jesusmolano.alisio.feature.home

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.begin
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.ClipTextKind
import dev.jesusmolano.alisio.core.now.DAY_SOON_MILLIS
import dev.jesusmolano.alisio.core.now.DayLater
import dev.jesusmolano.alisio.core.now.DayPhase
import dev.jesusmolano.alisio.core.now.HABIT_DAYS
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.PLACE_HABIT_DAYS
import dev.jesusmolano.alisio.core.now.WhySubject
import dev.jesusmolano.alisio.core.now.clipPreview
import dev.jesusmolano.alisio.core.scene.NightNow
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.feature.search.ClipToolChip
import dev.jesusmolano.alisio.feature.search.ImageClipTools
import dev.jesusmolano.alisio.feature.search.textClipTools
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.ChipLine
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * La ruta al evento con el coche conectado: «Dentista a las 10:30 · Abrir ruta · Calle Mayor 3».
 * Tocarla abre la ruta en el mapa (nunca sola); la X la oculta para esta repetición del evento.
 */
@Composable
internal fun RouteCard(
    event: CalendarEvent,
    clockFormat: ClockFormat,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val title = event.title.ifBlank { stringResource(R.string.glance_event_untitled) }
    NowPlate(
        icon = { VectorTileIcon(R.drawable.ic_car, size = AlisioTokens.IconSlot) },
        title = stringResource(R.string.now_route_title, title, formatShortTime(event.begin, clockFormat)),
        reason = stringResource(R.string.now_route_reason, event.location),
        onOpen = onOpen,
        onLongPress = onExplain,
        modifier = modifier,
        enabled = enabled
    ) { DismissButton(R.string.now_route_dismiss, onDismiss, enabled) }
}

/**
 * La placa de la escena Noche: «Alarma a las 7:00» con «Pon a cargar: 23 %» debajo, o solo una de las
 * dos. Tocarla abre el reloj (con alarma) o el uso de la batería; la X la oculta esta noche.
 */
@Composable
internal fun NightCard(
    night: NightNow,
    clockFormat: ClockFormat,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val alarm = night.alarmAt
    val charge = night.chargePercent
    val (title, reason) =
        when {
            alarm != null && charge != null ->
                stringResource(R.string.night_now_alarm, formatShortTime(alarm, clockFormat)) to
                    stringResource(R.string.night_now_charge_short, charge)

            alarm != null ->
                stringResource(R.string.night_now_alarm, formatShortTime(alarm, clockFormat)) to
                    stringResource(R.string.night_now_open_clock)

            else ->
                stringResource(R.string.night_now_charge) to
                    stringResource(R.string.night_now_charge_reason, charge ?: 0)
        }
    NowPlate(
        icon = {
            VectorTileIcon(
                if (alarm != null) R.drawable.ic_alarm else R.drawable.ic_battery_alert,
                size = AlisioTokens.IconSlot
            )
        },
        title = title,
        reason = reason,
        onOpen = onOpen,
        onLongPress = onExplain,
        modifier = modifier,
        enabled = enabled
    ) { DismissButton(R.string.night_now_dismiss, onDismiss, enabled) }
}

/**
 * Lo copiado, sin abrir la barra: «Ir a Gran Vía 28» abre el mapa y «Crear evento: Cena con Ana»
 * abre el editor del calendario ya relleno (el editor es quien guarda). Una frase, un texto o una
 * imagen llevan dentro de la placa una sola fila de chips de Gemini Nano ([textClipTools]) en una
 * [ChipLine]: no salta de línea, y el chip que no cabe entero se queda fuera, así la placa mide
 * siempre lo mismo. La X no la vuelve a ofrecer.
 *
 * @param onTask un chip de Nano: abre la barra con esa tarea.
 */
@Composable
internal fun ClipCard(
    offer: ClipOffer,
    clockFormat: ClockFormat,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onTask: (GeminiTask) -> Unit = {}
) {
    val (icon, title, reason) =
        when (offer) {
            is ClipOffer.Place -> Triple(
                R.drawable.ic_place,
                stringResource(R.string.now_clip_place_title, offer.address),
                stringResource(R.string.now_clip_place_reason)
            )

            is ClipOffer.Event -> Triple(
                R.drawable.ic_event,
                stringResource(R.string.now_clip_event_title, offer.event.title),
                stringResource(R.string.now_clip_event_reason, clipEventWhen(offer, clockFormat))
            )

            is ClipOffer.Text -> Triple(
                R.drawable.ic_content_copy,
                stringResource(R.string.now_clip_text_title, offer.preview),
                stringResource(R.string.now_clip_text_reason)
            )

            is ClipOffer.Image -> Triple(
                R.drawable.ic_image,
                stringResource(R.string.search_clip_image),
                stringResource(R.string.search_clip_image_sub)
            )
        }
    val tools =
        when (offer) {
            is ClipOffer.Text -> textClipTools(offer.kind == ClipTextKind.LONG, offer.fits, plate = true)
            is ClipOffer.Image -> ImageClipTools
            else -> emptyList()
        }
    NowPlate(
        icon = { VectorTileIcon(icon, size = AlisioTokens.IconSlot) },
        title = title,
        reason = reason,
        onOpen = onOpen,
        onLongPress = onExplain,
        modifier = modifier,
        enabled = enabled,
        below =
            tools.takeIf { it.isNotEmpty() }?.let {
                {
                    ChipLine(
                        Modifier
                            .fillMaxWidth()
                            // Mínimo y no fijo, como en MessageCard: con la letra grande el chip no se recorta.
                            .heightIn(min = AlisioTokens.MinTouch)
                            .padding(horizontal = AlisioTokens.ChipRowInset)
                    ) {
                        tools.forEach { tool -> ClipToolChip(tool, onTask = { if (enabled) onTask(it) }) }
                    }
                    Spacer(Modifier.height(AlisioTokens.ChipRowInset))
                }
            }
    ) { DismissButton(R.string.now_clip_dismiss, onDismiss, enabled) }
}

/** La frase copiada de muestra: la de la miniatura del Inicio y la del ejemplo del panel de Gemini. */
@Composable
internal fun sampleClipText(): ClipOffer.Text = ClipOffer.Text(
    ClipTextKind.SENTENCE,
    clipPreview(stringResource(R.string.settings_gemini_clip_tools_preview)),
    fits = true,
    key = ""
)

/** El día y la hora del evento copiado en el formato del teléfono: «sáb 19 dic · 21:00». */
@Composable
private fun clipEventWhen(offer: ClipOffer.Event, clockFormat: ClockFormat): String {
    val locale = LocalConfiguration.current.locales[0]
    val zone = ZoneId.systemDefault()
    val day = offer.event.date.format(
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
    )
    if (offer.event.time == null) return day
    val at = offer.event.begin(zone).toInstant().toEpochMilli()
    return day + stringResource(R.string.list_separator) + formatShortTime(at, clockFormat)
}

/**
 * Tu día pasada la mañana (docs/DISENO.md §6.1): por la tarde, el próximo evento de hoy con «en N
 * min» si empieza pronto; por la noche, la alarma y el primer evento de mañana. Tocarla abre el
 * calendario; la X la oculta hasta la franja siguiente.
 */
@Composable
internal fun DayLaterCard(
    later: DayLater,
    clockFormat: ClockFormat,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onExplain: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    // La hora compartida avanza cada minuto: el «en N min» no se queda parado.
    val nowMillis = rememberNow().toInstant().toEpochMilli()
    val untitled = stringResource(R.string.glance_event_untitled)
    val first = later.first
    val firstText = first?.let {
        stringResource(R.string.day_later_event, it.title.ifBlank { untitled }, formatShortTime(it.begin, clockFormat))
    }
    val separator = stringResource(R.string.list_separator)
    val (title, reason) =
        when (later.phase) {
            DayPhase.EVENING -> {
                val alarm = later.alarmAt?.let {
                    stringResource(R.string.day_later_alarm, formatShortTime(it, clockFormat))
                }
                when {
                    alarm != null && firstText != null ->
                        alarm to stringResource(R.string.day_later_first, firstText) +
                            more(later.count - 1, separator)

                    alarm != null -> alarm to stringResource(R.string.day_later_tomorrow)

                    else -> stringResource(R.string.day_later_tomorrow_event, firstText.orEmpty()) to
                        pluralStringResource(R.plurals.day_later_tomorrow_count, later.count, later.count)
                }
            }

            // Por la tarde (la mañana es la placa de siempre y no llega aquí).
            else -> {
                val minutes = first?.let { ((it.begin - nowMillis) / 60_000L).toInt() }
                val soon = minutes?.takeIf { first.begin - nowMillis in 0..DAY_SOON_MILLIS }?.let {
                    pluralStringResource(R.plurals.day_later_soon, it.coerceAtLeast(1), it.coerceAtLeast(1))
                }
                val rest = later.count - 1
                firstText.orEmpty() to listOfNotNull(
                    soon,
                    rest.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.day_later_more, it, it) }
                ).ifEmpty { listOf(stringResource(R.string.day_later_left)) }.joinToString(separator)
            }
        }
    NowPlate(
        icon = {
            VectorTileIcon(
                if (later.phase == DayPhase.EVENING &&
                    later.alarmAt != null
                ) {
                    R.drawable.ic_alarm
                } else {
                    R.drawable.ic_event
                },
                size = AlisioTokens.IconSlot
            )
        },
        title = title,
        reason = reason,
        onOpen = onOpen,
        onLongPress = onExplain,
        modifier = modifier,
        enabled = enabled
    ) {
        DismissButton(
            if (later.phase == DayPhase.EVENING) R.string.day_brief_dismiss else R.string.day_later_dismiss_tonight,
            onDismiss,
            enabled
        )
    }
}

@Composable
private fun more(count: Int, separator: String): String =
    if (count > 0) separator + pluralStringResource(R.plurals.day_later_more_tomorrow, count, count) else ""

@Composable
internal fun DismissButton(label: Int, onDismiss: () -> Unit, enabled: Boolean = true) {
    RoundIconButton(
        R.drawable.ic_close,
        stringResource(label),
        LocalHomePlate.current.secondary,
        onDismiss,
        iconSize = AlisioTokens.PlateIconSize,
        enabled = enabled
    )
}

/**
 * Por qué sale una placa de Ahora y cómo corregirlo (docs/IDEAS.md §2.6): el motivo de la regla y,
 * con «Por qué, con Gemini» y el modelo listo, la frase de Nano debajo ([why]). Ocultar hace lo mismo
 * que la X de la placa (solo esta vez); olvidar, solo en lo aprendido, deja de contar la costumbre o
 * el dispositivo; no volver a sugerirla la silencia hasta devolverla en los ajustes.
 *
 * @param title lo que dice la placa (la app, el sitio, el evento).
 * @param onForget olvidar lo aprendido; `null` en lo que no se aprende.
 * @param onSilence no volver a sugerirla; `null` en lo que no es una app (un sitio, una llamada). En
 *   lo que está en curso, no enseñar más lo en curso de esa app.
 */
@Composable
internal fun NowWhySheet(
    subject: WhySubject,
    title: String,
    why: WhyLine?,
    clockFormat: ClockFormat,
    onHide: () -> Unit,
    onForget: (() -> Unit)?,
    onDismiss: () -> Unit,
    onSilence: (() -> Unit)? = null
) {
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
        SheetTitle(title)
        // Las filas llevan su margen, como en las demás hojas: así su contenido cae en el filo.
        Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
            Note(whyReason(subject, clockFormat))
            when (why) {
                WhyLine.Asking -> GeminiWhy(stringResource(R.string.now_why_gemini_thinking), secondary = true)
                is WhyLine.Said -> GeminiWhy(why.text, secondary = false)
                WhyLine.Unsaid, null -> Unit
            }
            Spacer(Modifier.height(8.dp))
            if (onForget != null) {
                val suggestion = (subject as? WhySubject.Suggested)?.suggestion
                ItemRow(
                    title = AnnotatedString(
                        stringResource(
                            if (suggestion?.rule == NowRule.BLUETOOTH) {
                                R.string.now_forget_bluetooth
                            } else {
                                R.string.now_forget_habit
                            }
                        )
                    ),
                    leadingIcon = R.drawable.ic_restart,
                    subtitle = stringResource(R.string.now_forget_hint),
                    onClick = onForget
                )
            }
            // Lo en curso no vuelve «la próxima vez que toque», sino cuando su aviso acaba; y callarlo es
            // por app, no por sugerencia.
            val live = subject is WhySubject.Live
            // Un mensaje vuelve si llega otro más nuevo de la misma conversación (NotificationAccess.hideMessage),
            // y callarlo lleva la app a la lista de Ajustes → Gemini, no a la de Ahora.
            val message = subject as? WhySubject.Message
            ItemRow(
                title = AnnotatedString(stringResource(R.string.now_why_hide)),
                leadingIcon = R.drawable.ic_visibility_off,
                subtitle = stringResource(
                    when {
                        live -> R.string.now_why_live_hide_hint
                        message != null -> R.string.now_why_message_hide_hint
                        else -> R.string.now_why_hide_hint
                    }
                ),
                subtitleLines = 2,
                onClick = onHide
            )
            if (onSilence != null) {
                ItemRow(
                    title = AnnotatedString(
                        when {
                            live -> stringResource(R.string.now_why_live_silence)
                            message != null -> stringResource(R.string.now_why_message_silence, message.name)
                            else -> stringResource(R.string.now_why_silence)
                        }
                    ),
                    leadingIcon = R.drawable.ic_do_not_disturb,
                    subtitle = stringResource(
                        if (message != null) R.string.now_why_message_silence_hint else R.string.now_why_silence_hint
                    ),
                    subtitleLines = 2,
                    onClick = onSilence
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** La frase de Gemini bajo el motivo, con su estrella; mientras piensa, en gris. TalkBack la lee al llegar. */
@Composable
internal fun GeminiWhy(text: String, secondary: Boolean) {
    // El mismo margen que `Note`, para que la estrella caiga bajo el motivo.
    Row(
        Modifier
            .padding(start = 12.dp, end = 12.dp, top = 8.dp)
            .heightIn(min = AlisioTokens.MinTouch)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically
    ) {
        VectorTileIcon(R.drawable.ic_auto_awesome, size = 24.dp)
        Spacer(Modifier.width(AlisioTokens.IconGap))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (secondary) AlisioTokens.TextSecondary else AlisioTokens.Text
        )
    }
}

/** El motivo de la regla, con sus propios textos: lo que se ve sin Gemini. */
@Composable
private fun whyReason(subject: WhySubject, clockFormat: ClockFormat): String = when (subject) {
    is WhySubject.Suggested -> suggestionReason(subject.suggestion)

    is WhySubject.Route -> stringResource(
        R.string.now_why_route,
        subject.event.title.ifBlank { stringResource(R.string.glance_event_untitled) },
        formatShortTime(subject.event.begin, clockFormat),
        subject.event.location
    )

    is WhySubject.Clip -> stringResource(
        when (subject.offer) {
            is ClipOffer.Place -> R.string.now_why_clip_place
            is ClipOffer.Event -> R.string.now_why_clip_event
            is ClipOffer.Text -> R.string.now_why_clip_text
            is ClipOffer.Image -> R.string.now_why_clip_image
        }
    )

    is WhySubject.Day -> stringResource(
        when (subject.later?.phase) {
            DayPhase.AFTERNOON -> R.string.now_why_day_afternoon
            DayPhase.EVENING -> R.string.now_why_day_evening
            null, DayPhase.MORNING -> R.string.now_why_day_morning
        }
    )

    is WhySubject.Live -> stringResource(R.string.now_why_live, subject.name)

    is WhySubject.Message -> stringResource(R.string.now_why_message, subject.name)

    is WhySubject.Night -> stringResource(R.string.now_why_night)
}

@Composable
private fun suggestionReason(suggestion: NowSuggestion): String = when (suggestion.rule) {
    NowRule.BLUETOOTH ->
        pluralStringResource(
            R.plurals.now_why_bluetooth,
            suggestion.evidence,
            suggestion.device.orEmpty(),
            suggestion.evidence
        )

    // Recién puestos los auriculares, el motivo es la conexión y no la costumbre.
    NowRule.MUSIC ->
        suggestion.device?.let { stringResource(R.string.now_why_headphones, it) }
            ?: stringResource(R.string.now_why_music, suggestion.evidence, HABIT_DAYS)

    NowRule.PLACE -> stringResource(R.string.now_why_place, suggestion.evidence, PLACE_HABIT_DAYS)

    NowRule.HABIT -> stringResource(R.string.now_why_habit, suggestion.evidence, HABIT_DAYS)

    NowRule.NEW_VERSION -> stringResource(R.string.now_why_new_version)

    NowRule.NEARBY -> stringResource(
        if (suggestion.appKey == NearbyKind.FUEL.id) R.string.now_why_nearby_fuel else R.string.now_why_nearby_food
    )

    NowRule.CALL_BACK -> stringResource(R.string.now_why_call_back)
}
