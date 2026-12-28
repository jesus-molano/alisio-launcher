package dev.jesusmolano.alisio.feature.home

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.glance.BatteryShow
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.glance.LOW_BATTERY_PERCENT
import dev.jesusmolano.alisio.core.glance.SunEventKind
import dev.jesusmolano.alisio.core.glance.WeatherKind
import dev.jesusmolano.alisio.core.glance.alarmToShow
import dev.jesusmolano.alisio.core.glance.capGlancePieces
import dev.jesusmolano.alisio.core.glance.glanceLinesThatFit
import dev.jesusmolano.alisio.core.glance.nextEvent
import dev.jesusmolano.alisio.core.glance.nextSunEvent
import dev.jesusmolano.alisio.core.glance.screenTimeToShow
import dev.jesusmolano.alisio.core.glance.showBattery
import dev.jesusmolano.alisio.data.glance.Coordinates
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.glance.NextAlarm
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.appmenu.usageText
import dev.jesusmolano.alisio.feature.search.searchWeb
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalWallpaperInk
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.ZoneId
import kotlin.math.roundToInt

private const val TAG = "Glance"

// Las piezas caben en dos renglones como mucho: un tercero ya compite con la hora.
internal const val GLANCE_MAX_LINES = 2

// Lo que separa una pieza de la siguiente, repartido a sus dos lados: así el toque de cada una
// llega hasta la mitad del hueco y la primera cae donde empieza la fecha.
internal val PieceStart = 6.dp
internal val PieceEnd = 10.dp

// Valores de muestra para la miniatura de los ajustes: enseñan la pieza aunque hoy no diga nada.
private const val SAMPLE_ALARM_HOURS = 8
private const val SAMPLE_EVENT_HOURS = 3
private const val SAMPLE_SUN_HOURS = 2
private const val SAMPLE_BATTERY = 78
private const val SAMPLE_LOW_BATTERY = 22
private const val SAMPLE_TEMPERATURE = 18
private const val SAMPLE_SCREEN_MILLIS = 85 * 60_000L
private const val HOUR_MILLIS = 3_600_000L

/**
 * Una pieza de la línea lista para pintar: su dibujo, lo que se lee, lo que oye TalkBack y su toque.
 *
 * @param item la pieza elegida en los ajustes; `null` en la del motivo de una escena, que no se elige.
 * @param detail lo que sigue a [text] y no se puede cortar (la hora de un evento): [text] se acorta
 *   antes que él.
 */
internal class GlancePiece(
    val item: GlanceItem?,
    @param:DrawableRes val icon: Int,
    val text: String,
    val spoken: String,
    val action: String,
    val detail: String? = null,
    val onClick: () -> Unit
) {
    /** Todo lo que se lee, de una vez: para los secundarios de los ajustes. */
    val fullText: String get() = text + detail.orEmpty()
}

/**
 * La pieza «Música» con lo que necesita del Inicio: el nombre de la app de música por defecto y qué
 * hacer al tocarla (reanudarla sin abrirla, `HomeViewModel.playMusic`).
 */
internal class MusicGlance(val appLabel: String, val onPlay: () -> Unit)

/**
 * Las piezas que tienen algo que decir ahora, en el orden de [Prefs.glance]. Cada una se oculta sola
 * cuando no tiene nada (sin alarma en 12 h, sin permiso, sin datos guardados).
 *
 * @param now la hora de este minuto: decide qué alarma, evento y sol cuentan.
 * @param sample para la miniatura de los ajustes: una pieza encendida sin nada que decir se enseña
 *   con un valor de muestra, para ver dónde y cómo queda.
 * @param music la app de música, solo cuando no suena nada; `null` deja la pieza fuera.
 * @param opener abre la app elegida para la alarma, el evento y el tiempo; en las miniaturas, ninguna.
 */
@Composable
internal fun glancePieces(
    prefs: Prefs,
    data: GlanceData,
    now: Long,
    sample: Boolean = false,
    music: MusicGlance? = null,
    opener: HomeAppOpener = HomeAppOpener.None
): List<GlancePiece> {
    val context = LocalContext.current
    val pieces =
        prefs.glance.mapNotNull { item ->
            when (item) {
                GlanceItem.ALARM -> alarmPiece(prefs, data.alarm, now, sample, context, opener)
                GlanceItem.EVENT -> eventPiece(prefs, data.events, now, sample, context, opener)
                GlanceItem.WEATHER -> weatherPiece(prefs, data, sample, context, opener)
                GlanceItem.BATTERY -> batteryPiece(prefs, data, sample, context)
                GlanceItem.SUN -> sunPiece(prefs, data, now, sample, context, opener)
                GlanceItem.SCREEN_TIME -> screenPiece(data, sample, context)
                GlanceItem.MUSIC -> musicPiece(music, sample)
            }
        }
    return if (sample) pieces else capGlancePieces(pieces)
}

