package dev.jesusmolano.alisio.core.gesture

import dev.jesusmolano.alisio.core.zones.PINCH_IN_RATIO
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Los gestos del Inicio que comparten la pantalla y que el árbitro reparte. Se llaman por su acción
 * de serie, pero cada uno es un gesto: [SEARCH] deslizar arriba, [NOTIFICATIONS] deslizar abajo,
 * [TODAY] deslizar a la derecha, [SETTINGS] mantener, [LOCK] dos toques y [ZONES] pellizcar. Lo que
 * hacen al ganar lo dice [HomeGesture].
 */
enum class Candidate { SEARCH, NOTIFICATIONS, TODAY, SETTINGS, LOCK, ZONES }

/**
 * Dónde empieza un gesto, que ya descarta algunos.
 *
 * - [FREE]: cualquier zona del Inicio sin gesto propio.
 * - [TAPPED]: un hijo con toque propio (un icono, la píldora, una nota) se ha quedado el toque: solo
 *   valen los deslizares y el pellizco.
 * - [SYSTEM]: arriba la barra de estado y abajo el gesto de inicio: ahí manda el sistema.
 */
enum class StartArea { FREE, TAPPED, SYSTEM }

/** Qué vibración pide el veredicto: [COMMIT] al comprometerse un gesto y [RELEASE] al deshacerlo. */
enum class Haptic { NONE, COMMIT, RELEASE }

/**
 * Qué gestos del Inicio se escuchan ahora: los que tienen una acción que puede hacer algo (lo calcula
 * [gestureOptionsFor]). Deslizar arriba se escucha siempre.
 */
data class GestureOptions(
    val swipeDown: Boolean,
    val doubleTap: Boolean,
    val pinch: Boolean,
    val hold: Boolean = true,
    val swipeRight: Boolean = false
)

/**
 * Umbrales del árbitro, ya en píxeles y milisegundos. [of] los saca de dp con la densidad de la
 * pantalla y de los tiempos de `ViewConfiguration`, para que el árbitro siga sin Android.
 */
data class GestureThresholds(
    val slop: Float,
    val commit: Float,
    val uncommit: Float,
    val cornerTail: Float,
    val retraceWidth: Float,
    val holdEscape: Float,
    val doubleTapDistance: Float,
    val pinchMinDistance: Float,
    val turnStep: Float,
    val flingVelocity: Float,
    val flingStepMin: Float,
    val holdMillis: Long,
    val doubleTapMillis: Long
) {
    companion object {
        /** [density] son los píxeles de un dp; [touchSlop] ya va en píxeles. */
        fun of(density: Float, touchSlop: Float, longPressMillis: Long, doubleTapMillis: Long) = GestureThresholds(
            slop = touchSlop,
            commit = 48f * density,
            uncommit = 24f * density,
            cornerTail = 24f * density,
            retraceWidth = 16f * density,
            holdEscape = 24f * density,
            doubleTapDistance = 48f * density,
            pinchMinDistance = 48f * density,
            turnStep = 12f * density,
            flingVelocity = FLING_DP_PER_MS * density,
            flingStepMin = FLING_STEP_MIN_DP * density,
            holdMillis = longPressMillis,
            doubleTapMillis = doubleTapMillis
        )
    }
}

/**
 * Lo que el Inicio tiene que hacer ahora con un gesto.
 *
 * @property leader el gesto que va ganando, para insinuarlo (la píldora sube, la persiana asoma).
 * @property progress cuánto le falta a [leader], de 0 a 1; 1 es «soltar ya lo hace».
 * @property committed si [leader] ya se ha comprometido: los demás están fuera.
 * @property fire el gesto que hay que ejecutar ahora; solo al soltar.
 * @property claim si el Inicio se queda el gesto: consumirlo cancela la pulsación de los hijos.
 * @property travel lo que ha recorrido el dedo en la dirección de [leader] desde que cuenta como gesto,
 *   en píxeles y sin tope: para lo que lo sigue uno a uno.
 */
data class GestureVerdict(
    val leader: Candidate? = null,
    val progress: Float = 0f,
    val committed: Boolean = false,
    val fire: Candidate? = null,
    val haptic: Haptic = Haptic.NONE,
    val claim: Boolean = false,
    val travel: Float = 0f
) {
    companion object {
        val IDLE = GestureVerdict()
    }
}

// El pellizco comprometido se deshace al volver a separar los dedos hasta aquí (histéresis).
private const val PINCH_RELEASE_RATIO = 0.80f

// Ventana temporal usada al soltar para distinguir un fling rápido de un arrastre lento.
internal const val FLING_WINDOW_MILLIS = 80L
internal const val FLING_DP_PER_MS = 0.75f
internal const val FLING_STEP_MIN_DP = 0.25f

