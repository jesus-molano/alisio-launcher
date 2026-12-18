package dev.jesusmolano.alisio.feature.settings

import android.os.Process
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.day.DayEvent
import dev.jesusmolano.alisio.core.now.CALL_BACK_WINDOW_MILLIS
import dev.jesusmolano.alisio.core.now.DayLater
import dev.jesusmolano.alisio.core.now.DayPhase
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.now.PLACE_CELL_METERS
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.today.KNOWN_FOOD_DELIVERY_APPS
import dev.jesusmolano.alisio.core.today.foodDeliveryAppFor
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.feature.home.DayBriefCard
import dev.jesusmolano.alisio.feature.home.DayLaterCard
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.feature.home.sampleDayBrief
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.selectedFirst
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

// Los iconos de las apps sin En curso, alineados con el texto de su fila.
private val MutedIcon = 24.dp
private val MutedIconGap = 8.dp
private val MutedIconsInset = AlisioTokens.Outset + AlisioTokens.IconSlot + AlisioTokens.IconGap

// Las tres placas de Tu día a lo largo del día, a escala para que quepan juntas.
private const val DAY_SAMPLE_SCALE = 0.45f
private const val DAY_SAMPLE_SOON_MILLIS = 20 * 60_000L
private const val DAY_SAMPLE_EVENT_HOUR = 9
private const val DAY_SAMPLE_ALARM_HOUR = 7

/**
 * Ahora: la placa del Inicio que sugiere, contesta y avisa. Sale de Inicio, que con sus reglas pasaba
 * de diez grupos (docs/AJUSTES.md §3.5). Todo se ve en la miniatura de arriba: cada opción tocada
 * pone su placa de muestra (`SettingsContext.hint`).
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
                context.hint(PreviewHint.Now(NowSlot.HABIT))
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
                context.hint(PreviewHint.Now(NowSlot.LIVE))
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
        SettingAnchor("now.day_phases") {
            DependentSwitch(
                title = R.string.settings_now_day_phases,
                icon = R.drawable.ic_schedule,
                on = prefs.nowDayPhases,
                met = prefs.dayBrief,
                onToggle = {
                    context.hint(PreviewHint.Now(NowSlot.DAY))
                    settings.toggleNowDayPhases()
                },
                subtitle = stringResource(R.string.settings_now_day_phases_hint)
            )
        }
        DayPhasesSample(context, phases = prefs.nowDayPhases && prefs.dayBrief)
        InlineGeminiToggle(
            toggleTitle = R.string.settings_day_brief_gemini,
            toggleHint = R.string.settings_day_brief_gemini_hint,
            linkTitle = R.string.settings_gemini_link_day,
            section = GeminiSection.NOW,
            feature = GeminiFeature.DAY_BRIEF,
            on = prefs.dayBriefGemini,
            met = prefs.dayBrief,
            onToggle = settings::toggleDayBriefGemini,
            prefs = prefs,
            gemini = gemini,
            onOpenGemini = onOpenGemini
        )
    }

    // Grupo propio para no pasar de unas seis filas por grupo (DISENO §4.2).
    SettingsGroup(stringResource(R.string.settings_section_messages_ai), id = "now.messages") {
        MessagesOptions(context)
    }

    // Lo que Ahora puede enseñar además de la sugerencia, siempre de una en una (docs/PLAN.md §8, N17).
    SettingsGroup(stringResource(R.string.settings_section_now_more), id = "now.more") {
        NowMoreOptions(context)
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
            onClick = {
                context.hint(PreviewHint.NowRule(NowRule.BLUETOOTH))
                access.onBluetooth()
            }
        )
        SettingAnchor("now.place") { NowPlaceOption(context) }
        SettingAnchor("now.habit") { NowHabitOption(context) }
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
            context.hint(PreviewHint.NowRule(NowRule.PLACE))
            if (on) {
                context.settings.setNowPlace(false)
            } else {
                access.onPlaceLocation { context.settings.setNowPlace(true) }
            }
        }
    )
}

@Composable
private fun NowHabitOption(context: SettingsContext) {
    val on = context.prefs.nowHabit
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_now_habit)),
        leadingIcon = R.drawable.ic_schedule,
        subtitle = stringResource(R.string.settings_now_habit_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = on.takeIf { context.prefs.nowEnabled },
        enabled = context.prefs.nowEnabled,
        onClick = {
            context.hint(PreviewHint.NowRule(NowRule.HABIT))
            context.settings.setNowHabit(!on)
        }
    )
}

/** Selector de la app de comida a domicilio usada en la placa de restaurantes/comida en el Inicio. */
@Composable
internal fun FoodDeliveryAppOption(context: SettingsContext, enabled: Boolean = true) {
    val prefs = context.prefs
    var choosing by remember { mutableStateOf(false) }
    val apps = remember(context.apps) {
        val knownOrder = KNOWN_FOOD_DELIVERY_APPS.withIndex().associate { (i, pkg) -> pkg to i }
        context.apps
            .filter { !it.hidden && it.user == Process.myUserHandle() }
            .distinctBy { it.component.packageName }
            .sortedWith(
                compareBy<AppEntry> { knownOrder[it.component.packageName] ?: Int.MAX_VALUE }
                    .thenBy { it.label.lowercase() }
            )
    }
    val installed = remember(apps) { apps.mapTo(HashSet()) { it.component.packageName } }
    val activePkg = remember(prefs.foodDeliveryApp, installed) {
        foodDeliveryAppFor(prefs.foodDeliveryApp, installed)
    }
    val current = activePkg?.let { pkg -> apps.firstOrNull { it.component.packageName == pkg } }
    val modeLabel =
        when {
            current == null -> stringResource(R.string.settings_food_delivery_auto)

            prefs.foodDeliveryApp == null ->
                stringResource(R.string.settings_food_delivery_auto_picked, current.label)

            else -> current.label
        }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_food_delivery_app)),
        icon = current?.icon,
        leadingIcon = R.drawable.ic_place.takeIf { current == null },
        subtitle = stringResource(R.string.settings_food_delivery_hint, modeLabel),
        subtitleLines = Int.MAX_VALUE,
        trailing = stringResource(R.string.settings_change),
        enabled = enabled,
        onClick = { choosing = true }
    )
    if (choosing) {
        AppPickerSheet(
            title = stringResource(R.string.settings_food_delivery_app),
            items = apps,
            key = { it.key.toString() },
            label = AppEntry::label,
            icon = { it.icon },
            chosen = { it.component.packageName == prefs.foodDeliveryApp },
            onPick = {
                context.settings.setFoodDeliveryApp(it.component.packageName)
                choosing = false
            },
            onDismiss = { choosing = false }
        ) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_food_delivery_auto)),
                leadingIcon = R.drawable.ic_place,
                selected = prefs.foodDeliveryApp == null,
                onClick = {
                    context.settings.setFoodDeliveryApp(null)
                    choosing = false
                }
            )
        }
    }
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
            context.hint(PreviewHint.NowRule(NowRule.NEARBY))
            if (on && !access.preciseLocation) {
                access.onPlaceLocation {}
            } else {
                context.settings.setNowNearby(!on)
                if (!on && !access.preciseLocation) access.onPlaceLocation {}
            }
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
            context.hint(PreviewHint.NowRule(NowRule.CALL_BACK))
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
            context.hint(PreviewHint.Now(NowSlot.ROUTE))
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
            context.hint(PreviewHint.Now(NowSlot.CLIP))
            settings.toggleNowClip()
        },
        subtitle = stringResource(R.string.settings_now_clip_hint),
        modifier = Modifier.settingAnchor("now.clip")
    )
}

