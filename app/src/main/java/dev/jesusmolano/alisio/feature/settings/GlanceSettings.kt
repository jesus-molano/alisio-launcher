package dev.jesusmolano.alisio.feature.settings

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.MAX_DOCK_SLOTS
import dev.jesusmolano.alisio.core.glance.BatteryShow
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.glance.LOW_BATTERY_PERCENT
import dev.jesusmolano.alisio.core.glance.Place
import dev.jesusmolano.alisio.core.media.musicAppsFirst
import dev.jesusmolano.alisio.core.settings.PreviewAnchor
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.time.ClockLayout
import dev.jesusmolano.alisio.core.time.ClockSize
import dev.jesusmolano.alisio.core.time.ClockWeight
import dev.jesusmolano.alisio.core.time.DateStyle
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.feature.home.GlancePiece
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.MusicGlance
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.feature.home.glancePieces
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.time.LocalTime
import kotlinx.coroutines.delay

// Las teselas de formato enseñan una hora de tarde: a las 9:41 «12 h» y «24 h» se verían iguales.
private const val FORMAT_SAMPLE_HOUR = 17
private const val FORMAT_SAMPLE_MINUTE = 30

// Lo que se espera tras la última tecla antes de buscar la ciudad: no se pide un resultado por letra.
private const val SEARCH_DEBOUNCE_MILLIS = 400L

/** El orden en que se ofrecen las piezas apagadas: el de siempre, no el alfabético. */
private val GlanceOrder = GlanceItem.entries

/**
 * La hora del Inicio: su grosor, su tamaño, su formato, su sitio y su forma. Cada una se elige por su
 * nombre y la miniatura de arriba, que es el Inicio de verdad, la enseña al momento. La fecha va aparte
 * ([DateChoices]).
 */
@Composable
internal fun ClockStyleChoices(context: SettingsContext) {
    val prefs = context.prefs
    val settings = context.settings
    // Aspecto › Letra lleva aquí.
    SettingAnchor("home.clock_weight") {
        SubLabel(stringResource(R.string.settings_clock_weight), first = true)
        WordChoices(ClockWeight.entries, prefs.clockWeight, settings::setClockWeight) { stringResource(it.label()) }
    }
    SettingAnchor("home.clock_size") {
        SubLabel(stringResource(R.string.settings_clock_size))
        WordChoices(ClockSize.entries, prefs.clockSize, settings::setClockSize) { stringResource(it.label()) }
    }
    SettingAnchor("home.clock_format") { ClockFormatChoices(context) }
    SettingAnchor("home.clock_align") {
        SubLabel(stringResource(R.string.settings_clock_align))
        WordChoices(ClockAlign.entries, prefs.clockAlign, settings::setClockAlign) { stringResource(it.label()) }
    }
    SettingAnchor("home.clock_layout") {
        SubLabel(stringResource(R.string.settings_clock_layout))
        WordChoices(ClockLayout.entries, prefs.clockLayout, settings::setClockLayout) { stringResource(it.label()) }
    }
}

@Composable
internal fun ClockBehaviorChoices(context: SettingsContext) {
    val prefs = context.prefs
    val now = rememberNow()
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_clock_animate)),
        leadingIcon = R.drawable.ic_schedule,
        subtitle =
            stringResource(
                if (prefs.clockAnimate) R.string.settings_clock_animate_on else R.string.settings_clock_animate_off
            ),
        checked = prefs.clockAnimate,
        onClick = {
            context.hint(PreviewHint.SampleTime(now.plusMinutes(1).toLocalTime()))
            context.settings.setClockAnimate(!prefs.clockAnimate)
        },
        modifier = Modifier.settingAnchor("home.clock_animate")
    )
    SettingAnchor("home.clock_app") {
        ChosenAppRow(
            context = context,
            title = stringResource(R.string.settings_clock_app),
            chosenPackage = prefs.clockApp,
            fallbackIcon = R.drawable.ic_alarm,
            fallbackLabel = stringResource(R.string.settings_app_system),
            pickerTitle = stringResource(R.string.settings_clock_app_title),
            onSet = context.settings::setClockApp
        )
    }
}

/**
 * El formato de la hora. Elegir uno pone en la miniatura una hora de tarde: por la mañana «12 h» y
 * «24 h» se ven iguales. Con el del sistema, debajo dice a cuál equivale ahora.
 */
