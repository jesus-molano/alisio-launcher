package dev.jesusmolano.alisio.feature.settings

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.scene.CAR_DOCK_MAX
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.hideableAtNight
import dev.jesusmolano.alisio.core.theme.nightAccentIndex
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.icon
import dev.jesusmolano.alisio.feature.home.minuteText
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.nightAccentColor

// El dibujo de cada tesela de la vista previa: la escena se ve en la miniatura de arriba.
private val SceneTileIcon = 40.dp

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

    // El preámbulo, sin título: qué son las escenas y las teselas que eligen qué enseña la miniatura.
    SettingsGroup(null, first = true, id = "scenes.top") {
        Note(stringResource(R.string.settings_scenes_hint))
        Spacer(Modifier.height(8.dp))
        val kinds = listOf(null, SceneKind.CAR, SceneKind.NIGHT, SceneKind.HEADPHONES)
        ChoiceRow(count = kinds.size, shown = kinds.indexOf(preview).coerceAtLeast(0)) { tile ->
            kinds.forEach { kind ->
                PreviewChoice(
                    label = stringResource(kind?.title() ?: R.string.settings_scene_preview_normal),
                    selected = preview == kind,
                    onClick = { onPreview(kind) },
                    modifier = tile
                ) { VectorTileIcon(kind?.icon() ?: R.drawable.ic_home, size = SceneTileIcon) }
            }
        }
    }

    // Las opciones de cada escena salen con ella encendida o con su tesela elegida: si no, la
    // miniatura enseñaría (el dock del coche, el tono de la noche) algo que no se puede cambiar.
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
            subtitle = stringResource(R.string.settings_scene_car_hint),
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
        if (prefs.sceneCar || preview == SceneKind.CAR) {
            SettingAnchor("scenes.car_device") { CarDeviceRow(context, home, choosingCar) { choosingCar = it } }
            SettingAnchor("scenes.car_apps") { CarApps(context, home) }
        }
    }

    SettingsGroup(stringResource(R.string.settings_scene_night), id = "scenes.night") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_scene_night_on)),
            leadingIcon = R.drawable.ic_weather_clear_night,
            subtitle = stringResource(R.string.settings_scene_night_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.sceneNight,
            onClick = {
                if (!prefs.sceneNight) onPreview(SceneKind.NIGHT)
                settings.toggleSceneNight()
            }
        )
        if (prefs.sceneNight || preview == SceneKind.NIGHT) {
            SettingAnchor("scenes.night_hours") {
                SubLabel(stringResource(R.string.settings_night_hours))
                NightHours(context)
            }
            NightToneLink(context)
            SettingAnchor("scenes.night_hidden") { NightIslands(context, zones) }
        }
    }

    SettingsGroup(stringResource(R.string.settings_scene_headphones), id = "scenes.headphones") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_scene_headphones_on)),
            leadingIcon = R.drawable.ic_headphones,
            subtitle = stringResource(R.string.settings_scene_headphones_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.sceneHeadphones,
            onClick = {
                if (!prefs.sceneHeadphones) onPreview(SceneKind.HEADPHONES)
                settings.toggleSceneHeadphones()
            }
        )
        // Sin el permiso no se sabe qué hay conectado: la escena encendida no haría nada.
        if (prefs.sceneHeadphones && !context.access.bluetooth) {
            RequirementRow(R.string.settings_needs_bluetooth, context.access.onBluetooth)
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

// Las horas que se ofrecen: las noches de verdad empiezan y acaban por aquí. Más finas no hacen falta.
private val NightStarts = listOf(21, 22, 23, 0).map { it * 60 }
private val NightEnds = listOf(6, 7, 8).map { it * 60 }

/** Desde y hasta, con chips de horas fijas en el formato de hora elegido. */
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
    }
}

private val NightLabelWidth = 64.dp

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
    if (choosing) {
        AlisioSheet(onDismiss = { onChoosing(false) }, expanded = false) {
            SheetTitle(stringResource(R.string.settings_car_device))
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
}

/**
 * El dock del coche: las apps elegidas a la vista (tocar una la quita) y una tesela para añadir,
 * hasta [CAR_DOCK_MAX]. Sin elegir, el Inicio pone Maps y la música; la nota lo dice.
 */
@Composable
private fun CarApps(context: SettingsContext, home: HomeViewModel) {
    val prefs = context.prefs
    val settings = context.settings
    val android = LocalContext.current
    val view = LocalView.current
    var picking by remember { mutableStateOf(false) }
    val byKey = remember(context.apps) { context.apps.associateBy { it.key.toString() } }
    val chosen = prefs.carApps.mapNotNull(byKey::get)
    val musicPackages = remember { home.musicPackages() }
    val full = pluralStringResource(R.plurals.settings_car_apps_full, CAR_DOCK_MAX, CAR_DOCK_MAX)

    SubLabel(stringResource(R.string.settings_car_apps))
    Note(pluralStringResource(R.plurals.settings_car_apps_hint, CAR_DOCK_MAX, CAR_DOCK_MAX))
    AppGrid(Modifier.padding(top = 8.dp)) {
        chosen.forEach { app ->
            AppTile(
                label = app.label,
                description = stringResource(R.string.settings_car_apps_remove, app.label),
                interaction = Modifier.clickable(role = Role.Button) { settings.toggleCarApp(app.key.toString()) }
            ) {
                Box(Modifier.size(AlisioTokens.DockIconSize)) {
                    AppIcon(app.icon, AlisioTokens.DockIconSize)
                    RemoveBadge(Modifier.align(Alignment.TopEnd))
                }
            }
        }
        if (chosen.size < CAR_DOCK_MAX) {
            AppTile(
                label = stringResource(R.string.settings_car_apps_add),
                description = stringResource(R.string.settings_car_apps),
                interaction = Modifier.clickable(role = Role.Button) { picking = true }
            ) { VectorTileIcon(R.drawable.ic_add) }
        }
    }

    if (picking) {
        // Las de música primero: con Maps, son lo que más se usa al volante. El orden se fija al
        // abrir la hoja para que una fila no salte bajo el dedo al marcarla.
        val candidates =
            remember(context.apps) {
                context.apps.filterNot { it.hidden }.sortedByDescending { it.component.packageName in musicPackages }
            }
        AppPickerSheet(
            title = stringResource(R.string.settings_car_apps),
            items = candidates,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.key.toString() in prefs.carApps },
            onPick = {
                if (!settings.toggleCarApp(it.key.toString())) {
                    AlisioHaptics.limit(view)
                    Toast.makeText(android, full, Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}
