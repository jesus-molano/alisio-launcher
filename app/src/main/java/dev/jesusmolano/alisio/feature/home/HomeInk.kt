package dev.jesusmolano.alisio.feature.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import dev.jesusmolano.alisio.core.theme.MotionStyle
import dev.jesusmolano.alisio.core.theme.isDarkLine
import dev.jesusmolano.alisio.core.theme.lineColor
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.ui.components.ThreadInk
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.WallpaperInk

/**
 * Con qué se dibuja el Inicio sobre el fondo de pantalla: el color y el grosor de la línea y, con una
 * línea oscura, también el texto que la acompaña. Todo animado, así que un cambio en los ajustes se
 * funde. La línea y el grosor se leen al dibujar.
 */
@Stable
internal class HomeInk(line: State<Color>, width: State<Dp>, darkness: State<Float>) {
    /** Si la línea elegida es para fondos claros, sin esperar al fundido. */
    var isDark by mutableStateOf(false)
        internal set

    val line: Color by line
    val width: Dp by width

    /** De 0, una línea para fondos oscuros, a 1, una para fondos claros. */
    val darkness: Float by darkness

    /** El texto y los iconos de arriba del Inicio. */
    val text: WallpaperInk get() = textAt(1f)

    /** [text] a medio camino del claro ([part] 0): al abrir Trazo el fondo se oscurece. */
    fun textAt(part: Float): WallpaperInk = when (val dark = darkness * part) {
        0f -> WallpaperInk.Light

        1f -> WallpaperInk.Dark

        else ->
            WallpaperInk(
                lerp(WallpaperInk.Light.text, WallpaperInk.Dark.text, dark),
                lerp(WallpaperInk.Light.shadow, WallpaperInk.Dark.shadow, dark)
            )
    }

    /** La línea sobre el velo de otra pantalla, que es oscuro: la elegida, o clara si era para fondos claros. */
    val lineOverVeil: Color get() = lerp(line, AlisioTokens.Text, darkness)

    /**
     * El color de la línea y el de su sombra. Una línea oscura se aclara entre [veilTop] y [veilBottom],
     * al entrar en el velo del pie, que oscurece el fondo; y entera con Trazo abierto ([open]), que lo
     * oscurece todo.
     */
    fun brushes(veilTop: Float, veilBottom: Float, open: Float = 0f): ThreadInk {
        val dark = darkness
        if (dark == 0f) return ThreadInk(SolidColor(line), SolidColor(Color.Black))
        val top = lerp(line, AlisioTokens.Text, dark * open)
        val halo = lerp(Color.Black, Color.White, dark * (1f - open))
        if (veilBottom <= veilTop) return ThreadInk(SolidColor(top), SolidColor(halo))
        return ThreadInk(
            Brush.verticalGradient(listOf(top, lerp(line, AlisioTokens.Text, dark)), veilTop, veilBottom),
            Brush.verticalGradient(listOf(halo, Color.Black), veilTop, veilBottom)
        )
    }
}

/**
 * @param accent el acento que se ve ahora, por si la línea lo sigue.
 * @param draft el color propio que se está eligiendo con el dedo: manda sobre el guardado, sin fundido.
 */
@Composable
internal fun rememberHomeInk(prefs: Prefs, accent: Color, draft: Int? = null): HomeInk {
    val target =
        draft ?: lineColor(
            tint = prefs.lineTint,
            custom = prefs.lineCustom,
            white = AlisioTokens.Text.toArgb(),
            dark = WallpaperInk.Dark.text.toArgb(),
            accent = accent.toArgb()
        )
    // Siempre la curva Serena: un muelle que rebasa el destino pasaría un instante por otro color.
    val line =
        animateColorAsState(
            Color(target),
            if (draft != null) snap() else AlisioMotion.screen(MotionStyle.SERENE),
            label = "home-line"
        )
    val width =
        animateDpAsState(AlisioTokens.lineWidth(prefs.lineWidth), AlisioMotion.line(), label = "home-line-width")
    val darkness =
        animateFloatAsState(
            if (isDarkLine(target)) 1f else 0f,
            AlisioMotion.screen(MotionStyle.SERENE),
            label = "home-ink"
        )
    val dark = isDarkLine(target)
    return remember { HomeInk(line, width, darkness) }.also { it.isDark = dark }
}
