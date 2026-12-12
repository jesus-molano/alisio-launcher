package dev.jesusmolano.alisio.feature.settings

import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.settings.AccessUse
import dev.jesusmolano.alisio.core.settings.CoverGroup
import dev.jesusmolano.alisio.core.settings.GeminiSummary
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.blockingAccess
import dev.jesusmolano.alisio.core.settings.coverSections
import dev.jesusmolano.alisio.core.settings.geminiSummary
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.FontChoice
import dev.jesusmolano.alisio.core.theme.PlateOpacity
import dev.jesusmolano.alisio.core.theme.WALLPAPER_ACCENT
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.IconPackInfo
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.openNoteLink
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.ui.components.ItemRow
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
 * sola arriba del todo, porque es lo primero que hay que ver.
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
    val blocked = context.blockingAccess().isNotEmpty()
    // Fuera del hilo principal y con caché (`HomeViewModel.iconPacks`); se vuelve a pedir cuando
    // cambian las apps, que es cuando la caché se olvida. null mientras se lee, como en LookPage.
    val iconPacks by produceState<List<IconPackInfo>?>(null, context.apps) { value = home.iconPacks() }
    coverSections(blocked).forEachIndexed { index, section ->
        SettingsGroup(section.group?.let { stringResource(it.title()) }, first = index == 0) {
            section.pages.forEach { page ->
                ItemRow(
                    title = AnnotatedString(stringResource(page.title())),
                    leadingIcon = page.icon(),
                    subtitle = summary(page, context, zones, gemini, iconPacks),
                    onClick = { onNavigate(page) }
                )
            }
            if (section.group == CoverGroup.ALISIO) {
                BackupRows(backup)
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.settings_replay_welcome)),
                    leadingIcon = R.drawable.ic_restart,
                    // Al dejar de estar vista, MainActivity enseña la bienvenida en lugar de todo lo demás.
                    onClick = { context.settings.replayWelcome() }
                )
            }
        }
    }
    // Sin título, separado del grupo Alisio solo por el aire: no es un ajuste.
    SettingsGroup(null) {
        Credits()
    }
}

@StringRes
private fun CoverGroup.title(): Int = when (this) {
    CoverGroup.HOME_SCREEN -> R.string.settings_group_home_screen
    CoverGroup.FEATURES -> R.string.settings_group_features
    CoverGroup.APPS -> R.string.settings_group_apps
    CoverGroup.ALISIO -> R.string.app_name
}

/**
 * Al final de todo y en pequeño: quién hace Alisio, la versión y dónde invitarle a un café. El enlace
 * se abre en el navegador; Alisio no usa la red para esto.
 */
@Composable
private fun Credits() {
    val android = LocalContext.current
    val version = remember { android.packageManager.getPackageInfo(android.packageName, 0).versionName.orEmpty() }
    val failed = stringResource(R.string.app_launch_failed, KOFI_NAME)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_kofi)),
        leadingIcon = R.drawable.ic_kofi,
        // Sale de Alisio al navegador: lo avisa la marca junto al título, como en Permisos.
        titleMark = R.drawable.ic_open_in_new,
        subtitle = stringResource(R.string.settings_kofi_hint),
        secondary = true,
        // Sin navegador no se abre nada: se dice, como al fallar una app en el Inicio.
        onClick = {
            if (!android.openNoteLink(KOFI_URL)) Toast.makeText(android, failed, Toast.LENGTH_SHORT).show()
        }
    )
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
 * Los accesos que faltan y que algo encendido necesita (ver [blockingAccess]). Lo usan la portada,
 * para subir Permisos y su resumen, y la página Permisos, para su grupo «Hace falta».
 */