/**
 * Tu día en sus tres momentos, como tres placas reales pequeñas y de solo lectura: la mañana, la tarde
 * y la noche. Sin «a lo largo del día» (o sin Tu día) solo sale la de la mañana: la tarde y la noche
 * van tenues y tachadas con «—».
 *
 * @param phases si la tarde y la noche salen con lo elegido ahora.
 */
@Composable
private fun DayPhasesSample(context: SettingsContext, phases: Boolean) {
    val prefs = context.prefs
    val now = rememberNow()
    val nowMillis = now.toInstant().toEpochMilli()
    val zone = now.zone
    val tomorrow = now.toLocalDate().plusDays(1)
    val event = stringResource(R.string.settings_preview_day_later_event)
    val morning = sampleDayBrief(prefs, nowMillis)
    val afternoon =
        DayLater(
            phase = DayPhase.AFTERNOON,
            date = now.toLocalDate(),
            first = DayEvent(event, nowMillis + DAY_SAMPLE_SOON_MILLIS, allDay = false),
            count = 2,
            alarmAt = null
        )
    // La noche cuenta lo de mañana y la alarma: por eso lleva su dibujo.
    val evening =
        DayLater(
            phase = DayPhase.EVENING,
            date = now.toLocalDate(),
            first =
                DayEvent(
                    event,
                    tomorrow.atTime(DAY_SAMPLE_EVENT_HOUR, 0).atZone(zone).toInstant().toEpochMilli(),
                    allDay = false
                ),
            count = 1,
            alarmAt = tomorrow.atTime(DAY_SAMPLE_ALARM_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
        )
    val density = LocalDensity.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DayPhase.entries.forEach { phase ->
            val shown = phase == DayPhase.MORNING || phases
            Column(
                Modifier.weight(1f).alpha(if (shown) 1f else AlisioTokens.DISABLED_ALPHA),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.fillMaxWidth().clip(AlisioTokens.CardShape), contentAlignment = Alignment.Center) {
                    // Las placas a escala, como en la miniatura: a escala 1 no caben tres en una fila.
                    CompositionLocalProvider(
                        LocalDensity provides Density(density.density * DAY_SAMPLE_SCALE, density.fontScale)
                    ) {
                        when (phase) {
                            DayPhase.MORNING ->
                                DayBriefCard(parts = morning, clockFormat = prefs.clockFormat, onOpen = {
                                }, onDismiss = {})

                            DayPhase.AFTERNOON, DayPhase.EVENING ->
                                DayLaterCard(
                                    later = if (phase == DayPhase.AFTERNOON) afternoon else evening,
                                    clockFormat = prefs.clockFormat,
                                    onOpen = {},
                                    onDismiss = {},
                                    onExplain = {}
                                )
                        }
                    }
                    if (!shown) {
                        Text(
                            text = stringResource(R.string.settings_day_phase_off),
                            style = MaterialTheme.typography.headlineSmall,
                            color = AlisioTokens.Text
                        )
                    }
                    // Encima de la placa: es una muestra y no se toca.
                    Spacer(Modifier.matchParentSize().exampleShield())
                }
                Text(
                    text = stringResource(phase.label()),
                    style = MaterialTheme.typography.labelSmall,
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.padding(top = AlisioTokens.TightGap)
                )
            }
        }
    }
}

