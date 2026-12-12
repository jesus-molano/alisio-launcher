package dev.jesusmolano.alisio.core.zones

import dev.jesusmolano.alisio.core.text.normalize

/**
 * Una app que «Ordenar con Gemini» manda a Nano (docs/PLAN.md §8, G4i).
 *
 * @param current la isla en la que está ahora.
 * @param manual el dueño la puso a mano en [current]: entra en la revisión sin marcar.
 */
data class SortCandidate(val app: ZoneApp, val current: ZoneId, val manual: Boolean)

/** Una isla a la que Nano puede llevar apps: Dev o una propia, con el nombre que se ve en Zonas. */
data class SortIsland(val id: ZoneId, val name: String)

/** A dónde propone Nano llevar una app. */
sealed interface ZoneTarget {
    data class Existing(val id: ZoneId) : ZoneTarget

    /** Una isla que aún no existe; se crea al aplicar. */
    data class New(val name: String) : ZoneTarget
}

/**
 * Lo leído de un lote.
 *
 * @param newNames las islas nuevas propuestas hasta ahora en la pasada, este lote incluido.
 */
data class BatchProposal(val moves: Map<String, ZoneTarget>, val newNames: List<String>)

/** Lo que se aplica: las islas nuevas que hay que crear y a dónde va cada app, por su clave. */
data class ZonePlan(val newZones: List<String>, val moves: Map<String, ZoneTarget>) {
    val isEmpty: Boolean get() = moves.isEmpty()
}

/** Apps por lote: con unos 15 tokens por línea de app y 6 por línea de respuesta, 40 caben holgadas. */
const val ZONE_BATCH_MAX_APPS = 40

/** Tope de caracteres de la lista de apps de un lote: los paquetes largos gastan más tokens. */
const val ZONE_BATCH_MAX_CHARS = 2_000

/** Islas nuevas que Nano puede proponer en toda una pasada. */
const val ZONE_MAX_NEW = 2

/** Una isla nueva con menos apps que esto no compensa: se quita y sus apps se quedan como estaban. */
const val ZONE_MIN_NEW_APPS = 3

// Un nombre de app o de isla largo no aporta más a Nano y gasta tokens.
private const val LABEL_MAX_CHARS = 40
private const val NEW_NAME_MAX_CHARS = 24

// «N=I», «N=new:Nombre» o «N=-». Lo que no encaja se ignora.
private val ProposalLine = Regex("""^\s*(\d+)\s*[=:]\s*(\d+|new\s*:[^\n]{1,30}|-)\s*$""", RegexOption.IGNORE_CASE)
private val LineBreaks = Regex("""[\r\n]+""")
private val Spaces = Regex("""\s+""")

// Comillas, puntos y guiones con los que Nano envuelve a veces un nombre.
private const val NAME_TRIM = "\"'`«».,;:-*_ "

/**
 * Las apps que se mandan a Nano, de la A a la Z. Solo las que viven en Resto sin que nadie las haya
 * puesto allí: nunca las del dock (Diario, pilas), las de Sistema ni las ocultas, aunque el candado
 * esté abierto, para que nombrarlas no revele lo que se esconde. Con [includeManual] entran también
 * las que el dueño llevó a mano a otra isla, marcadas como [SortCandidate.manual].
 *
 * @param hidden claves de las apps ocultas; Zonas ya no las tiene en [input], pero se filtran otra vez
 *   porque mandarlas a Nano sería una fuga.
 */
fun sortCandidates(
    input: ZoneInput,
    resolver: ZoneResolver = ZoneResolver(input),
    includeManual: Boolean = false,
    hidden: Set<String> = emptySet()
): List<SortCandidate> = input.apps
    .asSequence()
    .filter { it.key !in hidden }
    .mapNotNull { app ->
        // Sin asignación iría a Resto: las del dock y las de Sistema tienen su sitio fijo.
        if (resolver.defaultZone(app) != ZoneId.Rest) return@mapNotNull null
        val current = resolver.zoneOf(app)
        val manual = current != ZoneId.Rest
        if (manual && !includeManual) null else SortCandidate(app, current, manual)
    }
    .sortedWith(compareBy({ normalize(it.app.label) }, { it.app.label }, { it.app.key }))
    .toList()

/** Las islas de destino: Dev y las propias, en el orden de Zonas. Diario, pilas, Sistema y Resto no. */
fun sortIslands(custom: List<CustomZone>, devName: String): List<SortIsland> =
    listOf(SortIsland(ZoneId.Dev, devName)) + custom.map { SortIsland(ZoneId.Custom(it.id), it.name) }

