package dev.jesusmolano.alisio.feature.zones

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.core.scene.hideableAtNight
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.core.zones.AssignmentChange
import dev.jesusmolano.alisio.core.zones.Pinch
import dev.jesusmolano.alisio.core.zones.RENAMABLE_ZONES
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.core.zones.assignmentChange
import dev.jesusmolano.alisio.core.zones.packZones
import dev.jesusmolano.alisio.core.zones.zoneSpan
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.appmenu.AppMenuSheet
import dev.jesusmolano.alisio.feature.appmenu.AppUsage
import dev.jesusmolano.alisio.feature.home.RestMinPitch
import dev.jesusmolano.alisio.feature.home.Trace
import dev.jesusmolano.alisio.feature.home.TraceRailWidth
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.IconLabel
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.onPinch
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.components.selectedTileSegment
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.LocalIconScale
import dev.jesusmolano.alisio.ui.theme.appIconSize
import dev.jesusmolano.alisio.ui.theme.mattePlate
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import kotlin.math.roundToInt

private val StartMargin = AlisioTokens.Outset

// Lo que Resto se retira además del margen para que su índice de Trazo quepa a su derecha.
private val RestRailGap = TraceRailWidth - StartMargin

// El índice no sube más allá de la cabecera de Zonas ni baja hasta el borde de la pantalla.
private val RailMinTop = 104.dp

// Abajo deja sitio para que, al tocar las últimas letras, se abran hacia abajo sin pisar la zona
// del gesto de inicio del sistema.
private val RailEdgeGap = 72.dp

// Claves de Resto en la lista: de ellas sale si Resto está a la vista y dónde empieza.
private const val REST_TITLE_KEY = "rest-title"
private const val REST_ROW_PREFIX = "rest-"

// Ancho mínimo de un icono con su nombre, sin contar el icono: de aquí sale cuántos caben a lo
// ancho. Con el tamaño de icono elegido el aire se queda igual, así que con iconos compactos cabe
// alguna columna más y con grandes, alguna menos.
private val MinCellSpare = 24.dp
private const val MIN_COLUMNS = 3

/** El ancho de las filas de iconos de Zonas en una pantalla de [width]: sin el margen ni el raíl de Trazo. */
internal fun zonesRowWidth(width: Dp): Dp = width - StartMargin - TraceRailWidth

/**
 * Cuántas columnas tiene cada isla con iconos de [iconSize] en una pantalla de [width]. Las saca del
 * ancho de Resto, la más estrecha: así todas las islas tienen las mismas. Los ajustes de Zonas lo
 * usan para dibujar la fila de muestra con las columnas de verdad.
 */
internal fun zonesColumns(width: Dp, iconSize: Dp): Int =
    (zonesRowWidth(width) / (iconSize + MinCellSpare)).toInt().coerceAtLeast(MIN_COLUMNS)
private val IslandGap = AlisioTokens.PlateGap

// Relleno interior de la placa: con el margen exterior, el nombre y el primer icono caen en el filo.
private val IslandInset = AlisioTokens.Edge - StartMargin
private val IslandBottom = 4.dp

// La celda es más ancha que el icono (`appIconSize`) para que quepa su nombre, y el icono va
// centrado en ella: la fila se mete solo lo que falta para que el primer icono, y no su celda,
// empiece en el relleno. Como el aire no cambia con el tamaño de icono, el sangrado tampoco.
private val CellLabelSpare = 20.dp
private val CellRowInset = IslandInset - CellLabelSpare / 2

// La app cogida crece lo justo para notarse levantada (docs/DISENO.md §2.6).
private const val DRAG_ICON_GROWTH = 1.04f

// Franja junto al borde superior e inferior en la que, con una app cogida, la lista se desplaza sola.
private val AutoScrollEdge = 88.dp
private val AutoScrollStep = 14.dp
private val IslandShape = AlisioTokens.CardShape
private val Square = CornerSize(0.dp)

// Resto se pinta por tramos: el primero y el último llevan las esquinas de una isla; los demás, ninguna.
private val RestTopShape = IslandShape.copy(bottomStart = Square, bottomEnd = Square)
private val RestBottomShape = IslandShape.copy(topStart = Square, topEnd = Square)
private val SquareShape = RoundedCornerShape(Square)

/** Una app cogida con el dedo: de qué isla sale, dónde va y sobre qué isla está. */
private class DragState(val app: AppEntry, val from: ZoneId, val default: ZoneId, val start: Offset) {
    var position by mutableStateOf(start)
    var over by mutableStateOf<ZoneId?>(null)

    // Si no se ha movido del sitio, soltar no es arrastrar a ninguna parte: abre el menú de la app.
    var moved = false