/**
 * Comprueba si una serie de muestras `(avancePositivoPx, tiempoMs)` termina sin retroceso brusco y
 * supera [minVelocityPxPerMs] dentro de la ventana de [FLING_WINDOW_MILLIS].
 */
internal fun isAxisFling(
    samples: List<Pair<Float, Long>>,
    endTimeMs: Long,
    minStepPx: Float,
    minVelocityPxPerMs: Float
): Boolean {
    if (samples.size < 2) return false
    val last = samples.last()
    for (i in samples.lastIndex downTo 1) {
        val delta = samples[i].first - samples[i - 1].first
        if (abs(delta) > minStepPx) {
            if (delta <= 0f) return false
            break
        }
    }
    val endTime = maxOf(last.second, endTimeMs)
    val cutoff = endTime - FLING_WINDOW_MILLIS
    val anchorIdx =
        samples.indexOfFirst { it.second >= cutoff }.let { idx ->
            when {
                idx < 0 -> samples.lastIndex - 1
                idx >= samples.lastIndex -> samples.lastIndex - 1
                else -> idx
            }
        }
    val anchor = samples[anchorIdx]
    val dt = endTime - anchor.second
    return dt > 0L && (last.first - anchor.first) / dt >= minVelocityPxPerMs
}

// «Mantener» empieza a insinuarse pasado este margen (antes sería atenuar con cada toque) y crece
// por fotogramas hasta [HOLD_HINT_MAX]; el compromiso lo lleva a 1, así se nota el salto.
private const val HOLD_HINT_MILLIS = 150L
private const val HOLD_FRAME_MILLIS = 16L
private const val HOLD_HINT_MAX = 0.6f

/**
 * Árbitro de los gestos del Inicio (docs/PLAN.md §11, «Gestos sin pisarse»): decide por intención
 * (dirección, rectitud, giros, tiempo y distancia), insinúa lo que va ganando, deja deshacer hasta
 * soltar y solo deja un ganador. Es puro: el Inicio le pasa los toques y hace lo que dice el
 * [GestureVerdict].
 *
 * Un gesto es [down], cualquier número de [move] y [tick], y [up] o [cancel]. El último toque se
 * recuerda entre gestos para el doble toque.
 */
class HomeGestureArbiter(var options: GestureOptions, var thresholds: GestureThresholds) {
    private val points = ArrayList<GesturePoint>()
    private val alive = HashSet<Candidate>()
    private var active = false
    private var start = GesturePoint(0f, 0f, 0L)
    private var moved = false
    private var committed: Candidate? = null
    private var pinching = false
    private var pinchStart = 0f
    private var pinchProgress = 0f
    private var lastTap: GesturePoint? = null
    private var secondTap = false

    /** Cuándo se compromete «mantener» si el dedo sigue quieto; `null` si ya no puede pasar. */
    val holdDeadline: Long?
        get() =
            if (active && !moved && !pinching && committed == null && Candidate.SETTINGS in alive) {
                start.t + thresholds.holdMillis
            } else {
                null
            }

    /**
     * Cuándo llamar a [tick] si no llega ningún toque antes, siendo [now] la hora del último: primero
     * al margen de la insinuación, luego cada fotograma hasta el plazo. `null` si no hace falta.
     */
    fun nextTick(now: Long): Long? {
        val deadline = holdDeadline ?: return null
        val hintFrom = start.t + HOLD_HINT_MILLIS
        return if (now < hintFrom) minOf(hintFrom, deadline) else minOf(deadline, now + HOLD_FRAME_MILLIS)
    }

    /** Baja el primer dedo en [point], que ha caído en [area]. */
    fun down(point: GesturePoint, area: StartArea): GestureVerdict {
        points.clear()
        points += point
        alive.clear()
        active = true
        start = point
        moved = false
        committed = null
        pinching = false
        pinchStart = 0f
        pinchProgress = 0f
        if (area != StartArea.SYSTEM) {
            alive += Candidate.SEARCH
            if (options.swipeDown) alive += Candidate.NOTIFICATIONS
            if (options.swipeRight) alive += Candidate.TODAY
            if (options.pinch) alive += Candidate.ZONES
            // Sobre un hijo, su toque y su pulsación larga son suyos.
            if (area != StartArea.TAPPED) {
                if (options.hold) alive += Candidate.SETTINGS
                if (options.doubleTap) alive += Candidate.LOCK
            }
        }
        val previous = lastTap
        lastTap = null
        secondTap = Candidate.LOCK in alive && previous != null &&
            point.t - previous.t <= thresholds.doubleTapMillis &&
            distance(point, previous) <= thresholds.doubleTapDistance
        return GestureVerdict.IDLE
    }

