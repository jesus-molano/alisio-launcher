package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.stackSwipeOwner
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.core.search.moved
import dev.jesusmolano.alisio.core.text.takeGraphemes
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.home.ResolvedStack
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.feature.appmenu.TargetPicker
import dev.jesusmolano.alisio.feature.appmenu.TargetRow
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetHeaderContent
import dev.jesusmolano.alisio.ui.components.SheetStepContent
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SymbolTileField
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.TitleTextField
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.selectedFirst
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.appIconSize
import kotlin.math.abs
import kotlinx.coroutines.launch

private val StackOrderRowMinHeight = 56.dp
private val StackHeaderIconSize = 36.dp
private val StackEditorIconSize = 40.dp
private val DragScrollEdge = 64.dp
private val DragScrollSpeed = 480.dp

private const val STACK_GLYPH_LENGTH = 2

// La pila abierta: cuatro columnas de filo a filo, con sitio para el nombre bajo cada icono.
private const val STACK_COLUMNS = 4
private val StackCellSpare = 24.dp

/** Pasos internos compartidos del editor de pila. */
internal enum class StackEditorStep { MAIN, ICON, ADD_APPS }

/**
 * Hoja con las apps de una pila, en rejilla como el dock del que sale: un toque abre la app y
 * mantenerla abre su Interior. La cabecera lleva el icono vivo y el botón de editar para no bajar
 * por la lista, y los iconos reflejan avisos sin leer.
 */
@Composable
internal fun StackSheet(
    stack: ResolvedStack,
    onLaunch: (AppEntry) -> Unit,
    onLaunchShortcut: (ShortcutEntry) -> Unit,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    onMenu: (AppEntry) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
    unread: Map<String, Int> = emptyMap(),
    unreadNumber: Boolean = false,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    AlisioSheet(
        onDismiss = onDismiss,
        expanded = false,
        dismissFromContent = true,
        visible = visible,
        onHidden = onHidden,
        header = { StackSheetHeader(stack, onEdit) }
    ) { StackSheetBody(stack, onLaunch, onLaunchShortcut, shortcutIcon, onMenu, unread, unreadNumber) }
}

@Composable
internal fun StackSheetHeader(stack: ResolvedStack, onEdit: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = AlisioTokens.MinTouch)
            .padding(start = AlisioTokens.Edge, end = AlisioTokens.Outset, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StackSlotIcon(stack, StackHeaderIconSize)
        Spacer(Modifier.width(AlisioTokens.Outset))
        Text(
            text = stack.name,
            style = MaterialTheme.typography.headlineSmall,
            color = AlisioTokens.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        RoundIconButton(
            icon = R.drawable.ic_edit,
            description = stringResource(R.string.stack_edit),
            tint = AlisioTokens.TextSecondary,
            onClick = onEdit
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StackSheetBody(
    stack: ResolvedStack,
    onLaunch: (AppEntry) -> Unit,
    onLaunchShortcut: (ShortcutEntry) -> Unit,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    onMenu: (AppEntry) -> Unit,
    unread: Map<String, Int> = emptyMap(),
    unreadNumber: Boolean = false
) {
    val menuLabel = stringResource(R.string.dock_app_menu)
    val iconSize = appIconSize()
    val cellWidth = iconSize + StackCellSpare
    // Las apps y después los accesos fijados desde otras apps, en la misma rejilla.
    val cells: List<Any> = stack.apps + stack.shortcuts
    Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 20.dp)) {
        cells.chunked(STACK_COLUMNS).forEach { row ->
            // De filo a filo, como el dock: el primer icono cae bajo el título.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AlisioTokens.Edge - StackCellSpare / 2),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                row.forEach { cell ->
                    val app = cell as? AppEntry
                    val shortcut = cell as? ShortcutEntry
                    val appUnread =
                        if (app != null) unreadCountFor(listOf(app.component.packageName), unread) else 0
                    Box(
                        Modifier
                            .width(cellWidth)
                            .clip(AlisioTokens.RowShape)
                            .combinedClickable(
                                role = Role.Button,
                                onLongClickLabel = if (app != null) menuLabel else null,
                                onLongClick = app?.let { { onMenu(it) } },
                                onClick = {
                                    if (app != null) {
                                        onLaunch(app)
                                    } else if (shortcut != null) {
                                        onLaunchShortcut(shortcut)
                                    }
                                }
                            )
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        if (app != null) {
                            DockIcon(
                                label = app.label,
                                showLabel = true,
                                size = iconSize,
                                unread = appUnread > 0,
                                unreadCount = appUnread.takeIf { unreadNumber },
                                labelMaxLines = 2
                            ) { AppIcon(app.icon, iconSize) }
                        } else if (shortcut != null) {
                            // Su icono propio, si se deja leer; mientras tanto, el de su app.
                            val icon by produceState(shortcut.app.icon, shortcut.key) {
                                shortcutIcon(shortcut)?.let { value = it }
                            }
                            DockIcon(
                                label = shortcut.label,
                                showLabel = true,
                                size = iconSize,
                                labelMaxLines = 2
                            ) { AppIcon(icon, iconSize) }
                        }
                    }
                }
                // Una fila incompleta guarda los huecos: sus iconos siguen en las mismas columnas.
                repeat(STACK_COLUMNS - row.size) { Spacer(Modifier.width(cellWidth)) }
            }
        }
    }
}

