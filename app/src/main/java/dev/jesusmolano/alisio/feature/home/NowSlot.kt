package dev.jesusmolano.alisio.feature.home

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.net.toUri
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.WhySubject
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.data.media.PendingMessage
import dev.jesusmolano.alisio.ui.theme.AlisioMotion

/**
 * La placa de Ahora al volver al Inicio. Mientras [fresh] es falso (la sugerencia es la de antes de
 * salir y aún no se ha mirado qué se abrió fuera), se queda en su sitio con alfa 0 y sin TalkBack,
 * para no enseñar la vieja ni mover el reproductor y el dock; [content] recibe si ya está al día para
 * apagar sus toques, y así un gesto del Inicio que empiece ahí sigue llegando a su sitio. Con el
 * cálculo nuevo aparece con un fundido; si ya no hay sugerencia, quien la llama la quita. La alfa va
 * en `graphicsLayer`: el fundido no recompone ni vuelve a medir (docs/IDEAS.md §3.1).
 */
@Composable
internal fun NowFade(fresh: State<Boolean>, content: @Composable (fresh: Boolean) -> Unit) {
    val isFresh = fresh.value
    val alpha = remember { Animatable(if (isFresh) 1f else 0f) }
    LaunchedEffect(isFresh) {
        if (isFresh) alpha.animateTo(1f, AlisioMotion.standard()) else alpha.snapTo(0f)
    }
    val waiting = if (isFresh) Modifier else Modifier.clearAndSetSemantics {}
    Box(Modifier.graphicsLayer { this.alpha = alpha.value }.then(waiting)) { content(isFresh) }
}

/**
 * Entrada de En curso y de la respuesta rápida, que llegan por un aviso y no esperan a la vuelta como
 * [NowFade]: aparecen con el mismo fundido `Standard`, solo alfa. El alto no se anima, porque un pie
 * que crece poco a poco se seguiría moviendo bajo el pulgar (DISENO §6.1). No hay salida a juego:
 * una placa que se fundiera al irse seguiría tocable con datos caducados (DISENO §6.1).
 */
@Composable
internal fun NowEnter(content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, AlisioMotion.standard()) }
    Box(Modifier.graphicsLayer { this.alpha = alpha.value }) { content() }
}

/**
 * Abre un sitio cercano en la app de mapas: el conocido, buscado por su nombre junto a sus
 * coordenadas (así sale su ficha y no un alfiler suelto); sin él, la búsqueda [query] alrededor de
 * donde esté el teléfono, que la hace la propia app de mapas. Devuelve `false` si no hay quien la abra.
 */
internal fun Context.openNearby(suggestion: NowSuggestion, query: String): Boolean {
    val spot = suggestion.spot
    val uri =
        if (spot != null) {
            "geo:${spot.latitude},${spot.longitude}?q=${Uri.encode(spot.name)}"
        } else {
            "geo:0,0?q=${Uri.encode(query)}"
        }
    return try {
        startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: RuntimeException) {
        // Sin app de mapas o una que se niega (SecurityException): que no cierre Alisio, como `open` y `contact`.
        false
    }
}

/**
 * Abre lo que está en curso por la pantalla que la propia notificación abre. Alisio cede su permiso
 * de abrir actividades, como con la alarma (`pendingIntentOptions`); si el sistema no lo deja,
 * devuelve `false` y quien llama abre la app por su icono.
 */
internal fun Context.sendLive(live: LiveNow): Boolean = sendNotificationIntent(live.open)

/** Lo mismo con la conversación de una respuesta rápida. */
internal fun Context.sendMessage(message: PendingMessage): Boolean = sendNotificationIntent(message.open)

private fun Context.sendNotificationIntent(open: PendingIntent?): Boolean {
    if (open == null) return false
    return try {
        open.send(this, 0, null, null, null, null, pendingIntentOptions())
        true
    } catch (e: PendingIntent.CanceledException) {
        Log.w("HomeScreen", "La notificación ya no abre nada", e)
        false
    }
}

/**
 * La hoja del porqué abierta ([NowWhySheet]): de qué placa, su título y cómo corregirla. [onHide] hace
 * lo mismo que la X de la placa; [onForget] solo existe en lo aprendido y [onSilence] en lo que es una app.
 */
internal class NowExplaining(
    val subject: WhySubject,
    val title: String,
    val onHide: () -> Unit,
    val onForget: (() -> Unit)?,
    val onSilence: (() -> Unit)? = null
)