    /**
     * El dedo primero está en [point]. [spread] es la distancia entre los dos primeros dedos si hay
     * dos o más apoyados, o `null` si solo hay uno.
     */
    fun move(point: GesturePoint, spread: Float? = null): GestureVerdict {
        if (!active) return GestureVerdict.IDLE
        // Con un gesto de un dedo ya comprometido, un segundo dedo no cambia nada.
        val pinchNow = spread != null && (committed == null || committed == Candidate.ZONES)
        if (pinching || pinchNow) return pinch(spread)
        return single(point)
    }

    /**
     * Pasa el tiempo sin moverse: «mantener» se insinúa poco a poco y se compromete al cumplirse su
     * plazo, el único momento en que vibra.
     */
    fun tick(now: Long): GestureVerdict {
        val deadline = holdDeadline ?: return GestureVerdict.IDLE
        if (now < deadline) return holdHint(now)
        committed = Candidate.SETTINGS
        alive.retainAll(setOf(Candidate.SETTINGS))
        return GestureVerdict(Candidate.SETTINGS, 1f, committed = true, haptic = Haptic.COMMIT, claim = true)
    }

    /** Lo que se ve de «mantener» antes de su plazo: nada hasta el margen, luego crece con el tiempo. */
    private fun holdHint(now: Long): GestureVerdict {
        val deadline = holdDeadline ?: return GestureVerdict.IDLE
        val hintFrom = start.t + HOLD_HINT_MILLIS
        if (now < hintFrom || deadline <= hintFrom) return GestureVerdict.IDLE
        val fraction = ((now - hintFrom).toFloat() / (deadline - hintFrom)).coerceIn(0f, 1f)
        return GestureVerdict(Candidate.SETTINGS, HOLD_HINT_MAX * fraction)
    }

    /** Se levanta el último dedo en [point]: si algo gana, va en [GestureVerdict.fire]. */
    fun up(point: GesturePoint): GestureVerdict {
        if (!active) return GestureVerdict.IDLE
        if (pinching) {
            active = false
            return GestureVerdict(fire = Candidate.ZONES.takeIf { committed == it })
        }
        val last = single(point)
        active = false
        val haptic = last.haptic
        when (val winner = committed) {
            Candidate.SETTINGS -> return GestureVerdict(fire = winner)

            Candidate.SEARCH, Candidate.NOTIFICATIONS, Candidate.TODAY ->
                // La vibración de compromiso ya sonó al pasar el umbral, salvo que pase justo ahora.
                return GestureVerdict(fire = winner, haptic = haptic.takeIf { it == Haptic.COMMIT } ?: Haptic.NONE)

            else -> Unit
        }
        val leader = last.leader
        if (moved && isDirectional(leader) && leader != null && isFastFling(leader)) {
            return GestureVerdict(
                fire = leader,
                haptic = if (haptic == Haptic.COMMIT) Haptic.NONE else Haptic.COMMIT
            )
        }
        if (!moved) return tap(point)
        // Lo que no se comprometió al moverse no hace nada al soltar.
        return GestureVerdict.IDLE
    }

    /** El sistema se ha quedado el gesto (atrás, inicio): nada se ejecuta y nada vibra. */
    fun cancel(): GestureVerdict {
        active = false
        committed = null
        alive.clear()
        lastTap = null
        return GestureVerdict.IDLE
    }

    private fun single(point: GesturePoint): GestureVerdict {
        points += point
        val travelled = distance(point, start)
        if (!moved && travelled > thresholds.slop) {
            moved = true
            // Moverse ya no es un toque ni un mantener, para todo el gesto.
            if (committed != Candidate.SETTINGS) {
                alive.remove(Candidate.SETTINGS)
                alive.remove(Candidate.LOCK)
            }
        }
        if (committed == Candidate.SETTINGS) {
            if (travelled <= thresholds.holdEscape) {
                return GestureVerdict(Candidate.SETTINGS, 1f, committed = true, claim = true)
            }
            // Alejarse después de comprometerse lo deshace; a partir de ahí ya no hace nada.
            committed = null
            alive.clear()
            return GestureVerdict(haptic = Haptic.RELEASE, claim = true)
        }
        if (!moved) return holdHint(point.t)
        val metrics = GestureMetrics.of(points, thresholds.turnStep)
        val direction =
            when {
                metrics.inCone -> if (metrics.dy < 0f) Candidate.SEARCH else Candidate.NOTIFICATIONS
                metrics.dx > 0f && metrics.inHorizontalCone && Candidate.TODAY in alive -> Candidate.TODAY
                else -> null
            }
        return withoutLetter(metrics, direction)
    }

