package dev.jesusmolano.alisio.feature.zones

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.core.scene.hideableAtNight
import dev.jesusmolano.alisio.core.text.normalize
import dev.jesusmolano.alisio.core.trace.TraceRail
import dev.jesusmolano.alisio.core.zones.AssignmentChange
import dev.jesusmolano.alisio.core.zones.Pinch
import dev.jesusmolano.alisio.core.zones.RENAMABLE_ZONES
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.core.zones.assignmentChange
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.OTHER_SECTION
import dev.jesusmolano.alisio.data.apps.sectionLetter
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.FooterVeil
import dev.jesusmolano.alisio.feature.home.RailLineGap
import dev.jesusmolano.alisio.feature.home.SearchPill
import dev.jesusmolano.alisio.feature.home.ThreadStage
import dev.jesusmolano.alisio.feature.home.Trace
import dev.jesusmolano.alisio.feature.home.TraceRailWidth
import dev.jesusmolano.alisio.feature.home.ZONES_FROM
import dev.jesusmolano.alisio.feature.home.after
import dev.jesusmolano.alisio.feature.home.stageRule
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.FooterBottom
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.ThreadCorner
import dev.jesusmolano.alisio.ui.components.blockInput
import dev.jesusmolano.alisio.ui.components.fadingFoot
import dev.jesusmolano.alisio.ui.components.fadingTop
import dev.jesusmolano.alisio.ui.components.onPinch
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.components.selectedTileSegment
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAlisioFonts
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.LocalIconScale
import dev.jesusmolano.alisio.ui.theme.appIconSize
import dev.jesusmolano.alisio.ui.theme.floatingPlate
import dev.jesusmolano.alisio.ui.theme.mattePlate
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val StartMargin = AlisioTokens.Outset

// El índice termina sobre la barra inferior fija.
private val BottomBarSpace = 88.dp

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
private val IslandGap = 20.dp

// Con el margen exterior, el nombre, su raya y el primer icono caen en el filo.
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
// Velocidades en dp/s para que el ritmo sea el mismo a 60 Hz y a 120 Hz.
private val AutoScrollEdge = 96.dp
private val AutoScrollMinSpeed = 360.dp
private val AutoScrollMaxSpeed = 1260.dp
private val IslandShape = AlisioTokens.CardShape

// Del nombre de una zona a su raya, y de la raya a sus apps.
private val TitleLift = 8.dp
private val TitleRowGap = 12.dp

private val ListTop = 24.dp

// Lo que sube la lista al salir, y el tramo de arriba en el que se funde en vez de cortarse.
private val ListRise = 20.dp
private val TopFade = 24.dp
private val FootFade = 40.dp

// Desde dónde oscurece el pie para que la lista no se lea bajo él.
private val BarVeil = 72.dp

/** La raya de una zona: del filo a donde empieza el índice de Trazo, que no cruza. */
private fun Modifier.zoneRule(stage: ThreadStage, y: () -> Int): Modifier = stageRule(
    stage,
    y = { y().toFloat() },
    start = IslandInset,
    end = 0.dp,
    drawn = { stage.zones.after(ZONES_FROM) }
)

