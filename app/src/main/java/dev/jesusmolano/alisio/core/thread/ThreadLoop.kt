package dev.jesusmolano.alisio.core.thread

import kotlin.math.abs

/**
 * Cómo se acopla el lazo de la barra de deshacer al hilo compartido ([ThreadRoute]) en la pantalla visible.
 */
enum class UndoThreadDock {
    /** Sin hilo visible debajo (Ajustes, pausa, aviso, Trazo abierto o en medio de una transición). */
    STANDALONE,

    /** Borde derecho con esquina inferior hacia la izquierda (Inicio con píldora, Zonas, Búsqueda). */
    RIGHT_LINE,

    /** Borde derecho sin esquina inferior visible (Inicio sin píldora de búsqueda). */
    RIGHT_RAIL,

    /** Borde izquierdo con esquina inferior hacia la derecha (Hoy con notas). */
    LEFT_LINE,

    /** Borde izquierdo sin esquina inferior visible (Hoy sin notas). */
    LEFT_RAIL
}

/** Fracción inicial de la animación reservada para recoger el rabillo o la cola antes de abrir el lazo. */
const val UNDO_TAIL_PHASE = 0.14f

private const val END_EPS = 0.001f

/** Tramo final del recorrido del hilo que debe pintarse tras ceder el hueco a la barra de deshacer. */
data class ThreadCut(val from: Float, val to: Float)

/** Radio cuadrático de esquina del lazo de deshacer, acotado para no cruzarse en lazos bajos o estrechos. */
fun undoLoopCorner(width: Float, height: Float, corner: Float): Float =
    minOf(corner, width / 2f, height / 2f).coerceAtLeast(0f)

/**
 * Decide si la barra de deshacer puede fundirse con el hilo en este instante y qué borde le sirve de ancla.
 * Durante transiciones, con Trazo abierto o con el hilo en otra altura se dibuja como lazo autónomo.
 */
fun undoThreadDock(
    threadVisible: Boolean,
    today: Float,
    zones: Float,
    search: Float,
    traceOpen: Float,
    tracePull: Float,
    threadBottom: Float,
    undoBottom: Float,
    viewportHeight: Float,
    tolerance: Float
): UndoThreadDock {
    if (!threadVisible || traceOpen > 0f || tracePull != 0f) return UndoThreadDock.STANDALONE
    val todaySettled = today <= END_EPS || today >= 1f - END_EPS
    val zonesSettled = zones <= END_EPS || zones >= 1f - END_EPS
    val searchSettled = search <= END_EPS || search >= 1f - END_EPS
    if (!todaySettled || !zonesSettled || !searchSettled) return UndoThreadDock.STANDALONE

    val railOffscreen = threadBottom > viewportHeight && threadBottom > undoBottom + tolerance
    return if (today <= END_EPS) {
        when {
            abs(threadBottom - undoBottom) <= tolerance -> UndoThreadDock.RIGHT_LINE
            railOffscreen && search <= END_EPS && zones <= END_EPS -> UndoThreadDock.RIGHT_RAIL
            else -> UndoThreadDock.STANDALONE
        }
    } else {
        when {
            abs(threadBottom - undoBottom) <= tolerance -> UndoThreadDock.LEFT_LINE
            railOffscreen -> UndoThreadDock.LEFT_RAIL
            else -> UndoThreadDock.STANDALONE
        }
    }
}

/** Fracción restante del rabillo o cola del hilo: 1 en reposo, 0 al concluir [UNDO_TAIL_PHASE]. */
fun undoTailFraction(progress: Float): Float = 1f - smoothStep(progress / UNDO_TAIL_PHASE)

/** Avance del arco superior del lazo: 0 durante [UNDO_TAIL_PHASE], 1 al abrirse del todo. */
fun undoArchFraction(progress: Float): Float = smoothStep((progress - UNDO_TAIL_PHASE) / (1f - UNDO_TAIL_PHASE))

/** Alfa del relleno y del texto del lazo; en modos acoplados espera a que se recoja la cola del hilo. */
fun undoContentAlpha(progress: Float, dock: UndoThreadDock): Float = if (dock == UndoThreadDock.STANDALONE) {
    progress.coerceIn(0f, 1f)
} else {
    ((progress - UNDO_TAIL_PHASE) / (1f - UNDO_TAIL_PHASE)).coerceIn(0f, 1f)
}

/**
 * Recorta el tramo `[from, to]` de `HomeThread` para ceder sin doble trazo el espacio ocupado por el lazo.
 *
 * @param head longitud del recorrido hasta el final de la bajada por el borde derecho.
 * @param climb longitud del recorrido al inicio de la subida por el borde izquierdo (rama de Hoy).
 * @param seamOverlap pequeño solape en píxeles para evitar grietas subpíxel en la unión recta.
 */
fun trimThreadForUndo(
    dock: UndoThreadDock,
    progress: Float,
    from: Float,
    to: Float,
    head: Float,
    climb: Float,
    railTop: Float,
    railBottom: Float,
    viewportHeight: Float,
    undoTop: Float,
    undoBottom: Float,
    undoCorner: Float,
    seamOverlap: Float
): ThreadCut {
    if (progress <= 0f || dock == UndoThreadDock.STANDALONE || railBottom <= railTop) return ThreadCut(from, to)
    val tail = undoTailFraction(progress)
    val joinY = (undoTop + undoCorner).coerceIn(railTop, railBottom)
    val bottomTurnY = (undoBottom - undoCorner).coerceIn(joinY, railBottom)
    val extra = seamOverlap.coerceIn(0f, (bottomTurnY - joinY).coerceAtLeast(0f))
    return when (dock) {
        UndoThreadDock.STANDALONE -> ThreadCut(from, to)

        UndoThreadDock.RIGHT_LINE -> {
            val joinLen = (head - (railBottom - joinY) + extra).coerceAtLeast(0f)
            ThreadCut(from, minOf(to, joinLen))
        }

        UndoThreadDock.RIGHT_RAIL -> {
            val targetLen =
                if (tail > 0f) {
                    val visibleEndY = viewportHeight.coerceIn(bottomTurnY, railBottom)
                    val targetY = bottomTurnY + (visibleEndY - bottomTurnY) * tail
                    (head - (railBottom - targetY)).coerceAtLeast(0f)
                } else {
                    (head - (railBottom - joinY) + extra).coerceAtLeast(0f)
                }
            ThreadCut(from, minOf(to, targetLen))
        }

        UndoThreadDock.LEFT_LINE -> {
            val joinLen = (climb - (joinY + extra)).coerceAtLeast(0f)
            ThreadCut(maxOf(from, joinLen), to)
        }

        UndoThreadDock.LEFT_RAIL -> {
            val targetLen =
                if (tail > 0f) {
                    val visibleEndY = viewportHeight.coerceIn(bottomTurnY, railBottom)
                    val targetY = bottomTurnY + (visibleEndY - bottomTurnY) * tail
                    (climb - targetY).coerceAtLeast(0f)
                } else {
                    (climb - (joinY + extra)).coerceAtLeast(0f)
                }
            ThreadCut(maxOf(from, targetLen), to)
        }
    }
}

private fun smoothStep(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
