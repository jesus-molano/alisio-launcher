package dev.jesusmolano.alisio.core.theme

/** Cuánta saturación conserva el acento en la calma de noche: se apaga sin volverse un gris. */
const val CALM_SATURATION = 0.35f

/**
 * El acento de la escena Noche: el tono de la noche ([nightTone]) con poca saturación y, después,
 * [legibleAccent] con [text] encima. Un gris sin más se confundiría con el texto secundario y podría
 * dejar el botón principal por debajo de 4,5:1 (DISENO §2.5).
 */
fun calmAccent(nightTone: Int, text: Int): Int {
    val hsv = hsvOf(nightTone)
    return legibleAccent(hsv.copy(saturation = hsv.saturation * CALM_SATURATION).toArgb(), text)
}
