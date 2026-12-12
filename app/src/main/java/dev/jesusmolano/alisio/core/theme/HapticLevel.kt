package dev.jesusmolano.alisio.core.theme

/** Las vibraciones del vocabulario de Alisio (`AlisioHaptics`), por su significado. */
enum class HapticKind { STEP, DONE, LIMIT, THRESHOLD, DRAG_START, HOLD, SELECT, TOGGLE }

/**
 * Cuánto vibra Alisio; se aplica además del ajuste de vibración táctil del sistema, que manda siempre.
 * [NORMAL] es el de siempre. [id] es lo que se guarda.
 */
enum class HapticLevel(val id: String) {
    OFF("off"),
    SOFT("soft"),
    NORMAL("normal"),
    STRONG("strong");

    /**
     * Si [kind] vibra con este nivel. Suave deja solo lo que confirma un toque (elegir, un interruptor,
     * un paso y el final de un gesto): los avisos de arrastre, umbral y límite callan.
     */
    fun allows(kind: HapticKind): Boolean = when (this) {
        OFF -> false
        SOFT -> kind in SOFT_KINDS
        NORMAL, STRONG -> true
    }

    /**
     * Si los toques ligeros (un paso, elegir) van con un clic firme en lugar del tic fino. Android no
     * deja subir la fuerza de una vibración táctil: Fuerte cambia el tic por uno más marcado.
     */
    val firmTicks: Boolean get() = this == STRONG

    /** Si los toques ligeros van con el tic más fino que tenga el sistema. */
    val lightTicks: Boolean get() = this == SOFT

    companion object {
        fun parse(id: String?): HapticLevel = entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

private val SOFT_KINDS = setOf(HapticKind.STEP, HapticKind.DONE, HapticKind.SELECT, HapticKind.TOGGLE)
