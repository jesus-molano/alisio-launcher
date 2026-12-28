package dev.jesusmolano.alisio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// Lo que tarda en irse la barra si no se toca.
private const val UNDO_MILLIS = 6_000L

// Un aviso sin acción solo hay que leerlo: dura menos que uno que se puede deshacer.
private const val INFORM_MILLIS = 4_000L
private val UndoBarHeight = 56.dp

/**
 * El único patrón para lo que borra configuración (docs/DISENO.md §4.8): se hace al primer toque y
 * durante unos segundos se puede deshacer. No hay confirmaciones de dos toques.
 */
@Stable
class UndoState internal constructor(
    private val scope: CoroutineScope,
    private val actionLabel: String,
    private val accessibility: AccessibilityManager?
) {
    internal val host = SnackbarHostState()
    private var showing: Job? = null
    private var replaced: (() -> Unit)? = null

    /**
     * Enseña la barra con [message] y la acción «Deshacer». Una barra nueva sustituye a la que
     * hubiera: lo anterior ya no se puede deshacer.
     *
     * @param onUndo devuelve las cosas a como estaban; quien llama guarda lo que haga falta para ello.
     */
    fun show(message: String, onUndo: () -> Unit) = show(message, actionLabel, onUndo)

    /**
     * La barra de «Deshacer» con un plazo propio de [millis] antes de ajustarlo a la accesibilidad
     * ([timeoutFor]). Para lo que se hace al vencer el plazo, como enviar una respuesta: quien llama
     * espera lo mismo que dura la barra.
     */
    fun show(message: String, millis: Long, onUndo: () -> Unit) = show(message, actionLabel, onUndo, millis)

    /**
     * Igual, y [onReplaced] corre si otra barra la sustituye o se retira antes de que venza el plazo:
     * desde entonces ya no se puede deshacer, así que lo que esperaba debe ejecutarse ya.
     */
    fun show(message: String, millis: Long, onUndo: () -> Unit, onReplaced: () -> Unit) =
        show(message, actionLabel, onUndo, millis, onReplaced)

    /**
     * Lo que dura de verdad una barra de [millis]: con lector de pantalla o con controles por
     * conmutador, el sistema pide más tiempo.
     */
    fun timeoutFor(millis: Long): Long = accessibility?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = millis,
        containsText = true,
        containsControls = true
    ) ?: millis

    /**
     * La misma barra con otra acción en lugar de «Deshacer»: deshace algo que ha hecho el sistema,
     * como quitarle a Alisio el papel de inicio.
     */
    fun show(message: String, action: String, onAction: () -> Unit) = show(message, action, onAction, UNDO_MILLIS)

    /**
     * La misma barra solo para informar, sin acción: un fallo o una confirmación que no se puede
     * deshacer. Sustituye a los Toast del sistema para que todos los avisos tengan el estilo de Alisio.
     */
    fun inform(message: String) = show(message, null, {}, INFORM_MILLIS)

    private fun show(
        message: String,
        action: String?,
        onAction: () -> Unit,
        millis: Long,
        onReplaced: (() -> Unit)? = null
    ) {
        cancelShowing()
        replaced = onReplaced
        showing =
            scope.launch {
                val timeout =
                    if (action == null) {
                        // Sin botón no hace falta el tiempo extra de los controles por conmutador.
                        accessibility?.calculateRecommendedTimeoutMillis(millis, containsText = true) ?: millis
                    } else {
                        timeoutFor(millis)
                    }
                val result =
                    withTimeoutOrNull(timeout) {
                        host.showSnackbar(message, action, duration = SnackbarDuration.Indefinite)
                    }
                if (result == SnackbarResult.ActionPerformed) onAction()
            }
    }

    /** Retira la barra sin deshacer nada: al cambiar de pantalla, lo borrado ya no viene a cuento. */
    fun dismiss() {
        cancelShowing()
    }

    // Quita la barra que hubiera. Si aún esperaba, avisa a quien pidió onReplaced: ya no se deshará.
    private fun cancelShowing() {
        val pending = replaced.takeIf { showing?.isActive == true }
        replaced = null
        showing?.cancel()
        pending?.invoke()
    }
}

@Composable
fun rememberUndoState(): UndoState {
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.undo)
    val accessibility = LocalAccessibilityManager.current
    return remember(scope, label, accessibility) { UndoState(scope, label, accessibility) }
}

/** La barra de deshacer de la actividad; la pone quien dibuja [UndoBar]. */
val LocalUndo = staticCompositionLocalOf<UndoState> { error("Falta un UndoState: lo provee la actividad") }

/**
 * Donde aparece la barra de deshacer: una sola por actividad, anclada abajo, encima de lo que haya.
 * El hilo cerrado en un lazo alrededor del texto de lo que se ha hecho y «Deshacer».
 */
@Composable
fun UndoBar(state: UndoState, modifier: Modifier = Modifier) {
    val rise = with(LocalDensity.current) { AlisioMotion.enterRise.roundToPx() }
    AnimatedContent(
        targetState = state.host.currentSnackbarData,
        transitionSpec = {
            (fadeIn(AlisioMotion.standard()) + slideInVertically(AlisioMotion.move()) { rise }) togetherWith
                fadeOut(AlisioMotion.exit())
        },
        modifier = modifier,
        label = "undo-bar"
    ) { data: SnackbarData? ->
        if (data == null) return@AnimatedContent
        Row(
            Modifier
                .padding(horizontal = AlisioTokens.Outset)
                .fillMaxWidth()
                .heightIn(min = UndoBarHeight)
                .background(AlisioTokens.Background, AlisioTokens.PillShape)
                .border(AlisioTokens.Line.width, AlisioTokens.Line.color, AlisioTokens.PillShape)
                .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodyLarge,
                color = AlisioTokens.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            data.visuals.actionLabel?.let { TextAction(it, onClick = data::performAction) }
        }
    }
}
