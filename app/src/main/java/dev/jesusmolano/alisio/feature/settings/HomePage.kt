package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.gesture.GestureAction
import dev.jesusmolano.alisio.core.gesture.HomeAction
import dev.jesusmolano.alisio.core.gesture.HomeGesture
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.TraceRailSample
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Muestra de Trazo: cinco letras del índice real y, a su izquierda, tres apps pequeñas.
private const val TRACE_SAMPLE_LETTERS = 5
private const val TRACE_SAMPLE_APPS = 3
private val TraceSampleIcon = 28.dp
private val TraceSampleGap = 8.dp

/**
 * Inicio: lo que se ve en la pantalla de inicio fuera de Ahora (la hora, la fecha, la línea bajo la
 * hora, las notas y el reproductor), con la hora primero. Todo se ve aparecer y desaparecer en la
 * miniatura de arriba. Ahora ([NowPage]), el dock ([DockPage]) y los gestos ([GesturesPage]) tienen
 * su página.
 *
 * @param home de dónde salen el tiempo y la app de música.
 * @param gemini si Gemini Nano está, para el estado de los enlaces al panel de Gemini.
 * @param onOpenGemini abre el panel de Gemini en una sección: las opciones de Gemini de cada grupo
 *   están allí, y aquí solo su enlace al final del grupo.
 */
@Composable
internal fun HomePage(
    context: SettingsContext,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit
) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val musicApp by home.musicApp.collectAsStateWithLifecycle()
    // La pieza de música y el reproductor leen las notificaciones. Sin ese acceso, la fila que lo pide
    // sale una sola vez en la página, en el primer grupo que lo necesita (AJUSTES §4.2).
    val missingNotifications = !access.notifications
    val askInGlance = missingNotifications && GlanceItem.MUSIC in prefs.glance
    val askInMusic = missingNotifications && !askInGlance

    SettingsGroup(stringResource(R.string.settings_clock), first = true, id = "home.clock") {
        ClockChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_date_style), id = "home.date") {
        DateChoices(context)
    }

    // La excepción a «unas seis filas por grupo»: es una lista ordenable con «subir», y partirla
    // rompería el orden. Lleva dentro las opciones de Batería y Tiempo como sub-etiquetas.
    SettingsGroup(stringResource(R.string.settings_glance), id = "home.glance") {
        GlanceChoices(context, home, askNotifications = askInGlance)
    }

    SettingsGroup(stringResource(R.string.settings_section_notes), id = "home.notes") {
        SettingAnchor("home.home_notes") { NotesOption(context) }
        SettingAnchor("home.note_actions") { NoteActionsOption(context) }
        SettingAnchor("home.note_strike") { NoteStrikeOption(context) }
        GeminiLink(
            R.string.settings_gemini_link_notes,
            GeminiSection.NOTES,
            listOf(GeminiFeature.NOTES),
            prefs,
            gemini,
            onOpenGemini
        )
    }

    SettingsGroup(stringResource(R.string.settings_music), id = "home.music") {
        if (askInMusic) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        DependentSwitch(
            title = R.string.settings_player,
            icon = R.drawable.ic_play,
            on = prefs.playerEnabled,
            met = access.notifications,
            onToggle = { settings.togglePlayer() },
            modifier = Modifier.settingAnchor("home.player")
        )
        SettingAnchor("home.music_app") { MusicAppOption(context, musicApp, home::musicPackages) }
    }
}

/**
 * Gestos: lo que hace el dedo sobre el Inicio. Sale de Inicio porque allí ya no cabía sin volverse
 * un listado largo. No lleva miniatura: los gestos no se ven; el índice de Trazo se elige en sus
 * propias teselas. Deslizar sobre el dock está en [DockPage]: aquí solo va su enlace.
 */
