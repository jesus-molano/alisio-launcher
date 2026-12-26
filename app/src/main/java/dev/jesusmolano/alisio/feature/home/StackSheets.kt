package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.stackSwipeOwner
import dev.jesusmolano.alisio.core.search.filterByName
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
import dev.jesusmolano.alisio.ui.components.IconLabel
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SymbolTileField
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.TitleTextField
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.appIconSize

private val DockIconSize = AlisioTokens.DockIconSize
private val StackOrderRowMinHeight = 56.dp

private const val STACK_GLYPH_LENGTH = 2

// La pila abierta: cuatro columnas de filo a filo, con sitio para el nombre bajo cada icono.
private const val STACK_COLUMNS = 4
private val StackCellSpare = 24.dp

/**
 * Hoja con las apps de una pila, en rejilla como el dock del que sale: un toque abre la app y
 * mantenerla abre su Interior.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StackSheet(
    stack: ResolvedStack,
    onLaunch: (AppEntry) -> Unit,
    onLaunchShortcut: (ShortcutEntry) -> Unit,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    onMenu: (AppEntry) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val menuLabel = stringResource(R.string.dock_app_menu)
    val iconSize = appIconSize()
    val cellWidth = iconSize + StackCellSpare
    // Las apps y después los accesos fijados desde otras apps, en la misma rejilla.
    val cells: List<Any> = stack.apps + stack.shortcuts
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
        SheetTitle(stack.name)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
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
                        Column(
                            Modifier
                                .width(cellWidth)
                                .clip(AlisioTokens.RowShape)
                                .combinedClickable(
                                    role = Role.Button,
                                    onLongClickLabel = if (app != null) menuLabel else null,
                                    onLongClick = app?.let { { onMenu(it) } },
                                    onClick = {
                                        if (app !=
                                            null
                                        ) {
                                            onLaunch(app)
                                        } else if (shortcut != null) {
                                            onLaunchShortcut(shortcut)
                                        }
                                    }
                                )
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (app != null) {
                                AppIcon(app.icon, iconSize)
                                Spacer(Modifier.height(AlisioTokens.IconLabelGap))
                                IconLabel(app.label, maxLines = 2)
                            } else if (shortcut != null) {
                                // Su icono propio, si se deja leer; mientras tanto, el de su app.
                                val icon by produceState(shortcut.app.icon, shortcut.key) {
                                    shortcutIcon(shortcut)?.let { value = it }
                                }
                                AppIcon(icon, iconSize)
                                Spacer(Modifier.height(AlisioTokens.IconLabelGap))
                                IconLabel(shortcut.label, maxLines = 2)
                            }
                        }
                    }
                    // Una fila incompleta guarda los huecos: sus iconos siguen en las mismas columnas.
                    repeat(STACK_COLUMNS - row.size) { Spacer(Modifier.width(cellWidth)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextAction(
                stringResource(R.string.stack_edit),
                onClick = onEdit,
                modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
            )
        }
    }
}

/**
 * Hoja para editar directamente una pila propia del gesto de deslizar (al abrirla vacía o pulsar
 * «Editar esta pila» desde [StackSheet]).
 */
