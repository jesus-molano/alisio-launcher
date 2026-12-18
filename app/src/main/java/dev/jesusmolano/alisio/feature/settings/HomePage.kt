package dev.jesusmolano.alisio.feature.settings

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.feature.home.DockSlot
import dev.jesusmolano.alisio.feature.home.DockSlotIcon
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.PlayerBar
import dev.jesusmolano.alisio.feature.home.TraceRailSample
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Muestra de Trazo: tres letras del índice real y, a su izquierda, dos apps pequeñas; va dos veces
// por tesela (en reposo y con el dedo), así que cada mitad es corta.
private const val TRACE_SAMPLE_LETTERS = 3
private const val TRACE_SAMPLE_APPS = 2
private val TraceSampleIcon = 28.dp
private val TraceEdgeIcon = 20.dp
private val TraceSampleGap = 8.dp
private val TraceFinger = 14.dp
private const val TRACE_FINGER_ALPHA = 0.8f

// «Ver opciones»: la hoja pequeña junto al icono, con filas de una barra de 6 dp y un dibujo de 12 dp.
private val HoldSheetWidth = 52.dp
private val HoldSheetPadding = 4.dp
private val HoldSheetIcon = 12.dp
private val HoldSheetBar = 6.dp

// «Abrir la app»: un móvil a escala, lleno del color de la app.
private val PhoneSampleWidth = 40.dp
private val PhoneSampleHeight = 64.dp
private val PhoneSampleStroke = 1.5.dp
private val PhoneSampleShape = RoundedCornerShape(8.dp)

// El pie del Inicio de las teselas del reproductor: tres iconos del dock, a la mitad de su tamaño.
private const val FOOT_SAMPLE_ICONS = 3
private const val FOOT_SCALE = 0.5f
private val FootSampleHeight = 88.dp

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
        // Las notas salen bajo la línea de piezas, que queda fuera de la miniatura plegada: cualquier
        // toque en sus filas la despliega un momento.
        Column(Modifier.onAnyTap { context.revealPreview() }) {
            SettingAnchor("home.home_notes") { NotesOption(context) }
            SettingAnchor("home.note_actions") { NoteActionsOption(context) }
            SettingAnchor("home.note_strike") { NoteStrikeOption(context) }
        }
        InlineGeminiToggle(
            toggleTitle = R.string.settings_note_actions_gemini,
            toggleHint = R.string.settings_note_actions_gemini_hint,
            linkTitle = R.string.settings_gemini_link_notes,
            section = GeminiSection.NOTES,
            feature = GeminiFeature.NOTES,
            on = prefs.noteActionsGemini,
            met = prefs.homeNotes && prefs.noteActions,
            onToggle = context.settings::toggleNoteActionsGemini,
            prefs = prefs,
            gemini = gemini,
            onOpenGemini = onOpenGemini
        )
    }

    SettingsGroup(stringResource(R.string.settings_music), id = "home.music") {
        if (askInMusic) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        SettingAnchor("home.player") {
            SubLabel(stringResource(R.string.settings_player))
            PlayerChoices(context, musicApp)
        }
        SettingAnchor("home.music_app") { MusicAppOption(context, musicApp, home::musicPackages) }
    }
}

/**
 * Con reproductor o sin él: dos teselas con el pie del Inicio a escala (el reproductor de muestra con
 * la app de música y tres iconos del dock). Elegir despliega la miniatura por abajo, donde sale.
 *
 * @param musicApp la app de música que se usa ahora: su icono y su nombre van en el reproductor.
 */
@Composable
private fun PlayerChoices(context: SettingsContext, musicApp: AppEntry?) {
    val sampleTitle = stringResource(R.string.settings_preview_track)
    val sampleArtist = stringResource(R.string.settings_preview_artist)
    val player =
        remember(musicApp, sampleTitle, sampleArtist) {
            NowPlaying(
                packageName = "",
                appLabel = musicApp?.label ?: sampleArtist,
                title = sampleTitle,
                artist = null,
                art = null,
                playing = true,
                canSkip = true
            )
        }
    val dock = context.dock.take(FOOT_SAMPLE_ICONS)
    SwitchChoices(
        checked = context.prefs.playerEnabled,
        onCheckedChange = {
            context.settings.togglePlayer()
            context.revealPreview(PreviewAnchor.BOTTOM)
        },
        offLabel = stringResource(R.string.settings_player_off),
        onLabel = stringResource(R.string.settings_player_on),
        enabled = context.access.notifications,
        previewHeight = FootSampleHeight
    ) { on ->
        Box(
            Modifier
                .matchParentSize()
                .clip(AlisioTokens.RowShape)
                .exampleHomeBackdrop(context.prefs.wallpaperDim)
        ) {
            // El pie a la mitad, como la miniatura: a escala 1 el reproductor no cabe en media fila.
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density * FOOT_SCALE, density.fontScale)) {
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (on) {
                        PlayerBar(
                            player = player,
                            appIcon = musicApp?.icon,
                            onOpen = {},
                            onToggle = {},
                            onNext = {},
                            onHide = {},
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        repeat(FOOT_SAMPLE_ICONS) { position ->
                            DockSlotIcon(dock.getOrElse(position) { DockSlot.Empty }, AlisioTokens.DockIconSize)
                        }
                    }
                }
            }
            // Encima del pie: sus botones son de muestra y el toque es para la tesela.
            Spacer(Modifier.matchParentSize().exampleShield())
        }
    }
}

