package dev.jesusmolano.alisio.feature.settings

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.gesture.HomeAction
import dev.jesusmolano.alisio.core.gesture.HomeGesture
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.icons.IconScale
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.settings.AccessReason
import dev.jesusmolano.alisio.core.settings.AccessUse
import dev.jesusmolano.alisio.core.settings.CoverGroup
import dev.jesusmolano.alisio.core.settings.GeminiSummary
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.accessNeeds
import dev.jesusmolano.alisio.core.settings.coverSections
import dev.jesusmolano.alisio.core.settings.geminiSummary
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.FontChoice
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.theme.SurfaceTone
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.IconPackInfo
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.minuteText
import dev.jesusmolano.alisio.feature.home.openNoteLink
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Los nombres de los acentos, en el orden de `AlisioTokens.Accents`.
private val AccentNames =
    listOf(R.string.accent_teal, R.string.accent_blue, R.string.accent_amber, R.string.accent_lilac)

/** El nombre de un acento, para decirlo en voz alta y para el resumen de Aspecto. */
@StringRes
internal fun accentName(index: Int): Int = when (index) {
    CUSTOM_ACCENT -> R.string.accent_custom
    WALLPAPER_ACCENT -> R.string.accent_wallpaper
    else -> AccentNames.getOrElse(index) { AccentNames.first() }
}

@StringRes
internal fun FontChoice.label(): Int = when (this) {
    FontChoice.PAIR -> R.string.font_pair
    FontChoice.INTER -> R.string.font_inter
    FontChoice.GROTESK -> R.string.font_grotesk
    FontChoice.SYSTEM -> R.string.font_system
}

/**
 * La portada: una fila por sección, con lo elegido en ella como resumen, en grupos ([coverSections]).
 * Permisos va en el grupo Alisio, salvo que falte un acceso que algo encendido necesita: entonces va
 * sola arriba del todo, porque es lo primero que hay que ver. Al pie, lo que se usa una vez: la
 * bienvenida, el café y los créditos.
 */
@Composable
internal fun CoverPage(
    context: SettingsContext,
    zones: ZoneSettings,
    backup: BackupActions,
    gemini: GeminiNano,
    home: HomeViewModel,
    onNavigate: (SettingsDestination) -> Unit
) {
    val blocked = context.accessNeeds().isNotEmpty()
    // Fuera del hilo principal y con caché (`HomeViewModel.iconPacks`); se vuelve a pedir cuando
    // cambian las apps, que es cuando la caché se olvida. null mientras se lee, como en LookPage.
    val iconPacks by produceState<List<IconPackInfo>?>(null, context.apps) { value = home.iconPacks() }
    // Bajo la miniatura, el estilo con el que se ve (docs/AJUSTES.md §2).
    CoverCard { CoverStyleRow(context.settings) }
    coverSections(blocked).forEachIndexed { index, section ->
        section.group?.let { group ->
            SectionLabel(
                stringResource(group.title()),
                first = false,
                gap = AlisioTokens.SettingsGroupGap,
                accent = true
            )
        }
        val groupBody: @Composable () -> Unit = {
            CoverCard {
                section.pages.forEachIndexed { rowIndex, page ->
                    if (rowIndex > 0) CoverDivider()
                    ItemRow(
                        title = AnnotatedString(stringResource(page.title())),
                        leadingIcon = page.icon(),
                        subtitle = summary(page, context, zones, gemini, iconPacks),
                        onClick = { onNavigate(page) }
                    )
                }
                if (section.group == CoverGroup.ALISIO) {
                    if (section.pages.isNotEmpty()) CoverDivider()
                    BackupRows(backup, context.prefs.lastBackupAt)
                }
            }
        }
        if (section.group == CoverGroup.ALISIO) {
            SettingAnchor("cover.alisio") { groupBody() }
        } else {
            if (section.group == null && index == 0) {
                Spacer(Modifier.height(AlisioTokens.SettingsGroupGap))
            }
            groupBody()
        }
    }
    // Sin título, separado del grupo Alisio solo por el aire: es lo que se usa una vez, no un ajuste.
    Spacer(Modifier.height(AlisioTokens.SettingsGroupGap))
    CoverCard {
        ItemRow(
            modifier = Modifier.settingAnchor("cover.welcome"),
            title = AnnotatedString(stringResource(R.string.settings_replay_welcome)),
            leadingIcon = R.drawable.ic_restart,
            // Al dejar de estar vista, MainActivity enseña la bienvenida en lugar de todo lo demás.
            onClick = { context.settings.replayWelcome() }
        )
        CoverDivider()
        val android = LocalContext.current
        val failed = stringResource(R.string.app_launch_failed, KOFI_NAME)
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_kofi)),
            leadingIcon = R.drawable.ic_kofi,
            titleMark = R.drawable.ic_open_in_new,
            subtitle = stringResource(R.string.settings_kofi_hint),
            secondary = true,
            onClick = {
                if (!android.openNoteLink(KOFI_URL)) Toast.makeText(android, failed, Toast.LENGTH_SHORT).show()
            }
        )
    }
    CreditsVersion()
}

