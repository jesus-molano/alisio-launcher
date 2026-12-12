package dev.jesusmolano.alisio.core.theme

/**
 * Cómo se mueve Alisio (docs/DISENO.md §2.7). [SERENE] es el de siempre: fundidos cortos y una subida
 * de 12 dp. [EXPRESSIVE] lo elige el dueño: muelles con un rebote leve y una subida mayor. Ninguno
 * anima en bucle. [id] es lo que se guarda.
 */
enum class MotionStyle(val id: String) {
    SERENE("serene"),
    EXPRESSIVE("expressive");

    /** Lo que sube al entrar una pantalla o una página, en dp. */
    val enterRiseDp: Int get() = if (this == EXPRESSIVE) EXPRESSIVE_RISE_DP else SERENE_RISE_DP

    /** Cuánto encoge un icono pulsado; en Expresivo algo más, para que el rebote al soltar se note. */
    val pressedScale: Float get() = if (this == EXPRESSIVE) EXPRESSIVE_PRESSED_SCALE else SERENE_PRESSED_SCALE

    companion object {
        fun parse(id: String?): MotionStyle = entries.firstOrNull { it.id == id } ?: SERENE
    }
}

private const val SERENE_RISE_DP = 12
private const val EXPRESSIVE_RISE_DP = 24
private const val SERENE_PRESSED_SCALE = 0.94f
private const val EXPRESSIVE_PRESSED_SCALE = 0.92f
