package dev.jesusmolano.alisio.feature.appmenu

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.search.filterByName
import dev.jesusmolano.alisio.core.ui.SheetDismissPolicy
import dev.jesusmolano.alisio.core.usage.usageDuration
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppKey
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.ownedBy
import dev.jesusmolano.alisio.data.home.ResolvedStack
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.feature.home.StackEditor
import dev.jesusmolano.alisio.feature.home.StackEditorHeader
import dev.jesusmolano.alisio.feature.home.StackEditorStep
import dev.jesusmolano.alisio.feature.home.StackSlotIcon
import dev.jesusmolano.alisio.feature.home.SwipeStackActions
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.IconLabel
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetHeaderContent
import dev.jesusmolano.alisio.ui.components.SheetStepContent
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.components.sheetScrollBarrier
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalIconShape

// Los que caben sin que la hoja se convierta en una lista: las acciones de la app van primero.
private const val MENU_SHORTCUTS = 6
private const val PICKER_SHORTCUTS = 8
private val HeaderIconSize = 56.dp

// El icono de un hueco (44 dp) va centrado en su toque de 48 dp, y es el icono el que cae en el filo.
private val SlotRowInset = 12.dp - (AlisioTokens.MinTouch - AlisioTokens.IconSlot) / 2
private const val SCROLLABLE_DOCK_SLOTS = 6

/** Lo que el Interior de app necesita saber del uso de hoy y cómo pedirlo. */
class AppUsage(val granted: Boolean, val today: suspend () -> Long?, val onGrant: () -> Unit)

/**
 * Lo que se puede hacer con el hueco del dock que ocupa la app; es lo que ofrece su hoja y, además,
 * moverlo sin arrastrar.
 *
 * @param position el hueco de la app, desde 0.
 * @param move los huecos a los que llevarla; `null` con un solo hueco, donde no hay orden que cambiar.
 *   Su `onPlace` mueve el hueco como el arrastre del dock y cierra la hoja.
 */
class SlotActions(
    val position: Int,
    val move: DockPlacement?,
    val onChangeApp: () -> Unit,
    val onMakeStack: () -> Unit,
    val onClear: () -> Unit
)

/**
 * «Poner en el dock»: los huecos del dock en miniatura, para llevar a uno la app de la hoja.
 *
 * @param holds si la app ya está en ese hueco, suelta o dentro de su pila.
 * @param description lo que TalkBack lee de cada hueco: las miniaturas no llevan nombre.
 * @param icon dibuja el hueco con las piezas del dock, al lado que se le pide.
 */
class DockPlacement(
    val slots: Int,
    val holds: (Int) -> Boolean,
    val description: @Composable (Int) -> String,
    val icon: @Composable (position: Int, size: Dp) -> Unit,
    val onPlace: (Int) -> Unit
)

/**
 * Lo que se hace con la app fuera de Alisio (ficha, Play Store, compartir, notificaciones). Quien
 * abre la hoja cierra antes de salir a otra pantalla.
 *
 * @param fromPlay si se instaló desde Play Store: solo entonces hay ficha de Play que ver o compartir.
 * @param onNotifications `null` si la app es de otro perfil, cuyos ajustes no se pueden abrir desde aquí.
 */
class AppActions(
    val fromPlay: suspend () -> Boolean,
    val onAppInfo: () -> Unit,
    val onPlayStore: () -> Unit,
    val onShare: () -> Unit,
    val onNotifications: (() -> Unit)?
)

/** Una isla de Zonas con el nombre que se enseña. */
class ZoneChoice(val id: ZoneId, val name: String)

/**
 * «Mover a otra isla»: la isla en la que está la app y las demás a las que puede ir.
 *
 * @param choices [current] y sus destinos posibles, en el orden en que se ven en Zonas.
 */
class ZoneMove(val current: ZoneId, val choices: List<ZoneChoice>, val onMove: (ZoneId) -> Unit)

/**
 * Partes de [AppMenuSheet] listas para montarse en un [AlisioSheet] compartido y evitar parpadeos
 * del velo al pasar desde una pila u otro paso de Inicio.
 */