@StringRes
private fun CoverGroup.title(): Int = when (this) {
    CoverGroup.WHAT_YOU_SEE -> R.string.settings_group_what_you_see
    CoverGroup.WHAT_IT_DOES -> R.string.settings_group_what_it_does
    CoverGroup.APPS -> R.string.settings_group_apps
    CoverGroup.ALISIO -> R.string.app_name
}

/**
 * Contenedor suave sin borde propio para agrupar bloques dentro de la lámina de la portada.
 */
@Composable
private fun CoverCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(AlisioTokens.CardShape)
            .background(Color.White.copy(alpha = 0.045f), AlisioTokens.CardShape),
        content = content
    )
}

@Composable
private fun CoverDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.06f))
    )
}

/** Versión al final de la portada, discreta y centrada. */
@Composable
private fun CreditsVersion() {
    val android = LocalContext.current
    val version = remember { android.packageManager.getPackageInfo(android.packageName, 0).versionName.orEmpty() }
    Text(
        text = stringResource(R.string.settings_credits, version),
        style = MaterialTheme.typography.bodySmall,
        color = AlisioTokens.TextSecondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
    )
}

private const val KOFI_URL = "https://ko-fi.com/jesusmolano"

// Nombre propio: igual en todos los idiomas.
private const val KOFI_NAME = "Ko-fi"

/**
 * Los accesos que faltan y que algo encendido necesita, con las opciones que los piden (ver
 * [accessNeeds]). Lo usan la portada, para subir Permisos y su resumen, y la página Permisos, para su
 * grupo «Hace falta».
 */
internal fun SettingsContext.accessNeeds(): Map<Access, List<AccessReason>> = accessNeeds(
    access.granted,
    AccessUse(
        player = prefs.playerEnabled,
        unreadDots = prefs.unreadDots,
        lockGesture = prefs.gestureActions.uses(HomeAction.LOCK),
        notificationsGesture = prefs.gestureActions.uses(HomeAction.NOTIFICATIONS),
        contactPhotos = prefs.contactPhotos,
        nextEvent = GlanceItem.EVENT in prefs.glance,
        deviceLocation = prefs.usesDeviceLocation(),
        screenTime = GlanceItem.SCREEN_TIME in prefs.glance,
        favoritePeople = prefs.favoritePeople.isNotEmpty(),
        bluetoothScene = prefs.usesBluetoothScene(),
        dayBrief = prefs.dayBrief,
        nowRoute = prefs.nowEnabled && prefs.nowRoute
    )
)

// Lo que cabe en el resumen de una fila antes de que se corte: las tres primeras piezas, en el orden
// de importancia de cada página (docs/AJUSTES.md §2). Con nombres largos como «Cambia con el sol» o
// «Fondo de la barra: Ligero», una cuarta ya no cabe.
private const val SUMMARY_ITEMS = 3

// En el resumen de la hora, lo que no es de serie cuenta como una sola pieza: como mucho dos nombres.
private const val CLOCK_SUMMARY_ITEMS = 2

private const val MINUTES_PER_HOUR = 60

/** El vector de cada sección: el mismo en la portada y en los resultados de la barra. */
@DrawableRes
internal fun SettingsDestination.icon(): Int = when (this) {
    SettingsDestination.COVER -> R.drawable.ic_settings
    SettingsDestination.LOOK -> R.drawable.ic_palette
    SettingsDestination.ICONS -> R.drawable.ic_interests
    SettingsDestination.HOME -> R.drawable.ic_home
    SettingsDestination.NOW -> R.drawable.ic_lightbulb
    SettingsDestination.DOCK -> R.drawable.ic_dock
    SettingsDestination.GESTURES -> R.drawable.ic_gesture
    SettingsDestination.GEMINI -> R.drawable.ic_auto_awesome
    SettingsDestination.SEARCH -> R.drawable.ic_search
    SettingsDestination.ZONES -> R.drawable.ic_zones
    SettingsDestination.PERMISSIONS -> R.drawable.ic_shield
    SettingsDestination.SCENES -> R.drawable.ic_scene
    SettingsDestination.TODAY -> R.drawable.ic_event
}

