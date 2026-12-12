package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import dev.jesusmolano.alisio.core.now.CALL_BACK_WINDOW_MILLIS
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.now.PLACE_CELL_METERS
import dev.jesusmolano.alisio.core.pause.pausedFirst
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.HomeAnchor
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
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

// Muestra de Trazo: cinco letras del índice real y, a su izquierda, tres apps pequeñas.
private const val TRACE_SAMPLE_LETTERS = 5
private const val TRACE_SAMPLE_APPS = 3
private val TraceSampleIcon = 28.dp
private val TraceSampleGap = 8.dp

// Más alto que cualquier pantalla: pide que el grupo quede arriba y no solo asomando por abajo.
private const val ANCHOR_REVEAL_HEIGHT = 100_000f

/** Un grupo de Inicio al que puede llevar una fila «Necesita…» del panel de Gemini ([HomeAnchor]). */
@Composable
private fun AnchoredGroup(
    anchor: HomeAnchor,
    requesters: Map<HomeAnchor, BringIntoViewRequester>,
    title: String,
    content: @Composable () -> Unit
) {
    Column(Modifier.bringIntoViewRequester(requesters.getValue(anchor))) {
        SettingsGroup(title, content = content)
    }
}

/**
 * Inicio: lo que se ve en la pantalla de inicio (Ahora, la hora, la línea bajo ella, las notas y el
 * reproductor). Todo se ve aparecer y desaparecer en la miniatura de arriba. El dock tiene su página
 * ([DockPage]) y los gestos la suya ([GesturesPage]).
 *
 * @param home de dónde salen las sugerencias silenciadas, el tiempo y la app de música.
 * @param gemini si Gemini Nano está, para el estado de los enlaces al panel de Gemini.
 * @param onOpenGemini abre el panel de Gemini en una sección: las opciones de Gemini de cada grupo
 *   están allí, y aquí solo su enlace al final del grupo.
 * @param anchor el grupo que se deja arriba al entrar desde una fila «Necesita…» del panel de Gemini;
 *   `null` empieza arriba del todo.
 */
