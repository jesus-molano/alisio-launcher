package dev.jesusmolano.alisio.feature.home

import android.view.View
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import dev.jesusmolano.alisio.core.dock.MAX_DOCK_SLOTS
import dev.jesusmolano.alisio.core.dock.dockDropIndex
import dev.jesusmolano.alisio.core.dock.dockMoves
import dev.jesusmolano.alisio.core.dock.dockShift
import dev.jesusmolano.alisio.core.search.moved
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Escala del hueco que se arrastra (docs/DISENO.md §2.6, «Arrastrando»). */
internal const val DOCK_DRAG_SCALE = 1.04f

/** Lo más que se espera a que Room traiga el orden nuevo antes de dejar el dock como lo diga Room. */
internal const val DOCK_SETTLE_TIMEOUT_MILLIS = 3_000L

/**
 * Lo que distingue un hueco de otro para saber si el dock que llega ya trae el orden nuevo: la app,
 * o la pila con su nombre y sus apps (los huecos y las pilas llegan de dos consultas, y un fotograma
 * puede traer el hueco movido con las apps de la pila aún en el sitio viejo).
 */
internal fun DockSlot.identity(): String = when (this) {
    DockSlot.Empty -> "empty"
    is DockSlot.App -> "app:${app.key}"
    is DockSlot.Stack -> "stack:$name:" + apps.joinToString(",") { it.key.toString() }
}

/**
 * Una clave de composición por hueco que lo sigue al cambiar de puesto: así el foco de TalkBack y
 * los iconos vivos van con él. Sin las apps de la pila, para no rehacerla al añadirle una; los
 * repetidos (huecos vacíos, pilas con el mismo nombre) se numeran.
 */
internal fun List<DockSlot>.compositionKeys(): List<String> {
    val seen = HashMap<String, Int>()
    return map { slot ->
        val base =
            when (slot) {
                DockSlot.Empty -> "empty"
                is DockSlot.App -> "app:${slot.app.key}"
                is DockSlot.Stack -> "stack:${slot.name}"
            }
        val nth = seen.merge(base, 1, Int::plus) ?: 1
        "$base#$nth"
    }
}

/**
 * Lo que hace un icono del dock al mantenerlo. Lo pone la fila, que conoce los demás huecos; el
 * icono solo sabe del dedo ([dockDrag]).
 */
internal interface DockDragHandler {
    /** Vence el plazo de mantener: `true` si el hueco se despega y se puede arrastrar. */
    fun lift(): Boolean

    /** El dedo está a [dx] en horizontal de donde bajó; [lift] es lo que sube el icono (≤ 0). */
    fun drag(dx: Float, lift: Float)

    /** Se acaba el arrastre: con [dropped] el dedo se ha levantado; si no, el gesto se ha perdido. */
    fun release(dropped: Boolean)
}

/**
 * Mantener y arrastrar un icono del dock. Antes del plazo de mantener no toma nada: un toque sigue
 * siendo del clic, y mover más de la holgura en cualquier sentido (deslizar arriba sobre el icono,
 * bajar las notificaciones) deja el gesto a quien lo quiera. Al vencer el plazo vibra y desde ahí
 * consume todo, también la subida: el árbitro del Inicio lo da por perdido (`childClaimed`) y el clic
 * no lo cuenta como toque. Soltar sin haber arrastrado llama a [onHold] (la hoja de siempre), también
 * si el hueco no se pudo despegar aunque el dedo se haya movido: entonces mantener es solo mantener.
 *
 * Va por dentro del clic y del deslizar del icono: en la pasada `Main` ve cada evento antes que
 * ellos, así que puede consumir la subida antes de que el clic la vea.
 *
 * [handler] se lee en cada paso y no una vez al despegar: el que da la fila lleva el dock de ahora, y
 * si Room trae otro dock a mitad de arrastre, soltar tiene que calcular el orden esperado sobre ese.
 */
