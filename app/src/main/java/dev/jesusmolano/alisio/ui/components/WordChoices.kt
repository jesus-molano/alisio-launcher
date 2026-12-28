package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import dev.jesusmolano.alisio.core.thread.WordRail
import dev.jesusmolano.alisio.core.thread.wordRail
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlin.math.roundToInt

// La palabra elegida se escribe a este tamaño y las demás son la misma, reducida: así crece y mengua sin
// volver a componer el texto en cada fotograma.
private val ChosenSize = 23.sp
private const val REST_SCALE = 17f / 23f

// El aire a los lados de una palabra, dentro de su toque, y lo que como mínimo separa dos palabras.
private val WordInset = 12.dp

// De la línea de base de las palabras al hilo, y lo que el hilo baja bajo la elegida.
private val BaseToThread = 9.dp
private val Dip = 9.dp
private val ChosenDrop = 3.dp
private val ThreadToEnd = 5.dp

// Lo que tarda el hilo en bajar, en horizontal, y lo que el subrayado sobresale de la palabra.
private val DipSlope = 16.dp
private val UnderlineOverhang = 4.dp

private const val REST_THREAD_ALPHA = 0.34f
private val RestThread = 1.5.dp
private val ChosenThread = 2.5.dp

/**
 * Una opción entre varias, escrita (docs/DISENO.md §4.5): sus valores en un renglón sobre el hilo, que
 * se hunde bajo el elegido. Lo que cambia se ve en el Inicio de arriba, no en un dibujo de cada valor.
 *
 * Las palabras se reparten de filo a filo y, si no caben, la fila se desplaza con la elegida a la vista.
 * Al elegir otra, el hundimiento viaja por el hilo hasta ella mientras una mengua y la otra crece.
 *
 * @param selected el índice de la elegida; fuera de rango, ninguna lo está y el hilo va recto.
 * @param spoken cómo dice TalkBack un valor cuando su palabra sola no basta (un número suelto).
 * @param style la letra propia de un valor, cuando es eso lo que se elige; su tamaño no cuenta.
 * @param selectFeedback si elegir vibra. Apagado cuando elegir ya da su propia vibración de muestra.
 */