@Composable
fun rememberAppMenuSheetParts(
    app: AppEntry,
    apps: List<AppEntry>,
    shortcuts: List<ShortcutEntry>,
    target: SwipeTarget?,
    gesturesEnabled: Boolean,
    usage: AppUsage,
    slot: SlotActions?,
    dock: DockPlacement?,
    onGrantHomeRole: (() -> Unit)?,
    zones: ZoneMove?,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    look: AppLook,
    onOpenShortcut: (ShortcutEntry) -> Unit,
    onUnpin: ((ShortcutEntry) -> Unit)?,
    onSetTarget: (SwipeTarget.Direct?) -> Unit,
    actions: AppActions,
    onUninstall: (() -> Unit)?,
    onDismiss: () -> Unit,
    startAtZone: Boolean = false,
    onRemoveRecent: (() -> Unit)? = null,
    locked: Boolean = false,
    lockAvailable: Boolean = true,
    onToggleLock: ((Boolean) -> Unit)? = null,
    paused: Boolean = false,
    onTogglePause: ((Boolean) -> Unit)? = null,
    recentsGuardActive: Boolean = true,
    onEnableRecentsGuard: (() -> Unit)? = null,
    swipeStack: SwipeStackActions? = null
): AppMenuSheetParts {
    // El segundo paso que ocupa la hoja, si hay alguno: nunca una hoja sobre otra.
    var step by remember(app.key, slot?.position, startAtZone) {
        mutableStateOf(if (startAtZone) MenuStep.ZONE else MenuStep.MAIN)
    }
    var swipeEditorStep by remember(app.key, slot?.position) { mutableStateOf(StackEditorStep.MAIN) }
    var pendingRestoreSwipe by remember(app.key, slot?.position) { mutableStateOf<(() -> Unit)?>(null) }
    val editedSwipe =
        (target as? SwipeTarget.Stack)?.stack
            ?: ResolvedStack(swipeStack?.defaultName.orEmpty(), emptyList(), StackIcon.FOLDER, "")
    var swipeName by remember(app.key) { mutableStateOf(editedSwipe.name) }
    val own = rememberOwnShortcuts(shortcuts, app)
    val icons = rememberShortcutIcons(own, shortcutIcon)
    val back = { step = MenuStep.MAIN }

    fun finishSwipeIfEmpty() {
        val restore = pendingRestoreSwipe
        if (restore != null && (target as? SwipeTarget.Stack)?.stack?.isEmpty != false) {
            restore()
        }
        pendingRestoreSwipe = null
    }

    val onSheetBack: (() -> Unit)? =
        when {
            step == MenuStep.MAIN -> null

            step == MenuStep.SWIPE_STACK && swipeEditorStep != StackEditorStep.MAIN -> {
                { swipeEditorStep = StackEditorStep.MAIN }
            }

            step == MenuStep.SWIPE_STACK -> {
                {
                    finishSwipeIfEmpty()
                    back()
                }
            }

            else -> back
        }

    return AppMenuSheetParts(
        onDismiss = {
            finishSwipeIfEmpty()
            onDismiss()
        },
        onBack = onSheetBack,
        dismissFromContent = step == MenuStep.MAIN,
        header = {
            SheetHeaderContent(step) { currentStep ->
                when (currentStep) {
                    MenuStep.MAIN -> Box(Modifier.padding(horizontal = AlisioTokens.Outset)) { Header(app, usage) }

                    MenuStep.TARGET ->
                        SheetTitle(stringResource(R.string.appmenu_swipe_title), onBack = back)

                    MenuStep.SWIPE_STACK ->
                        StackEditorHeader(
                            step = swipeEditorStep,
                            stack = editedSwipe,
                            name = swipeName,
                            onNameChange = {
                                swipeName = it
                                if (it.isNotBlank()) swipeStack?.onRename?.invoke(it.trim())
                            },
                            onBack = onSheetBack
                        )

                    else -> Unit
                }
            }
        },
        body = {
            SheetStepContent(step, modifier = Modifier.weight(1f, fill = false)) { currentStep ->
                Column(Modifier.fillMaxWidth()) {
                    when (currentStep) {
                        MenuStep.TARGET ->
                            TargetPicker(
                                excludeAppKey = app.key,
                                apps = apps,
                                shortcuts = shortcuts,
                                own = own,
                                icons = icons,
                                target = target,
                                onPick = {
                                    val replacingStack = target is SwipeTarget.Stack
                                    pendingRestoreSwipe = null
                                    onSetTarget(it)
                                    // Cerrar deja visible la barra de deshacer al sustituir o quitar una pila propia.
                                    if (replacingStack) onDismiss() else back()
                                },
                                onCreateStack =
                                    swipeStack?.let { actions ->
                                        {
                                            pendingRestoreSwipe = actions.onCreate()
                                            swipeName = actions.defaultName
                                            swipeEditorStep = StackEditorStep.ADD_APPS
                                            step = MenuStep.SWIPE_STACK
                                        }
                                    },
                                onEditStack =
                                    swipeStack?.let {
                                        {
                                            swipeName = editedSwipe.name
                                            swipeEditorStep = if (editedSwipe.isEmpty) {
                                                StackEditorStep.ADD_APPS
                                            } else {
                                                StackEditorStep.MAIN
                                            }
                                            step = MenuStep.SWIPE_STACK
                                        }
                                    }
                            )

                        MenuStep.SWIPE_STACK -> {
                            val actions = swipeStack
                            if (actions != null) {
                                StackEditor(
                                    editorKey = "swipe:${app.key}",
                                    step = swipeEditorStep,
                                    onStepChange = { swipeEditorStep = it },
                                    stack = editedSwipe,
                                    apps = apps,
                                    onToggleInStack = { candidate ->
                                        pendingRestoreSwipe = null
                                        actions.onToggleApp(candidate)
                                    },
                                    onSetStackIcon = actions.onSetIcon,
                                    onPickImage = actions.onPickImage,
                                    onReorderStack = actions.onReorder,
                                    onRemoveShortcut = actions.onRemoveShortcut,
                                    onRemove = {
                                        pendingRestoreSwipe = null
                                        actions.onRemove()
                                        onDismiss()
                                    },
                                    onChangeSwipeTarget = {
                                        finishSwipeIfEmpty()
                                        step = MenuStep.TARGET
                                    }
                                )
                            } else {
                                LaunchedEffect(Unit) { back() }
                            }
                        }

                        MenuStep.ICON -> IconStep(app, look, onDone = onDismiss, onBack = back)

                        MenuStep.NAME -> NameStep(app, look, onDone = onDismiss, onBack = back)

                        // El paso solo se abre con su fila, que no sale sin hueco ni destinos; si desaparecen con
                        // la hoja abierta (el dock cambia), se vuelve a lo principal.
                        MenuStep.MOVE -> {
                            val move = slot?.move
                            if (move != null) MoveStep(move, onBack = back) else LaunchedEffect(Unit) { back() }
                        }

                        MenuStep.ZONE -> {
                            val zone = zones
                            if (zone != null) {
                                // Abierta directamente en este paso (la acción «Mover a otra isla» de TalkBack en
                                // Zonas), elegir isla acaba lo pedido y cierra la hoja.
                                ZoneStep(zone, onPick = {
                                    if (it != zone.current) zone.onMove(it)
                                    if (startAtZone) onDismiss() else back()
                                }, onBack = back)
                            } else {
                                LaunchedEffect(Unit) { back() }
                            }
                        }

                        MenuStep.MAIN -> MainStep(
                            app, actions, onGrantHomeRole, own, icons, onOpenShortcut, onUnpin, gesturesEnabled,
                            target, zones, dock, slot, look, onUninstall, onDismiss, onRemoveRecent, locked,
                            lockAvailable, onToggleLock, paused, onTogglePause, recentsGuardActive,
                            onEnableRecentsGuard,
                            onStep = { next ->
                                if (next == MenuStep.SWIPE_STACK) {
                                    swipeName = editedSwipe.name
                                    swipeEditorStep =
                                        if (editedSwipe.isEmpty) StackEditorStep.ADD_APPS else StackEditorStep.MAIN
                                }
                                step = next
                            }
                        )
                    }
                }
            }
        }
    )
}

