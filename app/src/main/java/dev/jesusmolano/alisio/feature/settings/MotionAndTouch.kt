package dev.jesusmolano.alisio.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.theme.HapticLevel
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Lo que separa una vibración de la siguiente en la muestra de Vibración: se notan por separado.
private const val HAPTIC_DEMO_GAP_MILLIS = 180L

/**
 * Cómo se mueve Alisio: Sereno o Expresivo. La muestra es el propio control: al elegir, el hilo viaja
 * hasta la palabra con el movimiento recién puesto, y con él toda la app.
 */
@Composable
internal fun MotionChoices(current: MotionStyle, onChoose: (MotionStyle) -> Unit) {
    WordChoices(MotionStyle.entries, current, onChoose) { stringResource(it.label()) }
}

/**
 * Cuánto vibra Alisio. Cada nivel, al tocarlo y aunque ya sea el elegido, hace su demostración:
 * elegir, un umbral y un límite, separados, con el filtro de ese nivel (Suave solo da el primero,
 * Apagada ninguno).
 */
@Composable
internal fun HapticChoices(current: HapticLevel, onChoose: (HapticLevel) -> Unit) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    Note(stringResource(R.string.settings_haptics_hint))
    WordChoices(
        options = HapticLevel.entries,
        selected = current,
        onSelect = { level ->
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
        selectFeedback = false
    ) { stringResource(it.label()) }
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