    /** Si soltar aquí cambiaría algo: otra isla, y una a la que esta app pueda ir. */
    fun accepts(zone: ZoneId): Boolean = zone != from && assignmentChange(zone, default) != AssignmentChange.Invalid
}

/**
 * Dónde está cada cosa en pantalla, para saber qué app hay bajo el dedo y sobre qué isla se suelta.
 * No es estado de Compose a propósito: cambia en cada desplazamiento y solo se consulta desde los gestos.
 */
private class Geometry {
    class Cell(val app: AppEntry, val zone: ZoneId, val owner: Any, var coords: LayoutCoordinates)

    class Area(val zone: ZoneId, var coords: LayoutCoordinates)

    var root: LayoutCoordinates? = null
    val cells = HashMap<String, Cell>()
    val areas = HashMap<Any, Area>()

    fun cellAt(position: Offset): Cell? = cells.values.firstOrNull { position in it.coords }

    fun zoneAt(position: Offset): ZoneId? = areas.values.firstOrNull { position in it.coords }?.zone

    private operator fun LayoutCoordinates.contains(position: Offset): Boolean {
        val root = root ?: return false
        return isAttached && root.isAttached && root.localBoundingBoxOf(this).contains(position)
    }
}

/**
 * Zonas (§5.7, §6): todas las apps repartidas en islas, en lugar de un cajón. Tocar una app la abre;
 * mantenerla y arrastrarla a otra isla la cambia de sitio; mantenerla y soltarla abre su Interior.
 * Pellizcar hacia fuera vuelve al Inicio. La isla Resto lleva el índice de Trazo.
 *
 * @param onClose vuelve al Inicio; atrás e «inicio» los atiende quien muestra la pantalla.
 * @param onAppMenu abre el Interior de una app. La hoja la pinta el Inicio, que tiene sus datos y
 *   el dock donde ponerla.
 * @param onMoveApp abre ese Interior ya en el paso de elegir isla: es el camino de TalkBack, que no
 *   puede arrastrar.
 * @param hiddenIslands las islas que la escena Noche oculta. Ocultar no es bloquear: sus apps siguen
 *   en la barra y en Trazo, y Diario, Sistema y Resto nunca se ocultan (`hideableAtNight`).
 * @param unread los avisos sin leer que se enseñan, por paquete: los mismos que el dock
 *   (`unreadShown`, ya con `Prefs.unreadDots` y los silenciados aplicados).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZonesScreen(
    viewModel: ZonesViewModel,
    prefs: Prefs,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onMoveApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    hiddenIslands: Set<ZoneId> = emptySet(),
    unread: Map<String, Int> = emptyMap()
) {
    // Zonas tiene su propio tamaño de icono y su opacidad de placa; la placa y su gris secundario
    // salen de `zonesPlate`, así que con la translúcida el texto se lee igual que en el Inicio.
    CompositionLocalProvider(
        LocalIconScale provides prefs.zonesIconSize(),
        LocalHomePlate provides AlisioTokens.zonesPlate(prefs.zonesPlateOpacity())
    ) {
        ZonesContent(viewModel, prefs, onClose, onOpenSettings, onAppMenu, onMoveApp, modifier, hiddenIslands, unread)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZonesContent(
    viewModel: ZonesViewModel,
    prefs: Prefs,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onMoveApp: (AppEntry) -> Unit,
    modifier: Modifier,
    hiddenIslands: Set<ZoneId>,
    unread: Map<String, Int>
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val density = LocalDensity.current
    // Ignorando si se ven: con la barra de estado oculta (MainActivity) el contenido no sube hasta la
    // cámara ni salta cuando la barra asoma.
    val bars = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
    val listState = rememberLazyListState()
    val geometry = remember { Geometry() }
    var drag by remember { mutableStateOf<DragState?>(null) }
    // El gesto de coger una app vive lo que vive la pantalla: lee siempre la orden de ahora.
    val openMenu by rememberUpdatedState(onAppMenu)
    var editing by remember { mutableStateOf<ZoneEdit?>(null) }
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val nano by viewModel.nanoStatus.collectAsStateWithLifecycle()
    val undo = LocalUndo.current
    val devName = zoneName(ZoneId.Dev, state?.fixedName(ZoneId.Dev))
    val kindNames = zoneKindNames()
    val unreadNumber = prefs.unreadStyle == UnreadStyle.COUNT

    LaunchedEffect(Unit) { viewModel.onOpened() }
    // El estado del modelo sigue en UNKNOWN hasta que alguien lo mira: sin esto el botón no saldría
    // hasta abrir la barra o los ajustes. Es una consulta barata a AICore y no baja nada.
    LaunchedEffect(prefs.zonesSort()) { if (prefs.zonesSort()) viewModel.refreshNano() }
    val startSort: () -> Unit = {
        viewModel.startSort(devName, prefs.zonesGeminiManual, prefs.zonesGeminiNew, kindNames)
    }
    val onSort = startSort.takeIf { prefs.zonesSort() && nano.availability == NanoAvailability.AVAILABLE }

    // El fallo ofrece la ficha del sistema: ahí se ve si la app está desactivada o suspendida.
    fun launch(app: AppEntry) {
        if (!viewModel.launch(app)) {
            undo.show(
                resources.getString(R.string.app_launch_failed, app.label),
                resources.getString(R.string.appmenu_quick_info)
            ) { viewModel.openAppInfo(app) }
        }
    }

    // Con una app cogida cerca del borde, la lista se desplaza sola: la isla de destino puede no
    // estar a la vista. El dedo no se mueve, así que la isla bajo él se vuelve a mirar en cada paso.
    LaunchedEffect(drag) {
        val current = drag ?: return@LaunchedEffect
        val edge = with(density) { AutoScrollEdge.toPx() }
        val step = with(density) { AutoScrollStep.toPx() }
        while (true) {
            withFrameNanos {}
            // Una app cogida junto al borde y aún sin mover no desplaza nada: si no, otra isla
            // pasaría bajo el dedo y soltar para abrir el Interior movería la app a esa isla.
            if (!current.moved) continue
            val height = geometry.root?.takeIf { it.isAttached }?.size?.height ?: continue
            val y = current.position.y
            val delta =
                when {
                    y < edge -> -step
                    y > height - edge -> step
                    else -> 0f
                }
            if (delta != 0f && listState.scrollBy(delta) != 0f) current.over = geometry.zoneAt(current.position)
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            // El fondo de pantalla se ve detrás, como en el Inicio; las islas son placas sobre él.
            .background(AlisioTokens.ZonesVeil)
            .onGloballyPositioned { geometry.root = it }
            .onPinch { if (it == Pinch.OUT) onClose() }
            // Coger una app se detecta aquí y no en cada icono: la lista recicla sus filas al
            // desplazarse sola, y un gesto que viviera en el icono moriría con él a medio arrastre.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cell = geometry.cellAt(down.position) ?: return@awaitEachGesture
                    // Hasta que pasa el tiempo de la pulsación larga el toque es de la lista y del
                    // icono: si se levanta, se mueve, lo consume el desplazamiento o llega otro dedo,
                    // no se coge nada.
                    val released =
                        withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                val still =
                                    change != null && change.pressed && !change.isConsumed &&
                                        event.changes.size == 1 &&
                                        (change.position - down.position).getDistance() <= viewConfiguration.touchSlop
                                if (!still) break
                            }
                            true
                        }
                    if (released != null) return@awaitEachGesture
                    val current = state ?: return@awaitEachGesture
                    val picked = DragState(cell.app, cell.zone, current.defaultZone(cell.app), down.position)
                    AlisioHaptics.dragStart(view)
                    drag = picked
                    var dropped = false
                    try {
                        // Desde aquí el dedo es del arrastre: se mira antes que la lista (pasada
                        // inicial) y se consume todo, también el levantar, para que el icono no
                        // lo tome por un toque.
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            event.changes.forEach { it.consume() }
                            if (!change.pressed) {
                                dropped = true
                                break
                            }
                            picked.position = change.position
                            if ((change.position - picked.start).getDistance() > viewConfiguration.touchSlop * 2) {
                                picked.moved = true
                            }
                            val over = geometry.zoneAt(change.position)
                            if (over != picked.over) {
                                picked.over = over
                                if (over != null && picked.accepts(over)) {
                                    AlisioHaptics.step(view)
                                }
                            }
                        }
                        if (dropped) {
                            val target = picked.over
                            when {
                                target != null && picked.accepts(target) -> {
                                    AlisioHaptics.done(view)
                                    viewModel.move(picked.app, target)
                                }

                                // Soltada en Diario o en una pila: no se mueve, porque ahí solo se entra
                                // desde el dock (`assignmentChange`). Se nota y se dice por dónde se hace.
                                target != null && target != picked.from -> {
                                    AlisioHaptics.limit(view)
                                    val app = picked.app
                                    if (target == ZoneId.Daily || target is ZoneId.Stack) {
                                        undo.show(
                                            resources.getString(R.string.zones_drop_dock),
                                            resources.getString(R.string.zones_drop_dock_action)
                                        ) { openMenu(app) }
                                    }
                                }

                                !picked.moved -> openMenu(picked.app)
                            }
                        }
                    } finally {
                        // También si el sistema cancela el gesto a medias.
                        drag = null
                    }
                }
            }
    ) {
        // Las columnas salen del ancho de Resto, la más estrecha: así todas las islas tienen las mismas.
        val columns = zonesColumns(maxWidth, appIconSize())
        val allZones = state?.zones.orEmpty()
        val zones =
            remember(allZones, hiddenIslands) {
                allZones.filterNot { it.id in hiddenIslands && hideableAtNight(it.id) }
            }
        val islands = remember(zones) { zones.filter { it.id != ZoneId.Rest } }
        val rest = remember(zones) { zones.firstOrNull { it.id == ZoneId.Rest } }
        val rows = remember(islands, columns) { packZones(islands.map { it.apps.size }, columns) }
        val restRows = remember(rest, columns) { rest?.apps.orEmpty().chunked(columns) }
        val restSections = remember(rest) { rest?.apps.orEmpty().toSections { it.label } }
        val dragging = drag
        var tracing by remember { mutableStateOf(false) }

        LazyColumn(
            state = listState,
            // Durante un trazo sobre el índice de Resto, las islas se retiran para dejar ver su rejilla.
            modifier =
                Modifier
                    .fillMaxSize()
                    // La lista acaba donde empieza la barra de estado: al desplazarse, las islas no
                    // pasan por debajo de la hora.
                    .padding(top = bars.calculateTopPadding())
                    .graphicsLayer { alpha = if (tracing) 0f else 1f },
            contentPadding =
                PaddingValues(
                    start = StartMargin,
                    // Márgenes iguales a los dos lados; solo Resto deja sitio a su índice (RestPart).
                    end = StartMargin,
                    top = 24.dp,
                    bottom = bars.calculateBottomPadding() + 24.dp
                )
        ) {
            item(key = "header") {
                Header(onSettings = onOpenSettings, onNew = { editing = ZoneEdit.New }, onSort = onSort)
            }

            items(rows.size, key = { index -> rows[index].joinToString("+") { islands[it].id.encode() } }) { index ->
                val row = rows[index]
                val used = row.sumOf { zoneSpan(islands[it].apps.size, columns) }
                Row(
                    Modifier.fillMaxWidth().padding(bottom = IslandGap).height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(IslandGap)
                ) {
                    row.forEach { zoneIndex ->
                        val zone = islands[zoneIndex]
                        val span = zoneSpan(zone.apps.size, columns)
                        Island(
                            zone = zone,
                            span = span,
                            showLabels = prefs.zonesLabels,
                            drag = dragging,
                            geometry = geometry,
                            unread = unread,
                            unreadNumber = unreadNumber,
                            onLaunch = ::launch,
                            onMenu = onAppMenu,
                            onMove = onMoveApp,
                            onEdit = { editing = it },
                            onRaise = viewModel::raiseZone,
                            raisable = zone.id != state?.custom?.firstOrNull()?.let { ZoneId.Custom(it.id) },
                            onLower = viewModel::lowerZone,
                            lowerable = zone.id != state?.custom?.lastOrNull()?.let { ZoneId.Custom(it.id) },
                            modifier = Modifier.weight(span.toFloat()).fillMaxHeight()
                        )
                    }
                    // Una isla pequeña sola no se estira: ocupa lo que pide su tamaño.
                    if (used < columns) Spacer(Modifier.weight((columns - used).toFloat()))
                }
            }

            if (rest != null) {
                // Resto puede tener más de cien apps: cada fila es un elemento de la lista, y el
                // fondo de la isla se compone con el de sus filas.
                item(key = REST_TITLE_KEY) {
                    RestPart("title", top = true, bottom = false, dragging, geometry) {
                        FixedIslandTitle(ZoneId.Rest, rest.name) { editing = it }
                    }
                }
                if (restRows.isEmpty()) {
                    item(key = "rest-empty") {
                        RestPart("empty", top = false, bottom = true, dragging, geometry) { EmptyIsland() }
                    }
                }
                items(restRows.size, key = { REST_ROW_PREFIX + it }) { index ->
                    // La última fila cierra la isla: lleva sus esquinas y el aire del pie. Un tramo
                    // aparte solo para el pie sería más bajo que el radio y no las dibujaría.
                    val last = index == restRows.lastIndex
                    RestPart(index, top = false, bottom = last, dragging, geometry) {
                        CellRow(Modifier.padding(bottom = if (last) IslandBottom else 0.dp)) {
                            Cells(
                                apps = restRows[index],
                                columns = columns,
                                zone = ZoneId.Rest,
                                showLabels = prefs.zonesLabels,
                                drag = dragging,
                                geometry = geometry,
                                unread = unread,
                                unreadNumber = unreadNumber,
                                onLaunch = ::launch,
                                onMenu = onAppMenu,
                                onMove = onMoveApp
                            )
                        }
                    }
                }
            }
        }

        // El índice es de Resto: solo sale con Resto a la vista y no sube de su altura, para no quedar
        // junto a islas que no indexa.
        val railBottom = bars.calculateBottomPadding() + RailEdgeGap
        val railMinTop = bars.calculateTopPadding() + RailMinTop
        val restTop by remember(listState) {
            derivedStateOf {
                val info = listState.layoutInfo
                val visible = info.visibleItemsInfo
                val title = visible.firstOrNull { it.key == REST_TITLE_KEY }
                when {
                    title != null -> with(density) { (title.offset - info.viewportStartOffset).toDp() }
                    visible.any { (it.key as? String)?.startsWith(REST_ROW_PREFIX) == true } -> 0.dp
                    else -> null
                }
            }
        }
        // Con una app cogida el índice se retira: el borde derecho es entonces sitio para soltar.
        // Si Resto aún asoma tan abajo que sus letras no caben a su altura, el índice espera a que se
        // desplace: subirlo lo dejaba encima de las islas de arriba, que no indexa.
        val railTop =
            restTop
                ?.let { (bars.calculateTopPadding() + it).coerceAtLeast(railMinTop) }
                ?.takeIf { maxHeight - railBottom - it >= RestMinPitch * restSections.size }
        if (dragging == null && railTop != null) {
            Trace(
                sections = restSections,
                // La preferencia es del Inicio: aquí el índice es la forma de recorrer Resto y se ve siempre.
                mode = TraceRail.ALWAYS,
                railTop = railTop,
                railBottom = railBottom,
                railTopLimit = railTop,
                onLaunch = ::launch,
                onMenu = onAppMenu.takeIf { prefs.traceHoldMenu },
                onTracing = { tracing = it }
            )
        } else if (dragging != null) {
            val topInsetPx = with(density) { bars.calculateTopPadding().toPx() }
            DraggedIcon(dragging, topInsetPx)
        }
    }

    editing?.let { edit -> ZoneEditSheet(edit = edit, viewModel = viewModel, onDismiss = { editing = null }) }
    ZoneSortSheet(
        sort = sort,
        state = state,
        onCancel = viewModel::cancelSort,
        onClose = viewModel::closeSort,
        onDiscard = viewModel::discardSort,
        onRetry = startSort,
        // «Ordenar también las colocadas» solo amplía esta vez: el alcance guardado no cambia.
        onWiden = { viewModel.startSort(devName, true, prefs.zonesGeminiNew, kindNames) },
        onApply = { plan ->
            val restore = viewModel.applySort(plan)
            val count = plan.moves.size
            val created = plan.newZones.size
            val moved = resources.getQuantityString(R.plurals.zones_gemini_applied, count, count)
            // «2 islas creadas · 9 apps colocadas»: crear islas también se deshace desde aquí.
            val message =
                if (created == 0) {
                    moved
                } else {
                    resources.getQuantityString(R.plurals.zones_gemini_applied_islands, created, created) +
                        " · " + moved
                }
            undo.show(message, restore)
        }
    )
}

/**
 * Título, botones y, debajo, la única pista: cómo se mueve una app. Todo sobre el fondo, sin placa.
 *
 * @param onSort «Ordenar con Gemini»; sin él (opción apagada o sin modelo) el botón no sale.
 */
