package dev.jesusmolano.alisio.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.theme.HapticKind
import dev.jesusmolano.alisio.core.theme.HapticLevel
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// La hoja de muestra: casi todo el ancho de la tesela, baja para que quepa con su subida y la curva.
private const val SAMPLE_SHEET_WIDTH = 0.8f
private val SampleSheetHeight = 28.dp
private val SampleHandleWidth = 20.dp
private val SampleHandleHeight = 3.dp
private val SampleHandleTop = 6.dp

// La tesela: arriba la curva de la entrada; abajo la hoja con sitio para la subida de Expresivo.
private val MotionPreviewHeight = 124.dp
private val CurveHeight = 36.dp
private val CurveStroke = 2.dp
private val GhostStroke = 1.dp

// La curva enseña este tramo de tiempo: el tween de Sereno (320 ms) y el muelle de Expresivo caben.
private const val CURVE_WINDOW_NANOS = 600_000_000L
private const val CURVE_SAMPLES = 48

// Margen sobre el destino para que el rebote de Expresivo no se salga de la curva.
private const val CURVE_HEADROOM = 1.2f

// La muestra va a cámara lenta: el tramo de la curva (600 ms) dura 2,4 s.
private const val SLOW_MOTION_MILLIS = 2_400
private val CurveDot = 4.dp

// Entre la curva y el escenario de la hoja. La muestra dobla la subida real; el escenario cabe la
// mayor (Expresivo, `MotionStyle.enterRiseDp` 24 dp × 2): las dos teselas tienen el mismo alto.
private const val DEMO_RISE_FACTOR = 2
private val StageGap = 4.dp
private val MaxRise = 48.dp
private val BounceRoom = 4.dp

// Lo que separa una vibración de la siguiente en la muestra de Vibración: se notan por separado.
private const val HAPTIC_DEMO_GAP_MILLIS = 180L
private val HapticIconSize = 16.dp
private val HapticIconGap = 8.dp
private const val HAPTIC_OFF_ALPHA = 0.25f

/**
 * Cómo se mueve Alisio: Sereno o Expresivo. Cada tesela dibuja la curva de la entrada (posición en el
 * tiempo) y una hoja de muestra en su sitio. Tocar una tesela la elige y repite solo su entrada, a
 * cámara lenta, con un punto que recorre la curva a la vez que sube la hoja: a velocidad real
 * (unos 300 ms) las dos se confunden. Con las animaciones del sistema quitadas no se mueve nada.
 */
@Composable
internal fun MotionChoices(current: MotionStyle, onChoose: (MotionStyle) -> Unit) {
    val plays = remember { mutableStateMapOf<MotionStyle, Int>() }
    Note(stringResource(R.string.settings_motion_hint))
    ChoiceRow(MotionStyle.entries.size) { tile ->
        MotionStyle.entries.forEach { style ->
            PreviewChoice(
                label = stringResource(style.label()),
                selected = current == style,
                onClick = {
                    plays[style] = (plays[style] ?: 0) + 1
                    onChoose(style)
                },
                modifier = tile,
                previewHeight = MotionPreviewHeight
            ) { MotionSample(style, plays[style] ?: 0) }
        }
    }
}

/**
 * La posición de la entrada de [style] (0 abajo, 1 en su sitio) en cada fracción de [fractions] del
 * tramo de la curva. Sale del mismo `AlisioMotion.move` que sube las pantallas: la curva es la de
 * verdad, con el rebote del muelle en Expresivo.
 */
private fun entryProgress(style: MotionStyle, fractions: List<Float>): List<Float> {
    val animation = TargetBasedAnimation(AlisioMotion.move<Float>(style), Float.VectorConverter, 0f, 1f)
    return fractions.map { animation.getValueFromNanos((it * CURVE_WINDOW_NANOS).toLong()) }
}

/**
 * La muestra de [style]: la curva de la entrada en acento y, debajo, la hoja. Cada vez que [plays]
 * sube, la entrada se repite a cámara lenta; con 0 (al abrir la página) la hoja ya está en su sitio.
 */