@Composable
internal fun SwipeStackSheet(
    owner: String,
    stack: ResolvedStack,
    apps: List<AppEntry>,
    actions: SwipeStackActions,
    onDismiss: () -> Unit
) {
    AlisioSheet(onDismiss = onDismiss) {
        StackEditor(
            editorKey = "swipe:$owner",
            stack = stack,
            apps = apps,
            onToggleInStack = actions.onToggleApp,
            onRenameStack = actions.onRename,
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
}

private enum class StackSheetStep { MAIN, SWIPE_TARGET, SWIPE_STACK }

/**
 * Hoja para configurar un hueco del dock: elegir su app, convertirlo en pila o vaciarlo. Si ya es
 * una pila, cambia su nombre, su icono, su gesto al deslizar y qué apps contiene; añadir o quitar
 * una app no cierra la hoja.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    onDismiss: () -> Unit
) {
    val stack = slot as? DockSlot.Stack
    var step by remember(position, stack != null) { mutableStateOf(StackSheetStep.MAIN) }
    val swipeShortcut = (swipeTarget as? SwipeTarget.Shortcut)?.shortcut
    val swipeShortcutIcons by produceState(emptyMap<String, Bitmap>(), swipeShortcut?.key) {
        value =
            if (swipeShortcut != null) {
                shortcutIcon(swipeShortcut)?.let { mapOf(swipeShortcut.key to it) }.orEmpty()
            } else {
                emptyMap()
            }
    }
    val onSheetBack: (() -> Unit)? =
        when {
            stack == null || step == StackSheetStep.MAIN -> null

            step == StackSheetStep.SWIPE_STACK -> {
                { step = StackSheetStep.SWIPE_TARGET }
            }

            else -> {
                { step = StackSheetStep.MAIN }
            }
        }
    AlisioSheet(onDismiss = onDismiss, onBack = onSheetBack) {
        if (stack == null) {
            val current = (slot as? DockSlot.App)?.app?.key
            SheetTitle(stringResource(R.string.slot_title))
            AppPicker(
                items = apps,
                key = { it.key.toString() },
                label = { it.label },
                icon = { it.icon },
                chosen = { it.key == current },
                onPick = onPickApp,
                modifier = Modifier.weight(1f)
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
                            stringResource(if (current == null) R.string.slot_new_stack else R.string.slot_make_stack)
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
            when (step) {
                StackSheetStep.MAIN ->
                    StackEditor(
                        editorKey = "dock:$position",
                        stack = stack.toResolved(),
                        apps = apps,
                        onToggleInStack = onToggleInStack,
                        onRenameStack = onRenameStack,
                        onSetStackIcon = onSetStackIcon,
                        onPickImage = onPickStackImage,
                        onReorderStack = onReorderStack,
                        onRemoveShortcut = onRemoveShortcut,
                        onRemove = onClear,
                        swipeTarget = swipeTarget,
                        swipeShortcutIcons = swipeShortcutIcons,
                        onEditSwipeTarget = { step = StackSheetStep.SWIPE_TARGET }.takeIf { gesturesEnabled }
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
                            onSetSwipeTarget(it)
                            // Cerrar deja visible la barra de deshacer al sustituir o quitar una pila propia.
                            if (replacingStack) onDismiss() else step = StackSheetStep.MAIN
                        },
                        onCreateStack = {
                            swipeStack.onCreate()
                            step = StackSheetStep.SWIPE_STACK
                        },
                        onEditStack = { step = StackSheetStep.SWIPE_STACK },
                        onBack = { step = StackSheetStep.MAIN }
                    )

                StackSheetStep.SWIPE_STACK -> {
                    // Mientras Room guarda la pila recién creada, se pinta vacía con su nombre por defecto.
                    val edited =
                        (swipeTarget as? SwipeTarget.Stack)?.stack
                            ?: ResolvedStack(swipeStack.defaultName, emptyList(), StackIcon.FOLDER, "")
                    StackEditor(
                        editorKey = "swipe:${stackSwipeOwner(position)}",
                        stack = edited,
                        apps = apps,
                        onToggleInStack = swipeStack.onToggleApp,
                        onRenameStack = swipeStack.onRename,
                        onSetStackIcon = swipeStack.onSetIcon,
                        onPickImage = swipeStack.onPickImage,
                        onReorderStack = swipeStack.onReorder,
                        onRemoveShortcut = swipeStack.onRemoveShortcut,
                        onRemove = {
                            swipeStack.onRemove()
                            onDismiss()
                        },
                        onBack = { step = StackSheetStep.SWIPE_TARGET }
                    )
                }
            }
        }
    }
}

/**
 * El contenido de la hoja de una pila: su nombre, cómo se dibuja su icono, su destino al deslizar
 * (si aplica), sus apps en orden (cada una con su botón de quitar), las que se pueden añadir y, al
 * pie junto al teclado, el buscador de esas. Añadir o quitar no cierra la hoja.
 */
@Composable
internal fun ColumnScope.StackEditor(
    editorKey: Any,
    stack: ResolvedStack,
    apps: List<AppEntry>,
    onToggleInStack: (AppEntry) -> Unit,
    onRenameStack: (String) -> Unit,
    onSetStackIcon: (StackIcon, String) -> Unit,
    onPickImage: () -> Unit,
    onReorderStack: (List<AppEntry>) -> Unit,
    onRemoveShortcut: (ShortcutEntry) -> Unit,
    onRemove: () -> Unit,
    onBack: (() -> Unit)? = null,
    swipeTarget: SwipeTarget? = null,
    swipeShortcutIcons: Map<String, Bitmap> = emptyMap(),
    onEditSwipeTarget: (() -> Unit)? = null
) {
    var query by remember(editorKey) { mutableStateOf("") }
    // El nombre se edita en local y se guarda en cada cambio: releerlo de la base movería el cursor.
    var name by remember(editorKey) { mutableStateOf(stack.name) }
    var glyph by remember(editorKey) { mutableStateOf(stack.glyph) }
    val inStack = remember(stack.apps) { stack.apps.map { it.key }.toSet() }
    // «Añadir» solo ofrece lo que falta: lo que ya está en la pila se ve y se quita arriba.
    val addable = remember(apps, inStack, query) { apps.filter { it.key !in inStack }.filterByName(query) { it.label } }
    val symbolFocus = remember { FocusRequester() }
    // Elegir «Símbolo» lleva el teclado a su tesela; abrir la hoja de una pila que ya lo usa, no.
    var focusSymbol by remember(editorKey) { mutableStateOf(false) }
    LaunchedEffect(focusSymbol, stack.icon) {
        if (focusSymbol && stack.icon == StackIcon.SYMBOL) {
            symbolFocus.requestFocus()
            focusSymbol = false
        }
    }
    val symbolHint = stringResource(R.string.stack_symbol_hint)
    val addLabel = stringResource(R.string.stack_add_app)

    TitleTextField(
        value = name,
        onValueChange = {
            name = it
            if (it.isNotBlank()) onRenameStack(it.trim())
        },
        placeholder = stringResource(R.string.stack_name_hint),
        onBack = onBack
    )
    Spacer(Modifier.height(AlisioTokens.SheetTitleGap - 8.dp))
    // Cada opción se enseña dibujada con las apps de esta pila, no descrita con palabras.
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StackIcon.entries.forEach { mode ->
            PreviewChoice(
                label =
                    stringResource(
                        when (mode) {
                            StackIcon.FOLDER -> R.string.stack_icon_folder
                            StackIcon.FIRST_APP -> R.string.stack_icon_first
                            StackIcon.SYMBOL -> R.string.stack_icon_symbol
                            StackIcon.IMAGE -> R.string.icon_image
                        }
                    ),
                selected = stack.icon == mode,
                onClick = {
                    when {
                        // Sin imagen, o ya elegida (para cambiarla), se abre el selector de fotos; si la pila ya
                        // tuvo una, vuelve sin pedirla otra vez.
                        mode == StackIcon.IMAGE && (stack.image == null || stack.icon == StackIcon.IMAGE) ->
                            onPickImage()

                        else -> onSetStackIcon(mode, glyph)
                    }
                    if (mode == StackIcon.SYMBOL) focusSymbol = true
                },
                modifier = Modifier.weight(1f)
            ) {
                if (mode == StackIcon.SYMBOL && stack.icon == StackIcon.SYMBOL) {
                    // El símbolo se escribe en su propia tesela: no hace falta otro campo en la hoja.
                    SymbolTileField(
                        value = glyph,
                        onValueChange = {
                            // Un símbolo o un emoji: no cabe más en el icono.
                            glyph = it.takeGraphemes(STACK_GLYPH_LENGTH)
                            onSetStackIcon(StackIcon.SYMBOL, glyph)
                        },
                        description = symbolHint,
                        focusRequester = symbolFocus
                    )
                } else {
                    StackSlotIcon(ResolvedStack(stack.name, stack.apps, mode, glyph, stack.image, stack.shortcuts))
                }
            }
        }
    }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset, vertical = 8.dp)
    ) {
        if (query.isBlank() && onEditSwipeTarget != null) {
            item(key = "swipe-target") { TargetRow(swipeTarget, swipeShortcutIcons, onClick = onEditSwipeTarget) }
        }
        // Al buscar, la lista es solo lo que se puede añadir: lo que ya está no se mezcla con ello.
        if (query.isBlank() && stack.apps.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.stack_order_title)) }
            item { StackOrder(stack.apps, onReorderStack, onRemove = onToggleInStack) }
        }
        // Los accesos fijados desde otras apps: se quitan de la pila, pero siguen saliendo en la barra.
        if (query.isBlank() && stack.shortcuts.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.stack_pinned_title)) }
            items(stack.shortcuts, key = { it.key }) { shortcut ->
                ItemRow(
                    title = AnnotatedString(shortcut.label),
                    icon = shortcut.app.icon,
                    subtitle = shortcut.app.label,
                    // Como en «Añadir», tocar la fila la cambia de lado: aquí, la quita.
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
        if (addable.isNotEmpty()) item { SectionLabel(stringResource(R.string.stack_add_title)) }
        items(addable, key = { it.key.toString() }) { app ->
            ItemRow(
                title = AnnotatedString(app.label),
                icon = app.icon,
                onClick = { onToggleInStack(app) },
                actions = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = addLabel,
                        tint = AlisioTokens.TextSecondary,
                        // A la altura del asa de las filas de arriba.
                        modifier = Modifier.padding(start = 12.dp).size(24.dp)
                    )
                }
            )
        }
        if (query.isBlank()) {
            // Lo que borra va lo último y se puede deshacer.
            item {
                Spacer(Modifier.height(AlisioTokens.GroupGap))
                TextAction(stringResource(R.string.slot_remove_stack), onClick = onRemove, secondary = true)
            }
        }
    }
    PillTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = stringResource(R.string.picker_search),
        leadingIcon = R.drawable.ic_search,
        modifier =
            Modifier
                .imePadding()
                .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = 12.dp)
    )
}

