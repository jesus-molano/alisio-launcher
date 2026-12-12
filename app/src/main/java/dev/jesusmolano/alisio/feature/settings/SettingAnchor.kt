package dev.jesusmolano.alisio.feature.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.settings.settingGroupOf
import dev.jesusmolano.alisio.core.settings.settingLandings
import dev.jesusmolano.alisio.core.settings.settingOption
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import kotlinx.coroutines.delay

// Más alto que cualquier pantalla: pide que el destino quede arriba y no solo asomando por abajo.
private const val ANCHOR_REVEAL_HEIGHT = 100_000f

// El resalte de la llegada: el acento al 12 % que se funde en 1,2 s (docs/AJUSTES.md §5).
private const val GLOW_ALPHA = 0.12f
private const val GLOW_MILLIS = 1_200

/**
 * La llegada a una opción o a un grupo de una página (docs/AJUSTES.md §5). Las filas y los grupos con
 * [settingAnchor] se apuntan aquí; al entrar con [target], [RevealSettingAnchor] lleva a la vista el
 * primero de sus sitios de llegada ([settingLandings]) que esté compuesto y lo resalta.
 *
 * @param target la opción o el grupo al que se llega; `null` si la página se abre sin más.
 */
@Stable
internal class SettingAnchors(val target: String?) {
    val requesters = HashMap<String, BringIntoViewRequester>()

    /** El sitio donde se cayó: [target] o, si no salía, una opción de la que depende o su grupo. */
    var landed by mutableStateOf<String?>(null)

    /** El que se resalta ahora; `null` cuando el resalte ya se fue. */
    var lit by mutableStateOf<String?>(null)

    val glow = Animatable(0f)
}

/** La llegada de la página que se compone; `null` fuera de los ajustes. */
internal val LocalSettingAnchors = staticCompositionLocalOf<SettingAnchors?> { null }

/**
 * Abre la página de una opción o de un grupo del registro y la deja a la vista y resaltada: los
 * enlaces «Necesita… · Abrir», los de Gemini y los que llevan a la opción de otra página.
 */
internal val LocalOpenSettingFocus = staticCompositionLocalOf<(String) -> Unit> { {} }

/**
 * Marca una fila o un grupo como sitio de llegada con el [id] del registro: se puede llevar a la
 * vista y pinta el resalte detrás cuando le toca.
 */
@Composable
internal fun Modifier.settingAnchor(id: String): Modifier {
    val anchors = LocalSettingAnchors.current ?: return this
    val requester = remember { BringIntoViewRequester() }
    DisposableEffect(anchors, id, requester) {
        anchors.requesters[id] = requester
        onDispose { if (anchors.requesters[id] === requester) anchors.requesters.remove(id) }
    }
    val color = AlisioTokens.Accent
    val shape = AlisioTokens.RowShape
    return bringIntoViewRequester(requester).drawBehind {
        // Se lee al dibujar: el fundido no recompone la página.
        if (anchors.lit == id) {
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, color.copy(alpha = GLOW_ALPHA * anchors.glow.value))
        }
    }
}

/** Una fila o un bloque de filas que no admite modificador, como sitio de llegada. */
@Composable
internal fun SettingAnchor(id: String, content: @Composable () -> Unit) {
    Column(Modifier.settingAnchor(id)) { content() }
}

/**
 * La nota de una llegada que no encontró su fila porque depende de otra que no está elegida: sale
 * en el grupo donde se cayó, una sola vez, y dice qué hay que elegir para verla.
 */
@Composable
internal fun SettingDependencyNote(group: String) {
    val anchors = LocalSettingAnchors.current ?: return
    val target = anchors.target ?: return
    val landed = anchors.landed ?: return
    // Solo si se cayó en la opción madre: caer en el grupo puede ser solo que la fila no tiene sitio
    // de llegada propio, y entonces sí está a la vista.
    if (landed == target || settingOption(landed) == null || settingGroupOf(landed) != group) return
    val wanted = settingTitle(target) ?: return
    val parent = settingTitle(landed) ?: return
    Note(stringResource(R.string.settings_focus_depends, stringResource(wanted), stringResource(parent)))
}

/**
 * Una página de ajustes con sus sitios de llegada: da [anchors] y [onOpenFocus] a las filas de dentro
 * y hace la llegada encima, cuando la página ya está medida.
 */
@Composable
internal fun SettingAnchorScope(
    anchors: SettingAnchors,
    onOpenFocus: (String) -> Unit,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalSettingAnchors provides anchors, LocalOpenSettingFocus provides onOpenFocus) {
        Box(Modifier.fillMaxSize()) {
            content()
            RevealSettingAnchor(anchors)
        }
    }
}

/**
 * Hace la llegada de [anchors] una vez, tras el primer fotograma: desplaza el sitio al primer tercio
 * de la pantalla, lo resalta, lo funde y lo dice a TalkBack. Con las animaciones del sistema
 * quitadas, el resalte se queda quieto ese tiempo y se va de golpe, en vez de no verse.
 */
@Composable
internal fun RevealSettingAnchor(anchors: SettingAnchors) {
    val animate = LocalAnimationsOn.current
    val third = LocalWindowInfo.current.containerSize.height / 3f
    LaunchedEffect(anchors) {
        val target = anchors.target ?: return@LaunchedEffect
        // Tras el primer fotograma, cuando la página ya está medida y sus filas apuntadas.
        withFrameNanos {}
        val landing = settingLandings(target).firstOrNull { it in anchors.requesters } ?: return@LaunchedEffect
        anchors.landed = landing
        // Un rectángulo más alto que la pantalla que empieza un tercio por encima del sitio: queda
        // alineado arriba, así que el sitio cae en el primer tercio.
        val reveal = Rect(Offset(0f, -third), Size(1f, ANCHOR_REVEAL_HEIGHT))
        anchors.requesters.getValue(landing).bringIntoView(reveal)
        anchors.lit = landing
        anchors.glow.snapTo(1f)
        if (animate) {
            anchors.glow.animateTo(0f, tween(GLOW_MILLIS, easing = LinearEasing))
        } else {
            delay(GLOW_MILLIS.toLong())
            anchors.glow.snapTo(0f)
        }
        anchors.lit = null
    }
    // Una región viva que cambia de texto al llegar: TalkBack dice el título de la opción. Va sobre la
    // página, sin ocupar sitio en ella.
    val title = anchors.target?.takeIf { anchors.landed != null }?.let(::settingTitle)
    val announced = title?.let { stringResource(it) }.orEmpty()
    Box(
        Modifier
            .size(1.dp)
            .clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = announced
            }
    )
}
