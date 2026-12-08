package dev.jesusmolano.alisio.core.command

import dev.jesusmolano.alisio.core.extras.parseClockCommand
import dev.jesusmolano.alisio.core.text.normalize

// Los prefijos que piden poner algo. Se buscan sobre lo escrito tal cual (sin normalizar) para poder
// devolver la consulta con sus tildes y mayúsculas: llega a la app de música tal como se escribió.
// «♪» va aparte porque no necesita espacio detrás.
private val MUSIC_PREFIX =
    Regex("""^\s*(?:(?:pon|ponme|poner|escuchar|escucha|play|listen\s+to)\s+|♪\s*)""", RegexOption.IGNORE_CASE)

// Prefijo y «música» que [isMusicCommand] no recoge («♪ música», «escucha music»): también es
// reanudar, no buscar la palabra «música».
private val MUSIC_WORDS = setOf("musica", "music")

// Las palabras con las que empieza una orden del reloj (las de `parseClockCommand`). Con ellas
// delante, «pon alarma» o «pon temporizador mañana» son un error al pedir el reloj, no un artista.
private val CLOCK_WORDS = setOf("alarma", "alarm", "despertador", "temporizador", "timer")

private val SPACES = Regex("""\s+""")

/**
 * Lee «pon godsmack», «play Godsmack» o «♪ héroes del silencio» y devuelve lo que hay que buscar en
 * la app de música, con sus tildes y mayúsculas. Devuelve `null` si no lleva prefijo, si no queda
 * nada detrás o si lo escrito ya es otra orden:
 * - «pon música» es reanudar ([isMusicCommand]), no buscar «música»;
 * - «pon alarma 7» es el reloj ([parseClockCommand] solo la lee si «alarma» va primero);
 * - «pon wifi» y «pon linterna» son el teléfono ([parsePhoneCommand] toma «pon» como encender).
 *
 * @param readsAsOther las órdenes que no se pueden comprobar aquí, como la agenda; recibe el resto
 * sin el prefijo y devuelve `true` si ese resto ya es otra orden.
 */
fun parseMusicSearch(input: String, readsAsOther: (String) -> Boolean = { false }): String? {
    if (isMusicCommand(input)) return null
    val prefix = MUSIC_PREFIX.find(input) ?: return null
    val rest = input.substring(prefix.range.last + 1).replace(SPACES, " ").trim()
    if (rest.isEmpty()) return null
    val plain = normalize(rest)
    return when {
        plain in MUSIC_WORDS -> null
        firstWord(plain) in CLOCK_WORDS -> null
        parseClockCommand(rest) != null -> null
        parsePhoneCommand(input) != null || parsePhoneCommand(rest) != null -> null
        readsAsOther(rest) -> null
        else -> rest
    }
}

/**
 * Si lo escrito empieza por un prefijo de música («pon », «play », «♪»), aunque [parseMusicSearch]
 * lo rechace. Sirve para no ofrecer como música una orden que se ha cedido a otra parte a propósito:
 * «pon alarma 7» no se busca en la app de música.
 */
fun hasMusicPrefix(input: String): Boolean = MUSIC_PREFIX.containsMatchIn(input)

/**
 * Si la búsqueda de música debe ganar al mejor resultado de la barra. No gana cuando el nombre de
 * ese resultado empieza por todo lo escrito: «Play Store» es la app Play Store, no buscar «Store»,
 * y mientras se escribe («play sto») Enter tiene que seguir abriendo la app.
 *
 * @param bestTitle el nombre del mejor resultado; `null` si no hay ninguno.
 */
fun musicSearchWins(input: String, bestTitle: String?): Boolean {
    if (bestTitle == null) return true
    return !comparable(bestTitle).startsWith(comparable(input))
}

// «pon la alarma a las 7» o «play the alarm» también piden el reloj: el artículo no cuenta.
private val LEADING_ARTICLES = setOf("la", "el", "una", "un", "the", "an", "a")

private fun firstWord(plain: String): String {
    val words = plain.split(' ')
    return if (words.size > 1 && words[0] in LEADING_ARTICLES) words[1] else words[0]
}

private fun comparable(text: String): String = normalize(text).replace(SPACES, " ")
