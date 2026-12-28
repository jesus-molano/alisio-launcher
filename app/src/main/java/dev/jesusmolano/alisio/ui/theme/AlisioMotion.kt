package dev.jesusmolano.alisio.ui.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.core.theme.MotionStyle

/**
 * [AlisioMotion.animationsOn] leído una vez por [AlisioTheme], para las piezas que se repiten muchas
 * veces (un icono por app): cada lectura directa registraría su propio observador. Cambia muy poco,
 * por eso es estático.
 */
val LocalAnimationsOn = staticCompositionLocalOf { true }

/**
 * Movimiento de docs/DISENO.md §2.7. Solo se animan la alfa y un desplazamiento corto: lo que entra
 * sube un poco y aparece; lo que sale se desvanece. Nada en bucle, salvo la bienvenida, que por
 * decisión del dueño lleva un fondo que se mueve y demostraciones en bucle.
 *
 * Dos estilos ([MotionStyle], `Prefs.motion`): Sereno, el de serie, con curvas sin rebote; y Expresivo,
 * algo más pausado, que sube más al entrar y lo hace con un muelle de rebote leve ([move]) y un rebote
 * al soltar un icono ([release]). Alfas, alturas y rellenos nunca rebotan en ninguno de los dos.
 *
 * Compose ya multiplica estas duraciones por la escala de animaciones del sistema: con las
 * animaciones desactivadas valen 0.
 */
object AlisioMotion {
    private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    private val Leave = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    // Una línea que cambia de forma arranca despacio: con [Emphasized] el primer fotograma ya daba un salto.
    private val Reshape = CubicBezierEasing(0.45f, 0f, 0.1f, 1f)

    // Expresivo: el muelle solo mueve la posición y la escala de lo que entra ([move]). Amortiguado a
    // 0,72 rebasa un 4 % y se asienta en unos 0,4 s. Con 0,6 en fundidos y alturas, las hojas
    // temblaban y las alturas botaban (visto en el S26).
    private const val SPRING_DAMPING = 0.72f
    private const val SPRING_STIFFNESS = 380f

    // Ajustado para respuesta rápida a 120 Hz: Sereno sin rebote, Expresivo algo más pausado.
    private const val SERENE_STANDARD_MS = 190
    private const val EXPRESSIVE_STANDARD_MS = 280
    private const val SERENE_SCREEN_MS = 260
    private const val EXPRESSIVE_SCREEN_MS = 380
    private const val SERENE_LINE_MS = 460
    private const val EXPRESSIVE_LINE_MS = 620

    // Lo que espera la alfa de una pantalla que entra para no encimarse con el Inicio que sale.
    private const val SCREEN_FADE_DELAY_MS = 40

    // Lo que tarda en irse la página vieja; la nueva no empieza a verse hasta entonces.
    private const val PAGE_OUT_MS = 90

    // Con más rigidez, el pulsado de Expresivo vuelve con un rebote corto que no retrasa el siguiente toque.
    private const val PRESS_DAMPING = 0.55f
    private const val PRESS_STIFFNESS = 600f

    /**
     * El estilo elegido. Lo pone `AlisioTheme`; es un estado global y no un CompositionLocal porque
     * estas funciones se llaman fuera de la composición (en `transitionSpec`, en corrutinas). Al ser
     * estado de snapshot, lo que lo lee al componer se recompone si cambia.
     */
    var style: MotionStyle by mutableStateOf(MotionStyle.SERENE)

    /** Lo que sigue al dedo (atrás, un deslizar) nunca recorre más que esto. */
    val Rise = 12.dp

    /** Lo que sube al entrar una pantalla, una página o una pieza: [Rise] en Sereno, más en Expresivo. */
    val enterRise: Dp get() = style.enterRiseDp.dp

    /** Pulsado, marcas y anillo de elegido. */
    fun <T> fast(): FiniteAnimationSpec<T> = tween(120, easing = LinearOutSlowInEasing)

    /** Subpáginas, ocultar el Inicio, aparecer Ahora y el reproductor, cambio de contenido de una hoja. */
    fun <T> standard(): FiniteAnimationSpec<T> = standard(style)

    /**
     * [standard] con un estilo dado. Nunca rebasa el destino: sirve para alfas, alturas y rellenos,
     * donde un rebote tiembla o da valores negativos.
     */
    fun <T> standard(style: MotionStyle): FiniteAnimationSpec<T> =
        tween(if (style == MotionStyle.EXPRESSIVE) EXPRESSIVE_STANDARD_MS else SERENE_STANDARD_MS, easing = Emphasized)

    /** Pantallas que tapan el Inicio: barra, Zonas y ajustes. */
    fun <T> screen(): FiniteAnimationSpec<T> = screen(style)

    /** [screen] con un estilo dado. Sin rebote, como [standard]. */
    fun <T> screen(style: MotionStyle): FiniteAnimationSpec<T> =
        tween(if (style == MotionStyle.EXPRESSIVE) EXPRESSIVE_SCREEN_MS else SERENE_SCREEN_MS, easing = Emphasized)

    /** La subida y el crecer de lo que entra: el único sitio con rebote de Expresivo. */
    fun <T> move(): FiniteAnimationSpec<T> = move(style)

    /** [move] con un estilo dado: cada tesela de Movimiento enseña el suyo, sea o no el elegido. */
    fun <T> move(style: MotionStyle): FiniteAnimationSpec<T> =
        if (style == MotionStyle.EXPRESSIVE) expressive() else screen(style)

