package dev.jesusmolano.alisio.feature.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.DOCK_ITEM_SPARE_DP
import dev.jesusmolano.alisio.core.dock.dockIconSize
import dev.jesusmolano.alisio.core.dock.dockItemSpareDp
import dev.jesusmolano.alisio.core.gesture.FLING_DP_PER_MS
import dev.jesusmolano.alisio.core.gesture.FLING_STEP_MIN_DP
import dev.jesusmolano.alisio.core.gesture.isAxisFling
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.home.ResolvedStack
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.FolderTileIcon
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SymbolTileIcon
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.LocalIconScale
import dev.jesusmolano.alisio.ui.theme.floatingPlate
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val DockIconSize = AlisioTokens.DockIconSize

// Ancho de un hueco del dock: el icono y un poco de aire a cada lado para que el nombre respire.
internal val DockItemWidth = DockIconSize + DOCK_ITEM_SPARE_DP.dp

private val PillMinHeight = 56.dp
private val DockHeight = 86.dp

// Recorrido hacia arriba sobre un icono del dock que abre su destino secundario, o fling rápido desde aquí.
private val SwipeOpenDrag = 40.dp
private val SwipeFlingMinDrag = 24.dp
private val SwipeMaxLift = 14.dp
private const val SWIPE_LIFT_RATIO = 0.5f
private val SwipePeekSize = 36.dp
private val SwipePeekOffset = 52.dp

/**
 * La fila del dock, igual en el Inicio y en su miniatura. Mientras carga guarda su sitio para que la
 * píldora no salte. Los huecos se reparten de filo a filo: el primer icono empieza donde empiezan el
 * reloj y la fecha.
 *
 * @param plate el dock va sobre la placa del Inicio (`LocalHomePlate`, `CardShape`), con `Outset` a
 *   cada lado como la píldora. Los iconos no se mueven de lado: el relleno de dentro descuenta ese margen.
 */