/**
 * Partes reutilizables de una hoja de pila para alojarlas dentro del [AlisioSheet] compartido de
 * Inicio sin parpadeos del velo al cambiar entre rutas.
 */
internal class StackSheetParts(
    val onDismiss: () -> Unit,
    val onBack: (() -> Unit)?,
    val expanded: Boolean = true,
    val dismissFromContent: Boolean = false,
    val header: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
    val body: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
)

/**
 * Partes de [SwipeStackSheet] para montarse en el [AlisioSheet] único del Inicio.
 */
@Composable
internal fun rememberSwipeStackSheetParts(
    owner: String,
    stack: ResolvedStack,
    apps: List<AppEntry>,
    actions: SwipeStackActions,
    onDismiss: () -> Unit
): StackSheetParts {
    val editorKey = "swipe:$owner"
    var step by remember(editorKey) {
        mutableStateOf(if (stack.isEmpty) StackEditorStep.ADD_APPS else StackEditorStep.MAIN)
    }
    var name by remember(editorKey) { mutableStateOf(stack.name) }
    val backToMain: (() -> Unit)? = { step = StackEditorStep.MAIN }.takeIf { step != StackEditorStep.MAIN }
    return StackSheetParts(
        onDismiss = onDismiss,
        onBack = backToMain,
        header = {
            SheetHeaderContent(step) { current ->
                StackEditorHeader(
                    step = current,
                    stack = stack,
                    name = name,
                    onNameChange = {
                        name = it
                        if (it.isNotBlank()) actions.onRename(it.trim())
                    },
                    onBack = backToMain
                )
            }
        },
        body = {
            StackEditor(
                editorKey = editorKey,
                step = step,
                onStepChange = { step = it },
                stack = stack,
                apps = apps,
                onToggleInStack = actions.onToggleApp,
                onSetStackIcon = actions.onSetIcon,
                onPickImage = actions.onPickImage,
                onReorderStack = actions.onReorder,
                onRemoveShortcut = actions.onRemoveShortcut,
                onRemove = {
                    actions.onRemove()
                    onDismiss()
                }
            )
        }
    )
}

/**
 * Hoja para editar directamente una pila propia del gesto de deslizar (al abrirla vacía o pulsar
 * el botón de editar desde [StackSheet]).
 */
@Composable
internal fun SwipeStackSheet(
    owner: String,
    stack: ResolvedStack,
    apps: List<AppEntry>,
    actions: SwipeStackActions,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    val parts = rememberSwipeStackSheetParts(owner, stack, apps, actions, onDismiss)
    AlisioSheet(
        onDismiss = parts.onDismiss,
        onBack = parts.onBack,
        visible = visible,
        onHidden = onHidden,
        header = parts.header,
        content = parts.body
    )
}

private enum class StackSheetStep { MAIN, SWIPE_TARGET, SWIPE_STACK }

/**
 * Hoja para configurar un hueco del dock: elegir su app, convertirlo en pila o vaciarlo. Si ya es
 * una pila, cambia su nombre, su icono, su gesto al deslizar y qué apps contiene; añadir o quitar
 * una app no cierra la hoja.
 */
