package dev.jesusmolano.alisio.feature.search

import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.ui.components.followProgress
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal val CloseDrag = 64.dp

// Lo que hay que desplazar los resultados para que el teclado se esconda: un roce no lo quita.
internal val HideKeyboardDrag = 32.dp

/**
 * Cerrar la barra deslizando hacia abajo, con el mismo movimiento que el gesto atrás (DISENO
 * §2.7): la barra baja y pierde alfa con lo arrastrado, vibra al cruzar [threshold] y al deshacerlo,
 * y al soltar se cierra si lo ha cruzado; si no, vuelve a su sitio con Follow.
 */
@Stable
internal class PullToClose(
    private val threshold: Float,
    private val view: View,
    private val scope: CoroutineScope,
    private val onClose: () -> Unit
) {
    private var pulled = 0f
    private var shown by mutableFloatStateOf(0f)
    private var settling: Job? = null

    /** Lo arrastrado sobre el umbral, de 0 a 1, para [followProgress]. */
    val progress: Float get() = shown

    /** Suma [delta] (hacia abajo, positivo) sin bajar de cero; devuelve lo que ha usado. */
    fun pull(delta: Float): Float {
        // Un arrastre nuevo mientras la barra vuelve a su sitio sigue desde donde se ve, sin salto.
        settling?.takeIf { it.isActive }?.let { job ->
            job.cancel()
            pulled = shown * threshold
        }
        settling = null
        // Sin nada arrastrado, subir es desplazar la lista: no hay nada que deshacer.
        if (pulled == 0f && delta <= 0f) return 0f
        val before = pulled
        pulled = (pulled + delta).coerceAtLeast(0f)
        val armed = pulled >= threshold
        if (armed != before >= threshold) AlisioHaptics.threshold(view, armed)
        shown = (pulled / threshold).coerceAtMost(1f)
        return pulled - before
    }

    /** El dedo se levanta: cierra si ha cruzado el umbral. Al cerrar conserva la posición mientras se desvanece. */
    fun release() {
        val was = pulled
        pulled = 0f
        // Un fling de la lista sin arrastre previo también llega aquí: entonces no hay nada que mover.
        if (was >= threshold) {
            onClose()
        } else if (was > 0f) {
            settle()
        }
    }

    /** El gesto se ha cancelado: vuelve a su sitio sin cerrar. */
    fun cancel() {
        val was = pulled
        pulled = 0f
        if (was > 0f) settle()
    }

    private fun settle() {
        settling =
            scope.launch { animate(shown, 0f, animationSpec = AlisioMotion.follow()) { value, _ -> shown = value } }
    }
}

/**
 * Ni toques ni TalkBack para lo que está y no se ve: consume cada dedo en la pasada Initial, antes que
 * las filas, y quita su semántica.
 */
internal fun Modifier.blockInput(): Modifier = clearAndSetSemantics {}
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

// Lo justo para que el fondo de pantalla quede en manchas de color tras el velo, sin formas que distraigan.
private val WallpaperBlurRadius = 40.dp

/**
 * Con el velo, desenfoca el fondo de pantalla que hay detrás de la ventana mientras la barra está
 * abierta, y lo quita al cerrarla. No pide permisos; si el sistema tiene apagado el desenfoque entre
 * ventanas (ahorro de batería, `isCrossWindowBlurEnabled`), no hace nada y queda solo el velo.
 */
@Composable
internal fun WallpaperBlur(on: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val radius = with(LocalDensity.current) { WallpaperBlurRadius.roundToPx() }
    DisposableEffect(window, on, radius) {
        val enabled = window.windowManager.isCrossWindowBlurEnabled
        if (on && enabled) window.setBackgroundBlurRadius(radius)
        onDispose { if (on && enabled) window.setBackgroundBlurRadius(0) }
    }
}
