package dev.jesusmolano.alisio.feature.settings

import android.text.format.DateFormat
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.scene.ActiveScene
import dev.jesusmolano.alisio.core.scene.CAR_DOCK_MAX
import dev.jesusmolano.alisio.core.scene.NIGHT_CHARGE_BELOW
import dev.jesusmolano.alisio.core.scene.NIGHT_DIM_MAX
import dev.jesusmolano.alisio.core.scene.NIGHT_DIM_STEP
import dev.jesusmolano.alisio.core.scene.NIGHT_DOCK_MAX
import dev.jesusmolano.alisio.core.scene.NightIcons
import dev.jesusmolano.alisio.core.scene.NightLook
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.hideableAtNight
import dev.jesusmolano.alisio.core.search.moved
import dev.jesusmolano.alisio.core.theme.calmAccent
import dev.jesusmolano.alisio.core.theme.nightAccentIndex
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.wallpaper.veilStops
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.settings.WallpaperDim
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.home.minuteText
import dev.jesusmolano.alisio.feature.home.nightEffectsText
import dev.jesusmolano.alisio.feature.home.playerFirst
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ColorSlider
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.GraphiteSurfaces
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalCalm
import dev.jesusmolano.alisio.ui.theme.nightAccentColor
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

// El pie en pequeño de cada tesela de escena: tres iconos del dock y las placas de Ahora y del reproductor.
private const val FOOT_APPS = 3
private val FootIcon = 22.dp
private val FootGap = 4.dp
private val FootNowHeight = 10.dp
private val FootPlayerHeight = 16.dp
private val FootPlayerDot = 8.dp
private val FootTrackHeight = 3.dp
private const val FOOT_NOW_WIDTH = 0.75f
private const val FOOT_PROGRESS = 0.4f

/**
 * El pie del Inicio de una escena en pequeño, de arriba abajo como en el Inicio: la placa de Ahora y
 * el reproductor (este primero con la escena que lo adelanta, `playerFirst`) y el dock de la escena.
 * Con [look] (la Noche) los iconos llevan su filtro (`AppIcon` lee [LocalCalm]).
 */
@Composable
private fun SceneFoot(kind: SceneKind?, dock: List<AppEntry>, accent: Color, look: NightLook?) {
    val plate = AlisioTokens.Plate
    CompositionLocalProvider(LocalCalm provides look) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(FootGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val now: @Composable () -> Unit = {
                Box(
                    Modifier
                        .fillMaxWidth(FOOT_NOW_WIDTH)
                        .height(FootNowHeight)
                        .background(plate, AlisioTokens.PillShape)
                )
            }
            val player: @Composable () -> Unit = {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(FootPlayerHeight)
                        .background(plate, AlisioTokens.PillShape)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(FootPlayerDot).background(accent, CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier
                            .weight(1f)
                            .height(FootTrackHeight)
                            .background(AlisioTokens.Handle, AlisioTokens.PillShape)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(FOOT_PROGRESS)
                                .height(FootTrackHeight)
                                .background(accent, AlisioTokens.PillShape)
                        )
                    }
                }
            }
            if (kind.playerFirst()) {
                player()
                now()
            } else {
                now()
                player()
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                dock.take(FOOT_APPS).forEach { AppIcon(it.icon, FootIcon) }
            }
        }
    }
}

/**
 * Las escenas encendidas, por su nombre (recursos de texto): el resumen de la portada. El Coche sin
 * dispositivo elegido sale como incompleto: `carScene` no se activa nunca sin él.
 */
internal fun sceneNames(prefs: Prefs): List<Int> = listOfNotNull(
    (if (prefs.carDevice == null) R.string.settings_scene_car_incomplete else R.string.settings_scene_car)
        .takeIf { prefs.sceneCar },
    R.string.settings_scene_night.takeIf { prefs.sceneNight },
    R.string.settings_scene_headphones.takeIf { prefs.sceneHeadphones }
)

/**
 * Escenas: el Inicio se adapta al coche, la noche o los auriculares al volver a él (`core/scene`). Todas vienen apagadas y cada
 * una dice qué usa. Arriba, las teselas cambian solo lo que enseña la miniatura: así se ve cada
 * escena sin esperar a que ocurra.
 *
 * @param preview la escena que enseña la miniatura; `null` es el Inicio de siempre.
 * @param onPreview elige otra escena para la miniatura. No guarda nada.
 */
