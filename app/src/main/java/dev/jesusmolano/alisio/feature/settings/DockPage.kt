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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.stackSwipeOwner
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.settings.PreviewAnchor
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.feature.appmenu.SwipeTargetSheet
import dev.jesusmolano.alisio.feature.home.DockSlot
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.SAMPLE_UNREAD_COUNT
import dev.jesusmolano.alisio.feature.home.StackSlotIcon
import dev.jesusmolano.alisio.feature.home.SwipeTargetIcon
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.home.rememberSwipeStackActions
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// El destino de un icono va en su esquina, pequeño: es a dónde lleva, no lo que es.
private val TargetBadgeSize = 24.dp
private val TargetBadgeOffset = 6.dp

// Los iconos de muestra de los puntos y de deslizar: tres, de 40 dp; el punto en los dos primeros.
private const val SAMPLE_DOCK_ICONS = 3
private const val UNREAD_SAMPLE_DOTS = 2
private val SampleDockIcon = 40.dp
private val SampleDockGap = 6.dp

// Deslizar encendido: el tirador sobre el primer icono, la flecha y el destino saliendo de él.
private val SwipeSampleHeight = 112.dp
private val SwipeHandleWidth = 20.dp
private val SwipeHandleHeight = 4.dp
private val SwipeHandleGap = 4.dp
private val SwipeArrow = 16.dp
private val SwipeTargetSample = 24.dp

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
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_home_search_pill)),
            leadingIcon = R.drawable.ic_search,
            subtitle =
                stringResource(
                    if (prefs.showSearchPill) {
                        R.string.settings_home_search_pill_visible
                    } else {
                        R.string.settings_home_search_pill_hidden
                    }
                ),
            checked = prefs.showSearchPill,
            onClick = {
                settings.setShowSearchPill(!prefs.showSearchPill)
                context.revealPreview(PreviewAnchor.BOTTOM)
            },
            modifier = Modifier.settingAnchor("dock.home_pill")
        )
        SettingReveal(visible = noDock) {
            Note(stringResource(R.string.settings_dock_off_note))
        }
        SettingReveal(visible = !noDock) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_dock_plate)),
                leadingIcon = R.drawable.ic_dock,
                subtitle =
                    stringResource(
                        if (prefs.dockPlate) R.string.settings_dock_plate_on else R.string.settings_dock_plate_off
                    ),
                checked = prefs.dockPlate,
                onClick = { settings.setDockPlate(!prefs.dockPlate) },
                modifier = Modifier.settingAnchor("dock.plate")
            )
            // El orden se cambia en el propio dock: la miniatura no recibe toques y otra lista sería
            // un segundo sitio para lo mismo. Aquí solo se dice cómo.
            Note(stringResource(R.string.settings_dock_move_note))
        }
    }
    SettingReveal(visible = !noDock) {
        SettingsGroup(stringResource(R.string.settings_dock_group_names), id = "dock.labels") {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_dock_group_names)),
                leadingIcon = R.drawable.ic_text_fields,
                subtitle =
                    stringResource(if (prefs.dockLabels) R.string.settings_labels_on else R.string.settings_labels_off),
                checked = prefs.dockLabels,
                onClick = { settings.setDockLabels(!prefs.dockLabels) },
                modifier = Modifier.settingAnchor("dock.label_choice")
            )
        }

        SettingsGroup(stringResource(R.string.settings_dock_group_dots), id = "dock.dots") {
            SettingReveal(visible = !access.notifications) {
                RequirementRow(R.string.settings_needs_notifications, access.onNotifications)
            }
            DependentSwitch(
                title = R.string.settings_unread,
                icon = R.drawable.ic_notifications,
                on = prefs.unreadDots,
                met = access.notifications,
                onToggle = { settings.toggleUnreadDots() },
                subtitle =
                    stringResource(if (prefs.unreadDots) R.string.settings_unread_on else R.string.settings_unread_off),
                modifier = Modifier.settingAnchor("dock.unread_dots")
            )
            SettingReveal(visible = prefs.unreadDots && access.notifications) {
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
                subtitle =
                    stringResource(
                        if (prefs.dockGestures) R.string.settings_summary_on else R.string.settings_summary_off
                    ),
                checked = prefs.dockGestures,
                onClick = { settings.toggleDockGestures() },
                modifier = Modifier.settingAnchor("dock.gestures")
            )
            SettingReveal(visible = prefs.dockGestures) {
                SettingAnchor("dock.swipe_targets") { SwipeTargets(context, home) }
            }
        }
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