class AppMenuSheetParts(
    val onDismiss: () -> Unit,
    val onBack: (() -> Unit)?,
    val dismissFromContent: Boolean,
    val header: @Composable ColumnScope.() -> Unit,
    val body: @Composable ColumnScope.() -> Unit
)

/**
 * Interior de app (§5.6, §6, DISENO §6.5): la hoja que sale al mantener pulsada una app del dock, de
 * una pila, de Zonas o de la barra. Enseña su uso de hoy y, bajo la cabecera, las acciones rápidas
 * (ficha, Play Store, ocultar, desinstalar); abre sus accesos directos; según de dónde salga, ofrece
 * su hueco del dock (gesto, mover, cambiar, pila) o los huecos donde ponerla; después personaliza
 * icono, nombre e isla, comparte y lleva a sus notificaciones, y al final, aparte, lo que la quita o
 * la frena: ocultar, pausa, vaciar, desinstalar.
 *
 * @param shortcuts todos los accesos directos conocidos: los de [app] se listan, y cualquiera puede
 *   elegirse como destino.
 * @param target destino secundario actual del icono, si lo tiene.
 * @param gesturesEnabled con los gestos del dock apagados en los ajustes no se ofrece elegir destino.
 * @param slot acciones del hueco del dock; `null` cuando la hoja no sale de un hueco.
 * @param dock huecos donde poner la app; `null` cuando la hoja sale de un hueco, que ya es el suyo.
 * @param onGrantHomeRole pide ser la app de inicio; con valor, falta ese rol y sin él el sistema no
 *   da los accesos directos de ninguna app.
 * @param zones `null` mientras Zonas no ha cargado: entonces no se ofrece cambiar de isla.
 *   Elegir isla es un paso de la hoja: la app se mueve al tocarla y se vuelve a lo principal.
 * @param shortcutIcon carga el icono propio de un acceso directo; `null` si no tiene.
 * @param look cambia el icono y el nombre de la app (cada uno, un paso de la hoja) y la oculta.
 * @param onUnpin quita un acceso fijado a Alisio; `null` si desde aquí no se ofrece.
 * @param onUninstall pide al sistema desinstalar la app; `null` si no se puede (del sistema u otro perfil).
 * @param startAtZone la hoja se abre ya en el paso de elegir isla; atrás lleva a lo principal.
 * @param onRemoveRecent quita la app de Recientes de la barra; solo cuando la hoja sale de ahí.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppMenuSheet(
    app: AppEntry,
    apps: List<AppEntry>,
    shortcuts: List<ShortcutEntry>,
    target: SwipeTarget?,
    gesturesEnabled: Boolean,
    usage: AppUsage,
    slot: SlotActions?,
    dock: DockPlacement?,
    onGrantHomeRole: (() -> Unit)?,
    zones: ZoneMove?,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    look: AppLook,
    onOpenShortcut: (ShortcutEntry) -> Unit,
    onUnpin: ((ShortcutEntry) -> Unit)?,
    onSetTarget: (SwipeTarget.Direct?) -> Unit,
    actions: AppActions,
    onUninstall: (() -> Unit)?,
    onDismiss: () -> Unit,
    startAtZone: Boolean = false,
    onRemoveRecent: (() -> Unit)? = null,
    locked: Boolean = false,
    lockAvailable: Boolean = true,
    onToggleLock: ((Boolean) -> Unit)? = null,
    paused: Boolean = false,
    onTogglePause: ((Boolean) -> Unit)? = null,
    recentsGuardActive: Boolean = true,
    onEnableRecentsGuard: (() -> Unit)? = null,
    swipeStack: SwipeStackActions? = null
) {
    val parts =
        rememberAppMenuSheetParts(
            app = app,
            apps = apps,
            shortcuts = shortcuts,
            target = target,
            gesturesEnabled = gesturesEnabled,
            usage = usage,
            slot = slot,
            dock = dock,
            onGrantHomeRole = onGrantHomeRole,
            zones = zones,
            shortcutIcon = shortcutIcon,
            look = look,
            onOpenShortcut = onOpenShortcut,
            onUnpin = onUnpin,
            onSetTarget = onSetTarget,
            actions = actions,
            onUninstall = onUninstall,
            onDismiss = onDismiss,
            startAtZone = startAtZone,
            onRemoveRecent = onRemoveRecent,
            locked = locked,
            lockAvailable = lockAvailable,
            onToggleLock = onToggleLock,
            paused = paused,
            onTogglePause = onTogglePause,
            recentsGuardActive = recentsGuardActive,
            onEnableRecentsGuard = onEnableRecentsGuard,
            swipeStack = swipeStack
        )
    AlisioSheet(
        onDismiss = parts.onDismiss,
        onBack = parts.onBack,
        dismissFromContent = parts.dismissFromContent,
        header = parts.header,
        content = parts.body
    )
}

/** Los pasos de la hoja: lo principal, o uno de sus segundos pasos. */
private enum class MenuStep { MAIN, TARGET, SWIPE_STACK, ICON, NAME, MOVE, ZONE }