/** La línea de una app en el prompt: «3 Booking.com (com.booking)». [number] es local al lote. */
private fun appLine(number: Int, app: ZoneApp): String =
    "$number ${clean(app.label).take(LABEL_MAX_CHARS)} (${app.packageName})"

private fun clean(text: String): String = text.replace(LineBreaks, " ").trim()

/**
 * Parte [candidates] en lotes de como mucho [maxApps] apps y [maxChars] caracteres de lista: Nano
 * comparte unos 4.000 tokens entre la entrada y la salida. Un lote nunca queda vacío.
 */
fun zoneBatches(
    candidates: List<SortCandidate>,
    maxApps: Int = ZONE_BATCH_MAX_APPS,
    maxChars: Int = ZONE_BATCH_MAX_CHARS
): List<List<SortCandidate>> {
    val batches = mutableListOf<List<SortCandidate>>()
    var batch = mutableListOf<SortCandidate>()
    var chars = 0
    candidates.forEach { candidate ->
        // El número de la línea cuenta: con él se mide lo que ocupará en el prompt.
        val length = appLine(batch.size + 1, candidate.app).length + 1
        if (batch.isNotEmpty() && (batch.size >= maxApps || chars + length > maxChars)) {
            batches += batch
            batch = mutableListOf()
            chars = 0
        }
        chars += appLine(batch.size + 1, candidate.app).length + 1
        batch += candidate
    }
    if (batch.isNotEmpty()) batches += batch
    return batches
}

/**
 * Lo que se pide a Nano para un lote. Las instrucciones van en inglés, que sigue mejor; las islas
 * nuevas se piden en [language], el idioma del sistema. Las apps y las islas van numeradas: Nano solo
 * escribe números, así que no puede inventarse una app ni una isla. [proposedNew] son las islas nuevas
 * de lotes anteriores, para que repita el mismo nombre en lugar de inventar otro parecido.
 */
fun zoneSortPrompt(
    batch: List<SortCandidate>,
    islands: List<SortIsland>,
    proposedNew: List<String>,
    language: String,
    maxNew: Int = ZONE_MAX_NEW
): String = buildString {
    append("You sort phone apps into groups called islands. Existing islands:\n")
    islands.forEachIndexed { index, island -> append("${index + 1} ${clean(island.name)}\n") }
    if (proposedNew.isNotEmpty()) {
        append("New islands already proposed: ")
        append(proposedNew.joinToString(", "))
        append(". Reuse these exact names with \"N=new:Name\" for apps that fit them.\n")
    }
    append("For each app below write one line \"N=I\", where N is the app number and I an island number.\n")
    if (proposedNew.size < maxNew) {
        append("If no island fits but several apps share a clear purpose, write \"N=new:Name\" with a short name ")
        append("(max 2 words) in the language with code '$language'. Reuse the same new name for similar apps; ")
        append("at most $maxNew new names in total. ")
    }
    append("If nothing fits, write \"N=-\". Only these lines, nothing else.\nApps:")
    batch.forEachIndexed { index, candidate -> append("\n${appLine(index + 1, candidate.app)}") }
}

/**
 * Lee la respuesta de Nano a [zoneSortPrompt]. Se ignoran las líneas que no encajan, los números fuera
 * del lote o de las islas, los repetidos (gana el primero válido) y los nombres nuevos sin letras. Un
 * nombre nuevo igual a una isla que ya existe (sin mirar mayúsculas ni tildes) es esa isla; igual a uno
 * ya propuesto, ese. Pasado el tope de [maxNew] islas nuevas, el resto se queda sin cambio. Una app que
 * no recibe respuesta, que recibe «-» o que ya está en la isla propuesta no se mueve.
 */
fun parseZoneProposal(
    output: String,
    batch: List<SortCandidate>,
    islands: List<SortIsland>,
    proposedNew: List<String> = emptyList(),
    maxNew: Int = ZONE_MAX_NEW
): BatchProposal {
    val names = proposedNew.toMutableList()
    val moves = LinkedHashMap<String, ZoneTarget>()
    val answered = HashSet<Int>()
    output.lineSequence().forEach { line ->
        val match = ProposalLine.matchEntire(line) ?: return@forEach
        val index = (match.groupValues[1].toIntOrNull() ?: return@forEach) - 1
        if (index !in batch.indices || index in answered) return@forEach
        val value = match.groupValues[2]
        val target: ZoneTarget? =
            when {
                value == "-" -> null

                value.first().isDigit() ->
                    islands.getOrNull((value.toIntOrNull() ?: return@forEach) - 1)?.let { ZoneTarget.Existing(it.id) }
                        ?: return@forEach

                else -> {
                    val name = cleanName(value.substringAfter(':')) ?: return@forEach
                    newTarget(name, islands, names, maxNew)
                }
            }
        answered += index
        val candidate = batch[index]
        if (target != null && target != ZoneTarget.Existing(candidate.current)) moves[candidate.app.key] = target
    }
    return BatchProposal(moves, names)
}