@Composable
internal fun ScenesPage(
    context: SettingsContext,
    home: HomeViewModel,
    zones: ZoneSettings,
    preview: SceneKind?,
    onPreview: (SceneKind?) -> Unit
) {
    val prefs = context.prefs
    val settings = context.settings
    val active by home.scene.collectAsStateWithLifecycle()
    // La escena solo se decide al volver al Inicio o al tocar una opción de escenas: al entrar, y
    // cada vez que se conecta o desconecta un dispositivo con la página abierta, se decide con lo
    // conectado ahora, para que «Activa ahora» no diga lo de la última vuelta. Al salir de la
    // página deja de seguirlos.
    val audio by home.sceneAudio.collectAsStateWithLifecycle()
    LaunchedEffect(audio) { home.refreshScene() }

    // El preámbulo, sin título: qué son las escenas y las teselas que eligen qué enseña la miniatura.
    SettingsGroup(null, first = true, id = "scenes.top") {
        Note(stringResource(R.string.settings_scenes_hint))
        Spacer(Modifier.height(8.dp))
        val kinds = listOf(null, SceneKind.CAR, SceneKind.NIGHT, SceneKind.HEADPHONES)
        val carDock by home.carDock.collectAsStateWithLifecycle()
        val nightDock by home.nightDock.collectAsStateWithLifecycle()
        val usualDock = remember(context.dock) { context.dock.dockApps() }
        val backdrop = Modifier.exampleHomeBackdrop(prefs.wallpaperDim)
        val nightAccent = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
        ChoiceRow(count = kinds.size, shown = kinds.indexOf(preview).coerceAtLeast(0)) { tile ->
            kinds.forEach { kind ->
                // El pie de cada escena con su dock, el orden de sus piezas y, de noche, su aspecto:
                // lo mismo que cambia la miniatura, para compararlas sin elegirlas una a una.
                val dock =
                    when {
                        kind == SceneKind.CAR -> carDock
                        kind == SceneKind.NIGHT && prefs.nightDock -> nightDock
                        else -> emptyList()
                    }.ifEmpty { usualDock }
                val look = if (kind == SceneKind.NIGHT) prefs.nightLook() else null
                val accent =
                    when {
                        look == null -> AlisioTokens.Accent
                        look.softAccent -> Color(calmAccent(nightAccent.toArgb(), AlisioTokens.OnAccent.toArgb()))
                        else -> nightAccent
                    }
                PreviewChoice(
                    label = stringResource(kind?.title() ?: R.string.settings_scene_preview_normal),
                    selected = preview == kind,
                    onClick = { onPreview(kind) },
                    modifier = tile,
                    backdrop = backdrop
                ) { SceneFoot(kind, dock, accent, look) }
            }
        }
    }

    // Las teselas de arriba actúan como selector de escena; con «Normal» salen las tres.
    SettingReveal(visible = preview == null || preview == SceneKind.CAR) {
        SettingsGroup(stringResource(R.string.settings_scene_car), id = "scenes.car") {
            var choosingCar by remember { mutableStateOf(false) }
            // Encendida sin coche y sin el permiso: se pide el permiso y, al concederlo, se abre la hoja.
            var chooseAfterGrant by remember { mutableStateOf(false) }
            // El permiso puede llegar más tarde desde otra fila (Auriculares): con la escena ya apagada,
            // la hoja no debe abrirse sola.
            LaunchedEffect(context.access.bluetooth) {
                if (chooseAfterGrant && context.access.bluetooth) {
                    chooseAfterGrant = false
                    if (context.prefs.sceneCar && context.prefs.carDevice == null) choosingCar = true
                }
            }
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_scene_car_on)),
                leadingIcon = R.drawable.ic_car,
                subtitle = sceneHint(SceneKind.CAR, active, R.string.settings_scene_car_hint),
                subtitleLines = Int.MAX_VALUE,
                checked = prefs.sceneCar,
                onClick = {
                    // Al encenderla, la miniatura la enseña: se ve lo que se acaba de pedir.
                    if (!prefs.sceneCar) {
                        onPreview(SceneKind.CAR)
                        // Sin coche elegido la escena no se activaría nunca (`carScene`): se elige ya.
                        if (prefs.carDevice == null) {
                            if (context.access.bluetooth) {
                                choosingCar = true
                            } else {
                                chooseAfterGrant = true
                                context.access.onBluetooth()
                            }
                        }
                    } else {
                        chooseAfterGrant = false
                    }
                    settings.toggleSceneCar()
                }
            )
            SettingReveal(visible = prefs.sceneCar || preview == SceneKind.CAR) {
                SettingAnchor("scenes.car_device") { CarDeviceRow(context, home, choosingCar) { choosingCar = it } }
                SettingAnchor("scenes.car_apps") { CarApps(context, home) }
            }
        }
    }

    SettingReveal(visible = preview == null || preview == SceneKind.NIGHT) {
        val showNight = { onPreview(SceneKind.NIGHT) }
        val nightExpanded = prefs.sceneNight || preview == SceneKind.NIGHT
        SettingsGroup(stringResource(R.string.settings_scene_night), id = "scenes.night") {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_scene_night_on)),
                leadingIcon = R.drawable.ic_weather_clear_night,
                subtitle =
                    sceneHint(
                        SceneKind.NIGHT,
                        active,
                        stringResource(R.string.settings_scene_night_hint, nightEffectsText(prefs))
                    ),
                subtitleLines = Int.MAX_VALUE,
                checked = prefs.sceneNight,
                onClick = {
                    if (!prefs.sceneNight) onPreview(SceneKind.NIGHT)
                    settings.toggleSceneNight()
                }
            )
            SettingReveal(visible = nightExpanded) {
                SettingAnchor("scenes.night_hours") {
                    SubLabel(stringResource(R.string.settings_night_hours))
                    NightHours(context)
                }
            }
        }
        SettingReveal(visible = nightExpanded) {
            SettingsGroup(stringResource(R.string.settings_night_group_look), id = "scenes.night_look") {
                SettingAnchor("scenes.night_icons") { NightIconChoices(context, showNight) }
                NightToneLink(context)
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.settings_night_soft_accent)),
                    leadingIcon = R.drawable.ic_palette,
                    subtitle =
                        stringResource(
                            if (prefs.nightSoftAccent) {
                                R.string.settings_night_accent_soft
                            } else {
                                R.string.settings_night_accent_vivid
                            }
                        ),
                    checked = prefs.nightSoftAccent,
                    onClick = {
                        showNight()
                        settings.toggleNightSoftAccent()
                    },
                    modifier = Modifier.settingAnchor("scenes.night_soft_accent")
                )
                SettingAnchor("scenes.night_dim") { NightDimSlider(context, showNight) }
                SettingAnchor("scenes.night_hide_dots") {
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.settings_night_hide_dots)),
                        leadingIcon = R.drawable.ic_notifications,
                        subtitle = stringResource(R.string.settings_night_hide_dots_hint),
                        subtitleLines = Int.MAX_VALUE,
                        checked = prefs.nightHideDots,
                        onClick = {
                            showNight()
                            settings.toggleNightHideDots()
                        }
                    )
                    // Sin puntos en el Inicio no hay nada que ocultar, y la miniatura no cambia.
                    SettingReveal(visible = !prefs.unreadDots) {
                        Note(stringResource(R.string.settings_night_hide_dots_needs_dots))
                    }
                }
            }
            SettingsGroup(stringResource(R.string.settings_night_group_dock), id = "scenes.night_dock_islands") {
                SettingAnchor("scenes.night_hidden") { NightIslands(context, zones) }
                NightDockSection(context, home, showNight)
            }
            SettingsGroup(stringResource(R.string.settings_night_group_alerts), id = "scenes.night_alerts") {
                NightAlertsSection(context, home, showNight)
            }
        }
    }

    SettingReveal(visible = preview == null || preview == SceneKind.HEADPHONES) {
        SettingsGroup(stringResource(R.string.settings_scene_headphones), id = "scenes.headphones") {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_scene_headphones_on)),
                leadingIcon = R.drawable.ic_headphones,
                subtitle = sceneHint(SceneKind.HEADPHONES, active, R.string.settings_scene_headphones_hint),
                subtitleLines = Int.MAX_VALUE,
                checked = prefs.sceneHeadphones,
                onClick = {
                    if (!prefs.sceneHeadphones) onPreview(SceneKind.HEADPHONES)
                    settings.toggleSceneHeadphones()
                }
            )
            // Sin el permiso no se sabe qué hay conectado: la escena encendida no haría nada.
            SettingReveal(visible = prefs.sceneHeadphones && !context.access.bluetooth) {
                RequirementRow(R.string.settings_needs_bluetooth, context.access.onBluetooth)
            }
        }
    }
}

