package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

private val TileRing = 2.dp
private val TilePreviewHeight = 48.dp

/**
 * La marca de «elegido» de una tesela: un anillo de acento que no cambia su relleno. Vale también
 * para lo que está bajo el dedo (la celda de Trazo, la isla donde se va a soltar una app). Es el
 * único trazo de contorno de la app, junto con el aro del punto de no leído. Es `@Composable` porque
 * el acento sale de la composición (`LocalAccent`).
 */
@Composable
fun Modifier.selectedTile(selected: Boolean, shape: Shape = AlisioTokens.CardShape): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "selected-tile-ring"
    )
    val accent = AlisioTokens.Accent
    return drawWithContent {
        drawContent()
        if (alpha <= 0f) return@drawWithContent
        val ring = TileRing.toPx()
        val inset = ring / 2f
        val outline = shape.createOutline(
            Size((size.width - ring).coerceAtLeast(0f), (size.height - ring).coerceAtLeast(0f)),
            layoutDirection,
            this
        )
        translate(left = inset, top = inset) {
            drawOutline(outline, accent.copy(alpha = alpha), style = Stroke(ring))
        }
    }
}

/**
 * El anillo de [selectedTile] para una placa que se pinta por tramos apilados (la isla Resto de
 * Zonas, cuyas filas son elementos de una lista perezosa): cada tramo dibuja solo su parte del
 * contorno, y juntos forman un único anillo.
 *
 * @param top el tramo es el primero: lleva el borde superior y sus esquinas.
 * @param bottom el tramo es el último: lleva el borde inferior y sus esquinas.
 */
@Composable
fun Modifier.selectedTileSegment(
    selected: Boolean,
    top: Boolean,
    bottom: Boolean,
    shape: CornerBasedShape = AlisioTokens.CardShape
): Modifier {
    val alpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "selected-tile-segment"
    )
    val accent = AlisioTokens.Accent
    return drawWithContent {
        drawContent()
        if (alpha <= 0f) return@drawWithContent
        val ring = TileRing.toPx()
        val radius = shape.topStart.toPx(size, this)
        // El contorno se dibuja entero, más alto que el tramo por el lado que continúa, y se
        // recorta al tramo: lo que sobresale son las esquinas y el borde que tocan a otro tramo.
        val overflow = radius + ring
        val start = if (top) 0f else -overflow
        val end = if (bottom) size.height else size.height + overflow
        clipRect {
            drawRoundRect(
                color = accent.copy(alpha = alpha),
                topLeft = Offset(ring / 2, start + ring / 2),
                size = Size(size.width - ring, end - start - ring),
                cornerRadius = CornerRadius(radius - ring / 2),
                style = Stroke(ring)
            )
        }
    }
}

/**
 * Una opción que se elige mirando (docs/DISENO.md §4.5): una tesela con el resultado dibujado con
 * las piezas reales y su nombre debajo, sin descripción. Varias juntas van en una fila de pesos
 * iguales o, si son más de tres, en una fila que se desplaza.
 *
 * @param previewHeight alto mínimo del área del dibujo.
 * @param enabled sin su requisito cumplido la tesela se atenúa y no responde.
 * @param backdrop lo que pinta el fondo de la tesela en lugar del relleno de siempre, cuando el
 *   resultado que se enseña es un fondo (el velo del fondo de pantalla).
 * @param onLongClick con valor, mantener pulsada la tesela hace algo más que elegirla (cambiar el
 *   nombre de un estilo propio); [onLongClickLabel] es lo que TalkBack ofrece como acción.
 * @param selectFeedback si elegirla vibra con `AlisioHaptics.select`. Apagado cuando la tesela da
 *   su propia vibración de muestra (las de Vibración), para que no suenen dos.
 * @param caption el valor real bajo el nombre («17 %», «52 dp»): lo que el dibujo no deja medir.
 * @param previewAlignment dónde se coloca el dibujo en su área. Con `BottomCenter` las muestras de
 *   una fila comparten la línea de base y se comparan sus altos (densidad, tamaño, placas).
 * @param preview el resultado de elegir esta opción, a escala.
 */
