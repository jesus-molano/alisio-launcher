package dev.jesusmolano.alisio.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.day.DayBriefParts
import dev.jesusmolano.alisio.core.day.DayEvent
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import java.time.Instant
import java.time.ZoneId

// La frase cabe en tres renglones: más ya compite con Ahora y el reproductor.
private const val DAY_BRIEF_MAX_LINES = 3

/**
 * La placa de Tu día (docs/DISENO.md §6.1): ocupa el sitio de Ahora (focusSlot) y es su misma placa
 * con un texto de varios renglones ([NowTextPlate]). Tocarla abre el calendario, como la fecha; el
 * aspa la oculta hasta mañana. TalkBack lee «Tu día: …».
 *
 * @param enabled apagado (mientras espera invisible a la lectura de la vuelta) no atiende toques.
 * @param line la frase de Gemini Nano ya validada, en lugar de la plantilla; `null` sin ella.
 * @param onLongPress mantenerla explica por qué sale, como la placa de Ahora; `null` sin hoja.
 */
@Composable
internal fun DayBriefCard(
    parts: DayBriefParts,
    clockFormat: ClockFormat,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    line: String? = null,
    onLongPress: (() -> Unit)? = null
) {
    val text = line ?: dayBriefText(parts, clockFormat)
    NowTextPlate(
        icon = {
            VectorTileIcon(parts.weather?.kind?.icon(day = true) ?: R.drawable.ic_event, size = AlisioTokens.IconSlot)
        },
        text = text,
        spoken = stringResource(R.string.day_brief_spoken, text),
        maxLines = DAY_BRIEF_MAX_LINES,
        onOpen = onOpen,
        modifier = modifier,
        onClickLabel = stringResource(R.string.home_open_calendar),
        onLongPress = onLongPress,
        enabled = enabled
    ) {
        RoundIconButton(
            R.drawable.ic_close,
            stringResource(R.string.day_brief_dismiss),
            LocalHomePlate.current.secondary,
            onDismiss,
            iconSize = 20.dp,
            enabled = enabled
        )
    }
}

/**
 * La plantilla de Tu día: «3 eventos; el primero, Dentista a las 10:00 · Lluvia, 8–14° · Alarma
 * mañana 7:00». Cada parte sale solo si hay algo que decir ([DayBriefParts]).
 */
@Composable
internal fun dayBriefText(parts: DayBriefParts, clockFormat: ClockFormat): String {
    val locale = LocalConfiguration.current.locales[0]
    val untitled = stringResource(R.string.glance_event_untitled)
    fun DayEvent.name() = title.ifBlank { untitled }
    val segments = buildList {
        parts.first?.let { first ->
            val time = formatShortTime(first.begin, clockFormat)
            add(
                if (parts.timedCount > 1) {
                    pluralStringResource(
                        R.plurals.day_brief_events,
                        parts.timedCount,
                        parts.timedCount,
                        first.name(),
                        time
                    )
                } else {
                    stringResource(R.string.day_brief_one, first.name(), time)
                }
            )
        }
        parts.allDay?.let { add(stringResource(R.string.day_brief_all_day, it.ifBlank { untitled })) }
        if (parts.emptyCalendar) add(stringResource(R.string.day_brief_empty_day))
        parts.weather?.let {
            add(stringResource(R.string.day_brief_weather, stringResource(it.kind.label()), it.min, it.max))
        }
        parts.alarmAt?.let { at ->
            val time = formatShortTime(at, clockFormat)
            val zone = ZoneId.systemDefault()
            val tomorrow = Instant.ofEpochMilli(at).atZone(zone).toLocalDate() !=
                Instant.now().atZone(zone).toLocalDate()
            add(stringResource(if (tomorrow) R.string.day_brief_alarm_tomorrow else R.string.day_brief_alarm, time))
        }
    }
    // Las etiquetas del tiempo van en minúscula («lluvia») para ir dentro de una frase: aquí abren parte.
    return segments.joinToString(stringResource(R.string.list_separator)) { segment ->
        segment.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
    }
}