@Composable
private fun ClockFormatChoices(context: SettingsContext) {
    val prefs = context.prefs
    val system24 = DateFormat.is24HourFormat(LocalContext.current)
    SubLabel(stringResource(R.string.settings_clock_format))
    WordChoices(
        options = ClockFormat.entries,
        selected = prefs.clockFormat,
        onSelect = { format ->
            context.hint(PreviewHint.SampleTime(LocalTime.of(FORMAT_SAMPLE_HOUR, FORMAT_SAMPLE_MINUTE)))
            context.settings.setClockFormat(format)
        }
    ) { stringResource(it.label()) }
    SettingReveal(visible = prefs.clockFormat == ClockFormat.SYSTEM) {
        Note(
            stringResource(
                R.string.settings_clock_system_is,
                stringResource(if (system24) R.string.settings_clock_24 else R.string.settings_clock_12)
            )
        )
    }
}

/**
 * La fecha bajo la hora: cómo se escribe y qué app abre al tocarla. Grupo propio, aparte de la hora,
 * para que la hora no pase de unas seis filas (DISENO §4.2).
 */
@Composable
internal fun DateChoices(context: SettingsContext) {
    SettingAnchor("home.date_style") { DateStyleChoices(context) }
    SettingAnchor("home.calendar_app") {
        ChosenAppRow(
            context = context,
            title = stringResource(R.string.settings_calendar_app),
            chosenPackage = context.prefs.calendarApp,
            fallbackIcon = R.drawable.ic_event,
            fallbackLabel = stringResource(R.string.settings_app_system),
            pickerTitle = stringResource(R.string.settings_calendar_app_title),
            onSet = context.settings::setCalendarApp
        )
    }
}

/** Cómo se escribe la fecha bajo la hora. Sin subetiqueta: abre el grupo Fecha, que ya la nombra. */
@Composable
private fun DateStyleChoices(context: SettingsContext) {
    WordChoices(DateStyle.entries, context.prefs.dateStyle, context.settings::setDateStyle) {
        stringResource(it.label())
    }
}

/**
 * Qué app abre algo del Inicio (la hora, la fecha, el tiempo) y su selector. Sin app elegida vale la
 * opción de serie ([fallbackLabel]), que guarda `null`. Las ocultas no se listan ni cuentan como
 * elegidas: el Inicio no las abre (`HomeAppOpener`) y el selector no las delata.
 */
@Composable
private fun ChosenAppRow(
    context: SettingsContext,
    title: String,
    chosenPackage: String?,
    @DrawableRes fallbackIcon: Int,
    fallbackLabel: String,
    pickerTitle: String,
    onSet: (String?) -> Unit
) {
    var picking by remember { mutableStateOf(false) }
    val apps = remember(context.apps) { context.apps.filter { !it.hidden } }
    val chosen = remember(chosenPackage, apps) { apps.firstOrNull { it.component.packageName == chosenPackage } }
    ItemRow(
        title = AnnotatedString(title),
        icon = chosen?.icon,
        leadingIcon = fallbackIcon.takeIf { chosen == null },
        subtitle = chosen?.label ?: fallbackLabel,
        onClickLabel = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = { picking = false },
        header = { SheetTitle(pickerTitle) }
    ) {
        AppPicker(
            items = apps,
            key = { it.key.toString() },
            label = AppEntry::label,
            icon = { it.icon },
            chosen = { it.component.packageName == chosenPackage },
            onPick = {
                onSet(it.component.packageName)
                picking = false
            },
            modifier = Modifier.weight(1f)
        ) {
            ItemRow(
                title = AnnotatedString(fallbackLabel),
                leadingIcon = fallbackIcon,
                selected = chosen == null,
                onClick = {
                    onSet(null)
                    picking = false
                }
            )
        }
    }
}

@StringRes
private fun ClockLayout.label(): Int = when (this) {
    ClockLayout.HORIZONTAL -> R.string.settings_clock_layout_horizontal
    ClockLayout.STACKED -> R.string.settings_clock_layout_stacked
}

@StringRes
private fun ClockAlign.label(): Int = when (this) {
    ClockAlign.START -> R.string.settings_clock_align_start
    ClockAlign.CENTER -> R.string.settings_clock_align_center
}

