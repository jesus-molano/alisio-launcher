package dev.jesusmolano.alisio.core.dock

/** Prefijo de la clave de dueño de un gesto al deslizar sobre la pila de un hueco del dock. */
const val STACK_SWIPE_PREFIX = "stack:"

/** Clave estable mientras la pila siga en [position]: no choca con ninguna `AppKey`. */
fun stackSwipeOwner(position: Int): String = "$STACK_SWIPE_PREFIX$position"

/** Posición de la pila si [owner] pertenece a una pila del dock; `null` si es una app u otro texto. */
fun swipeOwnerStackSlot(owner: String): Int? {
    if (!owner.startsWith(STACK_SWIPE_PREFIX)) return null
    return owner.removePrefix(STACK_SWIPE_PREFIX).toIntOrNull()?.takeIf { it >= 0 }
}

/** Indica si [owner] identifica una pila del dock en lugar de una app. */
fun isStackSwipeOwner(owner: String): Boolean = swipeOwnerStackSlot(owner) != null

/**
 * Actualiza [owner] tras mover huecos del dock según [moves] (`dockMoves`). Las claves de app y los
 * huecos fuera del tramo no cambian.
 */
fun remapSwipeOwner(owner: String, moves: Map<Int, Int>): String {
    val slot = swipeOwnerStackSlot(owner) ?: return owner
    return moves[slot]?.let(::stackSwipeOwner) ?: owner
}