@Composable
internal fun GesturesPage(context: SettingsContext) {
    val prefs = context.prefs
    val access = context.access
    val openFocus = LocalOpenSettingFocus.current

    SettingsGroup(stringResource(R.string.settings_section_on_home), first = true, id = "gestures.home") {
        // Bloquear y bajar las notificaciones los ejecuta el servicio: su fila solo sale si algún
        // gesto los tiene y falta.
        val needsService =
            prefs.gestureActions.uses(HomeAction.LOCK) || prefs.gestureActions.uses(HomeAction.NOTIFICATIONS)
        if (needsService && !access.accessibility) {
            RequirementRow(R.string.settings_needs_accessibility, access.onAccessibility)
        }
        GestureActionRows(context)
        // Un enlace y no una opción: deslizar sobre el dock vive en Dock (AJUSTES §1, «un solo sitio»).
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gesture_dock_link)),
            leadingIcon = R.drawable.ic_dock,
            subtitle = stringResource(R.string.settings_dock),
            trailing = stringResource(R.string.settings_open),
            onClick = { openFocus("dock.gestures") }
        )
    }

    SettingsGroup(stringResource(R.string.settings_trace), id = "gestures.trace") {
        SettingAnchor("gestures.draw_initial") { DrawInitialOption(context) }
        SettingAnchor("gestures.trace_rail") {
            SubLabel(stringResource(R.string.settings_trace_rail))
            TraceChoices(context)
        }
        SettingAnchor("gestures.trace_hold") { TraceHoldChoices(context) }
    }

    SettingsGroup(stringResource(R.string.settings_haptics), id = "gestures.touch") {
        SettingAnchor("gestures.haptics") { HapticChoices(prefs.haptics, context.settings::setHaptics) }
    }
}

/**
 * Una fila por gesto asignable con lo que hace ahora (su icono, o el de la app elegida, y su nombre);
 * tocarla abre una hoja con las acciones de Alisio fijadas arriba y debajo todas las apps. Las ocultas
 * no salen: abrirlas con un gesto se saltaría su candado.
 */
@Composable
private fun GestureActionRows(context: SettingsContext) {
    val actions = context.prefs.gestureActions
    val service = context.access.accessibility
    val apps = remember(context.apps) { context.apps.filter { !it.hidden } }
    val byKey = remember(apps) { apps.associateBy { it.key.toString() } }
    var choosing by remember { mutableStateOf<HomeGesture?>(null) }

    HomeGesture.entries.forEach { gesture ->
        val chosen = actions[gesture]
        val app = chosen.app?.takeIf { chosen.action == HomeAction.APP }?.let(byKey::get)
        val label =
            when {
                chosen.action != HomeAction.APP -> stringResource(chosen.action.labelRes())
                app != null -> app.label
                else -> stringResource(R.string.settings_gesture_app_missing)
            }
        ItemRow(
            title = AnnotatedString(stringResource(gesture.titleRes())),
            icon = app?.icon,
            leadingIcon = chosen.action.iconRes().takeIf { app == null },
            subtitle =
                if (chosen.action.needsService && !service) {
                    stringResource(R.string.settings_gesture_needs_service, label)
                } else {
                    label
                },
            subtitleLines = 2,
            trailing = stringResource(R.string.settings_change),
            onClick = { choosing = gesture },
            modifier = Modifier.settingAnchor("gestures." + gesture.optionName())
        )
    }

    val gesture = choosing ?: return
    val current = actions[gesture]
    fun choose(action: GestureAction) {
        context.settings.setGestureAction(gesture, action)
        choosing = null
    }
    AppPickerSheet(
        title = stringResource(gesture.titleRes()),
        items = apps,
        key = { it.key.toString() },
        label = AppEntry::label,
        icon = { it.icon },
        chosen = { current.action == HomeAction.APP && current.app == it.key.toString() },
        onPick = { choose(GestureAction(HomeAction.APP, it.key.toString())) },
        onDismiss = { choosing = null }
    ) {
        HomeAction.entries.filter { it != HomeAction.APP }.forEach { action ->
            ItemRow(
                title = AnnotatedString(stringResource(action.labelRes())),
                leadingIcon = action.iconRes(),
                subtitle = stringResource(R.string.settings_needs_accessibility).takeIf {
                    action.needsService &&
                        !service
                },
                selected = current.action == action,
                onClick = { choose(GestureAction(action)) }
            )
        }
    }
}

/** El nombre de la opción de cada gesto en el registro: `gestures.<nombre>`. */
private fun HomeGesture.optionName(): String = name.lowercase()

