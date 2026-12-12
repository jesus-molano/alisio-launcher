package dev.jesusmolano.alisio.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.theme.HapticLevel
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

// La hoja de muestra: casi todo el ancho de la tesela y bastante alto para que se note la subida.
private const val SAMPLE_SHEET_WIDTH = 0.8f
private val SampleSheetHeight = 40.dp
private val SampleHandleWidth = 20.dp
private val SampleHandleHeight = 3.dp
private val SampleHandleTop = 6.dp

// Las barras de la muestra de Vibración: una por nivel, de menos a más alta.
private val HapticBarWidth = 6.dp
private val HapticBarGap = 4.dp
private val HapticBarHeights = listOf(10.dp, 18.dp, 26.dp)
private val HapticBarShape = RoundedCornerShape(3.dp)

/**
 * Cómo se mueve Alisio: Sereno o Expresivo. Cada tesela hace entrar una hoja de muestra con su
 * movimiento. Tocar cualquiera la hace entrar en las dos a la vez, una sola vez y sin bucle, para
 * compararlas. Con las animaciones del sistema quitadas la hoja ya está en su sitio.
 */
@Composable
internal fun MotionChoices(current: MotionStyle, onChoose: (MotionStyle) -> Unit) {
    var plays by remember { mutableIntStateOf(0) }
    Note(stringResource(R.string.settings_motion_hint))
    ChoiceRow(MotionStyle.entries.size) { tile ->
        MotionStyle.entries.forEach { style ->
            PreviewChoice(
                label = stringResource(style.label()),
                selected = current == style,
                onClick = {
                    plays++
                    onChoose(style)
                },
                modifier = tile
            ) { MotionSample(style, plays) }
        }
    }
}

/** Una hoja que entra desde abajo con el movimiento de [style] cada vez que cambia [plays]. */
@Composable
private fun BoxScope.MotionSample(style: MotionStyle, plays: Int) {
    val animate = LocalAnimationsOn.current
    val appear = remember { Animatable(1f) }
    LaunchedEffect(plays) {
        // Al abrir la página la hoja ya está: solo se mueve cuando el dueño lo pide.
        if (plays == 0 || !animate) return@LaunchedEffect
        appear.snapTo(0f)
        appear.animateTo(1f, AlisioMotion.screen(style))
    }
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth(SAMPLE_SHEET_WIDTH)
            .height(SampleSheetHeight)
            .graphicsLayer {
                // El muelle rebasa 1 un poco: la hoja sube de más y vuelve; la alfa no pasa de opaca.
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * style.enterRiseDp.dp.toPx()
            }
            .background(AlisioTokens.Surface, AlisioTokens.SheetShape)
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

/**
 * Cuánto vibra Alisio. Cada tesela vibra al tocarla con su nivel, aunque ya sea la elegida: es su
 * propia vista previa. Las barras dibujan cuánto, de ninguna a tres.
 */
@Composable
internal fun HapticChoices(current: HapticLevel, onChoose: (HapticLevel) -> Unit) {
    val view = LocalView.current
    Note(stringResource(R.string.settings_haptics_hint))
    ChoiceRow(HapticLevel.entries.size) { tile ->
        HapticLevel.entries.forEach { level ->
            PreviewChoice(
                label = stringResource(level.label()),
                selected = current == level,
                onClick = {
                    // El nivel nuevo aún no ha llegado a AlisioHaptics.level: la muestra lo lleva aparte.
                    AlisioHaptics.select(view, level)
                    onChoose(level)
                },
                modifier = tile,
                selectFeedback = false
            ) {
                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(HapticBarGap),
                    verticalAlignment = Alignment.Bottom
                ) {
                    HapticBarHeights.forEachIndexed { index, height ->
                        Box(
                            Modifier
                                .width(HapticBarWidth)
                                .height(height)
                                .background(
                                    if (index < level.ordinal) AlisioTokens.Text else AlisioTokens.Handle,
                                    HapticBarShape
                                )
                        )
                    }
                }
            }
        }
    }
}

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