@Composable
internal fun rememberSlotSheetParts(
    position: Int,
    slot: DockSlot,
    apps: List<AppEntry>,
    shortcuts: List<ShortcutEntry>,
    fillWith: List<AppEntry>,
    gesturesEnabled: Boolean,
    swipeTarget: SwipeTarget?,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    onFill: () -> Unit,
    onPickApp: (AppEntry) -> Unit,
    onToggleInStack: (AppEntry) -> Unit,
    onMakeStack: () -> Unit,
    onRenameStack: (String) -> Unit,
    onSetStackIcon: (StackIcon, String) -> Unit,
    onPickStackImage: () -> Unit,
    onReorderStack: (List<AppEntry>) -> Unit,
    onRemoveShortcut: (ShortcutEntry) -> Unit,
    onSetSwipeTarget: (SwipeTarget.Direct?) -> Unit,
    swipeStack: SwipeStackActions,
    onClear: () -> Unit,
    onDismiss: () -> Unit
): StackSheetParts {
    val stack = slot as? DockSlot.Stack
    var step by remember(position, stack != null) { mutableStateOf(StackSheetStep.MAIN) }
    var dockEditorStep by remember(position, stack != null) {
        mutableStateOf(if (stack?.isEmpty == true) StackEditorStep.ADD_APPS else StackEditorStep.MAIN)
    }
    var swipeEditorStep by remember(position) { mutableStateOf(StackEditorStep.MAIN) }
    var pendingRestoreSwipe by remember(position) { mutableStateOf<(() -> Unit)?>(null) }
    val dockKey = "dock:$position"
    val swipeKey = "swipe:${stackSwipeOwner(position)}"
    var dockName by remember(dockKey, stack != null) { mutableStateOf(stack?.name.orEmpty()) }
    val resolvedDock = stack?.toResolved()
    val editedSwipe =
        (swipeTarget as? SwipeTarget.Stack)?.stack
            ?: ResolvedStack(swipeStack.defaultName, emptyList(), StackIcon.FOLDER, "")
    var swipeName by remember(swipeKey) { mutableStateOf(editedSwipe.name) }

    val swipeShortcut = (swipeTarget as? SwipeTarget.Shortcut)?.shortcut
    val swipeShortcutIcons by produceState(emptyMap<String, Bitmap>(), swipeShortcut?.key) {
        value =
            if (swipeShortcut != null) {
                shortcutIcon(swipeShortcut)?.let { mapOf(swipeShortcut.key to it) }.orEmpty()
            } else {
                emptyMap()
            }
    }

    // Si el usuario creó una pila swipe-up y vuelve/cierra dejándola vacía, restaura el destino previo.
    fun finishSwipeIfEmpty() {
        val restore = pendingRestoreSwipe
        if (restore != null && (swipeTarget as? SwipeTarget.Stack)?.stack?.isEmpty != false) {
            restore()
        }
        pendingRestoreSwipe = null
    }

    val onSheetBack: (() -> Unit)? =
        when {
            stack == null -> null

            step == StackSheetStep.MAIN && dockEditorStep != StackEditorStep.MAIN -> {
                { dockEditorStep = StackEditorStep.MAIN }
            }

            step == StackSheetStep.MAIN -> null

            step == StackSheetStep.SWIPE_STACK && swipeEditorStep != StackEditorStep.MAIN -> {
                { swipeEditorStep = StackEditorStep.MAIN }
            }

            step == StackSheetStep.SWIPE_STACK -> {
                {
                    finishSwipeIfEmpty()
                    step = StackSheetStep.MAIN
                }
            }

            else -> {
                { step = StackSheetStep.MAIN }
            }
        }

    return StackSheetParts(
        onDismiss = {
            finishSwipeIfEmpty()
            onDismiss()
        },
        onBack = onSheetBack,
        header = {
            SheetHeaderContent(
                Triple(stack != null, step, if (step == StackSheetStep.MAIN) dockEditorStep else swipeEditorStep)
            ) {
                when {
                    stack == null -> SheetTitle(stringResource(R.string.slot_title))

                    step == StackSheetStep.MAIN && resolvedDock != null ->
                        StackEditorHeader(
                            step = dockEditorStep,
                            stack = resolvedDock,
                            name = dockName,
                            onNameChange = {
                                dockName = it
                                if (it.isNotBlank()) onRenameStack(it.trim())
                            },
                            onBack = { dockEditorStep = StackEditorStep.MAIN }.takeIf {
                                dockEditorStep != StackEditorStep.MAIN
                            }
                        )

                    step == StackSheetStep.SWIPE_TARGET ->
                        SheetTitle(stringResource(R.string.appmenu_swipe_title), onBack = {
                            step = StackSheetStep.MAIN
                        })

                    step == StackSheetStep.SWIPE_STACK ->
                        StackEditorHeader(
                            step = swipeEditorStep,
                            stack = editedSwipe,
                            name = swipeName,
                            onNameChange = {
                                swipeName = it
                                if (it.isNotBlank()) swipeStack.onRename(it.trim())
                            },
                            onBack = onSheetBack
                        )
                }
            }
        },
        body = {
            SheetStepContent(
                step = (stack != null) to step,
                modifier = Modifier.weight(1f, fill = false)
            ) { (isStack, currentStep) ->
                if (!isStack || resolvedDock == null) {
                    val current = (slot as? DockSlot.App)?.app?.key
                    AppPicker(
                        items = apps,
                        key = { it.key.toString() },
                        label = { it.label },
                        icon = { it.icon },
                        chosen = { it.key == current },
                        onPick = onPickApp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (fillWith.isNotEmpty()) {
                            ItemRow(
                                title = AnnotatedString(stringResource(R.string.slot_fill)),
                                // Las más usadas no salen de Gemini: la estrella queda solo para lo que hace él.
                                leadingIcon = R.drawable.ic_apps,
                                // Las apps que pondrá, no una explicación: se elige sabiendo el resultado.
                                subtitle = fillWith.joinToString(stringResource(R.string.list_separator)) { it.label },
                                onClick = onFill
                            )
                        }
                        ItemRow(
                            title =
                                AnnotatedString(
                                    stringResource(
                                        if (current == null) R.string.slot_new_stack else R.string.slot_make_stack
                                    )
                                ),
                            leadingIcon = R.drawable.ic_stacks,
                            subtitle = stringResource(R.string.slot_make_stack_hint),
                            onClick = onMakeStack
                        )
                        if (current != null) {
                            ItemRow(
                                title = AnnotatedString(stringResource(R.string.picker_clear)),
                                leadingIcon = R.drawable.ic_close,
                                secondary = true,
                                onClick = onClear
                            )
                        }
                    }
                } else {
                    when (currentStep) {
                        StackSheetStep.MAIN ->
                            StackEditor(
                                editorKey = dockKey,
                                step = dockEditorStep,
                                onStepChange = { dockEditorStep = it },
                                stack = resolvedDock,
                                apps = apps,
                                onToggleInStack = onToggleInStack,
                                onSetStackIcon = onSetStackIcon,
                                onPickImage = onPickStackImage,
                                onReorderStack = onReorderStack,
                                onRemoveShortcut = onRemoveShortcut,
                                onRemove = onClear,
                                swipeTarget = swipeTarget,
                                swipeShortcutIcons = swipeShortcutIcons,
                                onEditSwipeTarget =
                                    {
                                        if (swipeTarget is SwipeTarget.Stack) {
                                            swipeName = swipeTarget.stack.name
                                            swipeEditorStep = if (swipeTarget.stack.isEmpty) {
                                                StackEditorStep.ADD_APPS
                                            } else {
                                                StackEditorStep.MAIN
                                            }
                                            step = StackSheetStep.SWIPE_STACK
                                        } else {
                                            step = StackSheetStep.SWIPE_TARGET
                                        }
                                    }.takeIf { gesturesEnabled }
                            )

                        StackSheetStep.SWIPE_TARGET ->
                            TargetPicker(
                                excludeAppKey = null,
                                apps = apps,
                                shortcuts = shortcuts,
                                own = emptyList(),
                                icons = swipeShortcutIcons,
                                target = swipeTarget,
                                onPick = {
                                    val replacingStack = swipeTarget is SwipeTarget.Stack
                                    pendingRestoreSwipe = null
                                    onSetSwipeTarget(it)
                                    // Cerrar deja visible la barra de deshacer al sustituir o quitar una pila propia.
                                    if (replacingStack) onDismiss() else step = StackSheetStep.MAIN
                                },
                                onCreateStack = {
                                    pendingRestoreSwipe = swipeStack.onCreate()
                                    swipeName = swipeStack.defaultName
                                    swipeEditorStep = StackEditorStep.ADD_APPS
                                    step = StackSheetStep.SWIPE_STACK
                                },
                                onEditStack = {
                                    swipeName = editedSwipe.name
                                    swipeEditorStep =
                                        if (editedSwipe.isEmpty) StackEditorStep.ADD_APPS else StackEditorStep.MAIN
                                    step = StackSheetStep.SWIPE_STACK
                                }
                            )

                        StackSheetStep.SWIPE_STACK ->
                            StackEditor(
                                editorKey = swipeKey,
                                step = swipeEditorStep,
                                onStepChange = { swipeEditorStep = it },
                                stack = editedSwipe,
                                apps = apps,
                                onToggleInStack = { app ->
                                    pendingRestoreSwipe = null
                                    swipeStack.onToggleApp(app)
                                },
                                onSetStackIcon = swipeStack.onSetIcon,
                                onPickImage = swipeStack.onPickImage,
                                onReorderStack = swipeStack.onReorder,
                                onRemoveShortcut = swipeStack.onRemoveShortcut,
                                onRemove = {
                                    pendingRestoreSwipe = null
                                    swipeStack.onRemove()
                                    onDismiss()
                                },
                                onChangeSwipeTarget = {
                                    finishSwipeIfEmpty()
                                    step = StackSheetStep.SWIPE_TARGET
                                }
                            )
                    }
                }
            }
        }
    )
}