@Composable
internal fun HomePage(
    context: SettingsContext,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit,
    anchor: HomeAnchor? = null
) {
    val requesters = remember { HomeAnchor.entries.associateWith { BringIntoViewRequester() } }
    // Una sola vez al entrar, como GeminiPage con su sección: después manda el dedo.
    LaunchedEffect(Unit) {
        val target = anchor ?: return@LaunchedEffect
        // Tras el primer fotograma, cuando la página ya está medida.
        withFrameNanos {}
        requesters.getValue(target).bringIntoView(Rect(Offset.Zero, Size(1f, ANCHOR_REVEAL_HEIGHT)))
    }
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val silenced by home.silencedSuggestions.collectAsStateWithLifecycle()
    val musicApp by home.musicApp.collectAsStateWithLifecycle()
    // En Curso, las respuestas rápidas, la pieza de música y el reproductor leen las notificaciones. Sin ese acceso, la fila
    // que lo pide sale una sola vez en la página, en el primer grupo que lo necesita: tres filas
    // iguales serían ruido.
    val missingNotifications = !access.notifications
    val askInNow = missingNotifications && prefs.nowEnabled
    val askInMessages = missingNotifications && !askInNow
    val askInGlance = missingNotifications && !askInNow && !askInMessages && GlanceItem.MUSIC in prefs.glance
    val askInMusic = missingNotifications && !askInNow && !askInMessages && !askInGlance

    SettingsGroup(stringResource(R.string.settings_section_now), first = true) {
        if (askInNow) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_now)),
            leadingIcon = R.drawable.ic_lightbulb,
            checked = prefs.nowEnabled,
            onClick = {
                context.focusNow(NowSlot.HABIT)
                settings.toggleNow()
            }
        )
        // Va junto a la sugerencia porque ocupa su sitio: sin ella no tiene dónde salir. Lee las
        // notificaciones, así que sin ese acceso queda apagado (lo pide la fila de arriba).
        // Apagado de serie hasta probar en el S26 qué publican las apps (docs/IDEAS.md §2.7).
        DependentSwitch(
            title = R.string.settings_live_now,
            icon = R.drawable.ic_timer,
            on = prefs.liveNow,
            met = access.notifications && prefs.nowEnabled,
            onToggle = {
                context.focusNow(NowSlot.LIVE)
                settings.toggleLiveNow()
            },
            subtitle = stringResource(R.string.settings_live_now_hint)
        )
        // Junto a su interruptor: con En curso apagado solo sale si ya hay alguna app callada.
        if (prefs.liveNow || prefs.liveMuted.isNotEmpty()) LiveMutedApps(context)
    }

    // Va tras Ahora porque la respuesta rápida sale en su sitio; grupo propio para no pasar de unas
    // seis filas por grupo (DISENO §4.2).
    AnchoredGroup(HomeAnchor.MESSAGES, requesters, stringResource(R.string.settings_section_messages_ai)) {
        MessagesOptions(context, askNotifications = askInMessages, gemini = gemini, onOpenGemini = onOpenGemini)
    }

    // Lo que Ahora mira para elegir la sugerencia: cada regla se puede apagar por separado.
    SettingsGroup(stringResource(R.string.settings_section_now_inputs)) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_bluetooth)),
            leadingIcon = R.drawable.ic_bluetooth,
            // Con permiso, la fila enseña lo que la regla ve ahora mismo en vez de explicarla.
            subtitle =
                when {
                    !access.bluetooth -> stringResource(R.string.settings_bluetooth_hint)

                    access.bluetoothDevice != null -> stringResource(
                        R.string.now_reason_bluetooth,
                        access.bluetoothDevice
                    )

                    else -> stringResource(R.string.settings_bluetooth_none)
                },
            subtitleLines = Int.MAX_VALUE,
            trailing = if (access.bluetooth) null else stringResource(R.string.settings_allow),
            onClick = access.onBluetooth
        )
        NowPlaceOption(context)
        NowNearbyOption(context)
        NowCallBackOption(context)
    }

    // Lo que Ahora puede enseñar además de la sugerencia, siempre de una en una (docs/PLAN.md §8, N17).
    SettingsGroup(stringResource(R.string.settings_section_now_more)) {
        NowMoreOptions(context)
        GeminiLink(
            R.string.settings_gemini_link_now,
            GeminiSection.NOW,
            listOf(GeminiFeature.NOW_WHY),
            prefs,
            gemini,
            onOpenGemini
        )
    }

    // Una sugerencia silenciada con «No volver a sugerirla» no vuelve sola: aquí se le da otra oportunidad.
    if (silenced.isNotEmpty()) {
        SettingsGroup(stringResource(R.string.settings_section_silenced)) {
            SilencedApps(silenced, home::restoreSuggestion)
        }
    }

    SettingsGroup(stringResource(R.string.settings_clock)) {
        ClockChoices(context)
    }

    // La excepción a «unas seis filas por grupo»: es una lista ordenable con «subir», y partirla
    // rompería el orden. Lleva dentro las opciones de Batería y Tiempo como sub-etiquetas.
    SettingsGroup(stringResource(R.string.settings_glance)) {
        GlanceChoices(context, home, askNotifications = askInGlance)
    }

    // Tras la línea bajo la hora, porque cuenta lo mismo (eventos, tiempo, alarma) de todo el día.
    AnchoredGroup(HomeAnchor.DAY_BRIEF, requesters, stringResource(R.string.settings_day_brief)) {
        DayBriefOption(context)
        GeminiLink(
            R.string.settings_gemini_link_day,
            GeminiSection.NOW,
            listOf(GeminiFeature.DAY_BRIEF),
            prefs,
            gemini,
            onOpenGemini
        )
    }

    AnchoredGroup(HomeAnchor.NOTES, requesters, stringResource(R.string.settings_section_notes)) {
        NotesOption(context)
        NoteActionsOption(context)
        NoteStrikeOption(context)
        GeminiLink(
            R.string.settings_gemini_link_notes,
            GeminiSection.NOTES,
            listOf(GeminiFeature.NOTES),
            prefs,
            gemini,
            onOpenGemini
        )
    }

    SettingsGroup(stringResource(R.string.settings_music)) {
        if (askInMusic) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        DependentSwitch(
            title = R.string.settings_player,
            icon = R.drawable.ic_play,
            on = prefs.playerEnabled,
            met = access.notifications,
            onToggle = { settings.togglePlayer() }
        )
        MusicAppOption(context, musicApp, home::musicPackages)
    }
}

/**
 * Gestos: lo que hace el dedo sobre el Inicio. Sale de Inicio porque allí ya no cabía sin volverse
 * un listado largo. No lleva miniatura: los gestos no se ven; el índice de Trazo se elige en sus
 * propias teselas. Deslizar sobre el dock está en [DockPage].
 */