@Composable
private fun Header(onSettings: () -> Unit, onNew: () -> Unit, onSort: (() -> Unit)?) {
    // Las islas empiezan en el margen exterior; el título, como su contenido, en el filo.
    Column(Modifier.fillMaxWidth().padding(start = IslandInset, bottom = AlisioTokens.TitleGap)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.zones_title),
                style = MaterialTheme.typography.headlineLarge.onWallpaper(),
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            // Los ajustes no tenían ninguna salida a la vista: aquí y en la barra hay una.
            RoundIconButton(
                R.drawable.ic_settings,
                stringResource(R.string.settings_title),
                AlisioTokens.Text,
                onSettings
            )
            if (onSort != null) {
                RoundIconButton(
                    R.drawable.ic_auto_awesome,
                    stringResource(R.string.zones_gemini_sort),
                    AlisioTokens.Text,
                    onSort
                )
            }
            RoundIconButton(R.drawable.ic_add, stringResource(R.string.zone_new), AlisioTokens.Text, onNew)
        }
        Text(text = stringResource(R.string.zones_hint), style = MaterialTheme.typography.bodyMedium.onWallpaper())
    }
}

/**
 * Placa de una isla según lo que pase con la app cogida: bajo el dedo, si puede recibirla, lleva la
 * marca de tesela elegida.
 *
 * @param ring dibuja esa marca; los tramos de Resto dibujan cada uno su parte del anillo.
 */