/**
 * El tono de la noche, que la calma de la escena apaga (`calmAccent`, `rememberActivityAccent`). Se
 * elige en Aspecto › Acento de noche, su único sitio ([DayAccentOptions]): aquí va un enlace con la
 * muestra del tono de ahora, para que se vea cuál usará la escena sin ir a mirarlo.
 */
@Composable
private fun NightToneLink(context: SettingsContext) {
    val openFocus = LocalOpenSettingFocus.current
    val prefs = context.prefs
    val night = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
    val index = nightAccentIndex(prefs.nightAccent, prefs.customNightAccent, AlisioTokens.Accents.size)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_day_accent_night)),
        leadingIcon = R.drawable.ic_palette,
        subtitle = stringResource(R.string.settings_night_tone_link, stringResource(accentName(index))),
        onClickLabel = stringResource(R.string.settings_open),
        // La muestra es decorativa: el nombre del tono ya va en el secundario.
        actions = { Box(Modifier.size(NightToneSwatch).background(night, CircleShape)) },
        onClick = { openFocus("look.night_tone") }
    )
}

// La muestra del tono de la noche junto al enlace, del tamaño de un dibujo de fila.
private val NightToneSwatch = 24.dp

// Las horas de un toque: las noches de verdad suelen empezar y acabar por aquí. Otra hora, con
// minutos, se elige en el reloj de «Otra…».
private val NightStarts = listOf(21, 22, 23, 0).map { it * 60 }
private val NightEnds = listOf(6, 7, 8).map { it * 60 }

/** Desde y hasta, con chips de horas fijas y uno para otra hora, en el formato de hora elegido. */
@Composable
private fun NightHours(context: SettingsContext) {
    val prefs = context.prefs
    NightHourRow(R.string.settings_night_from, NightStarts, prefs.nightFrom, prefs) {
        context.settings.setNightFrom(it)
    }
    NightHourRow(R.string.settings_night_until, NightEnds, prefs.nightUntil, prefs) {
        context.settings.setNightUntil(it)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NightHourRow(@StringRes label: Int, hours: List<Int>, chosen: Int, prefs: Prefs, onPick: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    // Una hora fuera de los chips (23:30) se ve como un chip más, elegido; tocarlo vuelve al reloj.
    val custom = chosen !in hours
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = AlisioTokens.TextSecondary,
            modifier = Modifier.width(NightLabelWidth)
        )
        hours.forEach { minute ->
            Chip(
                label = minuteText(minute, prefs.clockFormat),
                selected = chosen == minute,
                onClick = { onPick(minute) },
                modifier = Modifier.padding(end = 8.dp)
            )
        }
        Chip(
            label =
                if (custom) minuteText(chosen, prefs.clockFormat) else stringResource(R.string.settings_night_other),
            selected = custom,
            onClick = { picking = true },
            modifier = Modifier.padding(end = 8.dp)
        )
    }
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = { picking = false },
        header = { SheetTitle(stringResource(label)) }
    ) {
        NightTimeContent(
            initial = chosen,
            format = prefs.clockFormat,
            onPick = {
                onPick(it)
                picking = false
            }
        )
    }
}