private sealed interface SwipeSlotOwner {
    val owner: String
    val label: String
    val app: AppEntry?

    class App(override val app: AppEntry) : SwipeSlotOwner {
        override val owner: String get() = app.key.toString()
        override val label: String get() = app.label
    }

    class Stack(val position: Int, val stack: DockSlot.Stack) : SwipeSlotOwner {
        override val owner: String get() = stackSwipeOwner(position)
        override val label: String get() = stack.name
        override val app: AppEntry? get() = null
    }
}

/**
 * A dónde lleva deslizar hacia arriba sobre cada icono o pila del dock: el destino va en pequeño en
 * su esquina, y un toque abre el selector.
 */
@Composable
private fun SwipeTargets(context: SettingsContext, home: HomeViewModel) {
    val targets by home.swipeTargets.collectAsStateWithLifecycle()
    val shortcuts by home.shortcuts.collectAsStateWithLifecycle()
    val items =
        remember(context.dock) {
            context.dock.mapIndexedNotNull { position, slot ->
                when (slot) {
                    DockSlot.Empty -> null
                    is DockSlot.App -> SwipeSlotOwner.App(slot.app)
                    is DockSlot.Stack -> SwipeSlotOwner.Stack(position, slot)
                }
            }
        }
    // Clave del hueco cuyo destino se está eligiendo en su hoja; se resuelve siempre contra `items`.
    var pickingOwner by remember { mutableStateOf<String?>(null) }
    val undo = LocalUndo.current
    val resources = LocalResources.current

    Note(
        stringResource(
            if (items.isEmpty()) R.string.settings_swipe_targets_empty else R.string.settings_swipe_targets
        )
    )
    AppGrid {
        items.forEach { item ->
            val target = targets[item.owner]
            AppTile(
                label = item.label,
                description =
                    if (target == null) {
                        stringResource(R.string.settings_swipe_target_none, item.label)
                    } else {
                        stringResource(R.string.settings_swipe_target, item.label, target.label)
                    },
                interaction = Modifier.clickable(role = Role.Button) { pickingOwner = item.owner },
                // La misma marca que lleva en el dock: así se reconoce allí cuál tiene destino.
                swipeMark = target != null
            ) {
                Box(Modifier.size(AlisioTokens.DockIconSize)) {
                    when (item) {
                        is SwipeSlotOwner.App -> AppIcon(item.app.icon, AlisioTokens.DockIconSize)
                        is SwipeSlotOwner.Stack -> StackSlotIcon(item.stack, AlisioTokens.DockIconSize)
                    }
                    if (target != null) {
                        SwipeTargetIcon(
                            target,
                            TargetBadgeSize,
                            Modifier.align(Alignment.BottomEnd).offset(x = TargetBadgeOffset, y = TargetBadgeOffset)
                        )
                    }
                }
            }
        }
    }

    RetainedSheet(
        value = pickingOwner?.let { owner -> items.firstOrNull { it.owner == owner } }
    ) { item, visible, onHidden ->
        val swipeStack = rememberSwipeStackActions(item.owner, home)
        SwipeTargetSheet(
            ownApp = item.app,
            apps = context.apps,
            shortcuts = shortcuts,
            target = targets[item.owner],
            shortcutIcon = home::shortcutIcon,
            swipeStack = swipeStack,
            onSetTarget = { target ->
                val replacingStack = targets[item.owner] is SwipeTarget.Stack
                val restore = home.setSwipeTarget(item.owner, target)
                if (replacingStack) undo.show(resources.getString(R.string.undo_stack_removed), restore)
            },
            onDismiss = { pickingOwner = null },
            visible = visible,
            onHidden = onHidden
        )
    }
}