@Composable
private fun Modifier.islandSurface(
    zone: ZoneId,
    drag: DragState?,
    shape: Shape,
    ring: @Composable Modifier.(hovered: Boolean) -> Modifier
): Modifier {
    val hovered = drag != null && drag.over == zone && drag.accepts(zone)
    // Las islas a las que la app no puede ir se apagan mientras dura el arrastre; la suya no.
    val blocked = drag != null && zone != drag.from && !drag.accepts(zone)
    return this
        .alpha(if (blocked) AlisioTokens.DISABLED_ALPHA else 1f)
        // La opacidad elegida para Zonas (`Prefs.zonesPlateOpacity`), que ZonesScreen pone en LocalHomePlate.
        .islandPlate(shape, LocalHomePlate.current.fill)
        .ring(hovered)
}

/**
 * La placa de una isla: la de Zonas y la de una isla nueva en la revisión de «Ordenar con Gemini»
 * (`NewIslandCard`), para que se reconozca como isla.
 *
 * @param fill el relleno: la placa de Zonas (`LocalHomePlate`) sobre el fondo de pantalla; dentro de una hoja, que ya
 *   es opaca, [AlisioTokens.Fill] (docs/DISENO.md §2.4).
 */
internal fun Modifier.islandPlate(shape: Shape, fill: Color): Modifier = mattePlate(shape, fill)