/** Una app cogida con el dedo: de qué isla sale, dónde va y sobre qué isla está. */
private class DragState(
    val app: AppEntry,
    val from: ZoneId,
    val default: ZoneId,
    val start: Offset,
    var originCenter: Offset
) {
    var position by mutableStateOf(start)
    var over by mutableStateOf<ZoneId?>(null)

    // Si no se ha movido del sitio, soltar no es arrastrar a ninguna parte: abre el menú de la app.
    var moved by mutableStateOf(false)
    var settling by mutableStateOf(false)
    val lift = Animatable(0f)
    val fade = Animatable(1f)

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

    // La bandeja de destinos flota sobre la lista y tiene prioridad al soltar.
    val trayAreas = HashMap<ZoneId, Area>()
    var trayRoot: LayoutCoordinates? = null
    var bottomBar: LayoutCoordinates? = null

    fun cellAt(position: Offset): Cell? = cells.values.firstOrNull { position in it.coords }

    fun cellCenter(cell: Cell): Offset? {
        val root = root ?: return null
        if (!cell.coords.isAttached || !root.isAttached) return null
        return root.localBoundingBoxOf(cell.coords).center
    }

    fun inBottomBar(position: Offset): Boolean = bottomBar?.let { position in it } == true

    fun zoneAt(position: Offset): ZoneId? {
        trayAreas.values.firstOrNull { position in it.coords }?.let { return it.zone }
        if (trayRoot?.let { position in it } == true) return null
        return areas.values.firstOrNull { position in it.coords }?.zone
    }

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
internal fun ZonesScreen(
    stage: ThreadStage,
    viewModel: ZonesViewModel,
    prefs: Prefs,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onMoveApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier,
    hiddenIslands: Set<ZoneId> = emptySet(),
    unread: Map<String, Int> = emptyMap(),
    onOpenSearch: () -> Unit = {}
) {
    // Zonas tiene su propio tamaño de icono; las zonas no llevan placa y su gris sale de `zonesPlate`.
    CompositionLocalProvider(
        LocalIconScale provides prefs.zonesIconSize(),
        LocalHomePlate provides AlisioTokens.zonesPlate()
    ) {
        ZonesContent(
            stage,
            viewModel,
            prefs,
            onClose,
            onOpenSettings,
            onAppMenu,
            onMoveApp,
            modifier,
            hiddenIslands,
            unread,
            onOpenSearch
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZonesContent(
    stage: ThreadStage,
    viewModel: ZonesViewModel,
    prefs: Prefs,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onMoveApp: (AppEntry) -> Unit,
    modifier: Modifier,
    hiddenIslands: Set<ZoneId>,
    unread: Map<String, Int>,
    onOpenSearch: () -> Unit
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
    val scope = rememberCoroutineScope()
    var drag by remember { mutableStateOf<DragState?>(null) }
    var tracing by remember { mutableStateOf(false) }
    val isTracing by rememberUpdatedState(tracing)
    var organizing by rememberSaveable { mutableStateOf(false) }
    // El gesto de coger una app vive lo que vive la pantalla: lee siempre la orden de ahora.
    val openMenu by rememberUpdatedState(onAppMenu)
    var editing by remember { mutableStateOf<ZoneEdit?>(null) }
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val nano by viewModel.nanoStatus.collectAsStateWithLifecycle()
    val undo = LocalUndo.current
    val devName = zoneName(ZoneId.Dev, state?.fixedName(ZoneId.Dev))
    val kindNames = zoneKindNames()
    val unreadNumber = prefs.unreadStyle == UnreadStyle.COUNT

    BackHandler(enabled = organizing && drag == null) { organizing = false }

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

    // Con una app cogida cerca del borde, la lista se desplaza sola según el tiempo real entre
    // fotogramas y acelera al acercarse al borde.
    LaunchedEffect(drag) {
        val current = drag ?: return@LaunchedEffect
        if (current.settling) return@LaunchedEffect
        launch { current.lift.animateTo(1f, AlisioMotion.follow()) }
        val edge = with(density) { AutoScrollEdge.toPx() }
        val minSpeed = with(density) { AutoScrollMinSpeed.toPx() }
        val maxSpeed = with(density) { AutoScrollMaxSpeed.toPx() }
        var lastNanos = 0L
        while (!current.settling) {
            val frameNanos = withFrameNanos { it }
            val dtSec =
                if (lastNanos == 0L) 0f else ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastNanos = frameNanos
            // Una app cogida junto al borde y aún sin mover no desplaza nada: si no, otra isla
            // pasaría bajo el dedo y soltar para abrir el Interior movería la app a esa isla.
            if (!current.moved || dtSec == 0f) continue
            val height = geometry.root?.takeIf { it.isAttached }?.size?.height ?: continue
            val y = current.position.y
            val speed =
                when {
                    y < edge -> {
                        val proximity = ((edge - y) / edge).coerceIn(0f, 1f)
                        -(minSpeed + (maxSpeed - minSpeed) * proximity)
                    }

                    y > height - edge -> {
                        val proximity = ((y - (height - edge)) / edge).coerceIn(0f, 1f)
                        minSpeed + (maxSpeed - minSpeed) * proximity
                    }

                    else -> 0f
                }
            val delta = speed * dtSec
            if (delta != 0f && listState.scrollBy(delta) != 0f) current.over = geometry.zoneAt(current.position)
        }
    }

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { geometry.root = it }
            .onPinch { if (it == Pinch.OUT) onClose() }
            // Coger una app se detecta aquí y no en cada icono: la lista recicla sus filas al
            // desplazarse sola, y un gesto que viviera en el icono moriría con él a medio arrastre.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (isTracing || geometry.inBottomBar(down.position)) return@awaitEachGesture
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
                    val origin = geometry.cellCenter(cell) ?: down.position
                    val picked = DragState(cell.app, cell.zone, current.defaultZone(cell.app), down.position, origin)
                    AlisioHaptics.dragStart(view)
                    drag = picked
                    var dropped = false
                    var accepted = false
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
                            if (picked.moved) {
                                val over = geometry.zoneAt(change.position)
                                if (over != picked.over) {
                                    picked.over = over
                                    if (over != null && picked.accepts(over)) {
                                        AlisioHaptics.step(view)
                                    }
                                }
                            }
                        }
                        if (dropped) {
                            val target = picked.over
                            when {
                                !picked.moved -> openMenu(picked.app)

                                target != null && picked.accepts(target) -> {
                                    accepted = true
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
                            }
                        }
                    } finally {
                        // Vuelve con muelle a su hueco actual (tras auto-scroll) o se funde al aceptar el movimiento.
                        geometry.cells[picked.app.key.toString()]?.let { cell ->
                            geometry.cellCenter(cell)?.let { picked.originCenter = it }
                        }
                        picked.settling = true
                        scope.launch {
                            if (accepted) {
                                picked.fade.animateTo(0f, AlisioMotion.exit())
                            } else {
                                picked.lift.animateTo(0f, AlisioMotion.follow())
                            }
                            if (drag === picked) drag = null
                        }
                    }
                }
            }
    ) {
        val dragging = drag
        val activeDrag = dragging?.takeUnless { it.settling }
        val columns = zonesColumns(maxWidth, appIconSize())
        val allZones = state?.zones.orEmpty()
        val unhiddenZones =
            remember(allZones, hiddenIslands) {
                allZones.filterNot { it.id in hiddenIslands && hideableAtNight(it.id) }
            }
        // Solo Organizar enseña islas vacías: crear huecos a medio arrastre movía las islas bajo el dedo.
        val zones =
            remember(unhiddenZones, organizing) {
                if (organizing) {
                    unhiddenZones
                } else {
                    unhiddenZones.filter { it.apps.isNotEmpty() || it.id == ZoneId.Rest }
                }
            }
        val islands = remember(zones) { zones.filter { it.id != ZoneId.Rest } }
        val rest = remember(zones) { zones.firstOrNull { it.id == ZoneId.Rest } }
        val restRows = remember(rest, columns) { rest?.apps.orEmpty().chunked(columns) }
        // El índice abarca todas las apps visibles de Zonas (no solo Resto) en posición fija.
        val allSections =
            remember(unhiddenZones) {
                unhiddenZones
                    .flatMap { it.apps }
                    .distinctBy { it.key }
                    .sortedWith(
                        compareBy(
                            { if (sectionLetter(it.label) == OTHER_SECTION) 1 else 0 },
                            { normalize(it.label) }
                        )
                    )
                    .toSections { it.label }
            }

        val listAlpha by animateFloatAsState(
            targetValue = if (state != null && !tracing) 1f else 0f,
            animationSpec = if (tracing) AlisioMotion.exit() else AlisioMotion.standard(),
            label = "zones-list-alpha"
        )
        // La línea del Inicio baja hasta la primera zona y la subraya; con la lista desplazada sube con
        // ella y se recoge en el borde antes de llegar a la barra de estado.
        var headerHeight by remember { mutableIntStateOf(0) }
        var titleHeight by remember { mutableIntStateOf(0) }
        var restRuleY by remember { mutableIntStateOf(0) }
        val listTop = with(density) { bars.calculateTopPadding().toPx() }
        SideEffect {
            stage.firstZone = {
                val info = listState.layoutInfo
                val offset = info.visibleItemsInfo.firstOrNull { it.index == 1 }?.offset
                if (offset == null) {
                    // Ya se fue por arriba: su esquina se queda fuera, o asomaría en la barra de estado.
                    val gone = listState.firstVisibleItemIndex > 0
                    (if (gone) -with(density) { (ThreadCorner * 2).toPx() } else 0f) to 0f
                } else {
                    val y = listTop + offset - info.viewportStartOffset + titleHeight
                    val fade = with(density) { TopFade.toPx() }
                    y to ((y - listTop - fade) / fade).coerceIn(0f, 1f) * listAlpha
                }
            }
        }
        LazyColumn(
            state = listState,
            // Durante un trazo sobre el índice de Trazo, las islas se retiran para dejar ver su rejilla.
            modifier =
                Modifier
                    .fillMaxSize()
                    // La lista acaba donde empieza la barra de estado: al desplazarse, las islas no
                    // pasan por debajo de la hora.
                    .padding(top = bars.calculateTopPadding())
                    .graphicsLayer {
                        val shown = stage.zones.after(ZONES_FROM)
                        alpha = listAlpha * shown
                        translationY = (1f - shown) * ListRise.toPx()
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .fadingTop(TopFade)
                    .fadingFoot(FootFade, bars.calculateBottomPadding() + BarVeil),
            contentPadding =
                PaddingValues(
                    start = StartMargin,
                    // Reservamos el ancho del índice en todas las islas: las columnas no se reducen
                    // porque zonesColumns ya descuenta TraceRailWidth.
                    end = TraceRailWidth,
                    top = ListTop,
                    bottom = bars.calculateBottomPadding() + BottomBarSpace
                )
        ) {
            item(key = "header") { Header(Modifier.onSizeChanged { headerHeight = it.height }) }

            items(islands, key = { it.id.encode() }) { zone ->
                Island(
                    stage = stage,
                    first = zone.id == islands.first().id,
                    onTitleHeight = { titleHeight = it },
                    zone = zone,
                    span = columns,
                    showLabels = prefs.zonesLabels,
                    organizing = organizing,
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
                    modifier =
                        Modifier
                            .animateItem(
                                fadeInSpec = AlisioMotion.fast(),
                                placementSpec = AlisioMotion.standard(),
                                fadeOutSpec = AlisioMotion.exit()
                            )
                            .fillMaxWidth()
                            .padding(bottom = IslandGap)
                )
            }

            if (rest != null) {
                // Resto puede tener más de cien apps: cada fila es un elemento de la lista, y el
                // fondo de la isla se compone con el de sus filas.
                item(key = REST_TITLE_KEY) {
                    RestPart(
                        "title",
                        top = true,
                        bottom = false,
                        dragging,
                        geometry,
                        Modifier
                            .then(if (islands.isEmpty()) Modifier else Modifier.zoneRule(stage) { restRuleY })
                            .padding(bottom = TitleRowGap)
                            .onSizeChanged {
                                restRuleY = it.height
                                if (islands.isEmpty()) titleHeight = it.height
                            }
                    ) {
                        FixedIslandTitle(ZoneId.Rest, rest.name, organizing) { editing = it }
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

        FooterVeil(
            top = { constraints.maxHeight - with(density) { (bars.calculateBottomPadding() + BarVeil).toPx() } },
            color = AlisioTokens.footerVeil(prefs.zonesPlateOpacity()),
            modifier = Modifier.graphicsLayer { alpha = listAlpha * stage.zones.after(ZONES_FROM) }
        )
        val railBottom = bars.calculateBottomPadding() + BottomBarSpace
        // Bajo la esquina de la línea, como en el Inicio.
        val railTop =
            bars.calculateTopPadding() + ListTop + with(density) { (headerHeight + titleHeight).toDp() } +
                ThreadCorner + RailLineGap
        val railAlpha by animateFloatAsState(
            targetValue = if (activeDrag == null) 1f else 0f,
            animationSpec = if (activeDrag != null) AlisioMotion.exit() else AlisioMotion.standard(),
            label = "zones-trace-rail"
        )
        if (allSections.isNotEmpty() && (activeDrag == null || railAlpha > 0f)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = railAlpha * stage.zones.after(ZONES_FROM) }
                    .then(if (activeDrag == null) Modifier else Modifier.blockInput())
            ) {
                Trace(
                    sections = allSections,
                    // Aquí el índice es la forma fija de saltar a cualquier app de Zonas.
                    mode = TraceRail.ALWAYS,
                    railTop = railTop,
                    railBottom = railBottom,
                    railTopLimit = railTop,
                    onLaunch = ::launch,
                    onMenu = onAppMenu.takeIf { prefs.traceHoldMenu },
                    onTracing = { tracing = it },
                    leaving = activeDrag != null,
                    unread = unread,
                    unreadNumber = unreadNumber,
                    thread = stage.trace
                )
            }
        }
        val trayTargets =
            remember(unhiddenZones, activeDrag) {
                activeDrag?.let { current -> unhiddenZones.filter { current.accepts(it.id) } }.orEmpty()
            }
        var heldTrayTargets by remember { mutableStateOf(trayTargets) }
        if (activeDrag?.moved == true && trayTargets.isNotEmpty()) heldTrayTargets = trayTargets
        val showTray = activeDrag?.moved == true && trayTargets.isNotEmpty()
        AnimatedVisibility(
            visible = showTray,
            enter = fadeIn(AlisioMotion.standard()) + slideInVertically(AlisioMotion.standard()) { it / 2 },
            exit = fadeOut(AlisioMotion.exit()) + slideOutVertically(AlisioMotion.exit()) { it / 2 },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (showTray) Modifier else Modifier.blockInput())
                    .padding(
                        start = StartMargin,
                        end = StartMargin,
                        bottom = bars.calculateBottomPadding() + 12.dp
                    )
        ) {
            CompositionLocalProvider(
                LocalHomePlate provides
                    LocalHomePlate.current.copy(
                        fill = AlisioTokens.Surface,
                        secondary = AlisioTokens.TextSecondary
                    )
            ) {
                DropTray(
                    targets = if (showTray) trayTargets else heldTrayTargets,
                    drag = activeDrag,
                    geometry = geometry
                )
            }
        }
        if (dragging != null) {
            val topInsetPx = with(density) { bars.calculateTopPadding().toPx() }
            DraggedIcon(dragging, topInsetPx)
        }

        val showBottomBar = activeDrag == null && !tracing
        AnimatedVisibility(
            visible = showBottomBar,
            enter = fadeIn(AlisioMotion.standard()) + slideInVertically(AlisioMotion.standard()) { it / 2 },
            exit = fadeOut(AlisioMotion.exit()) + slideOutVertically(AlisioMotion.exit()) { it / 2 },
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .then(if (showBottomBar) Modifier else Modifier.blockInput())
                    .graphicsLayer { alpha = stage.zones.after(ZONES_FROM) }
                    .padding(
                        start = StartMargin,
                        end = StartMargin,
                        bottom = bars.calculateBottomPadding() + FooterBottom
                    )
        ) {
            DisposableEffect(Unit) { onDispose { geometry.bottomBar = null } }
            CompositionLocalProvider(
                LocalHomePlate provides LocalHomePlate.current.copy(secondary = AlisioTokens.TextSecondary)
            ) {
                ZonesBottomBar(
                    organizing = organizing,
                    onOpenSearch = onOpenSearch,
                    onOrganize = { organizing = true },
                    onDone = { organizing = false },
                    onNew = { editing = ZoneEdit.New },
                    onSettings = onOpenSettings,
                    onSort = onSort,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { geometry.bottomBar = it }
                )
            }
        }
    }

    RetainedSheet(value = editing) { edit, visible, onHidden ->
        ZoneEditSheet(edit = edit, viewModel = viewModel, onDismiss = {
            editing = null
        }, visible = visible, onHidden = onHidden)
    }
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
 * Cabecera mínima sobre el fondo: las acciones viven abajo, al alcance del pulgar.
 */
@Composable
private fun Header(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(start = IslandInset, bottom = AlisioTokens.TitleGap)) {
        Text(
            text = stringResource(R.string.zones_title),
            style = MaterialTheme.typography.headlineLarge.onWallpaper(),
            modifier = Modifier.semantics { heading() }
        )
    }
}

/**
 * El pie de Zonas, sobre la misma línea que la búsqueda del Inicio: ella y «Organizar» en el uso diario, o
 * las acciones al organizar.
 */
@Composable
private fun ZonesBottomBar(
    organizing: Boolean,
    onOpenSearch: () -> Unit,
    onOrganize: () -> Unit,
    onDone: () -> Unit,
    onNew: () -> Unit,
    onSettings: () -> Unit,
    onSort: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = organizing,
        transitionSpec = { AlisioMotion.contentChange() },
        modifier = modifier.heightIn(min = 56.dp),
        label = "zones-bottom-bar"
    ) { isOrganizing ->
        if (!isOrganizing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchPill(
                    hint = stringResource(R.string.search_hint_plain),
                    onClick = onOpenSearch,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier =
                        Modifier
                            .heightIn(min = AlisioTokens.MinTouch)
                            .clip(AlisioTokens.PillShape)
                            .clickable(role = Role.Button, onClick = onOrganize)
                            .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AlisioTokens.InlineGap)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = null,
                        tint = AlisioTokens.Text,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.zones_organize),
                        style = MaterialTheme.typography.labelLarge,
                        color = AlisioTokens.Text,
                        maxLines = 1
                    )
                }
            }
        } else {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                RoundIconButton(R.drawable.ic_add, stringResource(R.string.zone_new), AlisioTokens.Text, onNew)
                if (onSort != null) {
                    RoundIconButton(
                        R.drawable.ic_auto_awesome,
                        stringResource(R.string.zones_gemini_sort),
                        AlisioTokens.Text,
                        onSort
                    )
                }
                RoundIconButton(
                    R.drawable.ic_settings,
                    stringResource(R.string.settings_title),
                    AlisioTokens.Text,
                    onSettings
                )
                Spacer(Modifier.weight(1f))
                PrimaryButton(text = stringResource(R.string.zones_done), onClick = onDone)
            }
        }
    }
}