    /**
     * El hilo al cambiar de forma: una cifra que pasa a otra, la hora que cambia de sitio o la curva que
     * viaja de una palabra a otra. Más lento que el resto porque lo que se mira es el recorrido.
     */
    fun <T> line(): FiniteAnimationSpec<T> =
        tween(if (style == MotionStyle.EXPRESSIVE) EXPRESSIVE_LINE_MS else SERENE_LINE_MS, easing = Reshape)

    /** Toda salida. */
    fun <T> exit(): FiniteAnimationSpec<T> = tween(140, easing = Leave)

    /** Lo que sigue al dedo y vuelve a su sitio al soltar. */
    fun <T> follow(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.92f, stiffness = 650f)

    /**
     * Recorrer la línea de una pantalla a la de al lado, con el dedo o al soltarlo: sigue a la velocidad
     * que llevaba. Sin rebote, que enseñaría lo que hay más allá del borde.
     */
    fun <T> pan(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 340f)

    /** Un icono pulsado que vuelve a su tamaño: [follow] en Sereno y un rebote corto en Expresivo. */
    fun <T> release(): FiniteAnimationSpec<T> = if (style == MotionStyle.EXPRESSIVE) {
        spring(dampingRatio = PRESS_DAMPING, stiffness = PRESS_STIFFNESS)
    } else {
        follow()
    }

    private fun <T> expressive(): FiniteAnimationSpec<T> =
        spring(dampingRatio = SPRING_DAMPING, stiffness = SPRING_STIFFNESS)

    /**
     * Entrada de una pantalla que tapa el Inicio: aparece subiendo [enterRise] y, en Expresivo,
     * creciendo desde `MotionStyle.enterScale`.
     */
    @Composable
    fun screenEnter(): EnterTransition {
        val rise = with(LocalDensity.current) { enterRise.roundToPx() }
        // La alfa espera a que el Inicio casi se haya ido (sale con [exit]): sin la espera, los dos
        // se ven a la vez y el reloj sale doble.
        val fade = tween<Float>(screenMs(), delayMillis = SCREEN_FADE_DELAY_MS, easing = Emphasized)
        return fadeIn(fade) + slideInVertically(move()) { rise } + enterGrow()
    }

    /** Duración actual de las transiciones de pantalla (útil para sincronizar retrasos puntuales). */
    fun screenMs(): Int = if (style == MotionStyle.EXPRESSIVE) EXPRESSIVE_SCREEN_MS else SERENE_SCREEN_MS

    /** Duración actual de las transiciones estándar (útil para sincronizar retrasos puntuales). */
    fun standardMs(): Int = if (style == MotionStyle.EXPRESSIVE) EXPRESSIVE_STANDARD_MS else SERENE_STANDARD_MS

    // En Sereno no crece: scaleIn desde 1 no hace nada.
    private fun enterGrow(): EnterTransition = scaleIn(move(), initialScale = style.enterScale)

    /**
     * Si el sistema deja animar. Con «Quitar animaciones» (escala 0) lo que se mueve solo, como el fondo
     * de la bienvenida, se queda quieto: las animaciones infinitas no respetan esa escala por sí solas.
     * Escucha el ajuste mientras está compuesto (un launcher vive días sin recrearse), sin sondear.
     */
    @Composable
    fun animationsOn(): Boolean {
        val resolver = LocalContext.current.contentResolver
        var on by remember { mutableStateOf(readAnimationsOn(resolver)) }
        DisposableEffect(resolver) {
            val observer =
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        on = readAnimationsOn(resolver)
                    }
                }
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
            // El valor pudo cambiar entre la primera lectura y el registro.
            on = readAnimationsOn(resolver)
            onDispose { resolver.unregisterContentObserver(observer) }
        }
        return on
    }

    private fun readAnimationsOn(resolver: ContentResolver): Boolean =
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    /** Salida de cualquier pantalla: solo se desvanece. */
    fun screenExit(): ExitTransition = fadeOut(exit())

    /** Cambio de contenido en el mismo hueco (sin desplazamiento vertical). */
    fun contentChange(): ContentTransform = fadeIn(standard()) togetherWith fadeOut(exit())

    /** Cambio rápido de icono o botón dentro de un control. */
    fun fastChange(): ContentTransform = fadeIn(fast()) togetherWith fadeOut(fast())

    /** Cambio de paso dentro de una hoja, animando el alto sin recortar el contenido al desplazarse. */
    fun sheetStepChange(rise: Int): ContentTransform {
        val base = pageChange(rise)
        return ContentTransform(
            targetContentEnter = base.targetContentEnter,
            initialContentExit = base.initialContentExit,
            sizeTransform = SizeTransform(clip = false) { _, _ -> standard() }
        )
    }

    /**
     * Cambio de página dentro de una pantalla (las subpáginas de los ajustes): lo viejo se va en
     * [PAGE_OUT_MS] y solo entonces lo nuevo aparece subiendo [rise] píxeles ([enterRise]). Si se
     * solapan, los dos títulos y sus filas se leen uno encima del otro.
     */
    fun pageChange(rise: Int): ContentTransform {
        val fade = tween<Float>(standardMs(), delayMillis = PAGE_OUT_MS, easing = Emphasized)
        return (fadeIn(fade) + slideInVertically(move()) { rise }) togetherWith
            fadeOut(tween(PAGE_OUT_MS, easing = Leave))
    }
}