/**
 * Lo principal del Interior, con tres etiquetas como mucho: cabecera y acciones rápidas; «Accesos
 * directos»; «En el dock» o «Poner en el dock»; «Personalizar»; y, sin etiqueta, compartir y
 * notificaciones, la zona de quitar y Desinstalar.
 */
@Composable
private fun MainStep(
    app: AppEntry,
    actions: AppActions,
    onGrantHomeRole: (() -> Unit)?,
    own: List<ShortcutEntry>,
    icons: Map<String, Bitmap>,
    onOpenShortcut: (ShortcutEntry) -> Unit,
    onUnpin: ((ShortcutEntry) -> Unit)?,
    gesturesEnabled: Boolean,
    target: SwipeTarget?,
    zones: ZoneMove?,
    dock: DockPlacement?,
    slot: SlotActions?,
    look: AppLook,
    onUninstall: (() -> Unit)?,
    onDismiss: () -> Unit,
    onRemoveRecent: (() -> Unit)?,
    locked: Boolean,
    lockAvailable: Boolean,
    onToggleLock: ((Boolean) -> Unit)?,
    paused: Boolean,
    onTogglePause: ((Boolean) -> Unit)?,
    recentsGuardActive: Boolean,
    onEnableRecentsGuard: (() -> Unit)?,
    onStep: (MenuStep) -> Unit
) {
    // Mientras se lee el instalador no se ofrece Play: mejor que aparezca tarde que ofrecer una ficha vacía.
    val fromPlay by produceState(false, app.key) { value = actions.fromPlay() }
    Column(
        Modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AlisioTokens.Outset)
            .padding(bottom = 16.dp)
    ) {
        QuickActions(
            app = app,
            fromPlay = fromPlay,
            actions = actions,
            // La hoja se cierra al ocultar: abierta taparía la barra de deshacer.
            onHide = {
                look.onHide(app, true)
                onDismiss()
            },
            // Solo la desinstalación entera: la de actualizaciones necesita su título largo, en el pie.
            onUninstall = onUninstall.takeIf { app.removal == Removal.UNINSTALL }
        )
        if (onGrantHomeRole != null) {
            SectionLabel(stringResource(R.string.appmenu_shortcuts))
            // El secundario dice por qué se pide: sin el rol, el sistema no da accesos directos.
            ItemRow(
                title = AnnotatedString(stringResource(R.string.settings_home_role)),
                leadingIcon = R.drawable.ic_home,
                subtitle = stringResource(R.string.appmenu_home_role_hint),
                trailing = stringResource(R.string.settings_allow),
                onClick = onGrantHomeRole
            )
        } else if (own.isNotEmpty()) {
            SectionLabel(stringResource(R.string.appmenu_shortcuts))
            own.forEach { shortcut ->
                ItemRow(
                    title = AnnotatedString(shortcut.label),
                    icon = icons[shortcut.key],
                    leadingIcon = R.drawable.ic_bolt,
                    onClick = { onOpenShortcut(shortcut) },
                    // Uno fijado con «Añadir a inicio» se quita aquí: no hay otro sitio donde hacerlo.
                    actions =
                        if (onUnpin != null && shortcut.info.isPinned) {
                            {
                                RoundIconButton(
                                    R.drawable.ic_close,
                                    stringResource(R.string.appmenu_unpin, shortcut.label),
                                    AlisioTokens.TextSecondary,
                                    { onUnpin(shortcut) }
                                )
                            }
                        } else {
                            null
                        }
                )
            }
        }
        // Lo que se busca al mantener un icono del dock va antes que el aspecto. El gesto solo existe
        // en apps sueltas del dock, así que va en su grupo.
        if (slot != null) {
            SectionLabel(stringResource(R.string.appmenu_in_dock))
            if (gesturesEnabled) {
                TargetRow(target, icons) {
                    // Si el destino ya es una pila propia, abre directamente su editor.
                    onStep(if (target is SwipeTarget.Stack) MenuStep.SWIPE_STACK else MenuStep.TARGET)
                }
            }
            slot.move?.let { move -> MoveRow(slot.position, move, onClick = { onStep(MenuStep.MOVE) }) }
            ItemRow(
                title = AnnotatedString(stringResource(R.string.appmenu_change_app)),
                leadingIcon = R.drawable.ic_swap_horiz,
                onClick = slot.onChangeApp
            )
            ItemRow(
                title = AnnotatedString(stringResource(R.string.slot_make_stack)),
                leadingIcon = R.drawable.ic_stacks,
                onClick = slot.onMakeStack
            )
        }
        if (dock != null) {
            SectionLabel(stringResource(R.string.appmenu_dock))
            DockSlots(dock, inScrollableParent = true)
        }
        LookRows(
            app = app,
            onIcon = { onStep(MenuStep.ICON) },
            onName = { onStep(MenuStep.NAME) },
            zone = zones,
            onZone = { onStep(MenuStep.ZONE) }
        )
        // Lo que sale al sistema o a otra app, sin etiqueta: no cambia nada en Alisio.
        if (fromPlay || actions.onNotifications != null) {
            Spacer(Modifier.height(AlisioTokens.GroupGap))
            if (fromPlay) {
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.appmenu_share)),
                    leadingIcon = R.drawable.ic_share,
                    subtitle = stringResource(R.string.appmenu_share_hint),
                    onClick = actions.onShare
                )
            }
            actions.onNotifications?.let { onNotifications ->
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.appmenu_notifications)),
                    leadingIcon = R.drawable.ic_notifications,
                    subtitle = stringResource(R.string.appmenu_notifications_hint),
                    onClick = onNotifications
                )
            }
        }
        // La zona de quitar, sin etiqueta y aparte: ocultar y vaciar el hueco se pueden deshacer.
        Spacer(Modifier.height(AlisioTokens.GroupGap))
        // Lo más leve de la zona de quitar, y lo primero: solo la esconde de Recientes hasta que se abra.
        if (onRemoveRecent != null) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.appmenu_remove_recent)),
                leadingIcon = R.drawable.ic_close,
                subtitle = stringResource(R.string.appmenu_remove_recent_hint),
                onClick = onRemoveRecent
            )
        }
        if (onToggleLock != null) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.appmenu_lock)),
                leadingIcon = R.drawable.ic_lock,
                subtitle =
                    stringResource(
                        when {
                            !lockAvailable && !locked -> R.string.settings_hidden_lock_unavailable
                            locked -> R.string.appmenu_lock_on_hint
                            else -> R.string.appmenu_lock_off_hint
                        }
                    ),
                subtitleLines = Int.MAX_VALUE,
                checked = locked,
                enabled = lockAvailable || locked,
                onClick = { onToggleLock(!locked) }
            )
            AnimatedVisibility(
                visible = locked && !recentsGuardActive && onEnableRecentsGuard != null,
                enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.standard())
            ) {
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.appmenu_lock_recents_title)),
                    leadingIcon = R.drawable.ic_accessibility,
                    subtitle = stringResource(R.string.appmenu_lock_recents_hint),
                    subtitleLines = Int.MAX_VALUE,
                    onClick = {
                        onDismiss()
                        onEnableRecentsGuard?.invoke()
                    }
                )
            }
        }
        if (onTogglePause != null) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.appmenu_pause)),
                leadingIcon = R.drawable.ic_schedule,
                subtitle =
                    stringResource(if (paused) R.string.appmenu_pause_on_hint else R.string.appmenu_pause_off_hint),
                subtitleLines = Int.MAX_VALUE,
                checked = paused,
                onClick = { onTogglePause(!paused) }
            )
        }
        // Si la app ya está oculta, no sale en QuickActions: aquí queda el interruptor para volver a mostrarla.
        if (app.hidden) HideRow(app, onHide = { look.onHide(app, it) })
        if (slot != null) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.picker_clear)),
                leadingIcon = R.drawable.ic_close,
                secondary = true,
                onClick = slot.onClear
            )
        }
        // Solo actualizaciones de apps del sistema: la desinstalación completa ya está arriba en QuickActions.
        if (onUninstall != null && app.removal == Removal.UPDATES) {
            Spacer(Modifier.height(AlisioTokens.GroupGap))
            ItemRow(
                title = AnnotatedString(stringResource(R.string.appmenu_uninstall_updates)),
                leadingIcon = R.drawable.ic_delete,
                subtitle = stringResource(R.string.appmenu_uninstall_hint),
                secondary = true,
                onClick = onUninstall
            )
        }
    }
}

