package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ui.SheetDismissPolicy
import dev.jesusmolano.alisio.core.ui.SheetDragGate
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

// El hilo que hace de borde: el aire que deja encima, para combarse hacia arriba al entrar, lo que cuelga en
// el centro y a lo ancho de cuánto.
private val EdgeTop = 12.dp
private val EdgeSag = 9.dp
private val EdgeSagWidth = 104.dp
private val EdgeHeight = 40.dp

/**
 * Impide que el sobrante de scroll o fling de una lista dentro de una hoja cierre `ModalBottomSheet`
 * por accidente al llegar al tope. El asa y la cabecera fija quedan fuera de la barrera y siguen
 * cerrando con naturalidad.
 */
@Composable
fun Modifier.sheetScrollBarrier(policy: SheetDismissPolicy = SheetDismissPolicy.HANDLE_AND_HEADER_ONLY): Modifier {
    val gate = remember { SheetDragGate(policy) }
    gate.policy = policy
    val connection =
        remember(gate) {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                    if (gate.shouldConsumePostScroll(available.y, consumed.y)) {
                        Offset(0f, available.y)
                    } else {
                        Offset.Zero
                    }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                    if (gate.shouldConsumePostFling(available.y)) {
                        Velocity(0f, available.y)
                    } else {
                        Velocity.Zero
                    }

                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    // Cualquier arrastre hacia arriba que no ha salido del tope marca el gesto como scroll.
                    if (available.y < 0f && source == NestedScrollSource.UserInput) gate.onContentScrolled(available.y)
                    return Offset.Zero
                }
            }
        }
    return nestedScroll(connection)
}

