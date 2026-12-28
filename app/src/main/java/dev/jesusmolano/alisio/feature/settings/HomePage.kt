package dev.jesusmolano.alisio.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.gesture.GestureAction
import dev.jesusmolano.alisio.core.gesture.HomeAction
import dev.jesusmolano.alisio.core.gesture.HomeGesture
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.PreviewAnchor
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.WordChoices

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
    val access = context.access
    val musicApp by home.musicApp.collectAsStateWithLifecycle()
    // La pieza de música y el reproductor leen las notificaciones. Sin ese acceso, la fila que lo pide
    // sale una sola vez en la página, en el primer grupo que lo necesita (AJUSTES §4.2).
    val missingNotifications = !access.notifications
    val askInGlance = missingNotifications && GlanceItem.MUSIC in prefs.glance
    val askInMusic = missingNotifications && !askInGlance

    SettingsGroup(stringResource(R.string.settings_clock), first = true, id = "home.clock") {
        ClockStyleChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_clock_behavior), id = "home.clock_behavior") {
        ClockBehaviorChoices(context)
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
            title = R.string.settings_gemini_link_notes,
            section = GeminiSection.NOTES,
            features = listOf(GeminiFeature.NOTES),
            prefs = prefs,
            gemini = gemini,
            onOpen = onOpenGemini
        )
    }

    SettingsGroup(stringResource(R.string.settings_music), id = "home.music") {
        if (askInMusic) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        DependentSwitch(
            title = R.string.settings_player,
            icon = R.drawable.ic_play,
            on = prefs.playerEnabled,
            met = access.notifications,
            onToggle = {
                context.settings.togglePlayer()
                context.revealPreview(PreviewAnchor.BOTTOM)
            },
            subtitle =
                stringResource(
                    if (prefs.playerEnabled) R.string.settings_player_on else R.string.settings_player_off
                ),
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
        SettingReveal(visible = needsService && !access.accessibility) {
            RequirementRow(R.string.settings_needs_accessibility, access.onAccessibility)
        }
        GestureActionRows(context)
        // Un enlace y no una opción: deslizar sobre el dock vive en Dock (AJUSTES §1, «un solo sitio»).
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gesture_dock_link)),
            leadingIcon = R.drawable.ic_dock,
            subtitle = stringResource(R.string.settings_dock),
            onClickLabel = stringResource(R.string.settings_open),
            onClick = { openFocus("dock.gestures") }
        )
    }

    SettingsGroup(stringResource(R.string.settings_trace), id = "gestures.trace") {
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
            onClickLabel = stringResource(R.string.settings_change),
            onClick = { choosing = gesture },
            modifier = Modifier.settingAnchor("gestures." + gesture.optionName())
        )
    }

    AlisioSheetHost(
        value = choosing,
        onDismiss = { choosing = null },
        header = { gesture -> SheetTitle(stringResource(gesture.titleRes())) }
    ) { gesture ->
        val current = actions[gesture]
        fun choose(action: GestureAction) {
            context.settings.setGestureAction(gesture, action)
            choosing = null
        }
        AppPicker(
            items = apps,
            key = { it.key.toString() },
            label = AppEntry::label,
            icon = { it.icon },
            chosen = { current.action == HomeAction.APP && current.app == it.key.toString() },
            onPick = { choose(GestureAction(HomeAction.APP, it.key.toString())) },
            modifier = Modifier.weight(1f)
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
    HomeAction.TODAY -> R.string.settings_gesture_action_today
    HomeAction.ASSISTANT -> R.string.settings_gesture_action_assistant
    HomeAction.SETTINGS -> R.string.settings_gesture_action_settings
    HomeAction.APP -> R.string.settings_gesture_app_missing
}

private fun HomeAction.iconRes(): Int = when (this) {
    HomeAction.NONE -> R.drawable.ic_close
    HomeAction.LOCK -> R.drawable.ic_lock
    HomeAction.NOTIFICATIONS -> R.drawable.ic_notifications
    HomeAction.SEARCH -> R.drawable.ic_search
    HomeAction.ZONES -> R.drawable.ic_zones
    HomeAction.TODAY -> R.drawable.ic_event
    HomeAction.ASSISTANT -> R.drawable.ic_auto_awesome
    HomeAction.SETTINGS -> R.drawable.ic_settings
    HomeAction.APP -> R.drawable.ic_apps
}

/** Qué hace Trazo al quedarse quieto sobre una app y soltar: enseñar sus opciones o abrirla. */
@Composable
private fun TraceHoldChoices(context: SettingsContext) {
    SubLabel(stringResource(R.string.settings_trace_hold))
    WordChoices(listOf(true, false), context.prefs.traceHoldMenu, context.settings::setTraceHoldMenu) {
        stringResource(if (it) R.string.settings_trace_hold_menu else R.string.settings_trace_hold_open)
    }
}

/** Cuándo se ven las letras de Trazo: siempre, solo con el dedo en el borde o nunca. */
@Composable
private fun TraceChoices(context: SettingsContext) {
    WordChoices(TraceRail.entries, context.prefs.traceRail, context.settings::setTraceRail) { mode ->
        stringResource(
            when (mode) {
                TraceRail.ALWAYS -> R.string.settings_trace_always
                TraceRail.EDGE -> R.string.settings_trace_edge
                TraceRail.NEVER -> R.string.settings_trace_never
            }
        )
    }
}
