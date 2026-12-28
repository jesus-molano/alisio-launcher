package dev.jesusmolano.alisio.core.theme

// Vecinos del tono del acento, en grados, y lo claro que es cada uno. Van salteados: dos seguidos se
// distinguen a la vez por el tono y por la luz.
private val HUE_SHIFTS = floatArrayOf(-12f, 5f, -5f, 12f)
private val LUMINANCES = doubleArrayOf(0.05, 0.12, 0.075, 0.15)

// Un acento pastel da un fondo apagado al oscurecerlo: se satura algo, sin llegar a estridente.
private const val SATURATE = 1.35f
private const val MAX_SATURATION = 0.7f
private const val SEARCH_STEPS = 16

/** Las tintas de las carátulas de Hoy: cuatro tonos hermanos de [accent] en los que se lee el blanco. */
fun coverInks(accent: Int): List<Int> {
    val base = hsvOf(accent)
    val saturation = (base.saturation * SATURATE).coerceAtMost(MAX_SATURATION)
    return HUE_SHIFTS.mapIndexed { index, shift -> withLuminance(base.hue + shift, saturation, LUMINANCES[index]) }
}

/** A igual brillo un amarillo es mucho más claro que un azul, así que se busca el que da [luminance]. */
private fun withLuminance(hue: Float, saturation: Float, luminance: Double): Int {
    var low = 0f
    var high = 1f
    repeat(SEARCH_STEPS) {
        val middle = (low + high) / 2
        if (relativeLuminance(Hsv(hue, saturation, middle).toArgb()) < luminance) low = middle else high = middle
    }
    return Hsv(hue, saturation, low).toArgb()
}