/**
 * La pieza «Música»: la nota y el nombre de la app. Sale solo sin nada sonando; mientras suena, el
 * reproductor ya está a la vista y la pieza estorbaría.
 */
@Composable
private fun musicPiece(music: MusicGlance?, sample: Boolean): GlancePiece? {
    val label = music?.appLabel ?: stringResource(R.string.glance_music_sample).takeIf { sample } ?: return null
    return GlancePiece(
        item = GlanceItem.MUSIC,
        icon = R.drawable.ic_music_note,
        text = label,
        spoken = stringResource(R.string.glance_music_spoken, label),
        action = stringResource(R.string.glance_music_action, label)
    ) { music?.onPlay?.invoke() }
}

@Composable
private fun alarmPiece(
    prefs: Prefs,
    alarm: NextAlarm?,
    now: Long,
    sample: Boolean,
    context: Context,
    opener: HomeAppOpener
): GlancePiece? {
    val at = alarmToShow(alarm?.at, now) ?: (now + SAMPLE_ALARM_HOURS * HOUR_MILLIS).takeIf { sample } ?: return null
    val time = formatShortTime(at, prefs.clockFormat)
    return GlancePiece(
        item = GlanceItem.ALARM,
        icon = R.drawable.ic_alarm,
        text = time,
        spoken = stringResource(R.string.glance_alarm_spoken, time),
        action = stringResource(R.string.glance_alarm_action)
    ) { context.openAlarm(alarm, opener, prefs.clockApp) }
}

@Composable
private fun eventPiece(
    prefs: Prefs,
    events: List<CalendarEvent>,
    now: Long,
    sample: Boolean,
    context: Context,
    opener: HomeAppOpener
): GlancePiece? {
    val event =
        nextEvent(events, now)
            ?: CalendarEvent(
                id = -1,
                title = stringResource(R.string.glance_sample_event),
                begin = now + SAMPLE_EVENT_HOURS * HOUR_MILLIS,
                end = now + (SAMPLE_EVENT_HOURS + 1) * HOUR_MILLIS,
                allDay = false,
                declined = false
            ).takeIf { sample }
            ?: return null
    val title = event.title.ifBlank { stringResource(R.string.glance_event_untitled) }
    val time = formatShortTime(event.begin, prefs.clockFormat)
    return GlancePiece(
        item = GlanceItem.EVENT,
        icon = R.drawable.ic_event,
        text = title,
        spoken = stringResource(R.string.glance_event_spoken, title, time),
        action = stringResource(R.string.glance_event_action),
        detail = stringResource(R.string.glance_event_time, time)
    ) { context.openEvent(event, opener, prefs.calendarApp) }
}

@Composable
private fun weatherPiece(
    prefs: Prefs,
    data: GlanceData,
    sample: Boolean,
    context: Context,
    opener: HomeAppOpener
): GlancePiece? {
    val reading = data.weather
    if (reading == null && !sample) return null
    val temperature = reading?.temperature?.roundToInt() ?: SAMPLE_TEMPERATURE
    val kind = reading?.kind ?: WeatherKind.PARTLY_CLOUDY
    val day = reading?.day ?: true
    val condition = stringResource(kind.label())
    val range =
        if (reading?.max != null && reading.min != null) {
            stringResource(R.string.glance_weather_range, reading.max.roundToInt(), reading.min.roundToInt())
        } else {
            ""
        }
    val query = stringResource(R.string.glance_weather_query, prefs.weatherPlace?.name.orEmpty()).trim()
    return GlancePiece(
        item = GlanceItem.WEATHER,
        icon = kind.icon(day),
        text = stringResource(R.string.glance_temperature, temperature),
        spoken = stringResource(R.string.glance_weather_spoken, temperature, condition, range).trim(),
        action = stringResource(R.string.glance_weather_action)
    ) { context.openWeather(prefs, opener, query) }
}

