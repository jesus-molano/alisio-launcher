package dev.jesusmolano.alisio.core.search

import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.jsonObject
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.text.normalize

/**
 * La categoría que una app declara en Android (`ApplicationInfo.category`), sin Android: la convierte
 * `data/apps`. Muchas apps no declaran ninguna ([UNDEFINED]) y aun así se mandan a Nano, que conoce
 * muchas por su nombre y su paquete.
 *
 * @param word lo que lee Nano en la lista; vacío si no hay categoría.
 */
enum class AppCategory(val word: String) {
    GAME("game"),
    AUDIO("audio"),
    VIDEO("video"),
    IMAGE("image"),
    SOCIAL("social"),
    NEWS("news"),
    MAPS("maps"),
    PRODUCTIVITY("productivity"),
    ACCESSIBILITY("accessibility"),
    UNDEFINED("")
}

/**
 * Lo que Nano ve de una app para «Buscar apps». [id] es un número corto que la barra le da: Nano lo
 * devuelve en vez del paquete, así no puede inventarse una app; como mucho elige mal entre las reales.
 *
 * @param unsuggested el sistema pide no sugerirla (`hideFromSuggestions`).
 */
data class AppFacts(
    val id: Int,
    val label: String,
    val packageName: String,
    val category: AppCategory = AppCategory.UNDEFINED,
    val hidden: Boolean = false,
    val suspended: Boolean = false,
    val unsuggested: Boolean = false
)

/** Palabras que bastan para que lo escrito describa lo que hace una app y no sea su nombre. */
private const val FIND_APPS_MIN_WORDS = 2

/**
 * Cuántas apps se mandan a Nano como mucho. Los paquetes se trocean en muchos tokens: 80 líneas caben
 * con holgura en los 4.000 tokens de Nano; si aun así no caben, [fewerCandidates] recorta más.
 */
const val FIND_APPS_MAX_CANDIDATES = 80

/** Cuántas apps propone Nano como mucho: las filas de una sección de la barra. */
const val FIND_APPS_MAX_RESULTS = 5

// Por debajo de esto ya no se recorta: la lista dejaría fuera casi todo y la respuesta no valdría.
private const val FIND_APPS_MIN_CANDIDATES = 20

// Recortar de cuarto en cuarto llega a la mitad en dos o tres pasos sin tirar más de lo necesario.
private const val SHRINK_NUMERATOR = 3
private const val SHRINK_DENOMINATOR = 4

// Un nombre de app largo no aporta más a Nano y gasta tokens.
private const val LABEL_MAX_CHARS = 40
private const val QUERY_MAX_CHARS = 200

private val Words = Regex("""[\p{L}\p{N}]+""")

// Saltos de línea y barras romperían el formato «id|nombre|paquete|categoría» de la lista.
private val ListBreakers = Regex("""[|\r\n]+""")

/**
 * Las palabras (normalizadas, en español y en inglés) que apuntan a una categoría. Solo ordenan las
 * candidatas cuando hay más de [FIND_APPS_MAX_CANDIDATES]: las que encajan entran primero.
 */
private val CategoryWords: Map<String, AppCategory> =
    buildMap {
        listOf(
            "foto", "fotos", "imagen", "imagenes", "editar", "camara", "galeria", "escanear", "escaner",
            "photo", "photos", "picture", "pictures", "image", "images", "edit", "camera", "gallery", "scan"
        ).forEach { put(it, AppCategory.IMAGE) }
        listOf(
            "mapa", "mapas", "ruta", "rutas", "navegar", "gps", "llegar", "direccion",
            "map", "maps", "route", "navigate", "directions"
        ).forEach { put(it, AppCategory.MAPS) }
        listOf(
            "musica", "cancion", "canciones", "podcast", "podcasts", "radio", "audio", "grabar",
            "music", "song", "songs", "record"
        ).forEach { put(it, AppCategory.AUDIO) }
        listOf("video", "videos", "pelicula", "peliculas", "series", "movie", "movies", "film")
            .forEach { put(it, AppCategory.VIDEO) }
        listOf("juego", "juegos", "jugar", "game", "games", "play").forEach { put(it, AppCategory.GAME) }
        listOf("noticias", "periodico", "news", "newspaper").forEach { put(it, AppCategory.NEWS) }
        listOf("chat", "chatear", "amigos", "social", "friends", "message", "mensajes")
            .forEach { put(it, AppCategory.SOCIAL) }
        listOf(
            "documento", "documentos", "pdf", "nota", "notas", "tareas", "calendario", "hoja", "correo",
            "document", "documents", "note", "notes", "tasks", "calendar", "spreadsheet", "mail", "email"
        ).forEach { put(it, AppCategory.PRODUCTIVITY) }
    }

/**
 * Si la barra ofrece «Buscar apps que sirvan» para [query]: solo cuando no se encuentra nada
 * ([fallback]) y lo escrito tiene dos palabras o más, porque una sola suele ser el nombre de una app
 * que no está. Nunca pide nada: la oferta solo se toca.
 */