private fun DayPhase.label(): Int = when (this) {
    DayPhase.MORNING -> R.string.settings_day_phase_morning
    DayPhase.AFTERNOON -> R.string.settings_day_phase_afternoon
    DayPhase.EVENING -> R.string.settings_day_phase_evening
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
            context.hint(PreviewHint.Now(NowSlot.DAY))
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
    // La última app callada desde el selector: al cerrarlo se enseña atenuada con «No saldrá».
    var lastMuted by remember { mutableStateOf<AppEntry?>(null) }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_live_muted)),
        leadingIcon = R.drawable.ic_visibility_off,
        subtitle = stringResource(R.string.settings_live_muted_hint).takeIf { muted.isEmpty() },
        subtitleLines = Int.MAX_VALUE,
        trailing = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    // Los iconos de las calladas en lugar de sus nombres: se reconocen de un vistazo.
    if (muted.isNotEmpty()) {
        FlowRow(
            Modifier.fillMaxWidth().padding(start = MutedIconsInset, end = AlisioTokens.Outset),
            horizontalArrangement = Arrangement.spacedBy(MutedIconGap),
            verticalArrangement = Arrangement.spacedBy(MutedIconGap)
        ) { muted.forEach { AppIcon(it.icon, MutedIcon) } }
    }
    lastMuted?.takeIf { it.component.packageName in prefs.liveMuted }?.let { app ->
        Row(
            Modifier.fillMaxWidth().padding(start = MutedIconsInset, top = 8.dp, end = AlisioTokens.Outset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(app.icon, AlisioTokens.IconSlot, Modifier.alpha(AlisioTokens.DISABLED_ALPHA))
            Spacer(Modifier.width(AlisioTokens.IconGap))
            Text(
                text = stringResource(R.string.settings_live_muted_sample, app.label),
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary
            )
        }
    }
    if (picking) {
        // El orden se fija al abrir la hoja: si cambiara con cada toque, la fila saltaría bajo el dedo.
        val candidates = remember(apps) { selectedFirst(apps, prefs.liveMuted) { it.component.packageName } }
        AppPickerSheet(
            title = stringResource(R.string.settings_live_muted),
            items = candidates,
            key = { it.component.packageName },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.component.packageName in prefs.liveMuted },
            onPick = {
                val packageName = it.component.packageName
                val mute = packageName !in prefs.liveMuted
                context.settings.setLiveMuted(packageName, mute)
                if (mute) lastMuted = it
            },
            onDismiss = {
                picking = false
                // De vuelta, la miniatura enseña la placa de En curso: lo que esas apps ya no ocuparán.
                context.hint(PreviewHint.Now(NowSlot.LIVE))
            },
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