/** Bandeja temporal al arrastrar una app: ofrece todas las islas válidas al alcance del pulgar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DropTray(targets: List<ZoneView>, drag: DragState?, geometry: Geometry, modifier: Modifier = Modifier) {
    if (targets.isEmpty()) return
    val colorSpec = if (LocalAnimationsOn.current) AlisioMotion.fast<Color>() else snap()
    DisposableEffect(Unit) { onDispose { geometry.trayRoot = null } }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .onGloballyPositioned { geometry.trayRoot = it }
                .floatingPlate(IslandShape, LocalHomePlate.current.fill)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.zones_drop_tray),
            style = AlisioTokens.SectionLabel,
            color = LocalHomePlate.current.secondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            targets.forEach { target ->
                val hovered = drag?.over == target.id
                val chipFill by animateColorAsState(
                    targetValue = if (hovered) AlisioTokens.Accent else AlisioTokens.Fill,
                    animationSpec = colorSpec,
                    label = "drop-chip-fill"
                )
                val chipText by animateColorAsState(
                    targetValue = if (hovered) AlisioTokens.OnAccent else AlisioTokens.Text,
                    animationSpec = colorSpec,
                    label = "drop-chip-text"
                )
                DisposableEffect(target.id) { onDispose { geometry.trayAreas.remove(target.id) } }
                Box(
                    Modifier
                        .onGloballyPositioned { coords ->
                            geometry.trayAreas.getOrPut(target.id) { Geometry.Area(target.id, coords) }.coords = coords
                        }
                        .clip(AlisioTokens.PillShape)
                        .background(chipFill, AlisioTokens.PillShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = zoneName(target.id, target.name),
                        style = MaterialTheme.typography.labelLarge,
                        color = chipText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Una zona según lo que pase con la app cogida: sin placa y, bajo el dedo, si puede recibirla, con la
 * marca de tesela elegida.
 *
 * @param ring dibuja esa marca; los tramos de Resto dibujan cada uno su parte del anillo.
 */