/**
 * El reloj de Material para elegir una hora con minutos, en una hoja: lo que no está en los chips.
 * Sigue el formato de hora elegido (12 o 24 h) y guarda al tocar «Guardar», no al mover las agujas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NightTimeContent(initial: Int, format: ClockFormat, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    val is24 =
        when (format) {
            ClockFormat.H24 -> true
            ClockFormat.H12 -> false
            ClockFormat.SYSTEM -> DateFormat.is24HourFormat(context)
        }
    val state = rememberTimePickerState(initialHour = initial / 60, initialMinute = initial % 60, is24Hour = is24)
    Box(Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Edge), contentAlignment = Alignment.Center) {
        TimePicker(
            state = state,
            colors =
                TimePickerDefaults.colors(
                    clockDialColor = AlisioTokens.Fill,
                    clockDialSelectedContentColor = AlisioTokens.OnAccent,
                    clockDialUnselectedContentColor = AlisioTokens.Text,
                    selectorColor = AlisioTokens.Accent,
                    containerColor = AlisioTokens.Surface,
                    periodSelectorBorderColor = AlisioTokens.Fill,
                    periodSelectorSelectedContainerColor = AlisioTokens.AccentSoft,
                    periodSelectorUnselectedContainerColor = AlisioTokens.Surface,
                    periodSelectorSelectedContentColor = AlisioTokens.Text,
                    periodSelectorUnselectedContentColor = AlisioTokens.TextSecondary,
                    timeSelectorSelectedContainerColor = AlisioTokens.AccentSoft,
                    timeSelectorUnselectedContainerColor = AlisioTokens.Fill,
                    timeSelectorSelectedContentColor = AlisioTokens.Text,
                    timeSelectorUnselectedContentColor = AlisioTokens.TextSecondary
                )
        )
    }
    Spacer(Modifier.height(16.dp))
    PrimaryButton(
        text = stringResource(R.string.settings_night_save),
        onClick = { onPick(state.hour * 60 + state.minute) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset)
    )
    Spacer(Modifier.height(24.dp))
}

private val NightLabelWidth = 64.dp

// Los iconos de muestra de cada tesela de «Iconos de noche», en una fila.
private const val NIGHT_SAMPLE_APPS = 3
private val NightSampleIcon = 36.dp
private val NightSampleGap = 2.dp

/**
 * «Iconos de noche»: una tesela por aspecto con apps reales (las del dock primero) pintadas con él,
 * con el mismo filtro que el Inicio (`AppIcon` lee [LocalCalm]), sobre el fondo de muestra del Inicio.
 */
@Composable
private fun NightIconChoices(context: SettingsContext, onChosen: () -> Unit) {
    val prefs = context.prefs
    val sample =
        remember(context.apps, context.dock) {
            (context.dock.dockApps() + context.apps).distinctBy { it.key }.take(NIGHT_SAMPLE_APPS)
        }
    val backdrop = Modifier.exampleHomeBackdrop(prefs.wallpaperDim)
    SubLabel(stringResource(R.string.settings_night_icons))
    ChoiceRow(count = NightIcons.entries.size, shown = prefs.nightIcons.ordinal) { tile ->
        NightIcons.entries.forEach { icons ->
            PreviewChoice(
                label = stringResource(icons.label()),
                selected = prefs.nightIcons == icons,
                onClick = {
                    onChosen()
                    context.settings.setNightIcons(icons)
                },
                modifier = tile,
                backdrop = backdrop
            ) {
                CompositionLocalProvider(LocalCalm provides NightLook(icons = icons)) {
                    // 36 dp si caben los tres; en una pantalla estrecha, lo que quepa.
                    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        val fit = (maxWidth - NightSampleGap * (NIGHT_SAMPLE_APPS - 1)) / NIGHT_SAMPLE_APPS
                        val size = minOf(NightSampleIcon, fit)
                        Row(horizontalArrangement = Arrangement.spacedBy(NightSampleGap)) {
                            sample.forEach { AppIcon(it.icon, size) }
                        }
                    }
                }
            }
        }
    }
    // Los monocromos ya son grises: los tres aspectos casi no se distinguen.
    if (prefs.iconStyle == IconStyle.Monochrome) Note(stringResource(R.string.settings_night_icons_mono_note))
}

@StringRes
private fun NightIcons.label(): Int = when (this) {
    NightIcons.GRAY -> R.string.settings_night_icons_gray
    NightIcons.DIM -> R.string.settings_night_icons_dim
    NightIcons.COLOR -> R.string.settings_night_icons_color
}

/**
 * «Atenuar el Inicio», de 0 a [NIGHT_DIM_MAX] en pasos de [NIGHT_DIM_STEP]. La pista va del fondo de
 * muestra del Inicio (el de `exampleHomeBackdrop`) sin velo de noche al más oscuro, y el pulgar lleva
 * el de ahora. Mientras se arrastra, la miniatura enseña cada paso con la pista
 * [PreviewHint.NightDimDraft]; se guarda al soltar: escribir en cada paso del dedo haría una
 * escritura por fotograma.
 */