/**
 * Una isla que no es Resto: su nombre y sus apps en tantas columnas como ocupa de ancho.
 *
 * @param onRaise sube una isla propia un puesto; con TalkBack es una acción de su nombre.
 * @param raisable la isla no es ya la primera de las propias.
 * @param onLower baja una isla propia un puesto; también es una acción de TalkBack de su nombre.
 * @param lowerable la isla no es ya la última de las propias.
 */
@Composable
private fun Island(
    zone: ZoneView,
    span: Int,
    showLabels: Boolean,
    drag: DragState?,
    geometry: Geometry,
    unread: Map<String, Int>,
    unreadNumber: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onMove: (AppEntry) -> Unit,
    onEdit: (ZoneEdit) -> Unit,
    onRaise: (Long) -> Unit,
    raisable: Boolean,
    onLower: (Long) -> Unit,
    lowerable: Boolean,
    modifier: Modifier = Modifier
) {
    val name = zoneName(zone.id, zone.name)
    DisposableEffect(zone.id) { onDispose { geometry.areas.remove(zone.id) } }
    Column(
        modifier
            .onGloballyPositioned { coords ->
                geometry.areas.getOrPut(zone.id) { Geometry.Area(zone.id, coords) }.coords = coords
            }
            .islandSurface(zone.id, drag, IslandShape) { selectedTile(it, IslandShape) }
            .padding(bottom = IslandBottom)
    ) {
        val custom = zone.id as? ZoneId.Custom
        when {
            custom != null -> {
                // El nombre de una isla propia es también su botón: tocarlo la renombra o la borra.
                val description = stringResource(R.string.zone_edit, name)
                val raiseLabel = stringResource(R.string.zone_raise)
                val lowerLabel = stringResource(R.string.zone_lower)
                IslandTitle(
                    name = name,
                    editable = true,
                    modifier =
                        Modifier
                            .clip(IslandShape)
                            .clickable(role = Role.Button) { onEdit(ZoneEdit.Existing(custom.id, name)) }
                            // La descripción ya nombra la isla: se borra el Text de dentro para que no
                            // se lea dos veces, y se conserva que es un encabezado.
                            .clearAndSetSemantics {
                                contentDescription = description
                                heading()
                                val actions =
                                    listOfNotNull(
                                        CustomAccessibilityAction(raiseLabel) {
                                            onRaise(custom.id)
                                            true
                                        }.takeIf { raisable },
                                        CustomAccessibilityAction(lowerLabel) {
                                            onLower(custom.id)
                                            true
                                        }.takeIf { lowerable }
                                    )
                                if (actions.isNotEmpty()) customActions = actions
                            }
                )
            }

            zone.id in RENAMABLE_ZONES -> FixedIslandTitle(zone.id, zone.name, onEdit)

            // Las pilas se renombran en su hoja del dock.
            else -> IslandTitle(name)
        }
        if (zone.apps.isEmpty()) {
            EmptyIsland()
        } else {
            zone.apps.chunked(span).forEach { rowApps ->
                CellRow {
                    Cells(
                        rowApps,
                        span,
                        zone.id,
                        showLabels,
                        drag,
                        geometry,
                        unread,
                        unreadNumber,
                        onLaunch,
                        onMenu,
                        onMove
                    )
                }
            }
        }
    }
}