/**
 * Las apps de la pila en su orden, que es el de la hoja y el del icono de carpeta. Se reordenan
 * arrastrando el asa de la derecha; TalkBack ofrece «subir» y «bajar» en el asa.
 *
 * El orden se lleva en local mientras dura el arrastre y se guarda al soltar: escribir en cada
 * cruce de fila haría saltar la lista con cada respuesta de la base de datos.
 */
@Composable
private fun StackOrder(apps: List<AppEntry>, onReorder: (List<AppEntry>) -> Unit, onRemove: (AppEntry) -> Unit) {
    var order by remember(apps) { mutableStateOf(apps) }
    var dragging by remember { mutableStateOf<AppEntry?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    // Alto real de una fila: con la letra del sistema grande crece, y el arrastre cuenta en filas.
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val moveUp = stringResource(R.string.stack_move_up)
    val moveDown = stringResource(R.string.stack_move_down)
    val view = LocalView.current

    fun move(app: AppEntry, by: Int): Boolean {
        val index = order.indexOf(app)
        val target = index + by
        if (index < 0 || target !in order.indices) return false
        order = order.moved(index, target)
        return true
    }

    Column {
        order.forEach { app ->
            key(app.key.toString()) {
                val isDragging = dragging === app
                val handle = stringResource(R.string.stack_drag, app.label)
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = StackOrderRowMinHeight)
                            .onSizeChanged { rowHeightPx = it.height.toFloat() }
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragging) offset else 0f }
                            .background(
                                // Opaca mientras se arrastra: pasa por encima de las otras filas.
                                if (isDragging) {
                                    AlisioTokens.Fill.compositeOver(
                                        AlisioTokens.Surface
                                    )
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
                                                move(app, -1).also { if (it) onReorder(order) }
                                            },
                                            CustomAccessibilityAction(moveDown) {
                                                move(app, 1).also { if (it) onReorder(order) }
                                            }
                                        )
                                }
                                .pointerInput(app.key) {
                                    detectDragGestures(
                                        onDragStart = {
                                            AlisioHaptics.dragStart(view)
                                            dragging = app
                                            offset = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            offset += amount.y
                                            // Al pasar de media fila, la app cambia de puesto y el arrastre sigue desde ahí.
                                            val step =
                                                when {
                                                    rowHeightPx <= 0f -> 0
                                                    offset > rowHeightPx / 2 -> 1
                                                    offset < -rowHeightPx / 2 -> -1
                                                    else -> 0
                                                }
                                            if (step != 0 && move(app, step)) {
                                                offset -= step * rowHeightPx
                                                AlisioHaptics.step(view)
                                            }
                                        },
                                        onDragEnd = {
                                            dragging = null
                                            offset = 0f
                                            onReorder(order)
                                        },
                                        onDragCancel = {
                                            dragging = null
                                            offset = 0f
                                            order = apps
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