@StringRes
private fun DateStyle.label(): Int = when (this) {
    DateStyle.LONG -> R.string.settings_date_long
    DateStyle.SHORT -> R.string.settings_date_short
    DateStyle.HIDDEN -> R.string.settings_date_hidden
}

@StringRes
internal fun ClockWeight.label(): Int = when (this) {
    ClockWeight.LIGHT -> R.string.settings_clock_light
    ClockWeight.REGULAR -> R.string.settings_clock_regular
    ClockWeight.BOLD -> R.string.settings_clock_bold
}

@StringRes
internal fun ClockSize.label(): Int = when (this) {
    ClockSize.SMALL -> R.string.settings_clock_small
    ClockSize.MEDIUM -> R.string.settings_clock_medium
    ClockSize.LARGE -> R.string.settings_clock_large
}

@StringRes
internal fun ClockFormat.label(): Int = when (this) {
    ClockFormat.SYSTEM -> R.string.settings_clock_system
    ClockFormat.H12 -> R.string.settings_clock_12
    ClockFormat.H24 -> R.string.settings_clock_24
}

/** Cuántos huecos tiene el dock, de 0 a 8. La nota lo dice: reducir no borra nada. */
@Composable
internal fun DockSlotChoices(context: SettingsContext) {
    WordChoices(
        options = (0..MAX_DOCK_SLOTS).toList(),
        selected = context.prefs.dockSlots,
        onSelect = context.settings::setDockSlots,
        spoken = { if (it == 0) null else pluralStringResource(R.plurals.settings_dock_slots, it, it) }
    ) { if (it == 0) stringResource(R.string.settings_dock_none) else it.toString() }
    Note(stringResource(R.string.settings_dock_slots_note))
}

/** Cómo se presenta cada pieza en los ajustes: su nombre y su dibujo. */
private class GlanceInfo(@param:StringRes val title: Int, @param:DrawableRes val icon: Int)

private fun GlanceItem.info(): GlanceInfo = when (this) {
    GlanceItem.ALARM -> GlanceInfo(R.string.settings_glance_alarm, R.drawable.ic_alarm)
    GlanceItem.EVENT -> GlanceInfo(R.string.settings_glance_event, R.drawable.ic_event)
    GlanceItem.WEATHER -> GlanceInfo(R.string.settings_glance_weather, R.drawable.ic_weather_partly)
    GlanceItem.BATTERY -> GlanceInfo(R.string.settings_glance_battery, R.drawable.ic_battery)
    GlanceItem.SUN -> GlanceInfo(R.string.settings_glance_sun, R.drawable.ic_twilight)
    GlanceItem.SCREEN_TIME -> GlanceInfo(R.string.settings_glance_screen, R.drawable.ic_smartphone)
    GlanceItem.MUSIC -> GlanceInfo(R.string.settings_glance_music, R.drawable.ic_music_note)
}

/**
 * Lo que va junto a la hora: las piezas encendidas primero, en su orden, con un botón para subir
 * cada una; las apagadas después. Cada fila dice lo que su pieza enseña ahora mismo, y la miniatura
 * de arriba la pone en su sitio al encenderla. Si a una pieza encendida le falta un permiso, la
 * primera fila del grupo lo pide.
 *
 * @param askNotifications pinta la fila que pide el acceso a notificaciones si la pieza de música lo
 *   necesita. Inicio pinta esa fila una sola vez, en el primer grupo que la necesita ([HomePage]).
 */