@Composable
internal fun DockRow(modifier: Modifier = Modifier, plate: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val inset = AlisioTokens.Edge - (DockItemWidth - DockIconSize) / 2
    if (!plate) {
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = DockHeight)
                .padding(horizontal = inset),
            horizontalArrangement = Arrangement.SpaceBetween,
            content = content
        )
        return
    }
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = AlisioTokens.Outset)
    ) {
        // La placa va como fondo hermano para no recortar el icono que asoma al deslizar hacia arriba.
        Box(Modifier.matchParentSize().floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = DockHeight)
                .padding(horizontal = inset - AlisioTokens.Outset, vertical = AlisioTokens.TightGap),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

/**
 * El lado de los iconos del dock con [count] huecos ([dockIconSize]). Se mide con el ancho real de
 * la pantalla, no con el de quien dibuja: la miniatura de los ajustes reduce la densidad y debe
 * salir con el mismo tamaño relativo que el Inicio. Sigue el tamaño de icono elegido ([LocalIconScale]).
 */
@Composable
internal fun rememberDockIconSize(count: Int): Dp {
    // Las métricas de la pantalla, no `LocalDensity`: la miniatura la cambia y el ancho saldría mayor.
    val metrics = LocalResources.current.displayMetrics
    val width = metrics.widthPixels / metrics.density
    val scale = LocalIconScale.current
    return remember(count, width, scale) { dockIconSize(count, width, scale).dp }
}

/**
 * El ancho de un hueco del dock con un icono de [iconSize]: el icono y su aire, que con iconos Grandes
 * es menor ([dockItemSpareDp]). Debe casar con lo que reparte [dockIconSize] o el dock no cabe.
 */
@Composable
internal fun dockCellWidth(iconSize: Dp): Dp = iconSize + dockItemSpareDp(LocalIconScale.current).dp

/** Destino secundario de un icono del dock: [label] es lo que abre [open], para decirlo en voz alta. */
internal class DockSwipe(val label: String, val target: SwipeTarget? = null, val open: () -> Unit)

/**
 * @param swipe con destino secundario, deslizar hacia arriba sobre el icono lo abre y el icono lleva
 *   una marca; sin él, el gesto sigue de largo y abre la barra, como en una zona vacía.
 * @param drag con él, mantener despega el hueco para arrastrarlo y [onLongClick] llega al soltar
 *   sin haberlo movido, no al vencer el plazo; sin él (el dock del coche), mantener es una
 *   pulsación larga de siempre.
 * @param actions acciones de TalkBack que se suman a la del destino secundario.
 * @param layer se aplica por dentro de los detectores, al icono y al nombre: el desplazamiento del
 *   arrastre. Por fuera movería también las coordenadas del dedo que lo provoca.
 * @param unread avisos sin leer del hueco; con alguno lleva su punto o, con [unreadNumber], el número.
 * @param onPlate el dock va sobre su placa: el nombre pierde la sombra (DISENO §3, sombra única).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun DockItem(
    label: String,
    description: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    clickLabel: String? = null,
    longClickLabel: String? = null,
    unread: Int = 0,
    unreadNumber: Boolean = false,
    onPlate: Boolean = false,
    swipe: DockSwipe? = null,
    drag: DockDragHandler? = null,
    actions: List<CustomAccessibilityAction> = emptyList(),
    layer: Modifier = Modifier,
    iconSize: Dp = DockIconSize,
    icon: @Composable () -> Unit
) {
    val name = description ?: label
    // El punto no se lee solo: lo que significa va en la descripción del icono, con el número si se ve.
    val spoken =
        when {
            unread <= 0 -> name
            unreadNumber -> pluralStringResource(R.plurals.dock_unread_count, unread, name, unread)
            else -> stringResource(R.string.dock_unread, name)
        }
    val swipeAction = swipe?.let { stringResource(R.string.dock_swipe_open, it.label) }
    // El detector vive lo que vive el icono; así abre siempre el destino de ahora, no el de cuando empezó.
    val currentSwipe by rememberUpdatedState(swipe)
    val currentDrag by rememberUpdatedState(drag)
    val currentLongClick by rememberUpdatedState(onLongClick)
    val movable = drag != null
    var liftPx by remember { mutableFloatStateOf(0f) }
    var swipeArmed by remember { mutableStateOf(false) }
    var liftJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val density = LocalDensity.current
    val config = LocalViewConfiguration.current
    // El mismo origen da el clic y el pulsado del icono: el deslizar y el arrastre consumen el gesto,
    // el clic lo cancela y el icono recupera su tamaño al despegarse.
    val interactions = remember { MutableInteractionSource() }
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        DockIcon(
            label = label,
            showLabel = showLabel,
            size = iconSize,
            unread = unread > 0,
            unreadCount = unread.takeIf { unreadNumber },
            swipeMark = swipe != null,
            onWallpaper = !onPlate,
            iconModifier = Modifier.graphicsLayer { translationY = liftPx }.pressScale(interactions),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        interactionSource = interactions,
                        indication = null,
                        role = Role.Button,
                        onClickLabel = clickLabel,
                        onClick = onClick,
                        // Con arrastre, mantener es de dockDrag: aquí dispararía en el plazo, antes de
                        // saber si el dedo se va a mover. TalkBack la recibe en la semántica de abajo.
                        onLongClickLabel = longClickLabel.takeUnless { movable },
                        onLongClick = onLongClick.takeUnless { movable }
                    )
                    .then(
                        if (swipe == null) {
                            Modifier
                        } else {
                            // Va en el propio icono para ganarle el arrastre al Inicio: al consumirlo aquí,
                            // el árbitro del Inicio lo da por perdido. Solo se lo queda hacia arriba: hacia
                            // abajo, o de lado, sigue siendo del Inicio (bajar las notificaciones).
                            Modifier.pointerInput(config, density) {
                                val openAt = -SwipeOpenDrag.toPx()
                                val flingMinDrag = -SwipeFlingMinDrag.toPx()
                                val flingVelocity = FLING_DP_PER_MS * this.density
                                val flingStepMin = FLING_STEP_MIN_DP * this.density
                                val maxLift = SwipeMaxLift.toPx()
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var claimed = false
                                    // Hasta salir de la holgura no se decide; si no sale hacia arriba, no es suyo.
                                    while (!claimed) {
                                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed || change.isConsumed) {
                                            return@awaitEachGesture
                                        }
                                        val moved = change.position - down.position
                                        if (moved.getDistance() <= viewConfiguration.touchSlop) continue
                                        if (moved.y >= 0f || abs(moved.x) > abs(moved.y)) {
                                            return@awaitEachGesture
                                        }
                                        claimed = true
                                        liftJob?.cancel()
                                        change.consume()
                                    }
                                    var dragged = 0f
                                    var armed = false
                                    var released = false
                                    var upTime = down.uptimeMillis
                                    val start = down.position.y
                                    val samples = ArrayList<Pair<Float, Long>>(16)
                                    samples += 0f to down.uptimeMillis
                                    try {
                                        while (true) {
                                            val change =
                                                awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                            // Llega ya consumido si el sistema cancela el gesto o si un segundo
                                            // dedo lo ha vuelto pellizco (homeFingers): no se abre nada.
                                            if (change.isConsumed) break
                                            if (!change.pressed) {
                                                released = true
                                                upTime = change.uptimeMillis
                                                dragged = change.position.y - start
                                                samples += -dragged to upTime
                                                change.consume()
                                                break
                                            }
                                            change.consume()
                                            dragged = change.position.y - start
                                            samples += -dragged to change.uptimeMillis
                                            // Una sola vibración por sentido: al cruzar el umbral (soltar ya
                                            // abre el destino) y al volver atrás (soltar ya no hace nada).
                                            val nowArmed = dragged <= openAt
                                            if (nowArmed != armed) {
                                                AlisioHaptics.threshold(view, nowArmed)
                                                swipeArmed = nowArmed
                                            }
                                            armed = nowArmed
                                            // Escribe directo al estado de snapshot sin crear corrutinas a 120 Hz.
                                            liftPx = (dragged * SWIPE_LIFT_RATIO).coerceIn(-maxLift, 0f)
                                        }
                                    } finally {
                                        swipeArmed = false
                                        liftJob?.cancel()
                                        liftJob =
                                            scope.launch {
                                                animate(liftPx, 0f, animationSpec = AlisioMotion.follow()) { v, _ ->
                                                    liftPx = v
                                                }
                                            }
                                    }
                                    val cancelled = SystemCancel.at >= down.uptimeMillis
                                    if (released && !cancelled) {
                                        val fling =
                                            !armed && dragged <= flingMinDrag &&
                                                isAxisFling(samples, upTime, flingStepMin, flingVelocity)
                                        if (fling) AlisioHaptics.threshold(view, true)
                                        if (armed || fling) currentSwipe?.open?.invoke()
                                    }
                                }
                            }
                        }
                    )
                    .then(
                        if (movable) {
                            // Por dentro del deslizar: antes del plazo se retira sin consumir, así que
                            // deslizar hacia arriba sigue siendo del detector de arriba.
                            Modifier.dockDrag(
                                view = view,
                                maxLift = SwipeMaxLift,
                                liftRatio = SWIPE_LIFT_RATIO,
                                handler = { currentDrag },
                                onHold = { currentLongClick() }
                            )
                        } else {
                            Modifier
                        }
                    )
                    // `spoken` dice el nombre (o la descripción de la pila) y los avisos, con o sin etiqueta
                    // visible: se borran el nombre y el número de dentro (DockIcon) para que no se repitan.
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        if (movable) {
                            onLongClick(longClickLabel) {
                                currentLongClick()
                                true
                            }
                        }
                        // El gesto no existe para TalkBack: el destino secundario va como acción con nombre.
                        val swipeOpen =
                            swipeAction?.let {
                                CustomAccessibilityAction(it) {
                                    currentSwipe?.open?.invoke()
                                    true
                                }
                            }
                        val all = listOfNotNull(swipeOpen) + actions
                        if (all.isNotEmpty()) customActions = all
                    }
                    .padding(vertical = 4.dp)
                    .then(layer),
            icon = icon
        )
        // Al cruzar el umbral de deslizar hacia arriba, asoma el icono del destino para confirmar qué se abre.
        val peekTarget = currentSwipe?.target
        if (peekTarget != null) {
            AnimatedVisibility(
                visible = swipeArmed,
                enter = fadeIn(AlisioMotion.fast()) + slideInVertically(AlisioMotion.fast()) {
                    with(density) { AlisioMotion.Rise.roundToPx() }
                },
                exit = fadeOut(AlisioMotion.exit()),
                modifier = Modifier.offset(y = -SwipePeekOffset)
            ) {
                SwipeTargetIcon(peekTarget, SwipePeekSize)
            }
        }
    }
}

/**
 * El dock de la escena Coche o de la Noche, de solo lectura: un toque abre la app y mantener abre su
 * Interior, sin huecos vacíos, pilas, destinos al deslizar ni nada que edite el dock de siempre
 * (`dock_slot`).
 */
@Composable
internal fun SceneDockRow(
    apps: List<AppEntry>,
    iconSize: Dp,
    showLabel: Boolean,
    unread: Map<String, Int>,
    unreadNumber: Boolean,
    plate: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    appIcon: @Composable (AppEntry) -> Unit
) {
    DockRow(plate = plate) {
        apps.forEach { app ->
            DockItem(
                label = app.label,
                description = null,
                onClick = { onLaunch(app) },
                onLongClick = { onMenu(app) },
                longClickLabel = stringResource(R.string.dock_app_menu),
                showLabel = showLabel,
                unread = unreadCountFor(listOf(app.component.packageName), unread),
                unreadNumber = unreadNumber,
                onPlate = plate,
                iconSize = iconSize,
                modifier = Modifier.width(dockCellWidth(iconSize))
            ) { appIcon(app) }
        }
    }
}

/**
 * Un hueco del dock sin nombre ni gestos, al lado que se pida: lo que enseñan «Poner en el dock», la
 * miniatura del Inicio y las vistas previas de los ajustes.
 */
@Composable
internal fun DockSlotIcon(slot: DockSlot, size: Dp) {
    when (slot) {
        DockSlot.Empty -> VectorTileIcon(R.drawable.ic_add, size = size)
        is DockSlot.App -> AppIcon(slot.app.icon, size)
        is DockSlot.Stack -> StackSlotIcon(slot, size)
    }
}

@Composable
internal fun dockSlotName(slot: DockSlot): String = when (slot) {
    DockSlot.Empty -> stringResource(R.string.dock_empty_description)
    is DockSlot.App -> slot.app.label
    is DockSlot.Stack -> slot.name
}

/** Si [app] ya está en el hueco: es su app o una de las de su pila. */
internal fun DockSlot.holds(app: AppEntry): Boolean = when (this) {
    DockSlot.Empty -> false
    is DockSlot.App -> this.app.key == app.key
    is DockSlot.Stack -> apps.any { it.key == app.key }
}

/**
 * Icono de pila según su modo: carpeta con sus cuatro primeras apps, el icono de la primera o el
 * símbolo que le ha escrito el usuario. Sin apps, o sin símbolo escrito, es el dibujo de una pila.
 *
 * @param size lado del icono; el contenido se escala con él, para dibujarlo también en una vista previa.
 */
@Composable
internal fun StackSlotIcon(stack: DockSlot.Stack, size: Dp = DockIconSize, modifier: Modifier = Modifier) =
    StackSlotIcon(stack.toResolved(), size, modifier)

@Composable
internal fun StackSlotIcon(stack: ResolvedStack, size: Dp = DockIconSize, modifier: Modifier = Modifier) {
    when {
        stack.icon == StackIcon.IMAGE && stack.image != null -> AppIcon(stack.image, size, modifier)

        // La imagen elegida ya no está en el disco: el dibujo de imagen dice qué falta por elegir.
        stack.icon == StackIcon.IMAGE -> VectorTileIcon(R.drawable.ic_image, modifier = modifier, size = size)

        stack.icon == StackIcon.SYMBOL && stack.glyph.isNotBlank() ->
            SymbolTileIcon(stack.glyph, modifier = modifier, size = size)

        stack.icon == StackIcon.SYMBOL || stack.isEmpty ->
            VectorTileIcon(R.drawable.ic_stacks, modifier = modifier, size = size)

        // Un acceso fijado se ve con el icono de su app, como en la barra.
        stack.icon == StackIcon.FIRST_APP -> AppIcon(
            (stack.apps.firstOrNull() ?: stack.shortcuts.first().app).icon,
            size,
            modifier
        )

        else ->
            FolderTileIcon(
                stack.apps.map { it.icon } + stack.shortcuts.map { it.app.icon },
                modifier = modifier,
                size = size
            )
    }
}

/** Icono del destino al deslizar: el de su app, el de la app del acceso directo o el de la pila propia. */
@Composable
internal fun SwipeTargetIcon(target: SwipeTarget, size: Dp, modifier: Modifier = Modifier) {
    when (target) {
        is SwipeTarget.App -> AppIcon(target.app.icon, size, modifier)
        is SwipeTarget.Shortcut -> AppIcon(target.shortcut.app.icon, size, modifier)
        is SwipeTarget.Stack -> StackSlotIcon(target.stack, size, modifier)
    }
}

/** La píldora del pie del Inicio: tiene el aspecto del campo de la barra y la abre al tocarla. */
@Composable
internal fun SearchPill(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onVoiceClick: (() -> Unit)? = null
) {
    val shape = AlisioTokens.PillShape
    val compact = LocalHomePlate.current.compact
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) AlisioTokens.PlateMinHeightCompact else PillMinHeight)
            .floatingPlate(shape, LocalHomePlate.current.fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(
                start = 20.dp,
                end = if (onVoiceClick != null) 6.dp else 20.dp,
                top = if (compact) 0.dp else 4.dp,
                bottom = if (compact) 0.dp else 4.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = LocalHomePlate.current.secondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyLarge,
            color = LocalHomePlate.current.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (onVoiceClick != null) {
            RoundIconButton(
                icon = R.drawable.ic_mic,
                description = stringResource(R.string.voice_dictate),
                tint = LocalHomePlate.current.secondary,
                onClick = onVoiceClick,
                iconSize = 20.dp
            )
        }
    }
}