/**
 * La hoja inferior de la app (docs/DISENO.md §4.6): el hilo cruza la pantalla de lado a lado, cuelga un
 * poco en el centro, que es el asa, y debajo va el contenido en filas. Nunca se abre una hoja sobre otra:
 * un segundo paso cambia el contenido de la misma y pone [SheetTitle] con su botón de volver.
 *
 * El gesto atrás sigue al dedo como en la barra y en Zonas ([FollowingBackHandler]): la hoja baja
 * y pierde alfa, en lugar de encogerse como hace por su cuenta la de Material (DISENO §2.7).
 *
 * @param expanded `true` la abre entera, sin el paso intermedio a media altura; es lo que necesita
 *   una hoja con lista o con campo de texto.
 * @param onBack con valor, la hoja está en un segundo paso: atrás vuelve al primero en vez de cerrarla.
 * @param header cabecera fija situada fuera de la barrera de scroll: arrastrarla cierra la hoja.
 * @param dismissFromContent si es `true`, las hojas cortas dejan cerrar arrastrando desde el contenido
 *   solo cuando el gesto empezó arriba del todo; por defecto solo cierran asa, cabecera, velo y atrás.
 * @param visible cuando pasa a `false`, la hoja ejecuta `hide()` y llama a [onHidden] al terminar,
 *   bloqueando toques y TalkBack mientras sale.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlisioSheet(
    onDismiss: () -> Unit,
    expanded: Boolean = true,
    onBack: (() -> Unit)? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    dismissFromContent: Boolean = false,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = expanded)
    val scope = rememberCoroutineScope()
    val back = rememberBackFollow()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnHidden by rememberUpdatedState(onHidden)
    val currentVisible by rememberUpdatedState(visible)
    val policy =
        if (dismissFromContent) SheetDismissPolicy.CONTENT_FROM_TOP else SheetDismissPolicy.HANDLE_AND_HEADER_ONLY
    var dismissAttempt by remember { mutableIntStateOf(0) }
    var closingByBack by remember { mutableStateOf(false) }
    val interactive = visible && !closingByBack
    // Cierre programático animado y re-apertura si el dueño mantiene `visible = true` tras un
    // gesto de cierre (p. ej. pasar de «Ordenando…» a Revisión) o reabre a mitad de salida.
    LaunchedEffect(visible, dismissAttempt) {
        if (!visible) {
            // Un arrastre en curso o un toque en el asa puede cancelar `hide()`: se insiste mientras siga cerrada.
            while (true) {
                try {
                    state.hide()
                    break
                } catch (_: CancellationException) {
                    currentCoroutineContext().ensureActive()
                    withFrameNanos {}
                }
            }
            if (!currentVisible) currentOnHidden()
        } else if (state.hasExpandedState || state.hasPartiallyExpandedState) {
            launch { back.settle() }
            state.show()
        }
    }
    ModalBottomSheet(
        onDismissRequest = {
            if (currentVisible) {
                currentOnDismiss()
                dismissAttempt++
            } else {
                // Si un toque en el velo o el asa canceló nuestro `hide()`, Material completa el cierre
                // y avisa aquí: se notifica igual para no dejar el diálogo modal retenido.
                currentOnHidden()
            }
        },
        sheetState = state,
        sheetGesturesEnabled = interactive,
        modifier = Modifier.followBack(back, SheetLayer, SHEET_BACK_FADE),
        // El atrás propio de Material escala la hoja: lo sustituye el de abajo, que la baja.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        // El fondo lo pinta [SheetEdge], que sabe por dónde va el hilo.
        shape = RectangleShape,
        containerColor = Color.Transparent,
        contentColor = AlisioTokens.Text,
        dragHandle = { SheetEdge() }
    ) {
        // Dentro de la hoja: así escucha el atrás de su ventana, que es la que tiene el foco.
        FollowingBackHandler(back, enabled = interactive, layer = { SheetLayer }) {
            val step = onBack
            if (step != null) {
                step()
                back.settle()
            } else {
                // Baja con la animación de la hoja, como al arrastrarla, y después se da por cerrada.
                closingByBack = true
                scope.launch {
                    try {
                        state.hide()
                    } catch (e: CancellationException) {
                        if (currentVisible && state.isVisible) scope.launch { back.settle() }
                        throw e
                    } finally {
                        closingByBack = false
                    }
                    if (currentVisible) {
                        currentOnDismiss()
                        dismissAttempt++
                    }
                }
            }
        }
        val guard = if (interactive) Modifier else Modifier.blockInput()
        header?.let { slot ->
            Column(Modifier.fillMaxWidth().then(guard)) { slot() }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .then(guard)
                    .sheetScrollBarrier(policy),
            content = content
        )
    }
}

/**
 * El borde de una hoja: el hilo de lado a lado, que cuelga en el centro, y el fondo de debajo. Al entrar, la
 * hoja sube tirada por el centro: el hilo llega combado hacia arriba y cae a su sitio.
 */
@Composable
private fun SheetEdge() {
    val animations = LocalAnimationsOn.current
    val sag = remember { Animatable(if (animations) -1f else 1f) }
    LaunchedEffect(Unit) { sag.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow)) }
    val fill = AlisioTokens.Background
    val line = AlisioTokens.Line
    Box(
        Modifier.fillMaxWidth().height(EdgeHeight).drawBehind {
            val y = EdgeTop.toPx()
            val low = y + EdgeSag.toPx() * sag.value
            val middle = size.width / 2
            val half = EdgeSagWidth.toPx() / 2
            val edge =
                Path().apply {
                    moveTo(0f, y)
                    lineTo(middle - half, y)
                    cubicTo(middle - half / 2, y, middle - half / 2, low, middle, low)
                    cubicTo(middle + half / 2, low, middle + half / 2, y, middle + half, y)
                    lineTo(size.width, y)
                }
            val body =
                Path().apply {
                    addPath(edge)
                    // Hasta el final de la hoja, que la recorta: el contenido va encima.
                    lineTo(size.width, SHEET_DEPTH)
                    lineTo(0f, SHEET_DEPTH)
                    close()
                }
            drawPath(body, fill)
            drawPath(edge, line.color, style = Stroke(line.width.toPx()))
        }
    )
}

private const val SHEET_DEPTH = 20_000f

/**
 * Anfitrión único de una hoja inferior ligada a un estado anulable [value]: retiene el último valor
 * no nulo mientras `ModalBottomSheet` ejecuta su animación de salida (`state.hide()`), de modo que
 * cerrar por código nunca corta la hoja ni el velo en un solo fotograma.
 */