@Composable
internal fun GlanceChoices(context: SettingsContext, home: HomeViewModel, askNotifications: Boolean) {
    val prefs = context.prefs
    val access = context.access
    val data by home.glance.collectAsStateWithLifecycle()
    val now = rememberNow().toInstant().toEpochMilli()
    val musicApp by home.musicApp.collectAsStateWithLifecycle()
    // Lo que diría cada pieza hoy, sin muestras: es el secundario de su fila. La de música dice su
    // app aunque ahora suene algo: es lo que saldrá cuando pare.
    val live = glancePieces(
        prefs,
        data,
        now,
        music = musicApp?.let {
            MusicGlance(it.label) {}
        }
    ).associateBy { it.item }

    SettingReveal(visible = GlanceItem.EVENT in prefs.glance && !access.calendar) {
        PermissionRow(R.string.settings_needs_calendar, access.onCalendar)
    }
    SettingReveal(visible = prefs.usesDeviceLocation() && !access.location) {
        PermissionRow(R.string.settings_needs_location, access.onLocation)
    }
    SettingReveal(visible = GlanceItem.SCREEN_TIME in prefs.glance && !access.usage) {
        RequirementRow(R.string.settings_needs_usage, access.onUsage)
    }
    // Sin el acceso, Alisio no sabe si algo suena y la pieza sale también con la música puesta.
    SettingReveal(visible = askNotifications && GlanceItem.MUSIC in prefs.glance && !access.notifications) {
        RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
    }

    val ordered = prefs.glance + GlanceOrder.filter { it !in prefs.glance }
    SettingAnchor("home.glance_items") { GlanceRows(context, ordered, live, data) }

    // Las opciones de cada pieza, como sub-etiquetas del mismo grupo: solo con la pieza encendida.
    SettingReveal(visible = GlanceItem.BATTERY in prefs.glance) {
        SettingAnchor("home.battery") {
            SubLabel(stringResource(R.string.settings_glance_battery))
            BatteryChoices(context)
        }
    }
    SettingReveal(visible = GlanceItem.WEATHER in prefs.glance || GlanceItem.SUN in prefs.glance) {
        SettingAnchor("home.weather_place") {
            SubLabel(stringResource(R.string.settings_glance_weather))
            WeatherOptions(context, home, live[GlanceItem.WEATHER]?.fullText)
        }
    }
}

/** Una fila por pieza, las encendidas primero y en su orden, con «subir» desde la segunda. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GlanceRows(
    context: SettingsContext,
    ordered: List<GlanceItem>,
    live: Map<GlanceItem?, GlancePiece>,
    data: GlanceData
) {
    val prefs = context.prefs
    val access = context.access
    LookaheadScope {
        Column {
            ordered.forEach { item ->
                val info = item.info()
                val on = item in prefs.glance
                val title = stringResource(info.title)
                val position = prefs.glance.indexOf(item)
                key(item) {
                    ItemRow(
                        title = AnnotatedString(title),
                        // El dibujo que la pieza lleva ahora (la batería con alerta, el tiempo de hoy), no uno genérico.
                        leadingIcon = live[item]?.icon ?: info.icon,
                        subtitle = glanceStatus(item, on, live[item]?.fullText, access.calendar, data.battery?.percent),
                        subtitleLines = Int.MAX_VALUE,
                        checked = on,
                        modifier = Modifier.animateBounds(this@LookaheadScope, boundsTransform = { _, _ ->
                            AlisioMotion.follow()
                        }),
                        onClick = {
                            // Al encenderla, la miniatura la pone primera y con halo: se ve dónde sale.
                            if (!on) showGlance(context, item)
                            context.settings.toggleGlance(item)
                        },
                        actions =
                            if (position > 0) {
                                {
                                    RoundIconButton(
                                        R.drawable.ic_arrow_upward,
                                        stringResource(R.string.settings_glance_raise, title),
                                        AlisioTokens.TextSecondary,
                                        onClick = {
                                            showGlance(context, item)
                                            context.settings.raiseGlance(item)
                                        }
                                    )
                                }
                            } else {
                                null
                            }
                    )
                }
            }
        }
    }
}

/** Pide a la miniatura que enseñe [item] delante y resaltado, y la despliega un momento para verlo. */
private fun showGlance(context: SettingsContext, item: GlanceItem) {
    context.hint(PreviewHint.Glance(item))
    context.revealPreview()
}

/**
 * La app de música por defecto, con el selector de apps de siempre. La primera opción es no elegir
 * ninguna: entonces vale la última que sonó, y la fila dice cuál es. Va junto al reproductor, siempre
 * a la vista: también decide qué reanuda Ahora, qué dice la pieza de música bajo la hora y qué abre
 * «música» en la barra.
 *
 * @param current la que se usa ahora (elegida, la última que sonó o una conocida instalada).
 * @param musicPackages las apps que cuentan como de música; se leen al abrir el selector.
 */