@Composable
private fun NightDimSlider(context: SettingsContext, onChosen: () -> Unit) {
    val saved = context.prefs.nightDim
    var draft by remember(saved) { mutableFloatStateOf(saved.toFloat()) }
    // Tras arrastrar, la miniatura sigue el borrador: si el valor guardado cambia por otro camino
    // (volver a lo de serie), se le pasa para que no se quede con el viejo.
    var drafted by remember { mutableStateOf(false) }
    LaunchedEffect(saved) { if (drafted) context.hint(PreviewHint.NightDimDraft(saved)) }
    val base = exampleHomeColor(context.prefs.wallpaperDim)
    val veil = GraphiteSurfaces.background
    val shade = { percent: Float -> veil.copy(alpha = percent / 100f).compositeOver(base) }
    ColorSlider(
        label = stringResource(R.string.settings_night_dim),
        value = draft,
        onValueChange = {
            val next = (it / NIGHT_DIM_STEP).roundToInt() * NIGHT_DIM_STEP.toFloat()
            // Solo en cada paso nuevo: cada pista cambia `PreviewHints.stamp` y vuelve a encender el halo.
            if (next != draft || !drafted) {
                onChosen()
                drafted = true
                context.hint(PreviewHint.NightDimDraft(next.roundToInt()))
            }
            draft = next
        },
        onValueChangeFinished = {
            onChosen()
            context.settings.setNightDim(draft.roundToInt())
        },
        track = Brush.horizontalGradient(listOf(base, shade(NIGHT_DIM_MAX.toFloat()))),
        thumb = shade(draft),
        valueText = stringResource(R.string.accent_percent, draft.roundToInt()),
        valueRange = 0f..NIGHT_DIM_MAX.toFloat(),
        steps = NIGHT_DIM_MAX / NIGHT_DIM_STEP
    )
    Note(stringResource(R.string.settings_night_dim_hint))
}

/**
 * El color del fondo de muestra del Inicio (`exampleHomeBackdrop`) a media altura, como un solo color:
 * el deslizador pinta su pista con un degradado, no con un modificador.
 */
@Composable
private fun exampleHomeColor(dim: WallpaperDim): Color {
    val stops = veilStops(dim.factor, rememberLightWallpaper())
    return GraphiteSurfaces.background.copy(alpha = stops.middle).compositeOver(AlisioTokens.TextSecondary)
}

/**
 * Las islas que se ocultan de noche: solo Dev, las pilas y las propias (`hideableAtNight`). Diario,
 * Sistema y Resto no salen: son el camino a todas las apps fuera de la barra.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NightIslands(context: SettingsContext, zones: ZoneSettings) {
    val prefs = context.prefs
    val state by zones.editor.state.collectAsStateWithLifecycle()
    val hideable = state?.zones.orEmpty().filter { hideableAtNight(it.id) }
    SubLabel(stringResource(R.string.settings_night_hidden))
    if (hideable.isEmpty()) {
        Note(stringResource(R.string.settings_night_hidden_none))
        return
    }
    Note(stringResource(R.string.settings_night_hidden_hint))
    FlowRow(Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp)) {
        hideable.forEach { zone ->
            val id = zone.id.encode()
            Chip(
                label = zoneName(zone.id, zone.name),
                selected = id in prefs.nightHiddenZones,
                multiple = true,
                onClick = { context.settings.toggleNightHidden(id) },
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

// Los iconos de cada tesela de «Dock de noche».
private const val NIGHT_DOCK_SAMPLE = 4
private val NightDockIcon = 30.dp
private val NightDockGap = 4.dp

/** Dock propio de la escena Noche. */
@Composable
private fun NightDockSection(context: SettingsContext, home: HomeViewModel, showNight: () -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_night_dock)),
        leadingIcon = R.drawable.ic_dock,
        subtitle = stringResource(R.string.settings_night_dock_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.nightDock,
        onClick = {
            showNight()
            settings.toggleNightDock()
        },
        modifier = Modifier.settingAnchor("scenes.night_dock")
    )
    SettingReveal(visible = prefs.nightDock) {
        SettingAnchor("scenes.night_apps") { NightApps(context, home, showNight) }
    }
}

