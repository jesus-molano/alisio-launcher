package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.TraceRailSample
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Muestra de Trazo: cinco letras del índice real y, a su izquierda, tres apps pequeñas.
private const val TRACE_SAMPLE_LETTERS = 5
private const val TRACE_SAMPLE_APPS = 3
private val TraceSampleIcon = 28.dp
private val TraceSampleGap = 8.dp

/**
 * Inicio: lo que se ve en la pantalla de inicio (Ahora, la hora, la línea bajo ella, las notas y el
 * reproductor). Todo se ve aparecer y desaparecer en la miniatura de arriba. El dock tiene su página
 * ([DockPage]) y los gestos la suya ([GesturesPage]).
 *
 * @param home de dónde salen las sugerencias silenciadas, el tiempo y la app de música.
 * @param gemini si Gemini Nano está, para la opción de las notas que lo usa.
 * @param onOpenGemini lleva a Búsqueda, donde están el general de Gemini Nano y «Bajar».
 */
@Composable
internal fun HomePage(context: SettingsContext, home: HomeViewModel, gemini: GeminiNano, onOpenGemini: () -> Unit) {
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
            leadingIcon = R.drawable.ic_auto_awesome,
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
    }

    // Va tras Ahora porque la respuesta rápida sale en su sitio; grupo propio para no pasar de unas
    // seis filas por grupo (DISENO §4.2).
    SettingsGroup(stringResource(R.string.settings_section_messages_ai)) {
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
            subtitleLines = 2,
            trailing = if (access.bluetooth) null else stringResource(R.string.settings_allow),
            onClick = access.onBluetooth
        )
        NowPlaceOption(context)
        NowNearbyOption(context)
        NowCallBackOption(context)
    }

    // Lo que Ahora puede enseñar además de la sugerencia, siempre de una en una (docs/PLAN.md §8, N17).
    SettingsGroup(stringResource(R.string.settings_section_now_more)) {
        NowMoreOptions(context, gemini, onOpenGemini)
    }

    // Una sugerencia descartada tres veces no vuelve sola: aquí se le da otra oportunidad.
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
    SettingsGroup(stringResource(R.string.settings_day_brief)) {
        DayBriefOption(context, gemini, onOpenGemini)
    }

    // Tras Tu día: también sale bajo la hora y lee datos del teléfono con su interruptor.
    SettingsGroup(stringResource(R.string.settings_digest)) {
        DigestOption(context, gemini, onOpenGemini)
    }

    SettingsGroup(stringResource(R.string.settings_section_notes)) {
        NotesOption(context)
        NoteActionsOption(context)
        NoteGeminiOptions(context, gemini, onOpenGemini)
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
    val settings = context.settings
    val access = context.access

    SettingsGroup(stringResource(R.string.settings_section_on_home), first = true) {
        DrawInitialOption(context)
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_zones_pinch)),
            leadingIcon = R.drawable.ic_pinch,
            checked = prefs.zonesPinch,
            onClick = { settings.toggleZonesPinch() }
        )
    }

    // Los dos gestos que ejecuta el servicio de accesibilidad, con la fila que lo pide al principio.
    SettingsGroup(stringResource(R.string.settings_section_accessibility_gestures)) {
        if (!access.accessibility) RequirementRow(R.string.settings_needs_accessibility, access.onAccessibility)
        DependentSwitch(
            title = R.string.settings_lock_double_tap,
            icon = R.drawable.ic_lock,
            on = prefs.lockDoubleTap,
            met = access.accessibility,
            onToggle = { settings.toggleLockDoubleTap() },
            subtitle = stringResource(R.string.settings_lock_double_tap_hint)
        )
        DependentSwitch(
            title = R.string.settings_notifications_swipe,
            icon = R.drawable.ic_swipe_down,
            on = prefs.notificationsSwipe,
            met = access.accessibility,
            onToggle = { settings.toggleNotificationsSwipe() },
            subtitle = stringResource(R.string.settings_notifications_swipe_hint)
        )
    }

    SettingsGroup(stringResource(R.string.settings_trace)) {
        TraceChoices(context)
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
                modifier = tile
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
            stringResource(
                if (access.placeLocation) R.string.settings_now_place_hint else R.string.settings_now_place_permission
            ),
        subtitleLines = 3,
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
        subtitleLines = 4,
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
            stringResource(
                if (access.callLog) R.string.settings_now_call_back_hint else R.string.settings_now_call_back_permission
            ),
        subtitleLines = 3,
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
 * portapapeles una vez por copia; el porqué con Gemini cuelga del general de Gemini y, si falta el
 * modelo, el enlace a Búsqueda dice por qué ([GeminiModelRow]).
 */
@Composable
private fun NowMoreOptions(context: SettingsContext, gemini: GeminiNano, onOpenGemini: () -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    DependentSwitch(
        title = R.string.settings_now_pending,
        icon = R.drawable.ic_notifications,
        on = prefs.nowPending,
        met = access.notifications && prefs.quickRepliesOn() && prefs.notificationDigest,
        onToggle = {
            context.focusNow(NowSlot.REPLY)
            settings.toggleNowPending()
        },
        subtitle = stringResource(R.string.settings_now_pending_hint)
    )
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
        subtitleLines = 3,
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
    DependentSwitch(
        title = R.string.settings_now_why_gemini,
        icon = R.drawable.ic_auto_awesome,
        on = prefs.nowWhyGemini,
        met = prefs.nowEnabled && prefs.geminiAnswers,
        onToggle = { settings.toggleNowWhyGemini() },
        subtitle = stringResource(R.string.settings_now_why_gemini_hint)
    )
    if (prefs.nowWhyNano()) GeminiModelRow(gemini, onOpen = onOpenGemini)
}

/**
 * «Tu día»: encenderlo pide el calendario si falta. Sin él también funciona, solo con el tiempo y la
 * alarma, así que se enciende aunque se niegue y la fila de arriba lo vuelve a pedir. La placa se ve
 * en la miniatura con datos de muestra. «Frase de Gemini» cuelga de Tu día y del general de Gemini
 * (Búsqueda); si falta el modelo, el enlace a Búsqueda dice por qué ([GeminiModelRow]). Con ella
 * encendida, la miniatura enseña una frase de muestra en lugar de la plantilla.
 */
@Composable
private fun DayBriefOption(context: SettingsContext, gemini: GeminiNano, onOpenGemini: () -> Unit) {
    val access = context.access
    val on = context.prefs.dayBrief
    if (on && !access.calendar) PermissionRow(R.string.settings_needs_calendar, access.onCalendar)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_day_brief)),
        leadingIcon = R.drawable.ic_event,
        subtitle = stringResource(R.string.settings_day_brief_hint),
        subtitleLines = 3,
        checked = on,
        onClick = {
            context.focusNow(NowSlot.DAY)
            context.settings.setDayBrief(!on)
            if (!on && !access.calendar) access.onCalendar()
        }
    )
    DependentSwitch(
        title = R.string.settings_day_brief_gemini,
        icon = R.drawable.ic_auto_awesome,
        on = context.prefs.dayBriefGemini,
        met = on && context.prefs.geminiAnswers,
        onToggle = {
            context.focusNow(NowSlot.DAY)
            context.settings.toggleDayBriefGemini()
        },
        subtitle = stringResource(R.string.settings_day_brief_gemini_hint)
    )
    if (context.prefs.dayBriefNano()) GeminiModelRow(gemini, onOpen = onOpenGemini)
}