internal fun Modifier.dockDrag(
    view: View,
    maxLift: Dp,
    liftRatio: Float,
    handler: () -> DockDragHandler?,
    onHold: () -> Unit
): Modifier = pointerInput(Unit) {
    val limit = maxLift.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        val left =
            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                awaitLeave(down.id, down.position, slop)
            }
        if (left != null) return@awaitEachGesture
        val lifter = handler()
        // Si el icono deja de dar manejador a mitad de gesto, el que despegó sigue recibiendo el final.
        val current = { handler() ?: lifter }
        val draggable = lifter?.lift() == true
        // `dragStart` es «algo se despega»; si no se despega (un solo hueco, la barra abierta, un
        // soltar pendiente), la vibración es la de mantener, como en un icono que no se mueve.
        if (draggable) AlisioHaptics.dragStart(view) else AlisioHaptics.hold(view)
        var moved = false
        var ended = false
        try {
            while (true) {
                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                // Llega consumido si un segundo dedo lo ha vuelto pellizco (homeFingers): no se guarda nada.
                if (change == null || change.isConsumed) break
                if (!change.pressed) {
                    change.consume()
                    ended = true
                    // Compose entrega el cancelar del sistema (atrás, recientes) como un soltar: solo la
                    // hora del último cancelar de la actividad los distingue.
                    val cancelled = SystemCancel.at >= down.uptimeMillis
                    if (moved && !cancelled) {
                        current()?.release(dropped = true)
                    } else {
                        current()?.release(dropped = false)
                        if (!cancelled) onHold()
                    }
                    break
                }
                change.consume()
                val delta = change.position - down.position
                if (!moved && draggable && delta.getDistance() > slop) moved = true
                if (moved) current()?.drag(delta.x, (delta.y * liftRatio).coerceIn(-limit, 0f))
            }
        } finally {
            // También si se quita el icono a mitad de gesto: el hueco vuelve a su sitio.
            if (!ended) current()?.release(dropped = false)
        }
    }
}

/** Espera hasta que el dedo [id] se levanta, lo toma otro o sale de la holgura. */
private suspend fun AwaitPointerEventScope.awaitLeave(id: PointerId, start: Offset, slop: Float): Boolean {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == id } ?: return true
        if (!change.pressed || change.isConsumed) return true
        if ((change.position - start).getDistance() > slop) return true
    }
}

/**
 * El arrastre de un hueco del dock, compartido por la fila. Cada hueco se dibuja desplazado
 * [offsetOf] desde su sitio; el que se arrastra sigue al dedo y los de en medio se apartan un puesto.
 *
 * Al soltar, el orden nuevo tarda en llegar de Room. Mientras tanto la fila sigue con el orden viejo
 * y los huecos donde se soltaron ([expected]). Cuando llega el dock con ese orden, los
 * desplazamientos se cuentan desde los sitios nuevos ([offsetOf] con `settled`), así que nada salta;
 * al acabar las animaciones todo vuelve a cero de una vez ([settle]). No empieza otro arrastre hasta
 * entonces: dos seguidos tendrían que componer dos órdenes pendientes.
 *
 * Los desplazamientos son estados sueltos y no `Animatable`: pasar de un orden a otro tiene que
 * escribirse en el mismo fotograma, sin esperar a que se cancele una animación.
 */
@Stable
internal class DockDragState(private val scope: CoroutineScope) {
    /** Puesto del hueco que se arrastra, en el orden de antes de soltar; [NONE] sin arrastre. */
    var from by mutableIntStateOf(NONE)
        private set

    /** Puesto sobre el que va el hueco arrastrado: donde caería al soltar. */
    var target by mutableIntStateOf(NONE)
        private set

    /** El hueco está despegado (escala de arrastre). */
    var lifted by mutableStateOf(false)
        private set

    /** Tras soltar, lo que tiene que traer Room ([identity] de cada hueco); `null` sin nada pendiente. */
    var expected by mutableStateOf<List<String>?>(null)
        private set

    /** Lo que sube el hueco arrastrado, en píxeles (≤ 0). */
    var liftY by mutableFloatStateOf(0f)
        private set

    /** Si se anima o se salta (`AlisioMotion.animationsOn`). */
    var animated = true

    /** Centro de cada hueco en la fila, en píxeles; lo mide cada hueco al colocarse. */
    val centers = FloatArray(MAX_DOCK_SLOTS)

    private val offsets = List(MAX_DOCK_SLOTS) { mutableFloatStateOf(0f) }

    // Una animación por hueco y otra para lo que sube el arrastrado.
    private val jobs = arrayOfNulls<Job>(MAX_DOCK_SLOTS + 1)
    private var count = 0

    // Puesto viejo → nuevo del último soltar, y al revés.
    private var moves: Map<Int, Int> = emptyMap()
    private var back: Map<Int, Int> = emptyMap()

    val busy: Boolean get() = from != NONE || expected != null