/** Lo elegido en una sección, en una línea: se sabe cómo está sin entrar. */
@Composable
private fun summary(
    page: SettingsDestination,
    context: SettingsContext,
    zones: ZoneSettings,
    gemini: GeminiNano,
    iconPacks: List<IconPackInfo>?
): String {
    val prefs = context.prefs
    val android = LocalContext.current
    val separator = stringResource(R.string.list_separator)
    return when (page) {
        SettingsDestination.COVER -> ""

        // El acento siempre; lo demás solo si no es lo de serie, por este orden.
        SettingsDestination.LOOK ->
            listOfNotNull(
                stringResource(if (prefs.dayAccent) R.string.settings_day_accent_summary else accentName(prefs.accent)),
                when {
                    prefs.surfaceTone != SurfaceTone.BLACK -> null
                    prefs.surfaceTint -> stringResource(R.string.settings_summary_black_tinted)
                    else -> stringResource(R.string.settings_surface_black)
                },
                stringResource(R.string.settings_wallpaper_rotation).takeIf {
                    prefs.wallpaperRotation && prefs.wallpaperFolder != null
                },
                stringResource(prefs.font.label()).takeIf { prefs.font != FontChoice.PAIR },
                when (prefs.plateOpacity) {
                    PlateOpacity.SOLID -> null
                    PlateOpacity.MEDIUM -> stringResource(R.string.settings_plate_medium)
                    PlateOpacity.LOW -> stringResource(R.string.settings_plate_low)
                }?.let { stringResource(R.string.settings_plates_summary, it) }
            ).take(SUMMARY_ITEMS).joinToString(separator)

        SettingsDestination.ICONS -> {
            val style =
                when (val style = prefs.iconStyle) {
                    IconStyle.Color -> stringResource(R.string.icons_color)

                    IconStyle.Monochrome -> stringResource(R.string.icons_mono)

                    IconStyle.System -> stringResource(R.string.icons_system)

                    // Un paquete desinstalado deja los iconos a color: se nombra lo que se ve. Mientras
                    // la lista se lee (null) no se nombra el estilo, para no decir «A color» de paso.
                    is IconStyle.Pack ->
                        iconPacks?.let { packs ->
                            packs.firstOrNull { it.packageName == style.packageName }?.label
                                ?: stringResource(R.string.icons_color)
                        }
                }
            val custom = context.apps.count { it.customIcon != null }
            // La forma solo se nombra si no es la de serie, como las demás piezas del resumen.
            val shape =
                when (prefs.iconShape) {
                    IconShape.ROUNDED -> null
                    IconShape.SOFT -> stringResource(R.string.icon_shape_soft)
                    IconShape.CIRCLE -> stringResource(R.string.icon_shape_circle)
                    IconShape.SQUARE -> stringResource(R.string.icon_shape_square)
                    IconShape.TEARDROP -> stringResource(R.string.icon_shape_teardrop)
                    IconShape.COOKIE -> stringResource(R.string.icon_shape_cookie)
                }
            val size =
                when (prefs.iconScale) {
                    IconScale.NORMAL -> null
                    IconScale.COMPACT -> stringResource(R.string.icon_size_compact_summary)
                    IconScale.LARGE -> stringResource(R.string.icon_size_large_summary)
                }
            listOfNotNull(
                style,
                shape,
                size,
                stringResource(R.string.settings_live_icons).takeIf { prefs.liveIcons },
                pluralStringResource(R.plurals.settings_summary_custom_icons, custom, custom).takeIf { custom > 0 }
            ).take(SUMMARY_ITEMS).joinToString(separator)
        }

        SettingsDestination.HOME -> {
            // La hora es una sola pieza: lo que no es de serie de ella, o «Hora» si todo lo es.
            val defaults = Prefs()
            val clock =
                listOfNotNull(
                    stringResource(prefs.clockWeight.label()).takeIf { prefs.clockWeight != defaults.clockWeight },
                    stringResource(prefs.clockSize.label()).takeIf { prefs.clockSize != defaults.clockSize },
                    stringResource(prefs.clockFormat.label()).takeIf { prefs.clockFormat != defaults.clockFormat },
                    stringResource(R.string.settings_clock_layout_horizontal)
                        .takeIf { prefs.clockLayout != defaults.clockLayout }
                ).take(CLOCK_SUMMARY_ITEMS)
                    .ifEmpty { listOf(stringResource(R.string.settings_clock)) }
                    .joinToString(separator)
            listOfNotNull(
                clock,
                pluralStringResource(R.plurals.settings_summary_glance, prefs.glance.size, prefs.glance.size)
                    .takeIf { prefs.glance.isNotEmpty() },
                // Sin acceso a notificaciones no hay reproductor, esté como esté su opción.
                if (prefs.homeNotes) {
                    stringResource(R.string.settings_section_notes)
                } else {
                    stringResource(R.string.settings_player).takeIf {
                        prefs.playerEnabled && context.access.notifications
                    }
                }
            ).joinToString(separator)
        }

        SettingsDestination.TODAY -> {
            val activeSections =
                listOf(
                    prefs.todayCloseCircle,
                    prefs.todayMusic,
                    prefs.todayAgenda,
                    prefs.todayNotes
                ).count { it }
            listOfNotNull(
                pluralStringResource(R.plurals.settings_summary_today_sections, activeSections, activeSections),
                pluralStringResource(
                    R.plurals.settings_summary_close_circle,
                    prefs.favoritePeople.size,
                    prefs.favoritePeople.size
                ).takeIf { prefs.todayCloseCircle && prefs.favoritePeople.isNotEmpty() }
            ).joinToString(separator)
        }

        // Solo lo encendido. Sin el acceso a notificaciones, En curso y las respuestas no trabajan: se
        // dice eso, que es lo que el dueño tiene que arreglar.
        SettingsDestination.NOW ->
            when {
                prefs.nowEnabled && !context.access.notifications ->
                    stringResource(R.string.settings_needs_notifications)

                !prefs.nowEnabled && !prefs.dayBrief -> stringResource(R.string.settings_summary_off)

                else ->
                    listOfNotNull(
                        stringResource(R.string.settings_live_now).takeIf { prefs.nowEnabled && prefs.liveNow },
                        stringResource(R.string.settings_day_brief).takeIf { prefs.dayBrief },
                        stringResource(R.string.settings_quick_replies).takeIf { prefs.quickRepliesOn() }
                    ).ifEmpty { listOf(stringResource(R.string.settings_summary_on)) }
                        .joinToString(separator)
            }

        SettingsDestination.DOCK ->
            if (prefs.dockSlots == 0) {
                // Sin dock, lo demás de la página no se ve en ningún sitio.
                stringResource(R.string.settings_summary_no_dock)
            } else {
                (
                    listOf(pluralStringResource(R.plurals.settings_summary_dock, prefs.dockSlots, prefs.dockSlots)) +
                        listOfNotNull(
                            stringResource(R.string.settings_dock_group_names).takeIf { prefs.dockLabels },
                            // Sin acceso a notificaciones no hay puntos, esté como esté su opción.
                            stringResource(
                                if (prefs.unreadStyle == UnreadStyle.COUNT) {
                                    R.string.settings_summary_numbers
                                } else {
                                    R.string.settings_summary_dots
                                }
                            ).takeIf { prefs.unreadDots && context.access.notifications },
                            stringResource(R.string.settings_summary_swipe).takeIf { prefs.dockGestures }
                        )
                    ).take(SUMMARY_ITEMS).joinToString(separator)
            }

        SettingsDestination.GESTURES -> {
            // Cuenta los cuatro gestos, también Mantener pulsado, con una acción distinta de «Nada».
            val gestures = HomeGesture.entries.count { prefs.gestureActions[it].action != HomeAction.NONE }
            listOfNotNull(
                pluralStringResource(R.plurals.settings_summary_gestures, gestures, gestures).takeIf { gestures > 0 },
                when (prefs.traceRail) {
                    TraceRail.ALWAYS -> null
                    TraceRail.EDGE -> stringResource(R.string.settings_summary_rail_edge)
                    TraceRail.NEVER -> stringResource(R.string.settings_summary_rail_never)
                }
            ).ifEmpty { listOf(stringResource(R.string.settings_summary_gestures_none)) }
                .joinToString(separator)
        }

        SettingsDestination.GEMINI -> {
            val status by gemini.status.collectAsStateWithLifecycle()
            val ready = status.availability == NanoAvailability.AVAILABLE
            when (val shown = geminiSummary(prefs.geminiAnswers, ready, prefs.geminiFeatures())) {
                GeminiSummary.Off -> stringResource(R.string.settings_gemini_summary_off)
                GeminiSummary.NotReady -> geminiShortStatus(status)
                is GeminiSummary.Ready -> pluralStringResource(R.plurals.settings_gemini_summary, shown.on, shown.on)
            }
        }

        // Solo opciones reales de la barra: Gemini tiene su propia fila, y un permiso no es una opción.
        SettingsDestination.SEARCH -> {
            val assistant = remember(prefs.assistantPackage, context.apps) { android.appLabel(prefs.assistantPackage) }
            listOfNotNull(
                stringResource(
                    if (prefs.searchKeyboardOnOpen) {
                        R.string.settings_summary_keyboard_open
                    } else {
                        R.string.settings_summary_keyboard_tap
                    }
                ),
                stringResource(
                    when (prefs.searchRecents) {
                        SearchRecents.APPS -> R.string.recents_apps
                        SearchRecents.APPS_AND_PEOPLE -> R.string.recents_apps_people
                        SearchRecents.PEOPLE -> R.string.recents_people
                        SearchRecents.NONE -> R.string.recents_none
                    }
                ),
                stringResource(R.string.settings_home_search_pill_hidden).takeIf { !prefs.showSearchPill },
                assistant
            ).take(SUMMARY_ITEMS).joinToString(separator)
        }

        SettingsDestination.SCENES ->
            sceneNames(prefs).map { name ->
                if (name == R.string.settings_scene_night) {
                    // Las horas se guardan en minutos desde medianoche. En punto, el resumen dice solo la
                    // hora («23–7»); con minutos elegidos en el reloj, las dos horas enteras.
                    val onTheHour = prefs.nightFrom % MINUTES_PER_HOUR == 0 && prefs.nightUntil % MINUTES_PER_HOUR == 0
                    val from =
                        if (onTheHour) {
                            "${prefs.nightFrom / MINUTES_PER_HOUR}"
                        } else {
                            minuteText(
                                prefs.nightFrom,
                                prefs.clockFormat
                            )
                        }
                    val until =
                        if (onTheHour) {
                            "${prefs.nightUntil / MINUTES_PER_HOUR}"
                        } else {
                            minuteText(prefs.nightUntil, prefs.clockFormat)
                        }
                    stringResource(R.string.settings_summary_night_hours, from, until)
                } else {
                    stringResource(name)
                }
            }.ifEmpty { listOf(stringResource(R.string.settings_summary_scenes_none)) }
                .joinToString(separator)

        SettingsDestination.ZONES -> {
            val hidden = context.apps.count { it.hidden }
            listOfNotNull(
                pluralStringResource(R.plurals.settings_summary_islands, zones.islands.size, zones.islands.size)
                    .takeIf { zones.islands.isNotEmpty() },
                when {
                    hidden == 0 -> null
                    prefs.hiddenLock -> pluralStringResource(R.plurals.settings_summary_hidden_locked, hidden, hidden)
                    else -> pluralStringResource(R.plurals.settings_summary_hidden, hidden, hidden)
                }
            ).ifEmpty { listOf(stringResource(R.string.settings_summary_no_islands)) }
                .joinToString(separator)
        }

        // Solo cuenta como «falta» lo que algo encendido necesita: los accesos opcionales (el brillo,
        // no molestar, el audio Bluetooth…) sin conceder no son un aviso.
        // El resumen nombra el primer acceso que falta y la primera opción que lo pide.
        SettingsDestination.PERMISSIONS -> {
            val needs = context.accessNeeds()
            val first = needs.entries.firstOrNull()
            val missing = needs.size
            when {
                first != null -> {
                    val name = stringResource(first.key.row().short)
                    val reason = first.value.firstOrNull()
                    if (reason == null) {
                        pluralStringResource(R.plurals.settings_summary_missing, missing, missing, name)
                    } else {
                        pluralStringResource(
                            R.plurals.settings_summary_missing_for,
                            missing,
                            missing,
                            name,
                            stringResource(reason.label())
                        )
                    }
                }

                context.access.granted.size == Access.entries.size -> stringResource(
                    R.string.settings_summary_all_granted
                )

                else -> stringResource(R.string.settings_summary_needed_granted)
            }
        }
    }
}