/** Avisos de la escena Noche: alarma, batería, mensajes de favoritas y «No molestar». */
@Composable
private fun NightAlertsSection(context: SettingsContext, home: HomeViewModel, showNight: () -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    SettingAnchor("scenes.night_alarm") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_night_alarm)),
            leadingIcon = R.drawable.ic_alarm,
            subtitle = stringResource(R.string.settings_night_alarm_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.nightAlarm,
            onClick = {
                showNight()
                context.hint(PreviewHint.Now(NowSlot.NIGHT))
                settings.toggleNightAlarm()
            }
        )
    }
    SettingAnchor("scenes.night_charge") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_night_charge)),
            leadingIcon = R.drawable.ic_battery_charging,
            subtitle = stringResource(R.string.settings_night_charge_hint, NIGHT_CHARGE_BELOW),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.nightCharge,
            onClick = {
                showNight()
                context.hint(PreviewHint.Now(NowSlot.NIGHT))
                settings.toggleNightCharge()
            }
        )
    }
    SettingAnchor("scenes.night_favorite_messages") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_night_favorite_messages)),
            leadingIcon = R.drawable.ic_channel_chat,
            subtitle = stringResource(R.string.settings_night_favorite_messages_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.nightFavoriteMessages,
            onClick = {
                showNight()
                context.hint(PreviewHint.Now(NowSlot.REPLY))
                settings.toggleNightFavoriteMessages()
            }
        )
        // Las favoritas se reconocen por su nombre en la agenda: sin ella no sale ningún mensaje.
        SettingReveal(visible = prefs.nightFavoriteMessages && !access.contacts) {
            RequirementRow(R.string.settings_needs_contacts, access.onContacts)
        }
    }
    SettingAnchor("scenes.night_dnd_settings") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_night_dnd_settings)),
            leadingIcon = R.drawable.ic_do_not_disturb,
            titleMark = R.drawable.ic_open_in_new,
            subtitle = stringResource(R.string.settings_night_dnd_settings_hint),
            onClickLabel = stringResource(R.string.settings_open),
            onClick = { home.openDndSettings() }
        )
    }
    SettingAnchor("scenes.night_dnd") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_night_dnd)),
            leadingIcon = R.drawable.ic_do_not_disturb,
            subtitle = stringResource(R.string.settings_night_dnd_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.nightDnd,
            onClick = {
                // Al encenderlo sin el acceso se pide: sin él, la Noche no puede tocar «No molestar».
                if (!prefs.nightDnd && !access.doNotDisturb) access.onDoNotDisturb()
                settings.toggleNightDnd()
            }
        )
        SettingReveal(visible = prefs.nightDnd && !access.doNotDisturb) {
            RequirementRow(R.string.settings_night_dnd_needs, access.onDoNotDisturb)
        }
    }
}

/**
 * El secundario del interruptor de una escena: si es la que manda ahora, un primer renglón lo dice
 * con el dispositivo que la ha activado. Así se comprueba, por ejemplo, que el coche elegido se
 * reconoce. Una escena de la que se ha salido no cuenta: `activeScene` ya la salta.
 */
@Composable
private fun sceneHint(kind: SceneKind, active: ActiveScene?, @StringRes hint: Int): String =
    sceneHint(kind, active, stringResource(hint))

/** [sceneHint] con el texto ya hecho (el de la Noche cuenta lo elegido). */
@Composable
private fun sceneHint(kind: SceneKind, active: ActiveScene?, text: String): String {
    if (active?.kind != kind) return text
    val now =
        active.device?.let { stringResource(R.string.settings_scene_active_device, it) }
            ?: stringResource(R.string.settings_scene_active)
    return "$now\n$text"
}

/** El nombre de cada escena: el de su tesela y el de su grupo. */
@StringRes
private fun SceneKind.title(): Int = when (this) {
    SceneKind.CAR -> R.string.settings_scene_car
    SceneKind.NIGHT -> R.string.settings_scene_night
    SceneKind.HEADPHONES -> R.string.settings_scene_headphones
}

/**
 * El coche, elegido entre los dispositivos de audio enlazados (no se adivina por la clase del
 * dispositivo). Se guarda su dirección; si ya no está enlazado, su nombre lo dice.
 */