    /** Empieza a arrastrar el hueco [index] de [count]. `false` si ahora no se puede. */
    fun start(index: Int, count: Int): Boolean {
        if (busy || count < 2 || index !in 0 until minOf(count, MAX_DOCK_SLOTS)) return false
        this.count = minOf(count, MAX_DOCK_SLOTS)
        from = index
        target = index
        lifted = true
        return true
    }

    /** Sigue al dedo. Devuelve `true` si ha cambiado el puesto donde caería (para vibrar). */
    fun drag(dx: Float, lift: Float): Boolean {
        if (from == NONE || expected != null) return false
        jobs[from]?.cancel()
        offsets[from].floatValue = dx
        jobs[LIFT]?.cancel()
        liftY = lift
        val next = dockDropIndex(centers[from] + dx, centers.take(count))
        if (next < 0 || next == target) return false
        target = next
        for (index in 0 until count) {
            if (index != from) slide(index, centers[index + dockShift(index, from, next)] - centers[index])
        }
        return true
    }

    /**
     * Suelta el hueco. Con un puesto nuevo lo deja ir hasta él, apunta el orden que debe traer Room a
     * partir de [identities] (las del dock que se ve) y devuelve el movimiento; si no, todo vuelve a
     * su sitio y devuelve `null`.
     */
    fun drop(identities: List<String>): Pair<Int, Int>? {
        if (from == NONE) return null
        if (target == from || expected != null || identities.size != count) {
            cancel()
            return null
        }
        lifted = false
        slideLift()
        moves = dockMoves(from, target, count)
        back = moves.entries.associate { (old, new) -> new to old }
        expected = identities.moved(from, target)
        slide(from, centers[target] - centers[from])
        return from to target
    }

    /** El arrastre se pierde o acaba donde empezó: todo vuelve a su sitio sin guardar nada. */
    fun cancel() {
        if (from == NONE || expected != null) return
        lifted = false
        target = from
        for (index in 0 until count) slide(index, 0f)
        slideLift()
        val running = jobs.filterNotNull()
        scope.launch {
            running.forEach { it.join() }
            if (expected == null) reset()
        }
    }

    /** Ha llegado el orden nuevo: cuando acaben las animaciones, todo a cero de una vez. */
    suspend fun settle() {
        jobs.filterNotNull().forEach { it.join() }
        reset()
    }

    /** Room no trae lo esperado (otra escritura, un fallo): vuelve con muelle a su sitio antes de limpiar. */
    fun giveUp() {
        if (!animated || from == NONE) {
            reset()
            return
        }
        lifted = false
        for (index in 0 until count) slide(index, 0f)
        slideLift()
        val running = jobs.filterNotNull()
        scope.launch {
            running.forEach { it.join() }
            reset()
        }
    }

    /**
     * Cuánto se dibuja desplazado el hueco que ahora está en [index]. Con [settled] la fila ya
     * tiene el orden nuevo y el desplazamiento se cuenta desde su sitio nuevo.
     */
    fun offsetOf(index: Int, settled: Boolean): Float {
        if (index !in 0 until MAX_DOCK_SLOTS) return 0f
        if (!settled) return offsets[index].floatValue
        val old = back[index] ?: index
        return offsets[old].floatValue - (centers[index] - centers[old])
    }

    /** Si el hueco que ahora está en [index] es el que se arrastra o el que se acaba de soltar. */
    fun isDragged(index: Int, settled: Boolean): Boolean =
        from != NONE && index == if (settled) moves[from] ?: from else from

    private fun slide(index: Int, goal: Float) {
        jobs[index]?.cancel()
        val state = offsets[index]
        if (!animated) {
            jobs[index] = null
            state.floatValue = goal
            return
        }
        jobs[index] =
            scope.launch {
                animate(state.floatValue, goal, animationSpec = AlisioMotion.follow()) { value, _ ->
                    state.floatValue = value
                }
            }
    }

    private fun slideLift() {
        jobs[LIFT]?.cancel()
        if (!animated) {
            jobs[LIFT] = null
            liftY = 0f
            return
        }
        jobs[LIFT] =
            scope.launch {
                animate(liftY, 0f, animationSpec = AlisioMotion.follow()) { value, _ -> liftY = value }
            }
    }

    private fun reset() {
        jobs.forEach { it?.cancel() }
        jobs.fill(null)
        offsets.forEach { it.floatValue = 0f }
        liftY = 0f
        lifted = false
        from = NONE
        target = NONE
        expected = null
        moves = emptyMap()
        back = emptyMap()
    }

    private companion object {
        const val NONE = -1
        const val LIFT = MAX_DOCK_SLOTS
    }
}