@Composable
internal fun SlotSheet(
    position: Int,
    slot: DockSlot,
    apps: List<AppEntry>,
    shortcuts: List<ShortcutEntry>,
    fillWith: List<AppEntry>,
    gesturesEnabled: Boolean,
    swipeTarget: SwipeTarget?,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    onFill: () -> Unit,
    onPickApp: (AppEntry) -> Unit,
    onToggleInStack: (AppEntry) -> Unit,
    onMakeStack: () -> Unit,
    onRenameStack: (String) -> Unit,
    onSetStackIcon: (StackIcon, String) -> Unit,
    onPickStackImage: () -> Unit,
    onReorderStack: (List<AppEntry>) -> Unit,
    onRemoveShortcut: (ShortcutEntry) -> Unit,
    onSetSwipeTarget: (SwipeTarget.Direct?) -> Unit,
    swipeStack: SwipeStackActions,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    val parts =
        rememberSlotSheetParts(
            position, slot, apps, shortcuts, fillWith, gesturesEnabled, swipeTarget, shortcutIcon,
            onFill, onPickApp, onToggleInStack, onMakeStack, onRenameStack, onSetStackIcon, onPickStackImage,
            onReorderStack, onRemoveShortcut, onSetSwipeTarget, swipeStack, onClear, onDismiss
        )
    AlisioSheet(
        onDismiss = parts.onDismiss,
        onBack = parts.onBack,
        visible = visible,
        onHidden = onHidden,
        header = parts.header,
        content = parts.body
    )
}