    /** El deslizar se compromete al pasar el umbral y se deshace al volver. */
    private fun withoutLetter(metrics: GestureMetrics, direction: Candidate?): GestureVerdict {
        var haptic = Haptic.NONE
        committed?.let { current ->
            val along = axisProgress(current, metrics)
            if (along < thresholds.uncommit) {
                committed = null
                haptic = Haptic.RELEASE
            }
        }
        if (committed == null && direction != null && direction in alive &&
            axisProgress(direction, metrics) >= thresholds.commit
        ) {
            committed = direction
            // Si en el mismo paso se deshizo uno y se comprometió el contrario, suena solo el nuevo.
            haptic = Haptic.COMMIT
        }
        val leader = committed ?: direction?.takeIf { it in alive }
        val progress = if (leader == null) 0f else axisProgress(leader, metrics) / thresholds.commit
        val travel = if (leader == null) 0f else (axisProgress(leader, metrics) - thresholds.slop).coerceAtLeast(0f)
        return GestureVerdict(
            leader,
            progress,
            committed = committed != null,
            haptic = haptic,
            claim = true,
            travel = travel
        ).clamped()
    }

    private fun isDirectional(candidate: Candidate?): Boolean =
        candidate == Candidate.SEARCH || candidate == Candidate.NOTIFICATIONS || candidate == Candidate.TODAY

    private fun axisProgress(candidate: Candidate, metrics: GestureMetrics): Float = when (candidate) {
        Candidate.SEARCH -> -metrics.dy
        Candidate.NOTIFICATIONS -> metrics.dy
        Candidate.TODAY -> metrics.dx
        else -> 0f
    }

    private fun axisDelta(candidate: Candidate, from: GesturePoint, to: GesturePoint): Float = when (candidate) {
        Candidate.SEARCH -> from.y - to.y
        Candidate.NOTIFICATIONS -> to.y - from.y
        Candidate.TODAY -> to.x - from.x
        else -> 0f
    }

    /** Un fling corto (>= uncommit) a >= flingVelocity y sin retroceso al final compromete al soltar. */
    private fun isFastFling(direction: Candidate): Boolean {
        if (points.size < 2) return false
        val end = points.last()
        val axisTotal = axisDelta(direction, start, end)
        if (axisTotal < thresholds.uncommit) return false
        val samples = points.map { point -> axisDelta(direction, start, point) to point.t }
        return isAxisFling(samples, end.t, thresholds.flingStepMin, thresholds.flingVelocity)
    }

    private fun tap(point: GesturePoint): GestureVerdict {
        if (Candidate.LOCK !in alive || point.t - start.t >= thresholds.holdMillis) return GestureVerdict.IDLE
        if (secondTap) return GestureVerdict(fire = Candidate.LOCK, haptic = Haptic.COMMIT)
        lastTap = point
        return GestureVerdict.IDLE
    }

    private fun pinch(spread: Float?): GestureVerdict {
        if (!pinching) {
            pinching = true
            // Dos dedos antes de comprometer nada: solo queda el pellizco.
            alive.retainAll(setOf(Candidate.ZONES))
            committed = null
            pinchStart = 0f
        }
        if (Candidate.ZONES !in alive) return GestureVerdict(claim = true)
        var haptic = Haptic.NONE
        if (spread == null) {
            // Se ha levantado un dedo: el siguiente par mide desde donde caiga, salvo que ya esté comprometido.
            if (committed == null) pinchStart = 0f
        } else if (pinchStart == 0f) {
            if (committed == null) pinchStart = spread
        } else if (pinchStart >= thresholds.pinchMinDistance) {
            val ratio = spread / pinchStart
            pinchProgress = ((1f - ratio) / (1f - PINCH_IN_RATIO)).coerceIn(0f, 1f)
            if (committed == null && ratio <= PINCH_IN_RATIO) {
                committed = Candidate.ZONES
                haptic = Haptic.COMMIT
            } else if (committed == Candidate.ZONES && ratio >= PINCH_RELEASE_RATIO) {
                committed = null
                haptic = Haptic.RELEASE
            }
        }
        return GestureVerdict(
            Candidate.ZONES,
            pinchProgress,
            committed = committed == Candidate.ZONES,
            haptic = haptic,
            claim = true
        )
    }

    private fun GestureVerdict.clamped() = copy(progress = progress.coerceIn(0f, 1f))

    private fun distance(a: GesturePoint, b: GesturePoint) = hypot(a.x - b.x, a.y - b.y)
}
