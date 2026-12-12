package dev.jesusmolano.alisio.core.zones

import dev.jesusmolano.alisio.core.text.normalize

/**
 * Una app que «Ordenar con Gemini» manda a Nano (docs/PLAN.md §8, G4i).
 *
 * @param current la isla en la que está ahora.
 * @param manual el dueño la puso a mano en [current]: entra en la revisión sin marcar.
 */
data class SortCandidate(val app: ZoneApp, val current: ZoneId, val manual: Boolean)

/**
 * Una isla a la que Nano puede llevar apps: Dev o una propia, con el nombre que se ve en Zonas.
 *
 * @param examples hasta [ZONE_ISLAND_EXAMPLES] apps suyas, las más usadas: le dicen a Nano de qué va
 *   una isla cuyo nombre no lo dice («Cosas»).
 */
data class SortIsland(val id: ZoneId, val name: String, val examples: List<String> = emptyList())

/** A dónde propone Nano llevar una app. */
sealed interface ZoneTarget {
    data class Existing(val id: ZoneId) : ZoneTarget

    /** Una isla que aún no existe; se crea al aplicar. */
    data class New(val name: String) : ZoneTarget
}

/**
 * Lo leído de un lote de la fase «Colocar».
 *
 * @param moves las apps que cambian de isla.
 * @param placed las apps a las que Nano ha dado una isla existente, también la suya de ahora: no pasan
 *   a la fase «Islas nuevas».
 */
data class Placement(val moves: Map<String, ZoneTarget>, val placed: Set<String>)

/**
 * Lo leído de un lote de la fase «Islas nuevas».
 *
 * @param newNames las islas nuevas propuestas hasta ahora en la pasada, este lote incluido.
 */
data class GroupProposal(val moves: Map<String, ZoneTarget>, val newNames: List<String>)

/** Lo que se aplica: las islas nuevas que hay que crear y a dónde va cada app, por su clave. */
data class ZonePlan(val newZones: List<String>, val moves: Map<String, ZoneTarget>) {
    val isEmpty: Boolean get() = moves.isEmpty()
}

/** Apps por lote: con unos 15 tokens por línea de app y 6 por línea de respuesta, 40 caben holgadas. */
const val ZONE_BATCH_MAX_APPS = 40

/** Apps por lote de «Islas nuevas»: la respuesta es una línea por grupo, no una por app. */
const val ZONE_GROUP_MAX_APPS = 60

/** Tope de caracteres de la lista de apps de un lote: los paquetes largos gastan más tokens. */
const val ZONE_BATCH_MAX_CHARS = 2_000

/** Apps de ejemplo de cada isla en el prompt de «Colocar». */
const val ZONE_ISLAND_EXAMPLES = 3

/** Nombres de islas nuevas que se recogen en toda una pasada, antes de quedarse con los mayores. */
const val ZONE_NEW_CANDIDATES = 5

/** Islas nuevas que llegan a la revisión. */
const val ZONE_MAX_NEW = 3

/** Una isla nueva con menos apps que esto no compensa: se quita y sus apps se quedan como estaban. */
const val ZONE_MIN_NEW_APPS = 3

// Un nombre de app o de isla largo no aporta más a Nano y gasta tokens.
private const val LABEL_MAX_CHARS = 40
private const val NEW_NAME_MAX_CHARS = 24

// «N=I» o «N=-». Lo que no encaja se ignora.
private val PlacementLine = Regex("""^\s*(\d+)\s*[=:]\s*(\d+|-)\s*$""")

// «Nombre: 1, 2, 3», a veces con viñeta delante. Lo que no encaja (también «none») se ignora.
private val GroupLine = Regex("""^\s*[-*•]?\s*([^:\n\d][^:\n]{0,39}?)\s*:\s*(\d+(?:[\s,;]+\d+)*)\s*[.,;]?\s*$""")
private val NumberSeparators = Regex("""[\s,;]+""")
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

/**
 * Las islas de destino: Dev y las propias, en el orden de Zonas. Diario, pilas, Sistema y Resto no.
 *
 * @param zones las islas ya repartidas (`buildZones`), ordenadas por frecencia: de ahí salen los
 *   ejemplos de cada una. Vacío, sin ejemplos.
 * @param hidden claves de las apps ocultas: nunca son ejemplo, aunque estuvieran en [zones].
 */