@Composable
private fun batteryPiece(prefs: Prefs, data: GlanceData, sample: Boolean, context: Context): GlancePiece? {
    val battery = data.battery
    val percent: Int
    val charging: Boolean
    when {
        // La muestra enseña lo que cada umbral hace ver: poca batería con su alerta, el rayo al cargar
        // o el valor de verdad. Si no, las tres teselas de «Cuándo» se verían iguales.
        sample && prefs.batteryShow == BatteryShow.LOW -> {
            percent = SAMPLE_LOW_BATTERY
            charging = false
        }

        sample && prefs.batteryShow == BatteryShow.CHARGING -> {
            percent = battery?.percent ?: SAMPLE_BATTERY
            charging = true
        }

        battery != null && (sample || showBattery(battery.percent, battery.charging, prefs.batteryShow)) -> {
            percent = battery.percent
            charging = battery.charging
        }

        sample -> {
            percent = SAMPLE_BATTERY
            charging = false
        }

        else -> return null
    }
    val text = stringResource(R.string.glance_battery, percent)
    return GlancePiece(
        item = GlanceItem.BATTERY,
        icon =
            when {
                charging -> R.drawable.ic_battery_charging
                percent < LOW_BATTERY_PERCENT -> R.drawable.ic_battery_alert
                else -> R.drawable.ic_battery
            },
        text = text,
        spoken =
            stringResource(
                if (charging) R.string.glance_battery_charging_spoken else R.string.glance_battery_spoken,
                text
            ),
        action = stringResource(R.string.glance_battery_action)
    ) { context.openBatteryUsage() }
}

@Composable
private fun sunPiece(
    prefs: Prefs,
    data: GlanceData,
    now: Long,
    sample: Boolean,
    context: Context,
    opener: HomeAppOpener
): GlancePiece? {
    val place = prefs.weatherPlace?.let { Coordinates(it.latitude, it.longitude) } ?: data.location
    val event =
        remember(place, now) { place?.let { nextSunEvent(now, it.latitude, it.longitude, ZoneId.systemDefault()) } }
    val kind = event?.kind ?: SunEventKind.SUNSET.takeIf { sample } ?: return null
    val at = event?.at ?: (now + SAMPLE_SUN_HOURS * HOUR_MILLIS)
    val time = formatShortTime(at, prefs.clockFormat)
    val spoken = stringResource(
        if (kind == SunEventKind.SUNSET) R.string.glance_sunset else R.string.glance_sunrise,
        time
    )
    val query = stringResource(R.string.glance_weather_query, prefs.weatherPlace?.name.orEmpty()).trim()
    // La palabra («Puesta», «Salida») se queda: el dibujo es el mismo para las dos y sin ella la
    // hora se confunde con la de la alarma.
    return GlancePiece(
        item = GlanceItem.SUN,
        icon = R.drawable.ic_twilight,
        text = spoken,
        spoken = spoken,
        action = stringResource(R.string.glance_weather_action)
    ) { context.openWeather(prefs, opener, query) }
}

@Composable
private fun screenPiece(data: GlanceData, sample: Boolean, context: Context): GlancePiece? {
    val millis = screenTimeToShow(data.screenMillis) ?: SAMPLE_SCREEN_MILLIS.takeIf { sample } ?: return null
    val text = usageText(millis)
    return GlancePiece(
        item = GlanceItem.SCREEN_TIME,
        icon = R.drawable.ic_smartphone,
        text = text,
        spoken = stringResource(R.string.glance_screen_spoken, text),
        action = stringResource(R.string.glance_screen_action)
    ) { context.openScreenTime() }
}

/**
 * La línea de piezas bajo la fecha: un dibujo pequeño y el dato justo, sin caja (docs/DISENO.md
 * §6.1). Más pequeña que la fecha para que se lea como un renglón de datos y no como un listado. Pasa
 * al renglón siguiente si no cabe, hasta [maxLines]; lo que no cabe se queda fuera, nunca se encoge.
 *
 * @param interactive en la miniatura de los ajustes es un dibujo: ni toques ni nada que leer.
 * @param centered con la seña centrada (`Prefs.clockAlign`) cada renglón va centrado.
 * @param highlight la pieza que lleva el halo de acento: la de la opción recién tocada en la miniatura.
 * @param animate las piezas se deslizan a su sitio nuevo al cambiar el orden o al entrar otra.
 * @param oneEach una pieza por renglón mientras quepan todas (al lado de la hora, donde el ancho es poco).
 */