internal fun SettingsContext.blockingAccess(): Set<Access> = blockingAccess(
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

// Lo que cabe en el resumen de una fila antes de que se corte: las primeras cosas encendidas.
private const val SUMMARY_ITEMS = 4

// En Aspecto los nombres son largos («Color del día», «Translúcidas»): con cuatro ya no caben.
private const val LOOK_SUMMARY_ITEMS = 3

/** El vector de cada sección: el mismo en la portada y en los resultados de la barra. */
@DrawableRes
internal fun SettingsDestination.icon(): Int = when (this) {
    SettingsDestination.COVER -> R.drawable.ic_settings
    SettingsDestination.LOOK -> R.drawable.ic_palette
    SettingsDestination.ICONS -> R.drawable.ic_interests
    SettingsDestination.HOME -> R.drawable.ic_home
    SettingsDestination.DOCK -> R.drawable.ic_dock
    SettingsDestination.GESTURES -> R.drawable.ic_gesture
    SettingsDestination.GEMINI -> R.drawable.ic_auto_awesome
    SettingsDestination.SEARCH -> R.drawable.ic_search
    SettingsDestination.ZONES -> R.drawable.ic_zones
    SettingsDestination.PAUSE -> R.drawable.ic_hourglass
    SettingsDestination.PERMISSIONS -> R.drawable.ic_shield
    SettingsDestination.SCENES -> R.drawable.ic_scene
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

        SettingsDestination.LOOK ->
            listOfNotNull(
                stringResource(if (prefs.dayAccent) R.string.settings_day_accent_summary else accentName(prefs.accent)),
                stringResource(prefs.font.label()),
                // Las placas solo se nombran si no son las de serie.
                when (prefs.plateOpacity) {
                    PlateOpacity.SOLID -> null
                    PlateOpacity.MEDIUM -> stringResource(R.string.settings_plate_medium)
                    PlateOpacity.LOW -> stringResource(R.string.settings_plate_low)
                }?.let { stringResource(R.string.settings_plates_summary, it) },
                stringResource(R.string.settings_wallpaper_rotation).takeIf {
                    prefs.wallpaperRotation && prefs.wallpaperFolder != null
                }
            ).take(LOOK_SUMMARY_ITEMS).joinToString(separator)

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
            ).joinToString(separator)
        }

        SettingsDestination.HOME ->
            listOfNotNull(
                stringResource(R.string.settings_now).takeIf { prefs.nowEnabled },
                pluralStringResource(R.plurals.settings_summary_glance, prefs.glance.size, prefs.glance.size)
                    .takeIf { prefs.glance.isNotEmpty() },
                stringResource(R.string.settings_section_notes).takeIf { prefs.homeNotes },
                // Sin acceso a notificaciones no hay reproductor, esté como esté su opción.
                stringResource(R.string.settings_player).takeIf { prefs.playerEnabled && context.access.notifications }
            ).take(SUMMARY_ITEMS)
                .ifEmpty { listOf(stringResource(R.string.settings_clock)) }
                .joinToString(separator)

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
                            stringResource(R.string.settings_summary_dots).takeIf {
                                prefs.unreadDots && context.access.notifications
                            },
                            stringResource(R.string.settings_summary_swipe).takeIf { prefs.dockGestures }
                        )
                    ).take(SUMMARY_ITEMS).joinToString(separator)
            }

        SettingsDestination.GESTURES -> {
            // Un gesto sin acción, o con una del servicio sin él, no hace nada: no se cuenta. Mantener
            // tampoco, como antes: no era un gesto de más.
            val served = context.access.accessibility
            val actions = prefs.gestureActions
            fun counts(gesture: HomeGesture) = actions[gesture].let {
                it.action != HomeAction.NONE && (served || !it.action.needsService)
            }
            listOfNotNull(
                stringResource(R.string.settings_draw_initial).takeIf { prefs.drawInitial },
                stringResource(R.string.settings_summary_pinch).takeIf { counts(HomeGesture.PINCH) },
                stringResource(R.string.settings_summary_double_tap).takeIf { counts(HomeGesture.DOUBLE_TAP) },
                stringResource(R.string.settings_summary_swipe_down).takeIf { counts(HomeGesture.SWIPE_DOWN) }
            ).take(SUMMARY_ITEMS)
                .ifEmpty { listOf(stringResource(R.string.settings_summary_gestures_none)) }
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

        // Gemini tiene su propia fila: aquí solo lo de la barra que no es Gemini.
        SettingsDestination.SEARCH -> {
            val assistant = remember(prefs.assistantPackage, context.apps) { android.appLabel(prefs.assistantPackage) }
            listOfNotNull(
                assistant,
                stringResource(R.string.settings_clipboard).takeIf { prefs.clipboardActions },
                stringResource(R.string.settings_section_people).takeIf { context.access.contacts },
                stringResource(R.string.settings_section_commands).takeIf { prefs.phoneCommands }
            ).take(SUMMARY_ITEMS).ifEmpty {
                listOf(stringResource(R.string.settings_web_search))
            }.joinToString(separator)
        }

        SettingsDestination.SCENES ->
            sceneNames(prefs).map { stringResource(it) }
                .ifEmpty { listOf(stringResource(R.string.settings_summary_scenes_none)) }
                .joinToString(separator)

        SettingsDestination.ZONES ->
            if (zones.islands.isEmpty()) {
                stringResource(R.string.settings_summary_no_islands)
            } else {
                pluralStringResource(R.plurals.settings_summary_islands, zones.islands.size, zones.islands.size)
            }

        SettingsDestination.PAUSE -> {
            val paused = context.apps.map { it.component.packageName }.distinct().count { it in prefs.pausedApps }
            if (paused == 0) {
                stringResource(R.string.settings_pause_none)
            } else {
                pluralStringResource(R.plurals.settings_summary_pause, paused, paused, prefs.pauseSeconds)
            }
        }

        // Solo cuenta como «falta» lo que algo encendido necesita: los accesos opcionales (el brillo,
        // no molestar, el audio Bluetooth…) sin conceder no son un aviso.
        SettingsDestination.PERMISSIONS -> {
            val missing = context.blockingAccess().size
            when {
                missing > 0 -> pluralStringResource(R.plurals.settings_summary_missing, missing, missing)

                context.access.granted.size == Access.entries.size -> stringResource(
                    R.string.settings_summary_all_granted
                )

                else -> stringResource(R.string.settings_summary_needed_granted)
            }
        }
    }
}