@Composable
private fun Modifier.islandSurface(
    zone: ZoneId,
    drag: DragState?,
    ring: @Composable Modifier.(hovered: Boolean) -> Modifier
): Modifier {
    val hovered = drag != null && !drag.settling && drag.over == zone && drag.accepts(zone)
    // Las zonas a las que la app no puede ir se apagan mientras dura el arrastre; la suya no.
    val blocked = drag != null && !drag.settling && zone != drag.from && !drag.accepts(zone)
    val surfaceAlpha by animateFloatAsState(
        targetValue = if (blocked) AlisioTokens.DISABLED_ALPHA else 1f,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "island-alpha"
    )
    return this
        .graphicsLayer { alpha = surfaceAlpha }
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
    stage: ThreadStage,
    first: Boolean,
    onTitleHeight: (Int) -> Unit,
    zone: ZoneView,
    span: Int,
    showLabels: Boolean,
    organizing: Boolean,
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
    var ruleY by remember { mutableIntStateOf(0) }
    val titled =
        Modifier.onSizeChanged {
            ruleY = it.height
            if (first) onTitleHeight(it.height)
        }
    DisposableEffect(zone.id) { onDispose { geometry.areas.remove(zone.id) } }
    Column(
        modifier
            .onGloballyPositioned { coords ->
                geometry.areas.getOrPut(zone.id) { Geometry.Area(zone.id, coords) }.coords = coords
            }
            // La primera la subraya la línea; las demás, una raya que sale de ella.
            .then(if (first) Modifier else Modifier.zoneRule(stage) { ruleY })
            .islandSurface(zone.id, drag) { selectedTile(it, IslandShape) }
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
                    editable = organizing,
                    modifier =
                        titled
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

            zone.id in RENAMABLE_ZONES -> FixedIslandTitle(zone.id, zone.name, organizing, titled, onEdit)

            // Las pilas se renombran en su hoja del dock.
            else -> IslandTitle(name, titled)
        }
        Spacer(Modifier.height(TitleRowGap))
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
private fun FixedIslandTitle(
    id: ZoneId,
    name: String?,
    organizing: Boolean,
    modifier: Modifier = Modifier,
    onEdit: (ZoneEdit) -> Unit
) {
    val shown = zoneName(id, name)
    val description = stringResource(R.string.zone_rename, shown)
    IslandTitle(
        name = shown,
        editable = organizing,
        modifier =
            modifier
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
        modifier
            .fillMaxWidth()
            .heightIn(min = AlisioTokens.MinTouch)
            .padding(start = IslandInset, end = IslandInset, bottom = TitleLift),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = name,
            style =
                MaterialTheme.typography.titleMedium.copy(
                    fontFamily = LocalAlisioFonts.current.display,
                    fontSize = 17.sp
                ),
            color = AlisioTokens.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).semantics { heading() }
        )
        AnimatedVisibility(
            visible = editable,
            enter = fadeIn(AlisioMotion.fast()) + expandHorizontally(AlisioMotion.fast()),
            exit = fadeOut(AlisioMotion.fast()) + shrinkHorizontally(AlisioMotion.fast())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
 * @param top es el primer tramo: lleva las esquinas de arriba de la isla y el filo superior.
 * @param bottom es el último: lleva las de abajo.
 */
@Composable
private fun RestPart(
    part: Any,
    top: Boolean,
    bottom: Boolean,
    drag: DragState?,
    geometry: Geometry,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val key = remember(part) { "rest" to part }
    DisposableEffect(key) { onDispose { geometry.areas.remove(key) } }
    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                geometry.areas.getOrPut(key) { Geometry.Area(ZoneId.Rest, coords) }.coords = coords
            }
            .then(modifier)
            .islandSurface(ZoneId.Rest, drag) { selectedTileSegment(it, top, bottom, IslandShape) }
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
    val cellAlpha by animateFloatAsState(
        targetValue = if (picked) AlisioTokens.DISABLED_ALPHA else 1f,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "zone-cell-alpha"
    )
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
                .graphicsLayer { alpha = cellAlpha }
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
    val size = appIconSize()
    val half = with(LocalDensity.current) { (size / 2).toPx() }
    AppIcon(
        icon = drag.app.icon,
        size = size,
        modifier =
            Modifier
                .offset {
                    val t = drag.lift.value
                    val targetX = drag.position.x
                    val targetY = (drag.position.y - half * 1.4f).coerceAtLeast(topInsetPx + half)
                    val x = drag.originCenter.x + (targetX - drag.originCenter.x) * t
                    val y = drag.originCenter.y + (targetY - drag.originCenter.y) * t
                    IntOffset((x - half).roundToInt(), (y - half).roundToInt())
                }
                .graphicsLayer {
                    val scale = 1f + (DRAG_ICON_GROWTH - 1f) * drag.lift.value
                    scaleX = scale
                    scaleY = scale
                    alpha = drag.fade.value
                }
    )
}
