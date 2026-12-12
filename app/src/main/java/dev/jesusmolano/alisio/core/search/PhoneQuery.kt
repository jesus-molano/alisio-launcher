package dev.jesusmolano.alisio.core.search

import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.clip.detectPhone

/**
 * Cifras que bastan para decir que dos teléfonos son el mismo: las de un móvil español sin prefijo.
 * Así «+34 600 12 34 56», «0034600123456» y «600123456» son el mismo número.
 */
const val PHONE_MATCH_DIGITS = 9

// Solo cifras, espacios y un «+» delante: así se teclea un número, y no es una cuenta.
private val PLAIN_NUMBER = Regex("""^\+?[\d ]+$""")

/**
 * Lo escrito en la barra como teléfono que marcar, o `null`. Usa las reglas de lo copiado
 * ([detectPhone]): entre 9 y 15 cifras (8 con «+»), con espacios, guiones, puntos o paréntesis.
 *
 * @param calculated si lo escrito también se lee como cuenta. Entonces solo gana el teléfono si se
 *   ha tecleado como número, sin guiones ni paréntesis («+34600123456»); «600-12-34-56» sigue siendo
 *   una resta, porque la cuenta va antes que todo lo demás en la barra.
 */
fun dialable(query: String, calculated: Boolean): ClipContent.Phone? {
    val text = query.trim()
    val phone = detectPhone(text) ?: return null
    return if (calculated && !PLAIN_NUMBER.matches(text)) null else phone
}

/**
 * Si [a] y [b] son el mismo teléfono escrito de dos formas. Se comparan solo las cifras: las últimas
 * [PHONE_MATCH_DIGITS] si los dos llegan a tantas (el prefijo del país puede ir o no) y, si alguno es
 * más corto, todas.
 */
fun samePhone(a: String, b: String): Boolean {
    val left = a.filter(Char::isDigit)
    val right = b.filter(Char::isDigit)
    if (left.isEmpty() || right.isEmpty()) return false
    if (left.length >= PHONE_MATCH_DIGITS && right.length >= PHONE_MATCH_DIGITS) {
        return left.takeLast(PHONE_MATCH_DIGITS) == right.takeLast(PHONE_MATCH_DIGITS)
    }
    return left == right
}

/** Quiénes de [people] tienen [number] entre sus teléfonos ([phonesOf]), en el orden de [people]. */
fun <P> ownersOf(number: String, people: List<P>, phonesOf: (P) -> List<String>): List<P> =
    people.filter { person -> phonesOf(person).any { samePhone(it, number) } }
