package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn

/**
 * El pulsado de un icono de app sobre el fondo (docs/DISENO.md §2.6): encoge a
 * `MotionStyle.pressedScale` (0,94 en Sereno) en lugar de pintar una caja. Baja con `Fast` y vuelve con
 * [AlisioMotion.release]; en Expresivo encoge algo más y vuelve con un rebote corto.
 * Con las animaciones del sistema quitadas cambia de golpe: la respuesta se ve, pero sin movimiento.
 */
@Composable
fun Modifier.pressScale(pressed: Boolean): Modifier {
    val animate = LocalAnimationsOn.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) AlisioMotion.style.pressedScale else 1f,
        animationSpec =
            when {
                !animate -> snap()
                pressed -> AlisioMotion.fast()
                else -> AlisioMotion.release()
            },
        label = "pressScale"
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * [pressScale] con el pulsado del toque que lleva [interactions]. Un arrastre que consume el gesto
 * (el del dock, el de Zonas) cancela el pulsado del clic, así que el icono vuelve a su tamaño en
 * cuanto se despega.
 */
@Composable
fun Modifier.pressScale(interactions: InteractionSource): Modifier {
    val pressed by interactions.collectIsPressedAsState()
    return pressScale(pressed)
}