@Composable
internal fun GesturesPage(context: SettingsContext) {
    val prefs = context.prefs
    val access = context.access

    SettingsGroup(stringResource(R.string.settings_section_on_home), first = true) {
        DrawInitialOption(context)
        // Bloquear y bajar las notificaciones los ejecuta el servicio: su fila solo sale si algún
        // gesto los tiene y falta.
        val needsService =
            prefs.gestureActions.uses(HomeAction.LOCK) || prefs.gestureActions.uses(HomeAction.NOTIFICATIONS)
        if (needsService && !access.accessibility) {
            RequirementRow(R.string.settings_needs_accessibility, access.onAccessibility)
        }
        GestureActionRows(context)
    }

    SettingsGroup(stringResource(R.string.settings_trace)) {
        TraceChoices(context)
        TraceHoldChoices(context)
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

    Note(stringResource(R.string.settings_gesture_where))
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
            onClick = { choosing = gesture }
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

/**
 * «Sueles abrirla aquí»: encenderla pide la ubicación si falta, y solo se enciende si se concede. Sin
 * permiso (retirado desde el sistema) se ve apagada aunque esté guardada encendida, porque no hace
 * nada; tocarla lo vuelve a pedir.
 */
@Composable
private fun NowPlaceOption(context: SettingsContext) {
    val access = context.access
    val on = context.prefs.nowPlace && access.placeLocation
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_now_place)),
        leadingIcon = R.drawable.ic_place,
        subtitle =
            if (access.placeLocation) {
                stringResource(R.string.settings_now_place_hint, PLACE_CELL_METERS.roundToInt())
            } else {
                stringResource(R.string.settings_now_place_permission)
            },
        subtitleLines = Int.MAX_VALUE,
        checked = on.takeIf { context.prefs.nowEnabled },
        enabled = context.prefs.nowEnabled,
        onClick = {
            if (on) {
                context.settings.setNowPlace(false)
            } else {
                access.onPlaceLocation { context.settings.setNowPlace(true) }
            }
        }
    )
}

/**
 * «Sitios cercanos»: se enciende al tocarla y, si falta la ubicación, la pide. Sin ella (o con solo la
 * aproximada) también funciona, sin nombres: la placa abre la búsqueda del mapa, y la fila lo dice.
 */
@Composable
private fun NowNearbyOption(context: SettingsContext) {
    val access = context.access
    val on = context.prefs.nowNearby
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_now_nearby)),
        leadingIcon = R.drawable.ic_search,
        subtitle =
            stringResource(
                if (on && !access.preciseLocation) {
                    R.string.settings_now_nearby_imprecise
                } else {
                    R.string.settings_now_nearby_hint
                }
            ),
        subtitleLines = Int.MAX_VALUE,
        checked = on.takeIf { context.prefs.nowEnabled },
        enabled = context.prefs.nowEnabled,
        onClick = {
            context.settings.setNowNearby(!on)
            // También con solo la aproximada: el sistema ofrece pasar a la precisa, que da nombres y distancia.
            if (!on && !access.preciseLocation) access.onPlaceLocation {}
        }
    )
}

/**
 * «Devolver llamadas»: como «Apps de cada sitio», encenderla pide el registro de llamadas y solo se
 * enciende si se concede; sin el permiso se ve apagada.
 */
@Composable
private fun NowCallBackOption(context: SettingsContext) {
    val access = context.access
    val on = context.prefs.nowCallBack && access.callLog
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_now_call_back)),
        leadingIcon = R.drawable.ic_channel_call,
        subtitle =
            if (access.callLog) {
                val hours = CALL_BACK_WINDOW_MILLIS.milliseconds.inWholeHours.toInt()
                pluralStringResource(R.plurals.settings_now_call_back_hint, hours, hours)
            } else {
                stringResource(R.string.settings_now_call_back_permission)
            },
        subtitleLines = Int.MAX_VALUE,
        checked = on.takeIf { context.prefs.nowEnabled },
        enabled = context.prefs.nowEnabled,
        onClick = {
            if (on) {
                context.settings.setNowCallBack(false)
            } else {
                access.onCallLog { context.settings.setNowCallBack(true) }
            }
        }
    )
}

/**
 * Las ideas de Ahora con más vida, cada una con su interruptor y apagada de serie. Se ven en la
 * miniatura de arriba: la placa de muestra cambia con cada una (`HomePreview`). La ruta lee el lugar
 * de los eventos (pide el calendario) y necesita el coche elegido en Escenas; lo copiado lee el
 * portapapeles una vez por copia. El porqué con Gemini está en el panel de Gemini.
 */
