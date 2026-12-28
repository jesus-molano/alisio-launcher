package dev.jesusmolano.alisio.core.today

import kotlin.math.PI
import kotlin.math.sin

/**
 * El dibujo de la carátula de una mezcla: la línea de Alisio la cruza de lado a lado y ondula como suena.
 * Entra y sale siempre por el medio, así que varias seguidas se leen como una sola línea.
 *
 * @property cycles las ondas que caben, en medias vueltas: lento o rápido.
 * @property height lo que se aparta del medio en su punto más alto, sobre el alto de la carátula.
 */
data class MoodWave(val cycles: Int, val height: Float, val swell: Swell) {
    /** Dónde va la onda más alta. */
    enum class Swell { EVEN, CENTER, RISING }

    /** Cuánto se aparta del medio en [t], de 0 a 1 a lo ancho. */
    fun at(t: Float): Float {
        val edge = sin(PI * t).toFloat()
        val envelope =
            when (swell) {
                Swell.EVEN -> edge.coerceAtLeast(0f).let { 1f - (1f - it) * (1f - it) }
                Swell.CENTER -> edge * edge * edge
                Swell.RISING -> edge * (t * RISE).coerceAtMost(1f)
            }
        return height * envelope * sin(PI * cycles * t).toFloat()
    }

    private companion object {
        const val RISE = 1.4f
    }
}

private val CALM = listOf("chill", "calm", "ambient", "lofi", "sunset", "coffee", "acoustic", "night", "sleep", "relax")
private val FOCUS = listOf("focus", "deep", "instrumental", "study", "coding", "concentr", "piano")
private val LIVELY = listOf("upbeat", "energy", "hits", "workout", "party", "dance", "rock", "road", "driving", "gym")

/** La onda de [mood] por las palabras de su búsqueda, que también escribe Gemini. Siempre la misma. */
fun moodWave(mood: MoodPlaylist): MoodWave {
    val words = "${mood.query} ${mood.customLabel.orEmpty()}".lowercase()
    // Dos mezclas del mismo tipo no salen iguales.
    val turn = (words.hashCode() and Int.MAX_VALUE) % 2
    return when {
        LIVELY.any(words::contains) -> MoodWave(cycles = 9 + turn * 2, height = 0.34f, swell = MoodWave.Swell.EVEN)
        FOCUS.any(words::contains) -> MoodWave(cycles = 7 + turn * 2, height = 0.36f, swell = MoodWave.Swell.CENTER)
        CALM.any(words::contains) -> MoodWave(cycles = 2 + turn, height = 0.2f, swell = MoodWave.Swell.EVEN)
        else -> MoodWave(cycles = 5 + turn, height = 0.32f, swell = MoodWave.Swell.RISING)
    }
}