private fun HomeGesture.titleRes(): Int = when (this) {
    HomeGesture.DOUBLE_TAP -> R.string.settings_gesture_double_tap
    HomeGesture.SWIPE_DOWN -> R.string.settings_gesture_swipe_down
    HomeGesture.LONG_PRESS -> R.string.settings_gesture_long_press
    HomeGesture.PINCH -> R.string.settings_gesture_pinch
}

private fun HomeAction.labelRes(): Int = when (this) {
    HomeAction.NONE -> R.string.settings_gesture_action_none
    HomeAction.LOCK -> R.string.settings_gesture_action_lock
    HomeAction.NOTIFICATIONS -> R.string.settings_gesture_action_notifications
    HomeAction.SEARCH -> R.string.settings_gesture_action_search
    HomeAction.ZONES -> R.string.settings_gesture_action_zones
    HomeAction.SETTINGS -> R.string.settings_gesture_action_settings
    HomeAction.APP -> R.string.settings_gesture_app_missing
}

private fun HomeAction.iconRes(): Int = when (this) {
    HomeAction.NONE -> R.drawable.ic_close
    HomeAction.LOCK -> R.drawable.ic_lock
    HomeAction.NOTIFICATIONS -> R.drawable.ic_notifications
    HomeAction.SEARCH -> R.drawable.ic_search
    HomeAction.ZONES -> R.drawable.ic_zones
    HomeAction.SETTINGS -> R.drawable.ic_settings
    HomeAction.APP -> R.drawable.ic_apps
}

/**
 * Qué hace Trazo al quedarse quieto sobre una app y soltar: dos teselas con una app real; la de
 * opciones lleva la pista que sale en el trazo, la otra solo la app, que es lo que se abre.
 */
@Composable
private fun TraceHoldChoices(context: SettingsContext) {
    val sample = remember(context.apps) { context.apps.firstOrNull { !it.hidden } }
    SubLabel(stringResource(R.string.settings_trace_hold))
    ChoiceRow(2) { tile ->
        listOf(true, false).forEach { menu ->
            PreviewChoice(
                label =
                    stringResource(
                        if (menu) R.string.settings_trace_hold_menu else R.string.settings_trace_hold_open
                    ),
                selected = context.prefs.traceHoldMenu == menu,
                onClick = { context.settings.setTraceHoldMenu(menu) },
                modifier = tile,
                backdrop = Modifier.exampleHomeBackdrop(context.prefs.wallpaperDim)
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(TraceSampleGap)
                ) {
                    sample?.let { AppIcon(it.icon, TraceSampleIcon) }
                    if (menu) {
                        Text(
                            text = stringResource(R.string.trace_hint_options),
                            style = MaterialTheme.typography.labelMedium,
                            color = AlisioTokens.TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Cuándo se ve el índice de Trazo: tres teselas con el borde derecho del Inicio dibujado con las
 * letras reales y, al lado, las primeras apps, para que se lea como un trozo del Inicio.
 */
@Composable
private fun TraceChoices(context: SettingsContext) {
    val letters =
        remember(context.apps) {
            context.apps.filterNot { it.hidden }.toSections { it.label }.take(TRACE_SAMPLE_LETTERS).map { it.letter }
        }
    val sample = remember(context.apps) { context.apps.take(TRACE_SAMPLE_APPS) }
    ChoiceRow(TraceRail.entries.size) { tile ->
        TraceRail.entries.forEach { mode ->
            PreviewChoice(
                label =
                    stringResource(
                        when (mode) {
                            TraceRail.ALWAYS -> R.string.settings_trace_always
                            TraceRail.EDGE -> R.string.settings_trace_edge
                            TraceRail.NEVER -> R.string.settings_trace_never
                        }
                    ),
                selected = context.prefs.traceRail == mode,
                onClick = { context.settings.setTraceRail(mode) },
                modifier = tile,
                // El índice vive sobre el fondo de pantalla: la tesela lleva el fondo de muestra del Inicio.
                backdrop = Modifier.exampleHomeBackdrop(context.prefs.wallpaperDim)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TraceSampleGap)) {
                        sample.forEach { AppIcon(it.icon, TraceSampleIcon) }
                    }
                    TraceRailSample(letters, mode)
                }
            }
        }
    }
}