/**
 * «Resumen de avisos»: un renglón bajo la hora con lo pendiente. Lee las notificaciones, así que sin
 * ese acceso queda apagado (lo pide Ahora o Mensajes, más arriba). Funciona sin Gemini; «Resumir
 * con Gemini» cuelga del resumen y del general de Gemini (Búsqueda), y si falta el modelo el enlace a
 * Búsqueda dice por qué ([GeminiModelRow]). La miniatura enseña una muestra de cada versión.
 */
@Composable
private fun DigestOption(context: SettingsContext, gemini: GeminiNano, onOpenGemini: () -> Unit) {
    val prefs = context.prefs
    val met = context.access.notifications
    DependentSwitch(
        title = R.string.settings_digest,
        icon = R.drawable.ic_notifications,
        on = prefs.notificationDigest,
        met = met,
        onToggle = { context.settings.toggleNotificationDigest() },
        subtitle = stringResource(R.string.settings_digest_hint)
    )
    DependentSwitch(
        title = R.string.settings_digest_gemini,
        icon = R.drawable.ic_auto_awesome,
        on = prefs.notificationDigestGemini,
        met = met && prefs.notificationDigest && prefs.geminiAnswers,
        onToggle = { context.settings.toggleNotificationDigestGemini() },
        subtitle = stringResource(R.string.settings_digest_gemini_hint)
    )
    if (prefs.digestNano()) GeminiModelRow(gemini, onOpen = onOpenGemini)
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