/**
 * El selector de destino al deslizar en su propia hoja, para elegirlo sin pasar por el Interior de
 * app: lo usan los ajustes, que enseñan el destino de cada icono o pila del dock.
 *
 * @param ownApp la app del dock si el dueño es una app suelta; `null` si es una pila del dock.
 * @param onSetTarget fija el destino; `null` lo quita. La hoja se cierra al elegir.
 */
@Composable
fun SwipeTargetSheet(
    ownApp: AppEntry?,
    apps: List<AppEntry>,
    shortcuts: List<ShortcutEntry>,
    target: SwipeTarget?,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    swipeStack: SwipeStackActions,
    onSetTarget: (SwipeTarget.Direct?) -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    var step by remember {
        mutableStateOf(if (target is SwipeTarget.Stack) SwipeSheetStep.STACK else SwipeSheetStep.PICKER)
    }
    var editorStep by remember {
        mutableStateOf(
            if ((target as? SwipeTarget.Stack)?.stack?.isEmpty == true) {
                StackEditorStep.ADD_APPS
            } else {
                StackEditorStep.MAIN
            }
        )
    }
    var pendingRestore by remember { mutableStateOf<(() -> Unit)?>(null) }
    val edited =
        (target as? SwipeTarget.Stack)?.stack
            ?: ResolvedStack(swipeStack.defaultName, emptyList(), StackIcon.FOLDER, "")
    var stackName by remember(ownApp?.key) { mutableStateOf(edited.name) }
    val own = rememberOwnShortcuts(shortcuts, ownApp)
    val icons = rememberShortcutIcons(own, shortcutIcon)

    fun finishIfEmpty() {
        val restore = pendingRestore
        if (restore != null && (target as? SwipeTarget.Stack)?.stack?.isEmpty != false) {
            restore()
        }
        pendingRestore = null
    }

    val onSheetBack: (() -> Unit)? =
        when {
            step == SwipeSheetStep.STACK && editorStep != StackEditorStep.MAIN -> {
                { editorStep = StackEditorStep.MAIN }
            }

            step == SwipeSheetStep.STACK -> {
                {
                    finishIfEmpty()
                    step = SwipeSheetStep.PICKER
                }
            }

            else -> null
        }

    AlisioSheet(
        onDismiss = {
            finishIfEmpty()
            onDismiss()
        },
        onBack = onSheetBack,
        visible = visible,
        onHidden = onHidden,
        header = {
            SheetHeaderContent(step) { currentStep ->
                when (currentStep) {
                    SwipeSheetStep.PICKER -> SheetTitle(stringResource(R.string.appmenu_swipe_title))

                    SwipeSheetStep.STACK ->
                        StackEditorHeader(
                            step = editorStep,
                            stack = edited,
                            name = stackName,
                            onNameChange = {
                                stackName = it
                                if (it.isNotBlank()) swipeStack.onRename(it.trim())
                            },
                            onBack = onSheetBack
                        )
                }
            }
        }
    ) {
        SheetStepContent(step, modifier = Modifier.weight(1f, fill = false)) { currentStep ->
            Column(Modifier.fillMaxWidth()) {
                when (currentStep) {
                    SwipeSheetStep.PICKER ->
                        TargetPicker(
                            excludeAppKey = ownApp?.key,
                            apps = apps,
                            shortcuts = shortcuts,
                            own = own,
                            icons = icons,
                            target = target,
                            onPick = {
                                pendingRestore = null
                                onSetTarget(it)
                                onDismiss()
                            },
                            onCreateStack = {
                                pendingRestore = swipeStack.onCreate()
                                stackName = swipeStack.defaultName
                                editorStep = StackEditorStep.ADD_APPS
                                step = SwipeSheetStep.STACK
                            },
                            onEditStack = {
                                stackName = edited.name
                                editorStep = if (edited.isEmpty) StackEditorStep.ADD_APPS else StackEditorStep.MAIN
                                step = SwipeSheetStep.STACK
                            }
                        )

                    SwipeSheetStep.STACK ->
                        StackEditor(
                            editorKey = "swipe:${ownApp?.key ?: "stack"}",
                            step = editorStep,
                            onStepChange = { editorStep = it },
                            stack = edited,
                            apps = apps,
                            onToggleInStack = { candidate ->
                                pendingRestore = null
                                swipeStack.onToggleApp(candidate)
                            },
                            onSetStackIcon = swipeStack.onSetIcon,
                            onPickImage = swipeStack.onPickImage,
                            onReorderStack = swipeStack.onReorder,
                            onRemoveShortcut = swipeStack.onRemoveShortcut,
                            onRemove = {
                                pendingRestore = null
                                swipeStack.onRemove()
                                onDismiss()
                            },
                            onChangeSwipeTarget = {
                                finishIfEmpty()
                                step = SwipeSheetStep.PICKER
                            }
                        )
                }
            }
        }
    }
}