/** El nombre tocable de Diario, Dev, Sistema o Resto: abre la hoja que lo renombra. */
@Composable
private fun FixedIslandTitle(id: ZoneId, name: String?, onEdit: (ZoneEdit) -> Unit) {
    val shown = zoneName(id, name)
    val description = stringResource(R.string.zone_rename, shown)
    IslandTitle(
        name = shown,
        editable = true,
        modifier =
            Modifier
                .clip(IslandShape)
                .clickable(role = Role.Button) { onEdit(ZoneEdit.Fixed(id, name)) }
                // Como en las islas propias: la descripción sustituye al Text, que no se repite.
                .clearAndSetSemantics {
                    contentDescription = description
                    heading()
                }
    )
}

/** Una fila de apps de una isla, con el primer icono y el último a la misma distancia del borde. */
@Composable
private fun CellRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = CellRowInset),
        horizontalArrangement = Arrangement.SpaceBetween,
        content = content
    )
}

@Composable
private fun IslandTitle(name: String, modifier: Modifier = Modifier, editable: Boolean = false) {
    Row(
        modifier.fillMaxWidth().heightIn(min = AlisioTokens.MinTouch).padding(horizontal = IslandInset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = AlisioTokens.SectionLabel,
            // El gris de la placa elegida: sobre la translúcida el de siempre no se lee (`zonesPlate`).
            color = LocalHomePlate.current.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() }
        )
        if (editable) {
            Spacer(Modifier.width(6.dp))
            // Decorativo: lo que hace el toque lo dice la descripción de la fila.
            Icon(
                painter = painterResource(R.drawable.ic_edit),
                contentDescription = null,
                tint = LocalHomePlate.current.secondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Lo que enseña una isla sin apps: que es un sitio donde soltarlas. */
@Composable
private fun EmptyIsland() {
    Box(
        Modifier.heightIn(min = AlisioTokens.MinTouch).padding(horizontal = IslandInset),
        contentAlignment = Alignment.TopStart
    ) {
        Text(
            text = stringResource(R.string.zone_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomePlate.current.secondary
        )
    }
}

/**
 * Un tramo de la isla Resto. Cada tramo es un elemento de la lista perezosa y todos cuentan como
 * la misma isla al soltar.
 *
 * @param part lo que distingue a este tramo de los demás.
 * @param top es el primer tramo: lleva las esquinas de arriba de la isla.
 * @param bottom es el último: lleva las de abajo.
 */
@Composable
private fun RestPart(
    part: Any,
    top: Boolean,
    bottom: Boolean,
    drag: DragState?,
    geometry: Geometry,
    content: @Composable () -> Unit
) {
    val key = remember(part) { "rest" to part }
    val shape =
        when {
            top -> RestTopShape
            bottom -> RestBottomShape
            else -> SquareShape
        }
    DisposableEffect(key) { onDispose { geometry.areas.remove(key) } }
    Box(
        Modifier
            .fillMaxWidth()
            // Solo Resto deja sitio a su índice, que va fuera de la placa, a la derecha.
            .padding(end = RestRailGap)
            .onGloballyPositioned { coords ->
                geometry.areas.getOrPut(key) { Geometry.Area(ZoneId.Rest, coords) }.coords = coords
            }
            .islandSurface(ZoneId.Rest, drag, shape) {
                selectedTileSegment(it, top, bottom, IslandShape)
            }
    ) { content() }
}

/** Una fila de apps de una isla; los huecos del final guardan su sitio para que las columnas cuadren. */
@Composable
private fun RowScope.Cells(
    apps: List<AppEntry>,
    columns: Int,
    zone: ZoneId,
    showLabels: Boolean,
    drag: DragState?,
    geometry: Geometry,
    unread: Map<String, Int>,
    unreadNumber: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    onMove: (AppEntry) -> Unit
) {
    val cellWidth = appIconSize() + CellLabelSpare
    apps.forEach { app ->
        AppCell(
            app = app,
            zone = zone,
            showLabel = showLabels,
            picked = drag?.app?.key == app.key,
            geometry = geometry,
            unread = unreadCountFor(listOf(app.component.packageName), unread),
            unreadNumber = unreadNumber,
            onClick = { onLaunch(app) },
            onMenu = { onMenu(app) },
            onMove = { onMove(app) },
            modifier = Modifier.width(cellWidth)
        )
    }
    repeat(columns - apps.size) { Spacer(Modifier.width(cellWidth)) }
}

/**
 * Una app de una isla. El toque la abre; cogerla lo detecta la pantalla, que sabe dónde está cada
 * icono por [geometry]. Con TalkBack no hay arrastre ni pulsación larga: la acción «Mover a otra isla»
 * abre su Interior en el paso de elegir isla ([onMove]) y «Opciones de X», el Interior entero ([onMenu]).
 */
@Composable
private fun AppCell(
    app: AppEntry,
    zone: ZoneId,
    showLabel: Boolean,
    picked: Boolean,
    geometry: Geometry,
    unread: Int,
    unreadNumber: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    onMove: () -> Unit,
    modifier: Modifier = Modifier
) {
    // El punto no se lee solo: como en el dock, lo dice la descripción, con el número si se ve.
    val baseSpoken =
        when {
            unread <= 0 -> app.label
            unreadNumber -> pluralStringResource(R.plurals.dock_unread_count, unread, app.label, unread)
            else -> stringResource(R.string.dock_unread, app.label)
        }
    val spoken =
        if (app.archived) "$baseSpoken, ${stringResource(R.string.app_archived)}" else baseSpoken
    val key = app.key.toString()
    val owner = remember { Any() }
    // Al cambiar de isla, el icono nuevo puede registrarse antes de que el viejo se retire: solo
    // borra su sitio quien sigue siendo su dueño.
    DisposableEffect(key) { onDispose { if (geometry.cells[key]?.owner === owner) geometry.cells.remove(key) } }
    val moveLabel = stringResource(R.string.appmenu_move)
    val optionsLabel = stringResource(R.string.search_app_options, app.label)
    val interactions = remember { MutableInteractionSource() }
    Column(
        modifier =
            modifier
                .onGloballyPositioned { coords ->
                    // Se llama en cada desplazamiento: mientras el icono sea el mismo solo cambia su sitio.
                    val known = geometry.cells[key]
                    if (known != null && known.owner === owner && known.app === app && known.zone == zone) {
                        known.coords = coords
                    } else {
                        geometry.cells[key] = Geometry.Cell(app, zone, owner, coords)
                    }
                }
                // Sin caja de pulsado: responde el icono, que encoge como en el dock.
                .clickable(
                    interactions,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.search_do_open),
                    onClick = onClick
                )
                // `spoken` ya dice el nombre y los avisos: se borran el nombre y el número de dentro
                // (DockIcon) para que TalkBack no los repita.
                .clearAndSetSemantics {
                    contentDescription = spoken
                    onLongClick(optionsLabel) {
                        onMenu()
                        true
                    }
                    customActions =
                        listOf(
                            CustomAccessibilityAction(moveLabel) {
                                onMove()
                                true
                            },
                            CustomAccessibilityAction(optionsLabel) {
                                onMenu()
                                true
                            }
                        )
                }
                // La app cogida deja su hueco a la vista, atenuado: ahí vuelve si se suelta fuera.
                .alpha(if (picked) AlisioTokens.DISABLED_ALPHA else 1f)
                // Más aire debajo que encima: el nombre de la isla ya trae el suyo, y entre filas
                // el nombre de una app no debe pegarse al icono de la siguiente.
                .padding(top = 4.dp, bottom = 12.dp)
    ) {
        // El mismo icono que el dock: su punto o número de no leído según `Prefs.unreadStyle`.
        DockIcon(
            label = app.label,
            showLabel = showLabel,
            modifier = Modifier.fillMaxWidth(),
            size = appIconSize(),
            unread = unread > 0,
            unreadCount = unread.takeIf { unreadNumber },
            iconModifier = Modifier.pressScale(interactions),
            labelMaxLines = 2
        ) { AppIcon(app.icon, appIconSize()) }
    }
}

/** La app cogida, algo más grande y por encima del dedo para que no la tape. */
@Composable
private fun DraggedIcon(drag: DragState, topInsetPx: Float) {
    val size = appIconSize() * DRAG_ICON_GROWTH
    val half = with(LocalDensity.current) { (size / 2).toPx() }
    AppIcon(
        icon = drag.app.icon,
        size = size,
        modifier =
            Modifier.offset {
                IntOffset(
                    (drag.position.x - half).roundToInt(),
                    (drag.position.y - half * 2.4f).coerceAtLeast(topInsetPx).roundToInt()
                )
            }
    )
}
