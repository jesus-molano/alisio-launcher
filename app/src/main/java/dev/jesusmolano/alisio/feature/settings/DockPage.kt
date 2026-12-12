package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.feature.appmenu.SwipeTargetSheet
import dev.jesusmolano.alisio.feature.home.DockSlot
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.SAMPLE_UNREAD_COUNT
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// El destino de un icono va en su esquina, pequeño: es a dónde lleva, no lo que es.
private val TargetBadgeSize = 24.dp
private val TargetBadgeOffset = 6.dp

/**
 * Dock: todo lo del dock en un sitio (cuántos huecos, su fondo y cómo se ordenan, sus nombres, sus
 * puntos y deslizar sobre él). Antes estaba repartido entre Inicio, Iconos y Gestos. La miniatura va anclada
 * abajo: plegada, el dock sigue a la vista y enseña cada cambio. El dock del coche sigue en Escenas.
 *
 * @param home de dónde salen los ocho huecos guardados y los destinos al deslizar, y quien los cambia.
 */
@Composable
internal fun DockPage(context: SettingsContext, home: HomeViewModel) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val allSlots by home.allSlots.collectAsStateWithLifecycle()

    // Sin huecos no hay dock en la miniatura: el resto de grupos se elegiría sin ver el resultado.
    val noDock = prefs.dockSlots == 0
    SettingsGroup(stringResource(R.string.settings_dock_group_slots), first = true, id = "dock.slots") {
        SettingAnchor("dock.slot_count") { DockSlotChoices(context, allSlots.orEmpty()) }
        if (noDock) {
            Note(stringResource(R.string.settings_dock_off_note))
        } else {
            SettingAnchor("dock.plate") {
                SubLabel(stringResource(R.string.settings_dock_plate))
                DockPlateChoices(context)
            }
            // El orden se cambia en el propio dock: la miniatura no recibe toques y otra lista sería
            // un segundo sitio para lo mismo. Aquí solo se dice cómo.
            Note(stringResource(R.string.settings_dock_move_note))
        }
    }
    if (noDock) return

    SettingsGroup(stringResource(R.string.settings_dock_group_names), id = "dock.labels") {
        DockLabelChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_dock_group_dots), id = "dock.dots") {
        if (!access.notifications) RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
        DependentSwitch(
            title = R.string.settings_unread,
            icon = R.drawable.ic_dot,
            on = prefs.unreadDots,
            met = access.notifications,
            onToggle = { settings.toggleUnreadDots() },
            modifier = Modifier.settingAnchor("dock.unread_dots")
        )
        if (prefs.unreadDots && access.notifications) {
            SettingAnchor("dock.unread_style") { UnreadStyleChoices(context) }
            SettingAnchor("dock.unread_muted") {
                UnreadApps(
                    context.dock.dockApps(),
                    prefs.unreadMuted,
                    SAMPLE_UNREAD_COUNT.takeIf { prefs.unreadStyle == UnreadStyle.COUNT },
                    settings::toggleUnreadFor
                )
            }
        }
    }

    SettingsGroup(stringResource(R.string.settings_dock_group_swipe), id = "dock.swipe") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_dock_gestures)),
            leadingIcon = R.drawable.ic_swipe_up,
            checked = prefs.dockGestures,
            onClick = { settings.toggleDockGestures() },
            modifier = Modifier.settingAnchor("dock.gestures")
        )
        if (prefs.dockGestures) SettingAnchor("dock.swipe_targets") { SwipeTargets(context, home) }
    }
}

/**
 * Las apps del dock tal como se ven en él: con su punto si está encendido y atenuadas sin él si está
 * apagado. Tocar una lo cambia. Se enseñan con el punto puesto aunque ahora no tengan nada sin leer:
 * aquí se elige cómo quedará, no se mira el estado.
 *
 * @param sampleCount con el estilo de número, el que enseña cada una en lugar del punto.
 */
@Composable
private fun UnreadApps(apps: List<AppEntry>, muted: Set<String>, sampleCount: Int?, onToggle: (String) -> Unit) {
    Note(
        stringResource(if (apps.isEmpty()) R.string.settings_unread_apps_empty else R.string.settings_unread_apps)
    )
    val view = LocalView.current
    AppGrid {
        apps.forEach { app ->
            val packageName = app.component.packageName
            val on = packageName !in muted
            AppTile(
                label = app.label,
                description = stringResource(R.string.settings_unread_app, app.label),
                interaction =
                    Modifier.toggleable(value = on, role = Role.Switch, onValueChange = {
                        AlisioHaptics.toggle(view, it)
                        onToggle(packageName)
                    }),
                dimmed = !on,
                unread = on,
                unreadCount = sampleCount
            ) { AppIcon(app.icon, AlisioTokens.DockIconSize) }
        }
    }
}

/**
 * A dónde lleva deslizar hacia arriba sobre cada icono suelto del dock: el destino va en pequeño en
 * su esquina, y un toque abre el selector. Las apps de una pila no tienen este gesto.
 */
@Composable
private fun SwipeTargets(context: SettingsContext, home: HomeViewModel) {
    val targets by home.swipeTargets.collectAsStateWithLifecycle()
    val shortcuts by home.shortcuts.collectAsStateWithLifecycle()
    val loose = remember(context.dock) { context.dock.filterIsInstance<DockSlot.App>().map { it.app } }
    // App cuyo destino se está eligiendo en su hoja.
    var picking by remember { mutableStateOf<AppEntry?>(null) }

    Note(
        stringResource(
            if (loose.isEmpty()) R.string.settings_swipe_targets_empty else R.string.settings_swipe_targets
        )
    )
    AppGrid {
        loose.forEach { app ->
            val target = targets[app.key.toString()]
            AppTile(
                label = app.label,
                description =
                    if (target == null) {
                        stringResource(R.string.settings_swipe_target_none, app.label)
                    } else {
                        stringResource(R.string.settings_swipe_target, app.label, target.label)
                    },
                interaction = Modifier.clickable(role = Role.Button) { picking = app }
            ) {
                Box(Modifier.size(AlisioTokens.DockIconSize)) {
                    AppIcon(app.icon, AlisioTokens.DockIconSize)
                    if (target != null) {
                        AppIcon(
                            target.icon(),
                            TargetBadgeSize,
                            Modifier.align(Alignment.BottomEnd).offset(x = TargetBadgeOffset, y = TargetBadgeOffset)
                        )
                    }
                }
            }
        }
    }

    picking?.let { app ->
        SwipeTargetSheet(
            app = app,
            apps = context.apps,
            shortcuts = shortcuts,
            target = targets[app.key.toString()],
            shortcutIcon = home::shortcutIcon,
            onSetTarget = { home.setSwipeTarget(app, it) },
            onDismiss = { picking = null }
        )
    }
}

private fun SwipeTarget.icon() = when (this) {
    is SwipeTarget.App -> app.icon
    is SwipeTarget.Shortcut -> shortcut.app.icon
}