@Composable
fun PreviewChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewHeight: Dp = TilePreviewHeight,
    enabled: Boolean = true,
    backdrop: Modifier? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    selectFeedback: Boolean = true,
    caption: String? = null,
    reserveCaption: Boolean = false,
    previewAlignment: Alignment = Alignment.Center,
    preview: @Composable BoxScope.() -> Unit
) {
    val shape = AlisioTokens.CardShape
    val view = LocalView.current
    val choose = {
        if (!selected && selectFeedback) AlisioHaptics.select(view)
        onClick()
    }
    val tileSurface =
        when {
            backdrop != null -> backdrop.selectedTile(selected && enabled, shape)

            selected && enabled ->
                Modifier
                    .background(AlisioTokens.Fill, shape)
                    .selectedTile(true, shape)

            else -> Modifier.background(AlisioTokens.Fill, shape)
        }
    val labelColor by animateColorAsState(
        targetValue = if (selected || backdrop != null) AlisioTokens.Text else AlisioTokens.TextSecondary,
        animationSpec = if (LocalAnimationsOn.current) AlisioMotion.fast() else snap(),
        label = "preview-choice-label"
    )
    Column(
        modifier
            .alpha(if (enabled) 1f else AlisioTokens.DISABLED_ALPHA)
            .clip(shape)
            .then(tileSurface)
            .then(
                if (onLongClick == null) {
                    Modifier.selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = choose
                    )
                } else {
                    // `selectable` no admite mantener: el estado elegido se dice a mano a TalkBack.
                    Modifier
                        .semantics { this.selected = selected }
                        .combinedClickable(
                            enabled = enabled,
                            role = Role.RadioButton,
                            onLongClickLabel = onLongClickLabel,
                            onLongClick = onLongClick,
                            onClick = choose
                        )
                }
            )
            .padding(horizontal = AlisioTokens.ControlPadding, vertical = AlisioTokens.Outset),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            // El dibujo es una muestra sin atenuar para comparar superficies y opacidad fielmente.
            Modifier
                .fillMaxWidth()
                .heightIn(min = previewHeight)
                .clearAndSetSemantics {},
            contentAlignment = previewAlignment,
            content = preview
        )
        Spacer(Modifier.height(AlisioTokens.ControlPadding))
        Text(
            text = label,
            // Peso fijo: alternar entre Normal y SemiBold podía partir el nombre en dos líneas.
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            // Sobre un fondo propio el nombre va siempre en claro: el gris no se leería.
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (caption != null || reserveCaption) {
            Text(
                text = caption.orEmpty(),
                style = MaterialTheme.typography.labelSmall,
                // Sobre un fondo propio, en claro como el nombre.
                color = if (backdrop != null) AlisioTokens.Text else AlisioTokens.TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private const val REFERENCE_ALPHA = 0.4f
private val ReferenceStroke = 1.dp
private val ReferenceDash = 3.dp

/**
 * El contorno discontinuo del tamaño Normal, centrado detrás de una muestra de tamaño (Iconos, Zonas,
 * Densidad): sin una medida fija al lado, un icono algo mayor o menor no se distingue. No ocupa sitio
 * en el diseño: se dibuja detrás del contenido y puede salirse de él.
 *
 * @param size el lado del tamaño Normal, a la escala de la muestra.
 */
@Composable
fun Modifier.referenceOutline(size: Dp, shape: Shape = AlisioTokens.CardShape): Modifier {
    val color = AlisioTokens.TextSecondary.copy(alpha = REFERENCE_ALPHA)
    return drawBehind {
        val side = size.toPx()
        val stroke = ReferenceStroke.toPx()
        val dash = ReferenceDash.toPx()
        val outline = shape.createOutline(Size(side, side), layoutDirection, this)
        translate(left = (this.size.width - side) / 2, top = (this.size.height - side) / 2) {
            drawOutline(
                outline = outline,
                color = color,
                style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
            )
        }
    }
}

// Con más opciones que estas, las teselas dejan de repartirse el ancho y miden ChoiceTileWidth.
private const val EVEN_CHOICES = 3
private val ChoiceTileWidth = 104.dp
private val ChoiceGap = 8.dp

/**
 * Una fila de [PreviewChoice] alineada con las filas de la página o de la hoja (docs/DISENO.md
 * §4.5): con hasta tres opciones se reparten el ancho a partes iguales; con más, miden
 * [ChoiceTileWidth] y la fila se desplaza, para que ninguna quede tan estrecha que su muestra no se lea.
 *
 * @param count cuántas teselas lleva la fila.
 * @param shown con desplazamiento, la tesela que se ve al entrar (la elegida).
 * @param content recibe el modificador de ancho que debe llevar cada tesela.
 */
@Composable
fun ChoiceRow(
    count: Int,
    modifier: Modifier = Modifier,
    shown: Int = 0,
    content: @Composable RowScope.(tile: Modifier) -> Unit
) {
    val scrolls = count > EVEN_CHOICES
    // Con desplazamiento, la fila abre con la tesela [shown] (la elegida) a la vista, aunque quede
    // lejos del principio: si no, lo elegido no se ve al entrar.
    val start = with(LocalDensity.current) { ((ChoiceTileWidth + ChoiceGap) * shown).roundToPx() }
    Row(
        modifier
            .fillMaxWidth()
            .then(if (scrolls) Modifier.horizontalScroll(rememberScrollState(start)) else Modifier)
            .padding(horizontal = AlisioTokens.Outset),
        horizontalArrangement = Arrangement.spacedBy(ChoiceGap)
    ) { content(if (scrolls) Modifier.width(ChoiceTileWidth) else Modifier.weight(1f)) }
}