fun sortIslands(
    custom: List<CustomZone>,
    devName: String,
    zones: List<Zone> = emptyList(),
    hidden: Set<String> = emptySet()
): List<SortIsland> {
    val byId = zones.associateBy { it.id }

    fun examples(id: ZoneId): List<String> = byId[id]?.apps.orEmpty()
        .asSequence()
        .filter { it.key !in hidden }
        .map { clean(it.label).take(LABEL_MAX_CHARS) }
        .take(ZONE_ISLAND_EXAMPLES)
        .toList()

    return listOf(SortIsland(ZoneId.Dev, devName, examples(ZoneId.Dev))) +
        custom.map { SortIsland(ZoneId.Custom(it.id), it.name, examples(ZoneId.Custom(it.id))) }
}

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
 * Fase 1, «Colocar»: lo que se pide a Nano para un lote. Solo islas que ya existen, con sus apps de
 * ejemplo; las islas nuevas son la fase 2 ([zoneGroupPrompt]). Las instrucciones van en inglés, que
 * sigue mejor. Las apps y las islas van numeradas: Nano solo escribe números, así que no puede
 * inventarse una app ni una isla.
 */
fun zonePlacePrompt(batch: List<SortCandidate>, islands: List<SortIsland>): String = buildString {
    append("You sort phone apps into groups called islands. Existing islands, with some of their apps:\n")
    islands.forEachIndexed { index, island ->
        append("${index + 1} ${clean(island.name)}")
        if (island.examples.isNotEmpty()) append(" (").append(island.examples.joinToString(", ")).append(')')
        append('\n')
    }
    append("For each app below write one line \"N=I\", where N is the app number and I an island number. ")
    append("If no island clearly fits, write \"N=-\". Only these lines, nothing else.\nApps:")
    batch.forEachIndexed { index, candidate -> append("\n${appLine(index + 1, candidate.app)}") }
}

/**
 * Lee la respuesta de Nano a [zonePlacePrompt]. Solo valen «N=I» con una isla de la lista y «N=-»: se
 * ignoran las demás líneas, los números fuera del lote o de las islas y los repetidos (gana el primero
 * válido). Una app que ya está en la isla propuesta no se mueve, pero cuenta como colocada.
 */
fun parsePlacement(output: String, batch: List<SortCandidate>, islands: List<SortIsland>): Placement {
    val moves = LinkedHashMap<String, ZoneTarget>()
    val placed = LinkedHashSet<String>()
    val answered = HashSet<Int>()
    output.lineSequence().forEach { line ->
        val match = PlacementLine.matchEntire(line) ?: return@forEach
        val index = (match.groupValues[1].toIntOrNull() ?: return@forEach) - 1
        if (index !in batch.indices || index in answered) return@forEach
        val value = match.groupValues[2]
        val island =
            if (value == "-") {
                null
            } else {
                islands.getOrNull((value.toIntOrNull() ?: return@forEach) - 1) ?: return@forEach
            }
        answered += index
        val candidate = batch[index]
        if (island != null) {
            placed += candidate.app.key
            if (island.id != candidate.current) moves[candidate.app.key] = ZoneTarget.Existing(island.id)
        }
    }
    return Placement(moves, placed)
}

/**
 * Las apps que pasan a la fase 2, «Islas nuevas»: las que la fase 1 no ha colocado en una isla. Sin
 * [regroup], solo las de Resto; con él (el alcance «También las que coloqué»), además las de Dev y las
 * islas propias. Nunca las del dock, Sistema ni ocultas: [sortCandidates] ya no las da, y aquí se
 * vuelve a mirar la isla.
 */
fun groupPool(candidates: List<SortCandidate>, placed: Set<String>, regroup: Boolean): List<SortCandidate> =
    candidates.filter { candidate ->
        val current = candidate.current
        val allowed = current == ZoneId.Rest || (regroup && (current == ZoneId.Dev || current is ZoneId.Custom))
        allowed && candidate.app.key !in placed
    }

/**
 * Parte [pool] en lotes para la fase 2. Como [zoneBatches], pero las apps de una misma isla van juntas
 * en un lote si caben en uno: así Nano ve la isla entera y [parseZoneGroups] sabe si un grupo es esa
 * isla tal cual. Resto, que puede no caber, se reparte como siempre.
 */