/**
 * Llama a [onTap] con cada toque dentro, sin quitárselo a lo de dentro: escucha en la pasada inicial y
 * no consume nada. Un arrastre (desplazar la página) no cuenta.
 */
private fun Modifier.onAnyTap(onTap: () -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
        if ((up.position - down.position).getDistance() < viewConfiguration.touchSlop) onTap()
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

/**
 * Qué hace Trazo al quedarse quieto sobre una app y soltar: dos teselas con una app real. La de
 * opciones dibuja el icono con una hoja pequeña de tres filas y la pista que sale en el trazo; la de
 * abrir, el icono dentro de un móvil lleno de su color, que es lo que pasa al soltar.
 */
@Composable
private fun TraceHoldChoices(context: SettingsContext) {
    val sample = remember(context.apps) { context.apps.firstOrNull { !it.hidden } }
    // El color medio del icono: el de la app que se abre, sin pedir nada al sistema.
    val appColor = remember(sample) { sample?.icon?.let { averageColor(it) } }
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
                    if (menu) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            sample?.let { AppIcon(it.icon, TraceSampleIcon) }
                            Spacer(Modifier.width(TraceSampleGap))
                            HoldMenuSample()
                        }
                    } else {
                        Box(
                            Modifier
                                .size(PhoneSampleWidth, PhoneSampleHeight)
                                .background(appColor ?: AlisioTokens.Plate, PhoneSampleShape)
                                .border(PhoneSampleStroke, AlisioTokens.Text, PhoneSampleShape),
                            contentAlignment = Alignment.Center
                        ) { sample?.let { AppIcon(it.icon, TraceSampleIcon) } }
                    }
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

/** La hoja de opciones de la muestra de Trazo: tres filas, cada una con su dibujo y una barra. */
@Composable
private fun HoldMenuSample() {
    val shape = AlisioTokens.RowShape
    Column(
        Modifier
            .width(HoldSheetWidth)
            .background(AlisioTokens.Fill, shape)
            .padding(HoldSheetPadding),
        verticalArrangement = Arrangement.spacedBy(HoldSheetPadding)
    ) {
        listOf(R.drawable.ic_info, R.drawable.ic_swipe_up, R.drawable.ic_close).forEach { icon ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = AlisioTokens.TextSecondary,
                    modifier = Modifier.size(HoldSheetIcon)
                )
                Spacer(Modifier.width(HoldSheetPadding))
                Box(
                    Modifier
                        .weight(1f)
                        .height(HoldSheetBar)
                        .background(AlisioTokens.TextSecondary, AlisioTokens.PillShape)
                )
            }
        }
    }
}

/** El color medio de [icon]: el sistema lo reduce a un solo píxel. */
private fun averageColor(icon: Bitmap): Color = Color(Bitmap.createScaledBitmap(icon, 1, 1, true).getPixel(0, 0))

/**
 * Cuándo se ve el índice de Trazo: cada tesela dibuja el borde derecho del Inicio dos veces, en reposo
 * arriba y con el dedo en el borde abajo, con las letras reales y las primeras apps al lado. «Al tocar»
 * deja el borde vacío en reposo y marca el dedo en acento abajo.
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
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(TraceSampleGap)
                ) {
                    TraceEdgeSample(
                        sample,
                        letters,
                        rail = if (mode ==
                            TraceRail.ALWAYS
                        ) {
                            mode
                        } else {
                            null
                        },
                        finger = false
                    )
                    // Con el dedo en el borde: Siempre y Al tocar enseñan el índice con su lupa; Nunca, nada.
                    TraceEdgeSample(
                        sample,
                        letters,
                        rail = TraceRail.EDGE.takeIf { mode != TraceRail.NEVER },
                        finger = mode == TraceRail.EDGE
                    )
                }
            }
        }
    }
}

/**
 * Un trozo del borde derecho del Inicio: las apps a la izquierda y el índice ([rail]) o, sin él, su
 * hueco vacío. Con [finger], la marca del dedo en acento sobre la letra del medio.
 */
@Composable
private fun TraceEdgeSample(sample: List<AppEntry>, letters: List<String>, rail: TraceRail?, finger: Boolean) {
    val accent = AlisioTokens.Accent
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(TraceSampleGap)) {
            sample.forEach { AppIcon(it.icon, TraceEdgeIcon) }
        }
        Box(contentAlignment = Alignment.Center) {
            if (rail != null) {
                TraceRailSample(letters, rail)
            } else {
                // El sitio del índice, vacío: la fila no cambia de ancho entre una tesela y otra.
                TraceRailSample(letters, TraceRail.ALWAYS, Modifier.alpha(0f))
            }
            if (finger) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .size(TraceFinger)
                        .background(accent.copy(alpha = TRACE_FINGER_ALPHA), CircleShape)
                )
            }
        }
    }
}