private enum class SwipeSheetStep { PICKER, STACK }

/** Los accesos directos de [app], con las acciones por delante de las conversaciones. */
@Composable
private fun rememberOwnShortcuts(shortcuts: List<ShortcutEntry>, app: AppEntry?): List<ShortcutEntry> =
    remember(shortcuts, app) {
        if (app == null) return@remember emptyList()
        shortcuts
            .ownedBy(app)
            .sortedBy { it.isConversation }
            .take(MENU_SHORTCUTS)
    }

/** El icono propio de cada acceso directo, por su clave, según se van leyendo. */
@Composable
private fun rememberShortcutIcons(
    shortcuts: List<ShortcutEntry>,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?
): Map<String, Bitmap> {
    val icons by produceState(emptyMap<String, Bitmap>(), shortcuts.map { it.key }) {
        shortcuts.forEach { shortcut -> shortcutIcon(shortcut)?.let { value = value + (shortcut.key to it) } }
    }
    return icons
}

/** Icono, nombre y uso de hoy. */
@Composable
private fun Header(app: AppEntry, usage: AppUsage) {
    val today by produceState<Long?>(null, app.key, usage.granted) {
        value = if (usage.granted) usage.today() else null
    }
    Row(
        // Sin aire debajo: lo pone la etiqueta del primer grupo.
        Modifier.fillMaxWidth().padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app.icon, HeaderIconSize)
        Spacer(Modifier.width(AlisioTokens.IconGap))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.label,
                style = MaterialTheme.typography.headlineSmall,
                color = AlisioTokens.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (app.archived) {
                Text(
                    text = stringResource(R.string.app_archived),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlisioTokens.TextSecondary
                )
            } else if (app.suspended) {
                // El sistema la tiene en pausa: lo dice antes que el uso, que es lo que explica el icono apagado.
                Text(
                    text = stringResource(R.string.app_suspended),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlisioTokens.TextSecondary
                )
            } else if (usage.granted) {
                val millis = today
                Text(
                    text =
                        when {
                            // Aún leyendo, o app de otro perfil: la línea guarda su sitio y no salta.
                            millis == null -> ""

                            millis <= 0L -> stringResource(R.string.app_usage_none)

                            else -> stringResource(R.string.app_usage_today, usageText(millis))
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlisioTokens.TextSecondary
                )
            } else {
                // Sin acceso a uso no hay dato que enseñar: en su lugar, el camino para concederlo.
                TextAction(
                    stringResource(R.string.app_usage_allow),
                    onClick = usage.onGrant
                )
            }
        }
    }
}

/**
 * Las acciones rápidas bajo la cabecera, para no tener que desplazarse: ficha, Play Store (solo si
 * se instaló desde allí), ocultar (si no lo está ya) y desinstalar (si se puede).
 */
@Composable
private fun QuickActions(
    app: AppEntry,
    fromPlay: Boolean,
    actions: AppActions,
    onHide: () -> Unit,
    onUninstall: (() -> Unit)?
) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, start = AlisioTokens.Outset, end = AlisioTokens.Outset)) {
        QuickAction(
            R.drawable.ic_info,
            stringResource(R.string.appmenu_quick_info),
            stringResource(R.string.appmenu_app_info),
            actions.onAppInfo,
            Modifier.weight(1f)
        )
        AnimatedVisibility(
            visible = fromPlay,
            enter = fadeIn(AlisioMotion.fast()) + expandHorizontally(AlisioMotion.fast()),
            exit = fadeOut(AlisioMotion.exit()) + shrinkHorizontally(AlisioMotion.exit()),
            modifier = Modifier.weight(1f, fill = fromPlay)
        ) {
            QuickAction(
                R.drawable.ic_open_in_new,
                stringResource(R.string.appmenu_play_store),
                stringResource(R.string.appmenu_play_store_description, app.label),
                actions.onPlayStore,
                Modifier.fillMaxWidth()
            )
        }
        if (!app.hidden) {
            QuickAction(
                R.drawable.ic_visibility_off,
                stringResource(R.string.appmenu_quick_hide),
                stringResource(R.string.hide_title),
                onHide,
                Modifier.weight(1f)
            )
        }
        if (onUninstall != null) {
            QuickAction(
                R.drawable.ic_delete,
                stringResource(R.string.appmenu_uninstall),
                stringResource(R.string.appmenu_uninstall),
                onUninstall,
                Modifier.weight(1f)
            )
        }
    }
}