@Composable
internal fun MusicAppOption(context: SettingsContext, current: AppEntry?, musicPackages: () -> Set<String>) {
    val prefs = context.prefs
    var choosing by remember { mutableStateOf(false) }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_music_app)),
        icon = current?.icon,
        leadingIcon = R.drawable.ic_music_note.takeIf { current == null },
        // `current` puede no ser la elegida ni la última que sonó: musicAppFor cae en una conocida
        // instalada. El secundario dice de cuál de los tres casos viene.
        subtitle =
            when {
                current == null -> stringResource(R.string.settings_music_none)

                current.component.packageName == prefs.musicApp -> current.label

                prefs.musicApp != null -> stringResource(R.string.settings_music_missing, current.label)

                current.component.packageName == prefs.lastMusicApp ->
                    stringResource(R.string.settings_music_last, current.label)

                else -> stringResource(R.string.settings_music_installed, current.label)
            },
        onClickLabel = stringResource(R.string.settings_change),
        onClick = { choosing = true }
    )
    AlisioSheetHost(
        value = if (choosing) Unit else null,
        onDismiss = { choosing = false },
        header = { SheetTitle(stringResource(R.string.settings_music_app)) }
    ) {
        // Una sola consulta al sistema por apertura del selector, no en cada recomposición.
        val music = remember { musicPackages() }
        val apps = remember(context.apps, music) {
            musicAppsFirst(context.apps, music) { it.component.packageName }
        }
        AppPicker(
            items = apps,
            key = { it.key.toString() },
            label = AppEntry::label,
            icon = { it.icon },
            chosen = { it.component.packageName == prefs.musicApp },
            onPick = {
                context.settings.setMusicApp(it.component.packageName)
                choosing = false
                // El reproductor de la miniatura lleva el icono y el nombre de la app: abajo del todo.
                context.revealPreview(PreviewAnchor.BOTTOM)
            },
            modifier = Modifier.weight(1f)
        ) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_music_auto)),
                leadingIcon = R.drawable.ic_music_note,
                selected = prefs.musicApp == null,
                onClick = {
                    context.settings.setMusicApp(null)
                    choosing = false
                    context.revealPreview(PreviewAnchor.BOTTOM)
                }
            )
        }
    }
}

/**
 * Lo que dice la fila de cada pieza: lo que enseña ahora y, si no enseña nada, por qué. Del tiempo,
 * apagado, que usa la red: es lo único de la línea que sale del teléfono.
 */
@Composable
private fun glanceStatus(
    item: GlanceItem,
    on: Boolean,
    shown: String?,
    calendarGranted: Boolean,
    batteryPercent: Int?
): String? {
    if (!on) return if (item == GlanceItem.WEATHER) stringResource(R.string.settings_glance_weather_hint) else null
    if (shown != null) return shown
    return when (item) {
        GlanceItem.ALARM -> stringResource(R.string.settings_glance_alarm_none)

        // Sin el permiso, lo que falta ya lo dice la primera fila del grupo.
        GlanceItem.EVENT -> stringResource(R.string.settings_glance_event_none).takeIf { calendarGranted }

        // Oculta por el umbral: se dice la cifra de ahora y cuándo saldrá. Sin lectura aún, nada.
        GlanceItem.BATTERY ->
            batteryPercent?.let {
                stringResource(R.string.settings_glance_battery_hidden, stringResource(R.string.glance_battery, it))
            }

        GlanceItem.MUSIC -> stringResource(R.string.settings_music_none)

        else -> stringResource(R.string.settings_glance_waiting)
    }
}

/** Un permiso que se concede con un diálogo sobre Alisio: delega en [RequirementRow]. */
@Composable
internal fun PermissionRow(@StringRes title: Int, onGrant: () -> Unit) {
    RequirementRow(title = title, onGrant = onGrant)
}

/** Cuándo sale la batería. Solo «Bajo» lleva cifra, y sale de la regla: no se repite en el texto. */
@Composable
private fun BatteryChoices(context: SettingsContext) {
    WordChoices(BatteryShow.entries, context.prefs.batteryShow, context.settings::setBatteryShow) { show ->
        stringResource(
            when (show) {
                BatteryShow.ALWAYS -> R.string.settings_battery_always
                BatteryShow.LOW -> R.string.settings_battery_low
                BatteryShow.CHARGING -> R.string.settings_battery_charging
            },
            LOW_BATTERY_PERCENT
        )
    }
}

/**
 * De dónde sale el tiempo (y el sol) y qué abre tocarlo.
 *
 * @param reading lo que dice ahora la pieza del tiempo con la lectura guardada, si la hay: va junto al
 *   lugar, para ver qué tiempo trae elegirlo.
 */