@Composable
private fun NowMoreOptions(context: SettingsContext) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    DependentSwitch(
        title = R.string.settings_now_day_phases,
        icon = R.drawable.ic_schedule,
        on = prefs.nowDayPhases,
        met = prefs.dayBrief,
        onToggle = {
            context.focusNow(NowSlot.DAY)
            settings.toggleNowDayPhases()
        },
        subtitle = stringResource(R.string.settings_now_day_phases_hint)
    )
    // Como «Devolver llamadas»: sin el calendario se ve apagada y tocarla lo pide. Sin coche elegido
    // no hace nada, y la fila lo dice en lugar de explicarse.
    val routeOn = prefs.nowRoute && access.calendar
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_now_route)),
        leadingIcon = R.drawable.ic_car,
        subtitle =
            stringResource(
                when {
                    prefs.carDevice == null -> R.string.settings_now_route_no_car
                    !access.calendar -> R.string.settings_now_route_permission
                    else -> R.string.settings_now_route_hint
                }
            ),
        subtitleLines = Int.MAX_VALUE,
        checked = routeOn.takeIf { prefs.nowEnabled },
        enabled = prefs.nowEnabled,
        onClick = {
            context.focusNow(NowSlot.ROUTE)
            if (routeOn) {
                settings.setNowRoute(false)
            } else {
                settings.setNowRoute(true)
                if (!access.calendar) access.onCalendar()
            }
        }
    )
    DependentSwitch(
        title = R.string.settings_now_clip,
        icon = R.drawable.ic_paste,
        on = prefs.nowClip,
        met = prefs.nowEnabled,
        onToggle = {
            context.focusNow(NowSlot.CLIP)
            settings.toggleNowClip()
        },
        subtitle = stringResource(R.string.settings_now_clip_hint)
    )
}

/**
 * «Tu día»: encenderlo pide el calendario si falta. Sin él también funciona, solo con el tiempo y la
 * alarma, así que se enciende aunque se niegue y la fila de arriba lo vuelve a pedir. La placa se ve
 * en la miniatura con datos de muestra. Tu día en una frase de Gemini está en el panel de Gemini.
 */
@Composable
private fun DayBriefOption(context: SettingsContext) {
    val access = context.access
    val on = context.prefs.dayBrief
    if (on && !access.calendar) PermissionRow(R.string.settings_needs_calendar, access.onCalendar)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_day_brief)),
        leadingIcon = R.drawable.ic_event,
        subtitle = stringResource(R.string.settings_day_brief_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = on,
        onClick = {
            context.focusNow(NowSlot.DAY)
            context.settings.setDayBrief(!on)
            if (!on && !access.calendar) access.onCalendar()
        }
    )
}

/**
 * «Sin En curso»: apps cuyo aviso en curso no sale nunca en Ahora. Se llenan desde la hoja del
 * porqué de la placa y aquí se quitan o se añaden; las ocultas no salen para no delatarlas.
 */
@Composable
private fun LiveMutedApps(context: SettingsContext) {
    val prefs = context.prefs
    var picking by remember { mutableStateOf(false) }
    // Por paquete, como la lista: la copia de una app en el perfil de trabajo repetiría fila.
    val apps = remember(context.apps) { context.apps.filter { !it.hidden }.distinctBy { it.component.packageName } }
    val muted = apps.filter { it.component.packageName in prefs.liveMuted }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_live_muted)),
        leadingIcon = R.drawable.ic_visibility_off,
        subtitle =
            if (muted.isEmpty()) {
                stringResource(R.string.settings_live_muted_hint)
            } else {
                muted.joinToString(stringResource(R.string.list_separator)) { it.label }
            },
        subtitleLines = Int.MAX_VALUE,
        trailing = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    if (picking) {
        // El orden se fija al abrir la hoja: si cambiara con cada toque, la fila saltaría bajo el dedo.
        val candidates = remember(apps) { pausedFirst(apps, prefs.liveMuted) { it.component.packageName } }
        AppPickerSheet(
            title = stringResource(R.string.settings_live_muted),
            items = candidates,
            key = { it.component.packageName },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.component.packageName in prefs.liveMuted },
            onPick = {
                val packageName = it.component.packageName
                context.settings.setLiveMuted(packageName, packageName !in prefs.liveMuted)
            },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}

/** Las apps que Ahora ya no sugiere: un toque en una la devuelve. */
@Composable
private fun SilencedApps(apps: List<AppEntry>, onRestore: (AppEntry) -> Unit) {
    Note(stringResource(R.string.settings_now_silenced))
    AppGrid {
        apps.forEach { app ->
            AppTile(
                label = app.label,
                description = stringResource(R.string.settings_now_restore, app.label),
                interaction = Modifier.clickable(role = Role.Button) { onRestore(app) }
            ) { AppIcon(app.icon, AlisioTokens.DockIconSize) }
        }
    }
}