/** Un botón redondo con su nombre debajo; TalkBack lee solo el botón, con [description]. */
@Composable
private fun QuickAction(
    @DrawableRes icon: Int,
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIconButton(icon, description, AlisioTokens.Text, onClick, container = AlisioTokens.Fill)
        IconLabel(label, Modifier.clearAndSetSemantics {}, color = AlisioTokens.TextSecondary, maxLines = 2)
    }
}

/** El uso como texto corto: «1 h 20 min», «2 h», «35 min» o «< 1 min». También lo usa la línea bajo la hora. */
@Composable
internal fun usageText(millis: Long): String {
    val usage = usageDuration(millis)
    return when {
        usage.underMinute -> stringResource(R.string.usage_under_minute)
        usage.hours == 0 -> stringResource(R.string.usage_minutes, usage.minutes)
        usage.minutes == 0 -> stringResource(R.string.usage_hours, usage.hours)
        else -> stringResource(R.string.usage_hours_minutes, usage.hours, usage.minutes)
    }
}

/**
 * El gesto de deslizar sobre el icono y a dónde lleva: con destino, su icono, para verlo como se
 * verá al abrirlo; sin él, el dibujo del gesto.
 */
@Composable
internal fun TargetRow(target: SwipeTarget?, icons: Map<String, Bitmap>, onClick: () -> Unit) {
    val title = AnnotatedString(stringResource(R.string.appmenu_swipe))
    when (target) {
        null ->
            ItemRow(
                title = title,
                leadingIcon = R.drawable.ic_swipe_up,
                subtitle = stringResource(R.string.appmenu_swipe_none),
                trailing = stringResource(R.string.appmenu_swipe_choose),
                onClick = onClick
            )

        is SwipeTarget.App ->
            ItemRow(
                title = title,
                icon = target.app.icon,
                subtitle = target.app.label,
                trailing = stringResource(R.string.settings_change),
                onClick = onClick
            )

        // El icono de su app repetiría el de la cabecera cuando el acceso es de la misma app: se usa
        // el suyo propio si está cargado y, si no, el dibujo del gesto.
        is SwipeTarget.Shortcut ->
            ItemRow(
                title = title,
                icon = icons[target.shortcut.key],
                leadingIcon = R.drawable.ic_swipe_up,
                subtitle =
                    stringResource(R.string.appmenu_swipe_shortcut, target.shortcut.label, target.shortcut.app.label),
                trailing = stringResource(R.string.settings_change),
                onClick = onClick
            )

        is SwipeTarget.Stack ->
            ItemRow(
                title = title,
                leading = { StackSlotIcon(target.stack, AlisioTokens.IconSlot) },
                subtitle = target.stack.name,
                trailing = stringResource(R.string.settings_change),
                onClick = onClick
            )
    }
}

/**
 * Los huecos del dock, de filo a filo como en el Inicio. Tocar uno pone ahí la app; el que ya la
 * tiene lleva el anillo de elegido y no hace nada.
 */
@Composable
private fun DockSlots(dock: DockPlacement, inScrollableParent: Boolean = false) {
    val shape = LocalIconShape.current
    val view = LocalView.current
    val scroll = dock.slots > SCROLLABLE_DOCK_SLOTS
    val horizontal =
        when {
            scroll && inScrollableParent -> AlisioTokens.Outset
            scroll -> 0.dp
            else -> SlotRowInset
        }
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (scroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = horizontal),
        horizontalArrangement = if (scroll) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween
    ) {
        repeat(dock.slots) { position ->
            val here = dock.holds(position)
            val description = dock.description(position)
            Box(
                Modifier
                    .size(AlisioTokens.MinTouch)
                    .clip(shape)
                    .selectedTile(here, shape)
                    .selectable(selected = here, role = Role.RadioButton) {
                        if (!here) {
                            AlisioHaptics.done(view)
                            dock.onPlace(position)
                        }
                    }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center
            ) { dock.icon(position, AlisioTokens.IconSlot) }
        }
    }
}

/**
 * «Mover»: dónde está la app en el dock y el paso para llevarla a otro hueco sin arrastrar. TalkBack
 * ofrece además moverla un hueco a cada lado, sin abrir el paso; en los extremos falta la que no cabe.
 */
@Composable
private fun MoveRow(position: Int, move: DockPlacement, onClick: () -> Unit) {
    val left = stringResource(R.string.dock_move_left)
    val right = stringResource(R.string.dock_move_right)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.appmenu_dock_move)),
        leadingIcon = R.drawable.ic_drag_indicator,
        subtitle = stringResource(R.string.appmenu_dock_position, position + 1, move.slots),
        trailing = stringResource(R.string.settings_change),
        onClick = onClick,
        modifier =
            Modifier.semantics {
                customActions =
                    listOfNotNull(
                        CustomAccessibilityAction(left) {
                            move.onPlace(position - 1)
                            true
                        }.takeIf { position > 0 },
                        CustomAccessibilityAction(right) {
                            move.onPlace(position + 1)
                            true
                        }.takeIf { position < move.slots - 1 }
                    )
            }
    )
}

/** El paso «Mover en el dock»: los huecos en miniatura; el de la app va marcado y tocar otro la lleva allí. */
@Composable
private fun ColumnScope.MoveStep(move: DockPlacement, onBack: () -> Unit) {
    SheetTitle(stringResource(R.string.appmenu_dock_move_title), onBack = onBack)
    Box(Modifier.padding(horizontal = AlisioTokens.Outset)) { DockSlots(move) }
    Spacer(Modifier.height(24.dp))
}