@Composable
fun <T : Any> AlisioSheetHost(
    value: T?,
    onDismiss: () -> Unit,
    expanded: (T) -> Boolean = { true },
    onBack: ((T) -> (() -> Unit)?) = { null },
    header: (@Composable ColumnScope.(T) -> Unit)? = null,
    dismissFromContent: (T) -> Boolean = { false },
    onHidden: () -> Unit = {},
    content: @Composable ColumnScope.(T) -> Unit
) {
    var held by remember { mutableStateOf(value) }
    if (value != null) held = value
    val currentValue by rememberUpdatedState(value)
    val currentOnHidden by rememberUpdatedState(onHidden)
    val shown = value ?: held ?: return
    AlisioSheet(
        onDismiss = onDismiss,
        expanded = expanded(shown),
        onBack = onBack(shown),
        header = header?.let { slot -> { slot(shown) } },
        dismissFromContent = dismissFromContent(shown),
        visible = value != null,
        onHidden = {
            if (currentValue == null && held != null) {
                held = null
                currentOnHidden()
            }
        },
        content = { content(shown) }
    )
}

/**
 * Retiene el último valor no nulo de [value] mientras una hoja que ya envuelve su propio
 * [AlisioSheet] anima su cierre con `visible = false`, y lo libera al terminar en `onHidden`.
 */
@Composable
fun <T : Any> RetainedSheet(
    value: T?,
    content: @Composable (shown: T, visible: Boolean, onHidden: () -> Unit) -> Unit
) {
    var held by remember { mutableStateOf(value) }
    if (value != null) held = value
    val currentValue by rememberUpdatedState(value)
    val shown = value ?: held ?: return
    content(shown, value != null) { if (currentValue == null) held = null }
}

/**
 * Transición de pasos internos dentro de una misma hoja (cabecera fija o título): fundido sereno
 * con adaptación suave del alto al cambiar entre pasos.
 */
@Composable
fun <S> SheetHeaderContent(
    step: S,
    modifier: Modifier = Modifier,
    contentKey: (S) -> Any? = { it },
    content: @Composable (S) -> Unit
) {
    AnimatedContent(
        targetState = step,
        transitionSpec = { AlisioMotion.contentChange() },
        contentKey = contentKey,
        modifier = modifier.animateContentSize(AlisioMotion.standard()),
        label = "sheet-header"
    ) { target -> content(target) }
}

/**
 * Transición de pasos internos en el cuerpo de una hoja: usa el cambio de página de [AlisioMotion]
 * con transición de tamaño para que la hoja crezca o encoja con fluidez en vez de saltar.
 */
@Composable
fun <S> SheetStepContent(
    step: S,
    modifier: Modifier = Modifier,
    contentKey: (S) -> Any? = { it },
    content: @Composable (S) -> Unit
) {
    val rise = with(LocalDensity.current) { AlisioMotion.enterRise.roundToPx() }
    AnimatedContent(
        targetState = step,
        transitionSpec = { AlisioMotion.sheetStepChange(rise) },
        contentKey = contentKey,
        modifier = modifier,
        label = "sheet-step"
    ) { target -> content(target) }
}

// La única capa de cada hoja: cada una lleva su propio estado del gesto.
private object SheetLayer

/**
 * Título de una hoja, en el filo.
 *
 * @param onBack con valor, la hoja está en un segundo paso: el título lleva delante el botón de volver.
 */
@Composable
fun SheetTitle(text: String, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = AlisioTokens.MinTouch)
            // El botón de volver trae su propio aire: su dibujo cae en el filo.
            .padding(start = if (onBack != null) AlisioTokens.Outset else AlisioTokens.Edge, end = AlisioTokens.Edge)
            .padding(bottom = AlisioTokens.SheetTitleGap - 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            RoundIconButton(R.drawable.ic_arrow_back, stringResource(R.string.appmenu_back), AlisioTokens.Text, onBack)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            color = AlisioTokens.Text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )
    }
}