fun offersFindApps(query: String, fallback: Boolean): Boolean =
    fallback && Words.findAll(query).count() >= FIND_APPS_MIN_WORDS

/**
 * Las apps que se mandan a Nano para [query]. Nunca entran las ocultas, las que están en pausa ni las
 * que el sistema pide no sugerir, aunque el candado esté abierto: Nano no las ve y la barra no las
 * delata. Con más de [max], entran primero las de la categoría que apuntan las palabras de [query];
 * el resto conserva su orden.
 */
fun appCandidates(query: String, apps: List<AppFacts>, max: Int = FIND_APPS_MAX_CANDIDATES): List<AppFacts> {
    val visible = apps.filter { !it.hidden && !it.suspended && !it.unsuggested }
    if (visible.size <= max) return visible
    val wanted = Words.findAll(normalize(query)).mapNotNull { CategoryWords[it.value] }.toSet()
    // sortedBy es estable: dentro de cada grupo se queda el orden de la lista (el alfabético).
    return visible.sortedBy { if (it.category in wanted) 0 else 1 }.take(max)
}

/**
 * La lista más corta que se prueba cuando la de antes no cabe en el contexto de Nano (lo mide
 * `GeminiNano.fits` con `countTokens`): tres cuartos de [candidates]. `null` si ya es tan corta que
 * recortar más dejaría fuera casi todo.
 */
fun fewerCandidates(candidates: List<AppFacts>): List<AppFacts>? {
    if (candidates.size <= FIND_APPS_MIN_CANDIDATES) return null
    val size = (candidates.size * SHRINK_NUMERATOR / SHRINK_DENOMINATOR).coerceAtLeast(FIND_APPS_MIN_CANDIDATES)
    return candidates.take(size)
}

/**
 * Lo que se pide a Nano: lo escrito y una línea por app, `12|Snapseed|com.niksoftware.snapseed|image`.
 * Devuelve solo los ids en JSON ([parseAppIds]). Va en inglés, que Nano sigue mejor; lo escrito puede
 * estar en cualquier idioma.
 */
fun findAppsPrompt(query: String, candidates: List<AppFacts>): String = buildString {
    val text = query.trim().take(QUERY_MAX_CHARS).replace(ListBreakers, " ")
    append("The user is looking for an installed app that can do this: \"")
    append(text)
    append("\". Below are the installed apps, one per line as id|name|package|category. ")
    append("Choose at most $FIND_APPS_MAX_RESULTS that can really do it, best first. ")
    append("Output only JSON, no prose and no markdown: {\"ids\":[12,3]}. If none fits, {\"ids\":[]}. ")
    append("Never output an id that is not in the list.\n\nApps:")
    candidates.forEach { app ->
        val label = app.label.replace(ListBreakers, " ").trim().take(LABEL_MAX_CHARS)
        append("\n${app.id}|$label|${app.packageName}|${app.category.word}")
    }
}

/**
 * Lee la respuesta de Nano a [findAppsPrompt]: los ids que están en [candidates], sin repetir, en su
 * orden y como mucho [FIND_APPS_MAX_RESULTS]. Lo que no es un entero de la lista se descarta. `null` si
 * la salida no es un objeto con la lista `ids`: entonces no ha respondido, que no es lo mismo que «no
 * sirve ninguna» (la lista vacía).
 */
fun parseAppIds(raw: String, candidates: List<AppFacts>): List<Int>? {
    val ids = jsonObject(raw)?.get("ids") as? List<*> ?: return null
    val allowed = candidates.mapTo(HashSet()) { it.id }
    return ids.asSequence()
        .mapNotNull { (it as? Double)?.takeIf { n -> n % 1.0 == 0.0 }?.toInt() }
        .filter { it in allowed }
        .distinct()
        .take(FIND_APPS_MAX_RESULTS)
        .toList()
}

// FNV-1a de 64 bits: estable entre arranques, al contrario que `hashCode` de un objeto cualquiera.
private const val FNV_OFFSET = -0x340d631b7bdddcdbL
private const val FNV_PRIME = 0x100000001b3L

/**
 * Una huella de las apps que puede ver Nano (id, paquete y nombre; las ocultas, en pausa o que no se
 * sugieren no cuentan), sin importar el orden de [apps]. Va en la clave de la caché de respuestas:
 * instalar, quitar, renombrar u ocultar una app hace que se pregunte otra vez en lugar de devolver
 * ids que ya apuntan a otra lista.
 */
fun appsKey(apps: List<AppFacts>): Long = apps
    .filter { !it.hidden && !it.suspended && !it.unsuggested }
    .map { "${it.id}|${it.packageName}|${it.label}|${it.category.word}" }
    .sorted()
    .joinToString("\n")
    .fold(FNV_OFFSET) { hash, c -> (hash xor c.code.toLong()) * FNV_PRIME }

/** Lo escrito tal como entra en la clave de la caché: «Editar Fotos » y «editar fotos» son lo mismo. */
fun findAppsQueryKey(query: String): String =
    normalize(query).replace(Spaces, " ").take(specOf(GeminiTask.FIND_APPS).maxInputChars)

private val Spaces = Regex("""\s+""")