fun groupBatches(
    pool: List<SortCandidate>,
    maxApps: Int = ZONE_GROUP_MAX_APPS,
    maxChars: Int = ZONE_BATCH_MAX_CHARS
): List<List<SortCandidate>> {
    val batches = mutableListOf<List<SortCandidate>>()
    var batch = mutableListOf<SortCandidate>()

    fun chars(list: List<SortCandidate>): Int =
        list.withIndex().sumOf { (index, candidate) -> appLine(index + 1, candidate.app).length + 1 }

    fun fits(extra: List<SortCandidate>): Boolean =
        batch.size + extra.size <= maxApps && chars(batch + extra) <= maxChars

    pool.groupBy { it.current }.values.forEach { group ->
        val wholeFits = group.size <= maxApps && chars(group) <= maxChars
        if (wholeFits) {
            if (!fits(group)) {
                if (batch.isNotEmpty()) batches += batch
                batch = mutableListOf()
            }
            batch += group
        } else {
            group.forEach { candidate ->
                if (batch.isNotEmpty() && !fits(listOf(candidate))) {
                    batches += batch
                    batch = mutableListOf()
                }
                batch += candidate
            }
        }
    }
    if (batch.isNotEmpty()) batches += batch
    return batches
}

/**
 * Fase 2, «Islas nuevas»: pide a Nano grupos de apps parecidas que no encajan en ninguna isla, como
 * líneas «Nombre: n, n, n», o «none». Los nombres se piden en [language], el idioma del sistema.
 * [proposed] son los nombres de lotes anteriores, para que amplíe esos grupos en lugar de inventar
 * otro parecido; pasado el tope de [maxNames] ya no se piden nombres nuevos.
 */
fun zoneGroupPrompt(
    batch: List<SortCandidate>,
    islands: List<SortIsland>,
    proposed: List<String>,
    language: String,
    maxNames: Int = ZONE_NEW_CANDIDATES
): String = buildString {
    append("You group phone apps into new groups called islands. Existing islands, do not create them again: ")
    append(islands.joinToString(", ") { clean(it.name) })
    append(".\n")
    if (proposed.isNotEmpty()) {
        append("New islands already proposed: ")
        append(proposed.joinToString(", "))
        append(". Reuse these exact names for apps that fit them.\n")
    }
    append("Find groups of at least $ZONE_MIN_NEW_APPS apps below that share a clear purpose. ")
    append("For each group write one line \"Name: N, N, N\" with the app numbers. ")
    if (proposed.size < maxNames) {
        append("Use a short name (max 2 words) in the language with code '$language'; ")
        append("at most $maxNames names in total. ")
    } else {
        append("Use only the names already proposed. ")
    }
    append("Leave out apps that fit no group. If there is no group, write \"none\". ")
    append("Only these lines, nothing else.\nApps:")
    batch.forEachIndexed { index, candidate -> append("\n${appLine(index + 1, candidate.app)}") }
}

/**
 * Lee la respuesta de Nano a [zoneGroupPrompt]. Un nombre igual a una isla existente (sin mirar
 * mayúsculas ni tildes) es un movimiento a ella; igual a uno ya propuesto, ese. Una app en dos grupos
 * se queda en el primero; los números fuera del lote se ignoran. Un grupo que es una isla existente tal
 * cual (todas sus apps de esa isla y ninguna que falte) se descarta: sería la misma isla con otro
 * nombre. Pasado el tope de [maxNames], los nombres nuevos se ignoran.
 */
fun parseZoneGroups(
    output: String,
    batch: List<SortCandidate>,
    islands: List<SortIsland>,
    proposed: List<String> = emptyList(),
    maxNames: Int = ZONE_NEW_CANDIDATES
): GroupProposal {
    val names = proposed.toMutableList()
    val moves = LinkedHashMap<String, ZoneTarget>()
    val grouped = HashSet<Int>()
    output.lineSequence().forEach { line ->
        val match = GroupLine.matchEntire(line) ?: return@forEach
        val name = cleanName(match.groupValues[1]) ?: return@forEach
        val members =
            match.groupValues[2].split(NumberSeparators)
                .mapNotNull { it.toIntOrNull()?.minus(1) }
                .filter { it in batch.indices && it !in grouped }
                .distinct()
        if (members.isEmpty()) return@forEach
        val sources = members.mapTo(HashSet()) { batch[it].current }
        val source = sources.singleOrNull()
        if (source != null && source != ZoneId.Rest) {
            val whole = batch.indices.filter { batch[it].current == source }
            if (members.containsAll(whole)) return@forEach
        }
        val target = groupTarget(name, islands, names, maxNames) ?: return@forEach
        members.forEach { index ->
            grouped += index
            val candidate = batch[index]
            if (target != ZoneTarget.Existing(candidate.current)) moves[candidate.app.key] = target
        }
    }
    return GroupProposal(moves, names)
}