@Composable
internal fun GlanceLine(
    pieces: List<GlancePiece>,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    centered: Boolean = false,
    highlight: GlanceItem? = null,
    animate: Boolean = false,
    maxLines: Int = GLANCE_MAX_LINES,
    oneEach: Boolean = false
) {
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium).onWallpaper()
    val noRipple = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    // Con un tope de alto (en el Inicio, el sitio que dejan la hora y la fecha sobre el pie) salen los
    // renglones que caben: FlowRow no recorta y un segundo renglón sin sitio pisaría las placas. Cada
    // renglón mide InfoRow o, con la letra grande, su interlineado.
    BoxWithConstraints(modifier) {
        val line = if (style.lineHeight.isSp) with(density) { style.lineHeight.toDp() } else 0.dp
        val row = maxOf(AlisioTokens.InfoRow, line, AlisioTokens.GlancePieceIconSize)
        val lines =
            if (constraints.hasBoundedHeight) {
                glanceLinesThatFit(maxHeight.value, row.value, maxLines)
            } else {
                maxLines
            }
        if (lines > 0) {
            val inRow = if (oneEach && pieces.size <= lines) 1 else Int.MAX_VALUE
            LookaheadScope {
                GlanceRows(
                    pieces,
                    lines,
                    inRow,
                    style,
                    noRipple,
                    interactive,
                    centered,
                    highlight,
                    this.takeIf { animate }
                )
            }
        }
    }
}

/**
 * @param moves con valor, cada pieza se desliza de su sitio viejo al nuevo (`animateBounds`), como
 *   haría `animateItem` en una lista perezosa.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class)
@Composable
private fun GlanceRows(
    pieces: List<GlancePiece>,
    lines: Int,
    inRow: Int,
    style: TextStyle,
    noRipple: MutableInteractionSource,
    interactive: Boolean,
    centered: Boolean,
    highlight: GlanceItem?,
    moves: LookaheadScope?
) {
    // Cada pieza lleva su media separación delante: la línea se adelanta eso para que la tinta de la
    // primera caiga en el filo, como la de la hora (ThreadClock). Centrada, cada pieza lleva más aire
    // detrás que delante: la línea se mueve la mitad de la diferencia para que la tinta quede en medio.
    FlowRow(
        Modifier.offset(x = if (centered) (PieceEnd - PieceStart) / 2 else -PieceStart),
        horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
        maxItemsInEachRow = inRow,
        maxLines = lines
    ) {
        // La clave sigue a cada pieza al cambiar de puesto: sin ella se animaría el sitio, no la pieza.
        pieces.forEach { piece ->
            key(piece.item ?: piece.icon) { GlancePieceRow(piece, style, noRipple, interactive, highlight, moves) }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GlancePieceRow(
    piece: GlancePiece,
    style: TextStyle,
    noRipple: MutableInteractionSource,
    interactive: Boolean,
    highlight: GlanceItem?,
    moves: LookaheadScope?
) {
    Row(
        Modifier
            .then(if (moves != null) Modifier.animateBounds(moves) else Modifier)
            .selectedTile(highlight != null && piece.item == highlight, AlisioTokens.PillShape)
            .then(
                if (interactive) {
                    Modifier
                        .clickable(
                            interactionSource = noRipple,
                            indication = null,
                            onClickLabel = piece.action,
                            role = Role.Button,
                            onClick = piece.onClick
                        )
                        // TalkBack lee la frase entera («Alarma a las 7:30»), no el dibujo y la cifra.
                        .clearAndSetSemantics { contentDescription = piece.spoken }
                } else {
                    Modifier.clearAndSetSemantics {}
                }
            )
            // Renglón junto, por debajo del toque mínimo a elección del dueño (AlisioTokens.InfoRow).
            .heightIn(min = AlisioTokens.InfoRow)
            .padding(start = PieceStart, end = PieceEnd),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(piece.icon),
            contentDescription = null,
            tint = LocalWallpaperInk.current.text,
            modifier = Modifier.size(AlisioTokens.GlancePieceIconSize)
        )
        Spacer(Modifier.width(AlisioTokens.TightGap))
        Text(
            text = piece.text,
            style = style,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = if (piece.detail !=
                null
            ) {
                Modifier.weight(1f, fill = false).widthIn(max = AlisioTokens.GlanceEventTitleMax)
            } else {
                Modifier
            }
        )
        // La hora del evento va aparte para que nunca se corte: lo que se acorta es el título.
        piece.detail?.let { Text(text = it, style = style, maxLines = 1) }
    }
}

/** El nombre de cada estado del cielo, para TalkBack y para la tesela de los ajustes. */
internal fun WeatherKind.label(): Int = when (this) {
    WeatherKind.CLEAR -> R.string.weather_clear
    WeatherKind.PARTLY_CLOUDY -> R.string.weather_partly
    WeatherKind.CLOUDY -> R.string.weather_cloudy
    WeatherKind.FOG -> R.string.weather_fog
    WeatherKind.DRIZZLE -> R.string.weather_drizzle
    WeatherKind.RAIN -> R.string.weather_rain
    WeatherKind.SNOW -> R.string.weather_snow
    WeatherKind.STORM -> R.string.weather_storm
}