@Composable
private fun CarDeviceRow(
    context: SettingsContext,
    home: HomeViewModel,
    choosing: Boolean,
    onChoosing: (Boolean) -> Unit
) {
    val prefs = context.prefs
    val access = context.access
    // Se leen al entrar y al conceder el permiso: los enlazados no cambian mientras se mira la página.
    val paired = remember(access.bluetooth, choosing) { home.pairedAudio() }
    val chosenName = prefs.carDeviceName ?: prefs.carDevice
    // Con la escena encendida y sin coche, la fila avisa de que no se activará y ofrece elegirlo.
    val missingCar = prefs.sceneCar && chosenName == null
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_car_device)),
        leadingIcon = if (missingCar) R.drawable.ic_info else R.drawable.ic_bluetooth,
        subtitle =
            when {
                !access.bluetooth && missingCar -> stringResource(R.string.settings_car_device_needed_permission)

                !access.bluetooth -> stringResource(R.string.settings_needs_bluetooth)

                missingCar -> stringResource(R.string.settings_car_device_needed)

                chosenName == null -> stringResource(R.string.settings_car_device_none)

                paired.none { it.address == prefs.carDevice } ->
                    stringResource(R.string.settings_car_device_missing, chosenName)

                else -> chosenName
            },
        subtitleLines = Int.MAX_VALUE,
        trailing =
            when {
                !access.bluetooth -> stringResource(R.string.settings_allow)
                missingCar -> stringResource(R.string.settings_choose)
                else -> null
            },
        onClick = { if (access.bluetooth) onChoosing(true) else access.onBluetooth() }
    )
    AlisioSheetHost(
        value = if (choosing) Unit else null,
        onDismiss = { onChoosing(false) },
        expanded = { false },
        header = { SheetTitle(stringResource(R.string.settings_car_device)) }
    ) {
        Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
            if (paired.isEmpty()) Note(stringResource(R.string.settings_car_devices_empty))
            paired.forEach { device ->
                ItemRow(
                    title = AnnotatedString(device.name),
                    leadingIcon = R.drawable.ic_bluetooth,
                    selected = device.address == prefs.carDevice,
                    onClick = {
                        context.settings.setCarDevice(device.address, device.name)
                        onChoosing(false)
                    }
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/**
 * El dock del coche, hasta [CAR_DOCK_MAX]. Sin elegir, el Inicio pone Maps y la música; la nota lo
 * dice. Las de música salen primero al elegir: con Maps, son lo que más se usa al volante.
 */
@Composable
private fun CarApps(context: SettingsContext, home: HomeViewModel) {
    val musicPackages = remember { home.musicPackages() }
    SceneApps(
        context = context,
        texts = SceneAppsTexts(
            R.string.settings_car_apps,
            R.plurals.settings_car_apps_hint,
            R.plurals.settings_car_apps_full,
            R.string.settings_car_apps_remove
        ),
        chosenKeys = context.prefs.carApps,
        max = CAR_DOCK_MAX,
        onToggle = context.settings::toggleCarApp,
        onReorder = context.settings::reorderCarApps,
        first = { it.component.packageName in musicPackages }
    )
}

/**
 * El dock de la noche, hasta [NIGHT_DOCK_MAX]. Sin elegir, el Inicio pone lo propuesto
 * (`HomeViewModel.nightSuggestions`: el reloj, la música y una linterna), que sale primero al elegir.
 * Cada cambio pasa la miniatura a la Noche ([onChosen]): el dock nuevo se ve en ella.
 */
@Composable
private fun NightApps(context: SettingsContext, home: HomeViewModel, onChosen: () -> Unit) {
    val suggested by home.nightSuggestions.collectAsStateWithLifecycle()
    val suggestedKeys = suggested.mapTo(HashSet()) { it.key }
    SceneApps(
        context = context,
        texts = SceneAppsTexts(
            R.string.settings_night_apps,
            R.plurals.settings_night_apps_hint,
            R.plurals.settings_night_apps_full,
            R.string.settings_night_apps_remove
        ),
        chosenKeys = context.prefs.nightApps,
        max = NIGHT_DOCK_MAX,
        onToggle = { key ->
            onChosen()
            context.settings.toggleNightApp(key)
        },
        onReorder = { keys ->
            onChosen()
            context.settings.reorderNightApps(keys)
        },
        first = { it.key in suggestedKeys }
    )
}

/** Los textos de un dock de escena: título, nota con el máximo, aviso de lleno y quitar una app. */
private class SceneAppsTexts(
    @StringRes val title: Int,
    @PluralsRes val hint: Int,
    @PluralsRes val full: Int,
    @StringRes val remove: Int
)

/**
 * El dock de una escena: las apps elegidas a la vista (tocar una la quita; mantenerla y arrastrarla
 * la cambia de puesto) y una tesela para añadir, hasta [max]. La hoja de elegir pone primero las de
 * [first]; el orden se fija al abrirla para que una fila no salte bajo el dedo al marcarla.
 *
 * El orden se lleva en local mientras dura el arrastre y se guarda al soltar, como en `StackOrder`:
 * escribir en cada cruce haría saltar la fila con cada respuesta de lo guardado.
 *
 * @param onToggle pone o quita una app; `false` si ya hay [max] y se pide otra.
 * @param onReorder guarda las claves en el orden nuevo.
 */
@Composable
private fun SceneApps(
    context: SettingsContext,
    texts: SceneAppsTexts,
    chosenKeys: List<String>,
    max: Int,
    onToggle: (String) -> Boolean,
    onReorder: (List<String>) -> Unit,
    first: (AppEntry) -> Boolean
) {
    val view = LocalView.current
    var picking by remember { mutableStateOf(false) }
    var limitNotice by remember { mutableStateOf<String?>(null) }
    val byKey = remember(context.apps) { context.apps.associateBy { it.key.toString() } }
    val saved = chosenKeys.filter { it in byKey }
    var order by remember(saved) { mutableStateOf(saved) }
    val chosen = order.mapNotNull(byKey::get)
    val full = pluralStringResource(texts.full, max, max)
    // El gesto vive mientras viva la tesela: lee lo guardado y el guardar de ahora, no los del primer toque.
    val currentSaved by rememberUpdatedState(saved)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    // Ancho real de una tesela: el arrastre cuenta en teselas, también con la letra del sistema grande.
    var tileWidthPx by remember { mutableFloatStateOf(0f) }
    // En un idioma de derecha a izquierda, arrastrar a la derecha es ir hacia el principio.
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    val moveLeft = stringResource(R.string.dock_move_left)
    val moveRight = stringResource(R.string.dock_move_right)

    fun move(key: String, by: Int): Boolean {
        val index = order.indexOf(key)
        val target = index + by
        if (index < 0 || target !in order.indices) return false
        order = order.moved(index, target)
        return true
    }

    SubLabel(stringResource(texts.title))
    Note(pluralStringResource(texts.hint, max, max))
    // Sobre el fondo de muestra del Inicio, donde vive el dock: se ve como quedará.
    @OptIn(ExperimentalSharedTransitionApi::class)
    LookaheadScope {
        AppGrid(
            Modifier
                .padding(top = 8.dp)
                .padding(horizontal = AlisioTokens.Outset)
                .clip(AlisioTokens.CardShape)
                .exampleHomeBackdrop(context.prefs.wallpaperDim)
                .padding(vertical = 4.dp)
        ) {
            chosen.forEach { app ->
                val appKey = app.key.toString()
                key(appKey) {
                    val isDragging = dragging == appKey
                    val animate = LocalAnimationsOn.current
                    // El desplazamiento va fuera de la tesela: dentro, su recorte cortaría el icono al moverlo.
                    Box(
                        Modifier
                            .then(
                                if (!isDragging && animate) {
                                    Modifier.animateBounds(
                                        this@LookaheadScope,
                                        boundsTransform = { _, _ -> AlisioMotion.follow() }
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .onSizeChanged { tileWidthPx = it.width.toFloat() }
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { translationX = if (isDragging) offset else 0f }
                    ) {
                        AppTile(
                            label = app.label,
                            description = stringResource(texts.remove, app.label),
                            interaction =
                                Modifier
                                    .semantics {
                                        // Con una sola app no hay orden que cambiar.
                                        if (order.size > 1) {
                                            customActions =
                                                listOf(
                                                    CustomAccessibilityAction(moveLeft) {
                                                        move(appKey, -direction).also { if (it) onReorder(order) }
                                                    },
                                                    CustomAccessibilityAction(moveRight) {
                                                        move(appKey, direction).also { if (it) onReorder(order) }
                                                    }
                                                )
                                        }
                                    }
                                    // El clic va por fuera del arrastre: el arrastre ve antes el soltar y lo
                                    // consume al acabar, así que mantener y soltar sin mover no quita la app.
                                    .clickable(role = Role.Button) { onToggle(appKey) }
                                    // Con `saved` en las claves: cada guardado crea un `order` nuevo
                                    // (remember(saved)) y el gesto debe escribir en ese, no en el primero.
                                    .pointerInput(appKey, saved) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                AlisioHaptics.dragStart(view)
                                                dragging = appKey
                                                offset = 0f
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                offset += amount.x
                                                // Al pasar de media tesela, la app cambia de puesto y el
                                                // arrastre sigue desde ahí.
                                                val step =
                                                    when {
                                                        tileWidthPx <= 0f -> 0
                                                        offset > tileWidthPx / 2 -> 1
                                                        offset < -tileWidthPx / 2 -> -1
                                                        else -> 0
                                                    }
                                                if (step != 0 && move(appKey, step * direction)) {
                                                    offset -= step * tileWidthPx
                                                    AlisioHaptics.step(view)
                                                }
                                            },
                                            onDragEnd = {
                                                val settledOrder = order
                                                scope.launch {
                                                    animate(offset, 0f, animationSpec = AlisioMotion.follow()) { v, _ ->
                                                        if (dragging == appKey) offset = v
                                                    }
                                                    if (dragging == appKey) {
                                                        dragging = null
                                                        offset = 0f
                                                    }
                                                }
                                                // Sin cambio de puesto no hay nada que guardar.
                                                if (settledOrder != currentSaved) currentOnReorder(settledOrder)
                                            },
                                            onDragCancel = {
                                                order = currentSaved
                                                scope.launch {
                                                    animate(offset, 0f, animationSpec = AlisioMotion.follow()) { v, _ ->
                                                        if (dragging == appKey) offset = v
                                                    }
                                                    if (dragging == appKey) {
                                                        dragging = null
                                                        offset = 0f
                                                    }
                                                }
                                            }
                                        )
                                    },
                            onWallpaper = true
                        ) {
                            Box(Modifier.size(AlisioTokens.DockIconSize)) {
                                AppIcon(app.icon, AlisioTokens.DockIconSize)
                                RemoveBadge(Modifier.align(Alignment.TopEnd))
                            }
                        }
                    }
                }
            }
            if (chosen.size < max) {
                AppTile(
                    label = stringResource(R.string.settings_car_apps_add),
                    description = stringResource(texts.title),
                    interaction = Modifier.clickable(role = Role.Button) { picking = true },
                    onWallpaper = true
                ) { VectorTileIcon(R.drawable.ic_add) }
            }
        }
    }

    val candidates =
        remember(context.apps) { context.apps.filterNot { it.hidden }.sortedByDescending(first) }
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = {
            picking = false
            limitNotice = null
        },
        header = { SheetTitle(stringResource(texts.title)) }
    ) {
        AppPicker(
            items = candidates,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.key.toString() in chosenKeys },
            onPick = {
                if (onToggle(it.key.toString())) {
                    limitNotice = null
                } else {
                    AlisioHaptics.limit(view)
                    limitNotice = full
                }
            },
            modifier = Modifier.weight(1f),
            multiple = true,
            pinned = limitNotice?.let { msg -> { Note(msg) } }
        )
    }
}

private val RemoveBadgeSize = 20.dp
private val RemoveBadgeOffset = 5.dp

/** La esquina de quitar una app fijada en la escena, decorativa; la acción va en la tesela. */
@Composable
private fun RemoveBadge(modifier: Modifier = Modifier) {
    Box(
        modifier
            .offset(x = RemoveBadgeOffset, y = -RemoveBadgeOffset)
            .size(RemoveBadgeSize)
            .background(AlisioTokens.Surface, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_close),
            contentDescription = null,
            tint = AlisioTokens.Text,
            modifier = Modifier.size(12.dp)
        )
    }
}