@Composable
private fun BoxScope.MotionSample(style: MotionStyle, plays: Int) {
    val animate = LocalAnimationsOn.current
    // El tiempo de la muestra (0 a 1 del tramo de la curva), lineal: la forma la pone la curva real.
    val time = remember { Animatable(1f) }
    LaunchedEffect(plays) {
        if (plays == 0 || !animate) {
            time.snapTo(1f)
            return@LaunchedEffect
        }
        time.snapTo(0f)
        time.animateTo(1f, tween(SLOW_MOTION_MILLIS, easing = LinearEasing))
    }
    val entry = remember(style) { TargetBasedAnimation(AlisioMotion.move<Float>(style), Float.VectorConverter, 0f, 1f) }
    val curve = remember(style) { entryProgress(style, List(CURVE_SAMPLES + 1) { it / CURVE_SAMPLES.toFloat() }) }
    val accent = AlisioTokens.Accent
    val baseline = AlisioTokens.Handle
    // La subida de verdad, al doble: a escala de tesela 12 o 24 dp apenas se distinguen.
    val rise = style.enterRiseDp.dp * DEMO_RISE_FACTOR
    val appear = { entry.getValueFromNanos((time.value * CURVE_WINDOW_NANOS).toLong()) }
    Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
        MotionCurve(curve, accent, baseline, time = { time.value }, position = appear)
        Spacer(Modifier.height(StageGap))
        // La hoja descansa arriba del escenario y empieza [rise] más abajo, dentro de él: se ve toda la
        // subida. Arriba queda [BounceRoom] para el rebote; el recorte evita que pise el nombre.
        Box(
            Modifier
                .fillMaxWidth()
                .height(BounceRoom + SampleSheetHeight + MaxRise)
                .clipToBounds()
        ) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = BounceRoom)
                    .fillMaxWidth(SAMPLE_SHEET_WIDTH)
                    .height(SampleSheetHeight)
                    .graphicsLayer {
                        // El muelle rebasa 1 un poco: la hoja sube de más y vuelve; la alfa no pasa de opaca.
                        val value = appear()
                        alpha = value.coerceIn(0f, 1f)
                        translationY = (1f - value) * rise.toPx()
                        val scale = style.enterScale + (1f - style.enterScale) * value
                        scaleX = scale
                        scaleY = scale
                    }
                    .background(AlisioTokens.Surface, AlisioTokens.SheetShape)
                    .border(GhostStroke, AlisioTokens.Handle, AlisioTokens.SheetShape)
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = SampleHandleTop)
                        .width(SampleHandleWidth)
                        .height(SampleHandleHeight)
                        .background(AlisioTokens.Handle, AlisioTokens.PillShape)
                )
            }
        }
    }
}

/** La curva de la entrada (posición en el tiempo), con la raya del destino: lo que pasa por encima es el rebote. */
@Composable
private fun MotionCurve(curve: List<Float>, accent: Color, baseline: Color, time: () -> Float, position: () -> Float) {
    Canvas(Modifier.fillMaxWidth().height(CurveHeight)) {
        val top = size.height * (1f - 1f / CURVE_HEADROOM)
        fun y(value: Float) = size.height - value * (size.height - top)
        // La raya del destino: lo que pasa por encima es el rebote.
        drawLine(baseline, Offset(0f, top), Offset(size.width, top), GhostStroke.toPx())
        val path =
            Path().apply {
                curve.forEachIndexed { index, value ->
                    val x = size.width * index / CURVE_SAMPLES
                    if (index == 0) moveTo(x, y(value)) else lineTo(x, y(value))
                }
            }
        drawPath(path, accent, style = Stroke(width = CurveStroke.toPx()))
        // El punto marca dónde va la hoja de abajo: une la curva con lo que se mueve. Quieto, al final.
        val now = time()
        if (now < 1f) drawCircle(accent, CurveDot.toPx(), Offset(size.width * now, y(position())))
    }
}

/**
 * Cuánto vibra Alisio. Cada tesela, al tocarla y aunque ya sea la elegida, hace su demostración:
 * elegir, un umbral y un límite, separados, con el filtro de ese nivel (Suave solo da el primero,
 * Apagada ninguno). Los tres iconos dicen cuáles suenan con ese nivel.
 */
@Composable
internal fun HapticChoices(current: HapticLevel, onChoose: (HapticLevel) -> Unit) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    Note(stringResource(R.string.settings_haptics_hint))
    ChoiceRow(HapticLevel.entries.size) { tile ->
        HapticLevel.entries.forEach { level ->
            PreviewChoice(
                label = stringResource(level.label()),
                selected = current == level,
                onClick = {
                    // El nivel nuevo aún no ha llegado a AlisioHaptics.level: la muestra lo lleva aparte.
                    scope.launch {
                        AlisioHaptics.select(view, level)
                        delay(HAPTIC_DEMO_GAP_MILLIS)
                        AlisioHaptics.threshold(view, armed = true, with = level)
                        delay(HAPTIC_DEMO_GAP_MILLIS)
                        AlisioHaptics.limit(view, with = level)
                    }
                    onChoose(level)
                },
                modifier = tile,
                selectFeedback = false
            ) {
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(HapticIconGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HAPTIC_DEMO.forEach { (kind, icon) ->
                        Icon(
                            painter = painterResource(icon),
                            contentDescription = null,
                            tint =
                                if (level.allows(kind)) {
                                    AlisioTokens.Text
                                } else {
                                    AlisioTokens.Text.copy(alpha = HAPTIC_OFF_ALPHA)
                                },
                            modifier = Modifier.size(HapticIconSize)
                        )
                    }
                }
            }
        }
    }
}

// La demostración de Vibración, en su orden: elegir, cruzar un umbral y chocar con un límite.
private val HAPTIC_DEMO =
    listOf(
        HapticKind.SELECT to R.drawable.ic_check,
        HapticKind.THRESHOLD to R.drawable.ic_swipe_up,
        HapticKind.LIMIT to R.drawable.ic_close
    )

private fun MotionStyle.label(): Int = when (this) {
    MotionStyle.SERENE -> R.string.settings_motion_serene
    MotionStyle.EXPRESSIVE -> R.string.settings_motion_expressive
}

private fun HapticLevel.label(): Int = when (this) {
    HapticLevel.OFF -> R.string.settings_haptics_off
    HapticLevel.SOFT -> R.string.settings_haptics_soft
    HapticLevel.NORMAL -> R.string.settings_haptics_normal
    HapticLevel.STRONG -> R.string.settings_haptics_strong
}