/** Un nombre de isla limpio, o `null` si no tiene letras. */
private fun cleanName(raw: String): String? {
    val name = raw.replace(Spaces, " ").trim(*NAME_TRIM.toCharArray()).take(NEW_NAME_MAX_CHARS).trim()
    return name.takeIf { it.any(Char::isLetter) }
}

/**
 * La isla de un grupo: la existente que se llama igual, la nueva ya propuesta que se llama igual o una
 * nueva si cabe en [maxNames]; `null` si no cabe. Añade a [names] la nueva.
 */
private fun groupTarget(
    name: String,
    islands: List<SortIsland>,
    names: MutableList<String>,
    maxNames: Int
): ZoneTarget? {
    val key = normalize(name)
    islands.firstOrNull { normalize(it.name) == key }?.let { return ZoneTarget.Existing(it.id) }
    names.firstOrNull { normalize(it) == key }?.let { return ZoneTarget.New(it) }
    if (names.size >= maxNames) return null
    names += name
    return ZoneTarget.New(name)
}

/**
 * Junta lo propuesto en las dos fases en un plan. Una isla nueva con menos de [minNewApps] apps se
 * quita: una isla para dos apps no ordena nada. De las que quedan, solo las [maxNew] con más apps
 * llegan a la revisión (en empate, la primera propuesta); las apps de las demás se quedan donde
 * estaban. Una isla quitada por pequeña no gasta hueco.
 */
fun finishPlan(
    moves: Map<String, ZoneTarget>,
    minNewApps: Int = ZONE_MIN_NEW_APPS,
    maxNew: Int = ZONE_MAX_NEW
): ZonePlan {
    // En el orden en que se propusieron: `sortedByDescending` es estable y deja el empate así.
    val sizes = LinkedHashMap<String, Int>()
    moves.values.filterIsInstance<ZoneTarget.New>().forEach { sizes[it.name] = (sizes[it.name] ?: 0) + 1 }
    val keptNames =
        sizes.entries
            .filter { it.value >= minNewApps }
            .sortedByDescending { it.value }
            .take(maxNew)
            .mapTo(HashSet()) { it.key }
    val kept = moves.filterValues { it !is ZoneTarget.New || it.name in keptNames }
    return ZonePlan(sizes.keys.filter { it in keptNames }, kept)
}

/**
 * Lo que el dueño aplica tras la revisión: solo las apps marcadas en [chosen], con la isla que haya
 * elegido en [targets] si la cambió, y las islas nuevas con el nombre que les haya puesto en [renames]
 * (por su nombre propuesto). Un nombre en blanco conserva el propuesto; uno igual a una isla existente
 * lleva sus apps a esa isla, y dos nuevas con el mismo nombre son una sola. Una isla nueva sin ninguna
 * app marcada no se crea. Aquí no cuenta el mínimo de apps: lo ha decidido el dueño.
 *
 * @param created las islas nuevas aceptadas, por su nombre propuesto. Con valor, una app cuyo destino es
 *   una isla nueva no aceptada se queda donde estaba aunque esté marcada; `null` las acepta todas.
 */
fun reviewedPlan(
    plan: ZonePlan,
    chosen: Set<String>,
    targets: Map<String, ZoneTarget> = emptyMap(),
    renames: Map<String, String> = emptyMap(),
    islands: List<SortIsland> = emptyList(),
    created: Set<String>? = null
): ZonePlan {
    val names = mutableListOf<String>()
    val moves = LinkedHashMap<String, ZoneTarget>()
    plan.moves.forEach { (key, proposed) ->
        if (key !in chosen) return@forEach
        moves[key] =
            when (val target = targets[key] ?: proposed) {
                is ZoneTarget.Existing -> target

                is ZoneTarget.New -> {
                    if (created != null && target.name !in created) return@forEach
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
 * Una huella de lo que se manda a Nano: las apps candidatas con su isla, las islas de destino y si se
 * buscan islas nuevas. Si no cambia, la propuesta guardada en memoria sigue valiendo y volver a tocar no
 * gasta batería ni cuota. Los ejemplos de las islas no cuentan: cambian con el uso y solo orientan.
 */
fun sortKey(
    candidates: List<SortCandidate>,
    islands: List<SortIsland>,
    includeManual: Boolean,
    newIslands: Boolean = false
): String = buildString {
    append(includeManual).append('|').append(newIslands)
    islands.forEach { append('\n').append(it.id.encode()).append('|').append(it.name) }
    candidates.forEach {
        append('\n').append(it.app.key).append('|').append(it.app.label).append('|').append(it.current.encode())
    }
}.let { "${it.length}:${it.hashCode()}" }