@Composable
fun WordChoices(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectFeedback: Boolean = true,
    spoken: @Composable (Int) -> String? = { null },
    style: @Composable (Int) -> TextStyle? = { null }
) {
    val view = LocalView.current
    val motion = if (LocalAnimationsOn.current) AlisioMotion.follow<Float>() else snap()
    val shown by animateFloatAsState(
        if (enabled) 1f else AlisioTokens.DISABLED_ALPHA,
        AlisioMotion.standard(),
        label = "words-enabled"
    )
    val scroll = rememberScrollState()
    var rail by remember { mutableStateOf<WordRail?>(null) }
    val lineY = remember { mutableFloatStateOf(0f) }
    val thread = AlisioTokens.Line.color.copy(alpha = REST_THREAD_ALPHA)
    val accent = AlisioTokens.Accent
    BoxWithConstraints(modifier.fillMaxWidth().bleed(AlisioTokens.Outset).graphicsLayer { alpha = shown }) {
        KeepInView(scroll, { rail }, selected, constraints.maxWidth)
        val viewport = maxWidth
        val grown = labels.indices.map { index -> grownState(index == selected, motion) }
        Layout(
            content = {
                labels.forEachIndexed { index, label ->
                    key(index) {
                        val said = spoken(index)
                        Word(
                            label = label,
                            grown = grown[index],
                            style = style(index),
                            modifier =
                                Modifier.selectable(
                                    selected = index == selected,
                                    enabled = enabled,
                                    role = Role.RadioButton
                                ) {
                                    if (index != selected && selectFeedback) AlisioHaptics.select(view)
                                    onSelect(index)
                                }.then(
                                    if (said == null) Modifier else Modifier.semantics { contentDescription = said }
                                )
                        )
                    }
                }
            },
            modifier =
                Modifier
                    .horizontalScroll(scroll)
                    .widthIn(min = viewport)
                    .drawBehind {
                        val placed = rail ?: return@drawBehind
                        val y = lineY.floatValue
                        val dip = Dip.toPx() * placed.depth
                        val slope = DipSlope.toPx()
                        val inset = WordInset.toPx() - UnderlineOverhang.toPx()
                        val left = placed.left + inset
                        val right = placed.right - inset
                        val path =
                            Path().apply {
                                moveTo(0f, y)
                                lineTo(left - slope, y)
                                cubicTo(left - slope / 2, y, left - slope / 2, y + dip, left, y + dip)
                                lineTo(right, y + dip)
                                cubicTo(right + slope / 2, y + dip, right + slope / 2, y, right + slope, y)
                                lineTo(size.width, y)
                            }
                        drawPath(path, thread, style = Stroke(RestThread.toPx()))
                        if (placed.depth > 0f && right > left) {
                            drawLine(
                                accent.copy(alpha = accent.alpha * placed.depth.coerceIn(0f, 1f)),
                                Offset(left, y + dip),
                                Offset(right, y + dip),
                                strokeWidth = ChosenThread.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    .selectableGroup()
        ) { measurables, constraints ->
            val words = measurables.map { it.measure(Constraints()) }
            val placed =
                wordRail(
                    widths = words.map { it.width.toFloat() },
                    chosen = grown.map { it.value },
                    available = constraints.minWidth.toFloat(),
                    margin = (AlisioTokens.Edge - WordInset).toPx()
                )
            val height = words.maxOfOrNull { it.height } ?: 0
            layout(placed.width.roundToInt(), height) {
                rail = placed
                lineY.floatValue = height - (Dip + ThreadToEnd).toPx()
                words.forEachIndexed { index, word -> word.placeRelative(placed.starts[index].roundToInt(), 0) }
            }
        }
    }
}

/** [WordChoices] sobre los propios valores: [selected] fuera de [options] deja el hilo recto. */
@Composable
fun <T> WordChoices(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectFeedback: Boolean = true,
    spoken: @Composable (T) -> String? = { null },
    style: @Composable (T) -> TextStyle? = { null },
    label: @Composable (T) -> String
) {
    WordChoices(
        labels = options.map { label(it) },
        selected = options.indexOf(selected),
        onSelect = { onSelect(options[it]) },
        modifier = modifier,
        enabled = enabled,
        selectFeedback = selectFeedback,
        spoken = { spoken(options[it]) },
        style = { style(options[it]) }
    )
}

@Composable
private fun grownState(chosen: Boolean, motion: AnimationSpec<Float>): State<Float> =
    animateFloatAsState(if (chosen) 1f else 0f, motion, label = "word")

/** Una palabra, colocada por su línea de base: el tamaño va en la capa y su ancho, en la medida. */
@Composable
private fun Word(label: String, grown: State<Float>, style: TextStyle?, modifier: Modifier) {
    val base = MaterialTheme.typography.titleMedium
    val letter =
        (style ?: base).copy(
            fontSize = ChosenSize,
            lineHeight = ChosenSize * 1.2f,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Medium
        )
    Box(modifier) {
        BasicText(
            text = label,
            style = letter,
            maxLines = 1,
            softWrap = false,
            color = { lerpColor(AlisioTokens.TextSecondary, AlisioTokens.Text, grown.value.coerceIn(0f, 1f)) },
            modifier =
                Modifier.layout { measurable, constraints ->
                    val word = measurable.measure(constraints)
                    val scale = lerp(REST_SCALE, 1f, grown.value)
                    val inset = WordInset.toPx()
                    val below = (BaseToThread + Dip + ThreadToEnd).toPx()
                    val height = maxOf(AlisioTokens.MinTouch.toPx(), word[FirstBaseline] + below)
                    val baseline = height - below
                    layout((word.width * scale + inset * 2).roundToInt(), height.roundToInt()) {
                        word.placeWithLayer(0, 0) {
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = scale
                            scaleY = scale
                            translationX = inset
                            translationY = baseline + ChosenDrop.toPx() * grown.value - word[FirstBaseline] * scale
                        }
                    }
                }
        )
    }
}

/** Lleva la palabra elegida a la vista: de golpe al entrar, acompañando al hundimiento al cambiar. */
@Composable
private fun KeepInView(scroll: ScrollState, rail: () -> WordRail?, selected: Int, viewport: Int) {
    var entered by remember { mutableStateOf(false) }
    // Derivado: el hilo se recoloca en cada fotograma y aquí solo importa si ya hay medida.
    val measured by remember { derivedStateOf { rail() != null } }
    LaunchedEffect(selected, measured, viewport) {
        val placed = rail() ?: return@LaunchedEffect
        val start = placed.starts.getOrNull(selected) ?: return@LaunchedEffect
        val end = placed.starts.getOrNull(selected + 1) ?: placed.width
        val target = ((start + end - viewport) / 2).roundToInt().coerceIn(0, scroll.maxValue)
        if (entered) scroll.animateScrollTo(target, AlisioMotion.line()) else scroll.scrollTo(target)
        entered = true
    }
}

/** Se sale [by] por cada lado del relleno de la página: el hilo llega de borde a borde de la pantalla. */
private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    if (!constraints.hasBoundedWidth) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    val placeable =
        measurable.measure(
            constraints.copy(
                minWidth = constraints.maxWidth + extra * 2,
                maxWidth = constraints.maxWidth + extra * 2
            )
        )
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}