@DrawableRes
internal fun WeatherKind.icon(day: Boolean): Int = when (this) {
    WeatherKind.CLEAR -> if (day) R.drawable.ic_weather_clear else R.drawable.ic_weather_clear_night
    WeatherKind.PARTLY_CLOUDY -> R.drawable.ic_weather_partly
    WeatherKind.CLOUDY -> R.drawable.ic_weather_cloudy
    WeatherKind.FOG -> R.drawable.ic_weather_fog
    WeatherKind.DRIZZLE -> R.drawable.ic_weather_drizzle
    WeatherKind.RAIN -> R.drawable.ic_weather_rain
    WeatherKind.SNOW -> R.drawable.ic_weather_snow
    WeatherKind.STORM -> R.drawable.ic_weather_storm
}

/**
 * Abre la pantalla del reloj que enseña la alarma. Desde Android 14 quien manda un `PendingIntent`
 * tiene que ceder su permiso de abrir actividades: Alisio está a la vista y lo cede. Si el reloj no
 * lo acepta, se abre la app de reloj sin más: la elegida en los ajustes ([clockApp]) o la del sistema.
 */
internal fun Context.openAlarm(alarm: NextAlarm?, opener: HomeAppOpener, clockApp: String?) {
    val show = alarm?.show
    if (show != null) {
        try {
            show.send(this, 0, null, null, null, null, pendingIntentOptions())
            return
        } catch (e: PendingIntent.CanceledException) {
            Log.w(TAG, "La pantalla de la alarma ya no existe", e)
        }
    }
    openClockApp(opener, clockApp)
}

@Suppress("DEPRECATION")
internal fun pendingIntentOptions() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
    // `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` pasa a obsoleto en API 36 en favor de un modo que no
    // existe antes: este vale en todas las versiones a partir de la 34.
    ActivityOptions.makeBasic()
        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        .toBundle()
} else {
    null
}

private const val EVENT_MIME = "vnd.android.cursor.item/event"

/**
 * Abre o edita un evento en el calendario en su repetición de hoy. Prueba primero la app elegida en
 * los ajustes ([calendarApp]) y luego la del sistema; si ninguna atiende el evento suelto (o es de
 * muestra), abre el calendario.
 */
internal fun Context.openEvent(
    event: CalendarEvent,
    opener: HomeAppOpener,
    calendarApp: String?,
    edit: Boolean = false
): Boolean {
    if (event.id >= 0) {
        val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id)
        val actions = if (edit) listOf(Intent.ACTION_EDIT, Intent.ACTION_VIEW) else listOf(Intent.ACTION_VIEW)
        val packages = buildList<String?> {
            if (!calendarApp.isNullOrBlank()) add(calendarApp)
            add(null)
        }
        for (action in actions) {
            for (pkg in packages) {
                // El MIME explícito evita el selector genérico de Android y hace que Google Calendar responda.
                val intent =
                    Intent(action)
                        .setDataAndType(uri, EVENT_MIME)
                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
                        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
                if (pkg != null) intent.setPackage(pkg)
                if (open(intent)) return true
            }
        }
    }
    return openCalendarApp(opener, calendarApp)
}

/**
 * La app del tiempo elegida (por [opener], que no abre una oculta) o, sin ella, la búsqueda web de
 * siempre con «tiempo» y la ciudad.
 */
private fun Context.openWeather(prefs: Prefs, opener: HomeAppOpener, query: String) {
    if (opener.openChosen(prefs.weatherApp)) return
    searchWeb(prefs.webSearchPackage, query)
}

internal fun Context.openBatteryUsage() {
    open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY))
}

// Bienestar digital no tiene una acción pública: se prueba la pantalla de Samsung, la de Google y,
// si no está ninguna, los ajustes del sistema.
private val WellbeingScreens =
    listOf(
        ComponentName("com.samsung.android.forest", "com.samsung.android.forest.launcher.LauncherActivity"),
        ComponentName(
            "com.google.android.apps.wellbeing",
            "com.google.android.apps.wellbeing.settings.TopLevelSettingsActivity"
        )
    )

private fun Context.openScreenTime() {
    if (WellbeingScreens.any { open(Intent().setComponent(it)) }) return
    open(Intent(android.provider.Settings.ACTION_SETTINGS))
}

private fun Context.open(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: RuntimeException) {
    Log.w(TAG, "No se ha podido abrir $intent", e)
    false
}
