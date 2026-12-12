package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.now.CALL_BACK_WINDOW_MILLIS
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.now.PLACE_CELL_METERS
import dev.jesusmolano.alisio.core.pause.pausedFirst
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * Ahora: la placa del Inicio que sugiere, contesta y avisa. Sale de Inicio, que con sus reglas pasaba
 * de diez grupos (docs/AJUSTES.md §3.5). Todo se ve en la miniatura de arriba: cada opción tocada
 * pone su placa de muestra (`SettingsContext.focusNow`).
 *
 * @param home de dónde salen las sugerencias silenciadas.
 * @param gemini si Gemini Nano está, para el estado de los enlaces al panel de Gemini.
 * @param onOpenGemini abre el panel de Gemini en una sección: aquí solo va su enlace.
 */
@Composable
internal fun NowPage(
    context: SettingsContext,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit
) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val silenced by home.silencedSuggestions.collectAsStateWithLifecycle()

    // Sin título: es la página. En Curso y las respuestas rápidas leen las notificaciones; sin ese
    // acceso, la fila que lo pide sale una sola vez, arriba del todo (AJUSTES §4.2).
    SettingsGroup(null, first = true, id = "now.top") {
        if (!access.notifications) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_now)),
            leadingIcon = R.drawable.ic_lightbulb,
            checked = prefs.nowEnabled,
            onClick = {
                context.focusNow(NowSlot.HABIT)
                settings.toggleNow()
            },
            modifier = Modifier.settingAnchor("now.enabled")
        )
        // Va junto a la sugerencia porque ocupa su sitio: sin ella no tiene dónde salir.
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
            subtitle = stringResource(R.string.settings_live_now_hint),
            modifier = Modifier.settingAnchor("now.live")
        )
        // Junto a su interruptor: con En curso apagado solo sale si ya hay alguna app callada.
        if (prefs.liveNow || prefs.liveMuted.isNotEmpty()) {
            SettingAnchor("now.live_muted") { LiveMutedApps(context) }
        }
    }

    // Tu día y lo que enseña el resto del día, juntos: son la misma placa en dos momentos.
    SettingsGroup(stringResource(R.string.settings_day_brief), id = "now.day_brief") {
        SettingAnchor("now.your_day") { DayBriefOption(context) }
        DependentSwitch(
            title = R.string.settings_now_day_phases,
            icon = R.drawable.ic_schedule,
            on = prefs.nowDayPhases,
            met = prefs.dayBrief,
            onToggle = {
                context.focusNow(NowSlot.DAY)
                settings.toggleNowDayPhases()
            },
            subtitle = stringResource(R.string.settings_now_day_phases_hint),
            modifier = Modifier.settingAnchor("now.day_phases")
        )
        GeminiLink(
            R.string.settings_gemini_link_day,
            GeminiSection.NOW,
            listOf(GeminiFeature.DAY_BRIEF),
            prefs,
            gemini,
            onOpenGemini
        )
    }

    // Grupo propio para no pasar de unas seis filas por grupo (DISENO §4.2).
    SettingsGroup(stringResource(R.string.settings_section_messages_ai), id = "now.messages") {
        MessagesOptions(context, gemini = gemini, onOpenGemini = onOpenGemini)
    }

    // Lo que Ahora puede enseñar además de la sugerencia, siempre de una en una (docs/PLAN.md §8, N17).
    SettingsGroup(stringResource(R.string.settings_section_now_more), id = "now.more") {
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

    // Lo que Ahora mira para elegir la sugerencia: cada regla se puede apagar por separado.
    SettingsGroup(stringResource(R.string.settings_section_now_inputs), id = "now.inputs") {
        ItemRow(
            // La regla se llama por lo que mira; el permiso que pide es «Dispositivos cercanos».
            title = AnnotatedString(stringResource(R.string.settings_bluetooth_audio)),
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
        SettingAnchor("now.place") { NowPlaceOption(context) }
        SettingAnchor("now.nearby") { NowNearbyOption(context) }
        SettingAnchor("now.call_back") { NowCallBackOption(context) }
    }

    // Una sugerencia silenciada con «No volver a sugerirla» no vuelve sola: aquí se le da otra oportunidad.
    if (silenced.isNotEmpty()) {
        SettingsGroup(stringResource(R.string.settings_section_silenced), id = "now.silenced") {
            SilencedApps(silenced, home::restoreSuggestion)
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
 * Lo que envía a la red va en una nota, solo con la opción encendida.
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
    if (on && context.prefs.nowEnabled) Note(stringResource(R.string.settings_now_nearby_note))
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
 * Lo que Ahora enseña además de la sugerencia, cada idea con su interruptor y apagada de serie. Se ve
 * en la miniatura de arriba: la placa de muestra cambia con cada una (`HomePreview`). La ruta lee el
 * lugar de los eventos (pide el calendario) y necesita el coche elegido en Escenas; lo copiado lee el
 * portapapeles una vez por copia. El porqué con Gemini está en el panel de Gemini.
 */
@Composable
private fun NowMoreOptions(context: SettingsContext) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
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
                    !access.calendar -> R.string.settings_needs_calendar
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
        },
        modifier = Modifier.settingAnchor("now.route")
    )
    if (routeOn && prefs.nowEnabled) Note(stringResource(R.string.settings_now_route_note))
    DependentSwitch(
        title = R.string.settings_now_clip,
        icon = R.drawable.ic_paste,
        on = prefs.nowClip,
        met = prefs.nowEnabled,
        onToggle = {
            context.focusNow(NowSlot.CLIP)
            settings.toggleNowClip()
        },
        subtitle = stringResource(R.string.settings_now_clip_hint),
        modifier = Modifier.settingAnchor("now.clip")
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
    if (on) Note(stringResource(R.string.settings_day_brief_note))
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