/**
 * El paso «Isla»: una fila por isla, la actual marcada; tocar otra mueve la app allí. También lo usa
 * la revisión de «Ordenar con Gemini» (`ZoneSortSheet`) para cambiar la isla propuesta.
 */
@Composable
internal fun ColumnScope.ZoneStep(zones: ZoneMove, onPick: (ZoneId) -> Unit, onBack: () -> Unit) {
    SheetTitle(stringResource(R.string.appmenu_zone), onBack = onBack)
    Column(
        Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AlisioTokens.Outset)
            .padding(bottom = 16.dp)
    ) {
        zones.choices.forEach { choice ->
            ItemRow(
                title = AnnotatedString(choice.name),
                selected = choice.id == zones.current,
                onClick = { onPick(choice.id) }
            )
        }
    }
}

/**
 * Elige el destino secundario: una app, un acceso directo o una pila propia. Sin texto, salen
 * primero los accesos directos de la propia app (si el dueño es una app); al escribir se busca en todo.
 */
@Composable
internal fun ColumnScope.TargetPicker(
    excludeAppKey: AppKey?,
    apps: List<AppEntry>,
    shortcuts: List<ShortcutEntry>,
    own: List<ShortcutEntry>,
    icons: Map<String, Bitmap>,
    target: SwipeTarget?,
    onPick: (SwipeTarget.Direct?) -> Unit,
    onCreateStack: (() -> Unit)? = null,
    onEditStack: (() -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    // Deslizar sobre una app para abrir esa misma app no aporta nada; en una pila se ofrecen todas.
    val others = remember(apps, excludeAppKey) {
        if (excludeAppKey == null) apps else apps.filter { it.key != excludeAppKey }
    }
    val foundApps = remember(others, query) { others.filterByName(query) { it.label } }
    val foundShortcuts =
        remember(shortcuts, own, query) {
            if (query.isBlank()) {
                own
            } else {
                shortcuts.distinctBy { it.key }.filterByName(query) { it.label }.take(PICKER_SHORTCUTS)
            }
        }
    val chosenApp = (target as? SwipeTarget.App)?.app?.key
    val chosenShortcut = (target as? SwipeTarget.Shortcut)?.shortcut?.key

    // Invertida como AppPicker: lo primero que se emite queda abajo, pegado al buscador y al pulgar.
    // Así «Crear/Editar pila», «Quitar destino» y los accesos propios no obligan a recorrer todas las apps.
    LazyColumn(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .sheetScrollBarrier(SheetDismissPolicy.HANDLE_AND_HEADER_ONLY),
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset, vertical = 8.dp)
    ) {
        if (query.isBlank()) {
            if (target is SwipeTarget.Stack && onEditStack != null) {
                item(key = "edit-stack") {
                    ItemRow(
                        title = AnnotatedString(target.stack.name),
                        leading = { StackSlotIcon(target.stack, AlisioTokens.IconSlot) },
                        subtitle = stringResource(R.string.stack_edit),
                        trailing = stringResource(R.string.settings_change),
                        onClick = onEditStack
                    )
                }
            } else if (target !is SwipeTarget.Stack && onCreateStack != null) {
                item(key = "create-stack") {
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.slot_new_stack)),
                        leadingIcon = R.drawable.ic_stacks,
                        subtitle = stringResource(R.string.appmenu_swipe_new_stack_hint),
                        onClick = onCreateStack
                    )
                }
            }
            if (target != null) {
                item(key = "clear") {
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.appmenu_swipe_clear)),
                        leadingIcon = R.drawable.ic_close,
                        secondary = true,
                        onClick = { onPick(null) }
                    )
                }
            }
        }
        val shortcutsLabel = if (query.isBlank()) R.string.appmenu_shortcuts else R.string.search_section_shortcuts
        shortcutRows(foundShortcuts, shortcutsLabel, icons, chosenShortcut, onPick)
        items(foundApps, key = { "app:" + it.key }) { candidate ->
            ItemRow(
                title = AnnotatedString(candidate.label),
                icon = candidate.icon,
                selected = candidate.key == chosenApp,
                onClick = { onPick(SwipeTarget.App(candidate)) }
            )
        }
        // Con reverseLayout, la etiqueta emitida después queda visualmente arriba de las apps.
        if ((query.isBlank() || foundShortcuts.isNotEmpty()) && foundApps.isNotEmpty()) {
            item(key = "label:apps") { SectionLabel(stringResource(R.string.stack_all_apps)) }
        }
    }
    // El buscador va al pie, junto al teclado, como en la barra.
    PillTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = stringResource(R.string.appmenu_swipe_search),
        leadingIcon = R.drawable.ic_search,
        modifier =
            Modifier
                .imePadding()
                .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = 12.dp)
    )
}

/**
 * Filas de accesos directos bajo su etiqueta, para una lista invertida: se emiten de la última a la
 * primera y la etiqueta al final, así se leen en su orden de arriba abajo. Sin ninguno no pinta nada.
 */
private fun LazyListScope.shortcutRows(
    shortcuts: List<ShortcutEntry>,
    @StringRes label: Int,
    icons: Map<String, Bitmap>,
    chosenKey: String?,
    onPick: (SwipeTarget.Direct?) -> Unit
) {
    if (shortcuts.isEmpty()) return
    items(shortcuts.asReversed(), key = { it.key }) { shortcut ->
        ItemRow(
            title = AnnotatedString(shortcut.label),
            // Su icono propio si ya se cargó para la hoja; si no, el de su app, que dice de quién es.
            icon = icons[shortcut.key] ?: shortcut.app.icon,
            subtitle = shortcut.app.label,
            selected = shortcut.key == chosenKey,
            onClick = { onPick(SwipeTarget.Shortcut(shortcut)) }
        )
    }
    item(key = "label:$label") { SectionLabel(stringResource(label)) }
}