/**
 * Cabecera fija del editor de pila (arrastrable para cerrar la hoja). En el paso principal enseña el
 * icono vivo junto al título editable; en los pasos secundarios, su título con botón de volver.
 */
@Composable
internal fun StackEditorHeader(
    step: StackEditorStep,
    stack: ResolvedStack,
    name: String,
    onNameChange: (String) -> Unit,
    onBack: (() -> Unit)?
) {
    when (step) {
        StackEditorStep.ICON -> SheetTitle(stringResource(R.string.stack_icon_row), onBack = onBack)

        StackEditorStep.ADD_APPS -> SheetTitle(stringResource(R.string.stack_add_apps), onBack = onBack)

        StackEditorStep.MAIN ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = if (onBack != null) AlisioTokens.Outset else AlisioTokens.Edge, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    RoundIconButton(
                        R.drawable.ic_arrow_back,
                        stringResource(R.string.appmenu_back),
                        AlisioTokens.Text,
                        onBack
                    )
                }
                StackSlotIcon(stack, StackEditorIconSize)
                Spacer(Modifier.width(AlisioTokens.TightGap))
                TitleTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = stringResource(R.string.stack_name_hint),
                    modifier = Modifier.weight(1f)
                )
            }
    }
}

/**
 * Cuerpo del editor de pila en tres pasos limpios:
 * - [StackEditorStep.MAIN]: fila Icono, fila Al deslizar (o Cambiar destino en pilas swipe-up),
 *   lista corta reordenable «En esta pila», «Quitar esta pila» y pie fijo «Añadir apps».
 * - [StackEditorStep.ICON]: selector visual de 4 teselas (Carpeta / Primera app / Símbolo / Imagen).
 * - [StackEditorStep.ADD_APPS]: [AppPicker] múltiple con buscador al pulgar.
 */