/** Un nombre de isla limpio, o `null` si no tiene letras. */
private fun cleanName(raw: String): String? {
    val name = raw.replace(Spaces, " ").trim(*NAME_TRIM.toCharArray()).take(NEW_NAME_MAX_CHARS).trim()
    return name.takeIf { it.any(Char::isLetter) }
}

/**
 * La isla de un nombre nuevo: la existente que se llama igual, la nueva ya propuesta que se llama
 * igual o una nueva si cabe en [maxNew]; `null` (sin cambio) si no cabe. Añade a [names] la nueva.
 */
private fun newTarget(name: String, islands: List<SortIsland>, names: MutableList<String>, maxNew: Int): ZoneTarget? {
    val key = normalize(name)
    islands.firstOrNull { normalize(it.name) == key }?.let { return ZoneTarget.Existing(it.id) }
    names.firstOrNull { normalize(it) == key }?.let { return ZoneTarget.New(it) }
    if (names.size >= maxNew) return null
    names += name
    return ZoneTarget.New(name)
}

/**
 * Junta lo propuesto en todos los lotes en un plan. Una isla nueva con menos de [minNewApps] apps se
 * quita y sus apps se quedan donde estaban: una isla para dos apps no ordena nada.
 */
fun finishPlan(moves: Map<String, ZoneTarget>, minNewApps: Int = ZONE_MIN_NEW_APPS): ZonePlan {
    val sizes = moves.values.filterIsInstance<ZoneTarget.New>().groupingBy { it.name }.eachCount()
    val kept = moves.filterValues { it !is ZoneTarget.New || (sizes[it.name] ?: 0) >= minNewApps }
    return ZonePlan(kept.values.filterIsInstance<ZoneTarget.New>().map { it.name }.distinct(), kept)
}

/**
 * Lo que el dueño aplica tras la revisión: solo las apps marcadas en [chosen], con la isla que haya
 * elegido en [targets] si la cambió, y las islas nuevas con el nombre que les haya puesto en [renames]
 * (por su nombre propuesto). Un nombre en blanco conserva el propuesto; uno igual a una isla existente
 * lleva sus apps a esa isla, y dos nuevas con el mismo nombre son una sola. Una isla nueva sin ninguna
 * app marcada no se crea. Aquí no cuenta el mínimo de apps: lo ha decidido el dueño.
 */
fun reviewedPlan(
    plan: ZonePlan,
    chosen: Set<String>,
    targets: Map<String, ZoneTarget> = emptyMap(),
    renames: Map<String, String> = emptyMap(),
    islands: List<SortIsland> = emptyList()
): ZonePlan {
    val names = mutableListOf<String>()
    val moves = LinkedHashMap<String, ZoneTarget>()
    plan.moves.forEach { (key, proposed) ->
        if (key !in chosen) return@forEach
        moves[key] =
            when (val target = targets[key] ?: proposed) {
                is ZoneTarget.Existing -> target

                is ZoneTarget.New -> {
                    val name = renames[target.name]?.let(::cleanName) ?: target.name
                    val normalized = normalize(name)
                    islands.firstOrNull { normalize(it.name) == normalized }?.let { ZoneTarget.Existing(it.id) }
                        ?: ZoneTarget.New(
                            names.firstOrNull {
                                normalize(it) == normalized
                            } ?: name.also { names += it }
                        )
                }
            }
    }
    return ZonePlan(names, moves)
}

/**
 * Una huella de lo que se manda a Nano: las apps candidatas con su isla y las islas de destino. Si no
 * cambia, la propuesta guardada en memoria sigue valiendo y volver a tocar no gasta batería ni cuota.
 */
fun sortKey(candidates: List<SortCandidate>, islands: List<SortIsland>, includeManual: Boolean): String = buildString {
    append(includeManual)
    islands.forEach { append('\n').append(it.id.encode()).append('|').append(it.name) }
    candidates.forEach {
        append('\n').append(it.app.key).append('|').append(it.app.label).append('|').append(it.current.encode())
    }
}.let { "${it.length}:${it.hashCode()}" }
