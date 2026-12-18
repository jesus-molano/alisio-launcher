package dev.jesusmolano.alisio.feature.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private const val TOP_WASH_ALPHA = 0.12f
private const val TOP_WASH_END = 0.38f

/**
 * Fondo sereno de la bienvenida en «Alisio Instrumento»: superficie base mate con un baño cenital
 * discreto del acento elegido, sin manchas ni animaciones en bucle.
 */
@Composable
internal fun WelcomeBackground(accent: Color, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val background = AlisioTokens.Background
    Box(
        modifier.drawBehind {
            drawRect(background)
            drawRect(
                Brush.verticalGradient(
                    0f to accent.copy(alpha = TOP_WASH_ALPHA),
                    TOP_WASH_END to Color.Transparent
                )
            )
        }
    ) {
        content()
    }
}