@Composable
internal fun ColumnScope.StackEditor(
    editorKey: Any,
    step: StackEditorStep,
    onStepChange: (StackEditorStep) -> Unit,
    stack: ResolvedStack,
    apps: List<AppEntry>,
    onToggleInStack: (AppEntry) -> Unit,
    onSetStackIcon: (StackIcon, String) -> Unit,
    onPickImage: () -> Unit,
    onReorderStack: (List<AppEntry>) -> Unit,
    onRemoveShortcut: (ShortcutEntry) -> Unit,
    onRemove: () -> Unit,
    swipeTarget: SwipeTarget? = null,
    swipeShortcutIcons: Map<String, Bitmap> = emptyMap(),
    onEditSwipeTarget: (() -> Unit)? = null,
    onChangeSwipeTarget: (() -> Unit)? = null
) {
    var glyph by remember(editorKey) { mutableStateOf(stack.glyph) }
    val inStackKeys = remember(stack.apps) { stack.apps.mapTo(HashSet()) { it.key.toString() } }
    val orderedPickerApps = remember(apps, editorKey) { selectedFirst(apps, inStackKeys) { it.key.toString() } }

    SheetStepContent(step, modifier = Modifier.weight(1f, fill = false)) { currentStep ->
        Column(Modifier.fillMaxWidth()) {
            when (currentStep) {
                StackEditorStep.ICON -> StackIconStep(
                    stack = stack,
                    glyph = glyph,
                    onGlyphChange = {
                        glyph = it
                        onSetStackIcon(StackIcon.SYMBOL, it)
                    },
                    onSetStackIcon = { mode -> onSetStackIcon(mode, glyph) },
                    onPickImage = onPickImage
                )

                StackEditorStep.ADD_APPS ->
                    AppPicker(
                        items = orderedPickerApps,
                        key = { it.key.toString() },
                        label = { it.label },
                        icon = { it.icon },
                        chosen = { it.key.toString() in inStackKeys },
                        onPick = onToggleInStack,
                        modifier = Modifier.weight(1f),
                        multiple = true
                    )

                StackEditorStep.MAIN -> {
                    val listState = rememberLazyListState()
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset, vertical = 4.dp)
                    ) {
                        item(key = "icon-mode") {
                            ItemRow(
                                title = AnnotatedString(stringResource(R.string.stack_icon_row)),
                                leading = { StackSlotIcon(stack, AlisioTokens.IconSlot) },
                                subtitle = stringResource(stackIconLabel(stack.icon)),
                                trailing = stringResource(R.string.settings_change),
                                onClick = { onStepChange(StackEditorStep.ICON) }
                            )
                        }
                        if (onEditSwipeTarget != null) {
                            item(key = "swipe-target") {
                                TargetRow(swipeTarget, swipeShortcutIcons, onClick = onEditSwipeTarget)
                            }
                        }
                        if (onChangeSwipeTarget != null) {
                            item(key = "change-swipe-target") {
                                ItemRow(
                                    title = AnnotatedString(stringResource(R.string.stack_change_swipe_target)),
                                    leadingIcon = R.drawable.ic_swap_horiz,
                                    onClick = onChangeSwipeTarget
                                )
                            }
                        }
                        if (stack.apps.isNotEmpty()) {
                            item(key = "order-label") { SectionLabel(stringResource(R.string.stack_order_title)) }
                            item(key = "order-list") {
                                StackOrder(
                                    apps = stack.apps,
                                    listState = listState,
                                    onReorder = onReorderStack,
                                    onRemove = onToggleInStack
                                )
                            }
                        }
                        if (stack.shortcuts.isNotEmpty()) {
                            item(key = "pinned-label") { SectionLabel(stringResource(R.string.stack_pinned_title)) }
                            items(stack.shortcuts, key = { it.key }) { shortcut ->
                                ItemRow(
                                    title = AnnotatedString(shortcut.label),
                                    icon = shortcut.app.icon,
                                    subtitle = shortcut.app.label,
                                    onClick = { onRemoveShortcut(shortcut) },
                                    actions = {
                                        RoundIconButton(
                                            R.drawable.ic_close,
                                            stringResource(R.string.stack_remove_app, shortcut.label),
                                            AlisioTokens.TextSecondary,
                                            onClick = { onRemoveShortcut(shortcut) }
                                        )
                                    }
                                )
                            }
                        }
                        item(key = "remove") {
                            Spacer(Modifier.height(AlisioTokens.GroupGap))
                            TextAction(stringResource(R.string.slot_remove_stack), onClick = onRemove, secondary = true)
                        }
                    }
                    TonalButton(
                        text = stringResource(R.string.stack_add_apps),
                        icon = R.drawable.ic_add,
                        onClick = { onStepChange(StackEditorStep.ADD_APPS) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AlisioTokens.Outset, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun stackIconLabel(icon: StackIcon): Int = when (icon) {
    StackIcon.FOLDER -> R.string.stack_icon_folder
    StackIcon.FIRST_APP -> R.string.stack_icon_first
    StackIcon.SYMBOL -> R.string.stack_icon_symbol
    StackIcon.IMAGE -> R.string.icon_image
}

@Composable
private fun StackIconStep(
    stack: ResolvedStack,
    glyph: String,
    onGlyphChange: (String) -> Unit,
    onSetStackIcon: (StackIcon) -> Unit,
    onPickImage: () -> Unit
) {
    val symbolFocus = remember { FocusRequester() }
    var focusSymbol by remember { mutableStateOf(false) }
    LaunchedEffect(focusSymbol, stack.icon) {
        if (focusSymbol && stack.icon == StackIcon.SYMBOL) {
            symbolFocus.requestFocus()
            focusSymbol = false
        }
    }
    val symbolHint = stringResource(R.string.stack_symbol_hint)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AlisioTokens.Outset)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StackIcon.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { mode ->
                    PreviewChoice(
                        label = stringResource(stackIconLabel(mode)),
                        selected = stack.icon == mode,
                        onClick = {
                            when {
                                mode == StackIcon.IMAGE && (stack.image == null || stack.icon == StackIcon.IMAGE) ->
                                    onPickImage()

                                else -> onSetStackIcon(mode)
                            }
                            if (mode == StackIcon.SYMBOL) focusSymbol = true
                        },
                        modifier = Modifier.weight(1f),
                        previewHeight = 68.dp
                    ) {
                        if (mode == StackIcon.SYMBOL && stack.icon == StackIcon.SYMBOL) {
                            SymbolTileField(
                                value = glyph,
                                onValueChange = { onGlyphChange(it.takeGraphemes(STACK_GLYPH_LENGTH)) },
                                description = symbolHint,
                                focusRequester = symbolFocus
                            )
                        } else {
                            StackSlotIcon(
                                ResolvedStack(stack.name, stack.apps, mode, glyph, stack.image, stack.shortcuts)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Las apps de la pila en su orden, que es el de la hoja y el del icono de carpeta. Se reordenan
 * arrastrando el asa de la derecha; TalkBack ofrece «subir» y «bajar» en el asa.
 *
 * El orden y el callback se leen vía `rememberUpdatedState` para que arrastres consecutivos sobre
 * la misma fila nunca usen una copia obsoleta de `order`, y desplaza suavemente la lista al borde.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun StackOrder(
    apps: List<AppEntry>,
    listState: LazyListState,
    onReorder: (List<AppEntry>) -> Unit,
    onRemove: (AppEntry) -> Unit
) {
    val orderState = remember { mutableStateOf(apps) }
    var dragging by remember { mutableStateOf<AppEntry?>(null) }
    LaunchedEffect(apps, dragging) { if (dragging == null) orderState.value = apps }
    val order = orderState.value
    val currentApps by rememberUpdatedState(apps)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val scope = rememberCoroutineScope()
    var offset by remember { mutableFloatStateOf(0f) }
    var pointerOffsetInEdge by remember { mutableFloatStateOf(0f) }
    // Alto real de una fila: con la letra del sistema grande crece, y el arrastre cuenta en filas.
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val moveUp = stringResource(R.string.stack_move_up)
    val moveDown = stringResource(R.string.stack_move_down)
    val view = LocalView.current
    val density = LocalDensity.current
    val animate = LocalAnimationsOn.current

    fun move(app: AppEntry, by: Int): List<AppEntry>? {
        val list = orderState.value
        val index = list.indexOfFirst { it.key == app.key }
        val target = index + by
        if (index < 0 || target !in list.indices) return null
        return list.moved(index, target).also { orderState.value = it }
    }

    fun settleCrossings(app: AppEntry) {
        while (rowHeightPx > 0f && abs(offset) > rowHeightPx / 2f) {
            val step = if (offset > 0f) 1 else -1
            if (move(app, step) == null) break
            offset -= step * rowHeightPx
            AlisioHaptics.step(view)
        }
    }

    LaunchedEffect(dragging) {
        val current = dragging ?: return@LaunchedEffect
        val speedPerSec = with(density) { DragScrollSpeed.toPx() }
        var lastNanos = 0L
        while (true) {
            val frameNanos = withFrameNanos { it }
            val dtSec =
                if (lastNanos == 0L) 0f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = frameNanos
            val dir = pointerOffsetInEdge
            if (dir != 0f && dtSec > 0f) {
                val scrolled = listState.scrollBy(dir * speedPerSec * dtSec)
                if (scrolled != 0f) {
                    offset += scrolled
                    settleCrossings(current)
                }
            }
        }
    }

    LookaheadScope {
        Column {
            order.forEach { app ->
                key(app.key.toString()) {
                    val isDragging = dragging?.key == app.key
                    val scale by animateFloatAsState(
                        targetValue = if (isDragging) DOCK_DRAG_SCALE else 1f,
                        animationSpec = if (animate) AlisioMotion.follow() else snap(),
                        label = "stack-drag-scale"
                    )
                    val handle = stringResource(R.string.stack_drag, app.label)
                    Row(
                        modifier =
                            Modifier
                                .then(
                                    if (!isDragging && animate) {
                                        Modifier.animateBounds(
                                            this@LookaheadScope,
                                            boundsTransform = { _, _ -> AlisioMotion.follow() }
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .fillMaxWidth()
                                .heightIn(min = StackOrderRowMinHeight)
                                .onSizeChanged { rowHeightPx = it.height.toFloat() }
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    translationY = if (isDragging) offset else 0f
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .background(
                                    // Opaca mientras se arrastra: pasa por encima de las otras filas.
                                    if (isDragging) {
                                        AlisioTokens.Fill.compositeOver(AlisioTokens.Surface)
                                    } else {
                                        Color.Transparent
                                    },
                                    AlisioTokens.RowShape
                                )
                                .padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(app.icon, AlisioTokens.IconSlot)
                        Spacer(Modifier.width(AlisioTokens.IconGap))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        RoundIconButton(
                            R.drawable.ic_close,
                            stringResource(R.string.stack_remove_app, app.label),
                            AlisioTokens.TextSecondary,
                            onClick = { onRemove(app) }
                        )
                        // Con una sola app no hay orden que cambiar.
                        if (order.size > 1) {
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .semantics {
                                        contentDescription = handle
                                        customActions =
                                            listOf(
                                                CustomAccessibilityAction(moveUp) {
                                                    move(app, -1)?.let {
                                                        currentOnReorder(it)
                                                        true
                                                    } ?: false
                                                },
                                                CustomAccessibilityAction(moveDown) {
                                                    move(app, 1)?.let {
                                                        currentOnReorder(it)
                                                        true
                                                    } ?: false
                                                }
                                            )
                                    }
                                    .pointerInput(app.key) {
                                        val edgePx = DragScrollEdge.toPx()
                                        detectDragGestures(
                                            onDragStart = {
                                                AlisioHaptics.dragStart(view)
                                                dragging = app
                                                offset = 0f
                                                pointerOffsetInEdge = 0f
                                            },
                                            onDrag = { change, amount ->
                                                change.consume()
                                                offset += amount.y
                                                val viewport = listState.layoutInfo.viewportSize.height.toFloat()
                                                val itemTop =
                                                    listState.layoutInfo.visibleItemsInfo
                                                        .firstOrNull { it.key == "order-list" }?.offset ?: 0
                                                val rowIndex = orderState.value.indexOfFirst {
                                                    it.key == app.key
                                                }.coerceAtLeast(0)
                                                val approxY = itemTop + rowIndex * rowHeightPx + offset
                                                pointerOffsetInEdge =
                                                    when {
                                                        viewport <= 0f -> 0f
                                                        approxY < edgePx -> -1f
                                                        approxY > viewport - edgePx -> 1f
                                                        else -> 0f
                                                    }
                                                settleCrossings(app)
                                            },
                                            onDragEnd = {
                                                pointerOffsetInEdge = 0f
                                                val finalOrder = orderState.value
                                                if (animate && offset != 0f) {
                                                    scope.launch {
                                                        animate(offset, 0f, animationSpec = AlisioMotion.follow()) {
                                                                v,
                                                                _
                                                            ->
                                                            offset = v
                                                        }
                                                        dragging = null
                                                        currentOnReorder(finalOrder)
                                                    }
                                                } else {
                                                    offset = 0f
                                                    dragging = null
                                                    currentOnReorder(finalOrder)
                                                }
                                            },
                                            onDragCancel = {
                                                pointerOffsetInEdge = 0f
                                                if (animate && offset != 0f) {
                                                    scope.launch {
                                                        animate(offset, 0f, animationSpec = AlisioMotion.follow()) {
                                                                v,
                                                                _
                                                            ->
                                                            offset = v
                                                        }
                                                        dragging = null
                                                        orderState.value = currentApps
                                                    }
                                                } else {
                                                    offset = 0f
                                                    dragging = null
                                                    orderState.value = currentApps
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_drag_indicator),
                                    contentDescription = null,
                                    tint = AlisioTokens.TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
