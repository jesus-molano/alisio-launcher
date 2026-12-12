package dev.jesusmolano.alisio.core.ai

import dev.jesusmolano.alisio.core.text.normalize
import kotlin.math.max
import kotlin.math.roundToInt

/** Las dos tareas de una imagen copiada: los chips «Describir» y «Sacar el texto». */
val IMAGE_TASKS: Set<GeminiTask> = setOf(GeminiTask.IMAGE_DESCRIBE, GeminiTask.IMAGE_TEXT)

/**
 * El lado mayor al que se reduce una imagen antes de pasársela a Nano. ML Kit la reduce por su cuenta;
 * esto solo ahorra memoria al decodificar una captura de 3.000 px. Es una elección propia, no una cifra
 * publicada por ML Kit.
 */
const val IMAGE_MAX_SIDE = 1_024

/**
 * El texto que acompaña a la imagen en la petición multimodal de [task] (una de [IMAGE_TASKS]; otra
 * lanza `IllegalArgumentException`). En inglés, que Nano sigue mejor. Describir contesta en el idioma
 * de [language]; sacar el texto lo copia tal cual, sin traducir ni corregir.
 */
fun imagePrompt(task: GeminiTask, language: String): String = when (task) {
    GeminiTask.IMAGE_DESCRIBE ->
        "Describe this image in 1-2 short sentences in the language with code '$language'. Say what it is " +
            "(a receipt, a chat, a map, a ticket...) and its key facts. Plain text only, no markdown, no preamble."

    GeminiTask.IMAGE_TEXT ->
        "Transcribe all the text in this image exactly as written, keeping line breaks. Do not translate, " +
            "correct, summarize or add anything. No preamble. If there is no text, reply with an empty line."

    else -> throw IllegalArgumentException("$task no es una tarea de imagen")
}

// Lo que dice Nano cuando no ve texto aunque se le pida una línea vacía. Solo cuenta si es toda la
// salida: «No text» dentro de una transcripción larga es del cartel.
private val NoText =
    Regex(
        """^(\(|\[)?\s*(there is |there's )?(no|none)( visible| readable)? text""" +
            """( in (this|the) image)?\s*(\)|])?\.?$|""" +
            """^(\(|\[)?\s*no hay texto( visible| legible)?( en (esta|la) imagen)?\s*(\)|])?\.?$"""
    )

/**
 * Limpia la salida de «Sacar el texto»: quita las vallas de código y una primera línea de preámbulo
 * («Here is the text in the image:»), igual que `cleanRewrite`, y respeta los saltos de línea. Da `null`
 * si no queda nada o si Nano solo dice que no hay texto: la tarjeta lo dice con sus palabras.
 */
fun cleanTranscript(raw: String): String? {
    val text = stripPreamble(nanoOutput(raw, Output.VERBATIM)).trim()
    if (text.isEmpty()) return null
    return text.takeUnless { NoText.matches(normalize(text)) }
}

/**
 * El tamaño al que decodificar una imagen de [width] × [height] para que su lado mayor no pase de
 * [maxSide], con la misma proporción. Una imagen ya pequeña se queda como está; ningún lado baja de 1.
 */
fun imageTarget(width: Int, height: Int, maxSide: Int = IMAGE_MAX_SIDE): Pair<Int, Int> {
    val longest = max(width, height)
    if (width <= 0 || height <= 0 || longest <= maxSide) return width.coerceAtLeast(1) to height.coerceAtLeast(1)
    val scale = maxSide.toDouble() / longest
    return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
}