@Composable
private fun WeatherOptions(context: SettingsContext, home: HomeViewModel, reading: String?) {
    val prefs = context.prefs
    var choosingPlace by remember { mutableStateOf(false) }
    val place = prefs.weatherPlace
    val placeName = place?.name ?: stringResource(R.string.settings_weather_location)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_weather_place)),
        leadingIcon = R.drawable.ic_place,
        subtitle = reading?.let { stringResource(R.string.settings_weather_place_reading, placeName, it) } ?: placeName,
        subtitleLines = 2,
        onClickLabel = stringResource(R.string.settings_change),
        onClick = { choosingPlace = true }
    )
    ChosenAppRow(
        context = context,
        title = stringResource(R.string.settings_weather_open),
        chosenPackage = prefs.weatherApp,
        fallbackIcon = R.drawable.ic_search,
        fallbackLabel = stringResource(R.string.settings_weather_web),
        pickerTitle = stringResource(R.string.settings_weather_app_title),
        onSet = context.settings::setWeatherApp
    )
    AlisioSheetHost(
        value = if (choosingPlace) Unit else null,
        onDismiss = { choosingPlace = false },
        header = { SheetTitle(stringResource(R.string.settings_weather_place_title)) }
    ) {
        PlaceSheetContent(
            current = place,
            search = home::searchPlaces,
            onPick = {
                context.settings.setWeatherPlace(it)
                choosingPlace = false
            }
        )
    }
}

/** Lo que dice la búsqueda de una ciudad mientras se escribe. */
private sealed interface PlaceSearch {
    data object Idle : PlaceSearch

    data object Loading : PlaceSearch

    data object Offline : PlaceSearch

    class Found(val places: List<Place>) : PlaceSearch
}

/**
 * Dónde se mira el tiempo: la ubicación aproximada o una ciudad buscada por su nombre. Como el
 * selector de apps, la lista crece desde el buscador, que va abajo junto al teclado. Buscar usa la
 * red: sin ella lo dice, y lo elegido antes se queda.
 */
@Composable
private fun androidx.compose.foundation.layout.ColumnScope.PlaceSheetContent(
    current: Place?,
    search: suspend (String, String) -> List<Place>?,
    onPick: (Place?) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<PlaceSearch>(PlaceSearch.Idle) }
    val language = LocalConfiguration.current.locales[0].language
    LaunchedEffect(query, language) {
        if (query.isBlank()) {
            result = PlaceSearch.Idle
            return@LaunchedEffect
        }
        result = PlaceSearch.Loading
        // Cada tecla cancela la búsqueda anterior: solo se pide lo escrito al parar.
        delay(SEARCH_DEBOUNCE_MILLIS)
        result = search(query, language)?.let(PlaceSearch::Found) ?: PlaceSearch.Offline
    }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset, vertical = 8.dp)
    ) {
        when (val found = result) {
            PlaceSearch.Idle -> Unit

            PlaceSearch.Loading -> item(key = "loading") {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = AlisioTokens.Accent
                    )
                }
            }

            PlaceSearch.Offline -> item(key = "offline") { Note(stringResource(R.string.settings_weather_offline)) }

            is PlaceSearch.Found -> {
                if (found.places.isEmpty()) {
                    item(key = "empty") { Note(stringResource(R.string.settings_weather_no_results)) }
                }
                items(found.places, key = { "${it.latitude},${it.longitude}" }) { place ->
                    ItemRow(
                        title = AnnotatedString(place.name),
                        leadingIcon = R.drawable.ic_place,
                        subtitle = place.region,
                        selected = current == place,
                        onClick = { onPick(place) }
                    )
                }
            }
        }
        // Arriba de lo buscado, la opción de siempre: volver a la ubicación aproximada.
        if (query.isBlank()) {
            item(key = "location") {
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.settings_weather_location)),
                    leadingIcon = R.drawable.ic_place,
                    selected = current == null,
                    onClick = { onPick(null) }
                )
            }
            current?.let { chosen ->
                item(key = "current") {
                    ItemRow(
                        title = AnnotatedString(chosen.name),
                        leadingIcon = R.drawable.ic_place,
                        subtitle = chosen.region,
                        selected = true,
                        onClick = { onPick(chosen) }
                    )
                }
            }
        }
    }
    PillTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = stringResource(R.string.settings_weather_search),
        leadingIcon = R.drawable.ic_search,
        modifier =
            Modifier
                .imePadding()
                .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = 12.dp)
    )
}
