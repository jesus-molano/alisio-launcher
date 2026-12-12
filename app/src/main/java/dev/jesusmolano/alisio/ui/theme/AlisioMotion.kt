package dev.jesusmolano.alisio.ui.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
 * que cambia Standard y Screen por un muelle con un rebote leve y sube más al entrar. Fast, Exit y
 * Follow son los mismos en los dos: una salida o un pulsado con rebote se leerían como un fallo.
 *
 * Compose ya multiplica estas duraciones por la escala de animaciones del sistema: con las
 * animaciones desactivadas valen 0.
 */
object AlisioMotion {
    private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    private val Leave = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    // Expresivo: amortiguado a 0,8 rebasa el destino en torno a un 1,5 % y vuelve; se nota sin bailar.
    private const val SPRING_DAMPING = 0.8f
    private const val SPRING_STIFFNESS = 380f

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

    /** Lo que sube al entrar una pantalla, una página o una pieza: [Rise] en Sereno, el doble en Expresivo. */
    val enterRise: Dp get() = style.enterRiseDp.dp

    /** Pulsado, marcas y anillo de elegido. */
    fun <T> fast(): FiniteAnimationSpec<T> = tween(120, easing = LinearOutSlowInEasing)

    /** Subpáginas, ocultar el Inicio, aparecer Ahora y el reproductor, cambio de contenido de una hoja. */
    fun <T> standard(): FiniteAnimationSpec<T> = standard(style)

    /** [standard] con un estilo dado: las teselas de Movimiento enseñan los dos a la vez. */
    fun <T> standard(style: MotionStyle): FiniteAnimationSpec<T> =
        if (style == MotionStyle.EXPRESSIVE) expressive() else tween(220, easing = Emphasized)

    /** Pantallas que tapan el Inicio: barra, Zonas y ajustes. */
    fun <T> screen(): FiniteAnimationSpec<T> = screen(style)

    /** [screen] con un estilo dado. */
    fun <T> screen(style: MotionStyle): FiniteAnimationSpec<T> =
        if (style == MotionStyle.EXPRESSIVE) expressive() else tween(320, easing = Emphasized)

    /** Toda salida. */
    fun <T> exit(): FiniteAnimationSpec<T> = tween(160, easing = Leave)

    /** Lo que sigue al dedo y vuelve a su sitio al soltar. */
    fun <T> follow(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = 500f)

    /** Un icono pulsado que vuelve a su tamaño: [follow] en Sereno y un rebote corto en Expresivo. */
    fun <T> release(): FiniteAnimationSpec<T> = if (style == MotionStyle.EXPRESSIVE) {
        spring(dampingRatio = PRESS_DAMPING, stiffness = PRESS_STIFFNESS)
    } else {
        follow()
    }

    private fun <T> expressive(): FiniteAnimationSpec<T> =
        spring(dampingRatio = SPRING_DAMPING, stiffness = SPRING_STIFFNESS)

    /** Entrada de una pantalla que tapa el Inicio: aparece subiendo [enterRise]. */
    @Composable
    fun screenEnter(): EnterTransition {
        val rise = with(LocalDensity.current) { enterRise.roundToPx() }
        return fadeIn(screen()) + slideInVertically(screen()) { rise }
    }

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

    /**
     * Cambio de página dentro de una pantalla (las subpáginas de los ajustes): lo nuevo sube [rise]
     * píxeles ([enterRise]) y aparece con Standard mientras lo viejo se desvanece con Exit.
     */
    fun pageChange(rise: Int): ContentTransform =
        (fadeIn(standard()) + slideInVertically(standard()) { rise }) togetherWith fadeOut(exit())
}
