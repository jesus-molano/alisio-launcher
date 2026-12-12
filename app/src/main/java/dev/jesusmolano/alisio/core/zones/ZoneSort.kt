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
 * @param members hasta [ZONE_ISLAND_PROBES] apps suyas, las más usadas. Nano las clasifica también: lo
 *   que son dice de qué va una isla cuyo nombre no lo dice («Cosas»), y a ella van las apps iguales.
 */
data class SortIsland(val id: ZoneId, val name: String, val members: List<ZoneApp> = emptyList())

/**
 * Para qué sirve una app: Nano elige uno de estos para cada app, por su número, y no inventa nombres.
 * Las islas nuevas se llaman como su propósito, en el idioma del sistema. [prompt] va en inglés, que
 * Nano sigue mejor: el nombre y, tras los dos puntos, lo que entra, para que no dude.
 *
 * [DEV] es siempre la isla Dev. Las descripciones dicen también lo que no entra donde Nano se
 * equivocaba en el S26, con el criterio del dueño: el deporte en directo no es un juego, Discord es
 * social, la app del operador o de la luz y los navegadores son herramientas, Hacienda no es
 * seguridad, un seguro no es dinero y los fondos de pantalla no son fotos.
 */
enum class ZoneKind(val prompt: String) {
    DEV("Development: programming, code editors, terminals, developer tools"),
    AI("AI: AI assistants and chatbots"),
    SOCIAL("Social: social networks, forums, communities like Discord, dating"),
    MESSAGING("Messaging: chat apps, calls, video meetings, email"),
    PHOTOS("Photos: photo gallery, camera, photo editing"),
    MUSIC("Music: music, podcasts, radio, headphones"),
    VIDEO("Video: films, series, TV channels, live sports streaming (like Netflix or DAZN), cinema tickets"),
    GAMES("Games: video games, game stores and consoles"),
    HEALTH("Health: fitness, gym booking, workouts, health records, nutrition, food scanners"),
    MONEY("Money: banks, payments, wallets, investing"),
    SHOPPING("Shopping: stores, food delivery, marketplaces, real estate"),
    TRAVEL("Travel: maps, public transport, driving, parking, trips"),
    NEWS("News: news, reading, books"),
    WORK("Work: documents, notes, calendar, tasks, contacts, job apps"),
    HOME("Home: smart home devices, security cameras, alarms, TV remotes"),
    PAPERWORK("Paperwork: tax agency, government and public administration, digital ID, driving licence"),
    SECURITY("Security: password managers, VPN, ad blockers, authenticators (not government apps)"),
    STYLE("Customization: wallpapers, ringtones, icon packs, launchers, themes"),
    TOOLS(
        "Tools: web browsers, files, calculator, keyboards, voice recorder, app stores, cloud backup, " +
            "accounts of the phone, internet or energy company, phone utilities"
    );

    /** El nombre en inglés, antes de los dos puntos: Nano a veces lo escribe en vez del número. */
    val word: String get() = prompt.substringBefore(':')

    /** Lo que va tras los dos puntos: si sale en una línea, Nano está repitiendo la lista de propósitos. */
    val description: String get() = prompt.substringAfter(':').trim()
}

/** A dónde propone Nano llevar una app. */
sealed interface ZoneTarget {
    data class Existing(val id: ZoneId) : ZoneTarget

    /** Una isla que aún no existe; se crea al aplicar. */
    data class New(val name: String) : ZoneTarget
}

/** Lo que se aplica: las islas nuevas que hay que crear y a dónde va cada app, por su clave. */
data class ZonePlan(val newZones: List<String>, val moves: Map<String, ZoneTarget>) {
    val isEmpty: Boolean get() = moves.isEmpty()
}

/** Apps por lote: con unos 15 tokens por línea de app y 6 por línea de respuesta, 40 caben holgadas. */
const val ZONE_BATCH_MAX_APPS = 40

/** Tope de caracteres de la lista de apps de un lote: los paquetes largos gastan más tokens. */
const val ZONE_BATCH_MAX_CHARS = 2_000

/** Apps de cada isla que Nano clasifica para saber de qué va. */
const val ZONE_ISLAND_PROBES = 8

/** Islas nuevas que llegan a la revisión: el dueño acepta o rechaza cada una. */
const val ZONE_MAX_NEW = 8

/** Una isla nueva con menos apps que esto no compensa: se quita y sus apps se quedan como estaban. */
const val ZONE_MIN_NEW_APPS = 3

// Apps de un propósito que hacen falta en una isla para que las demás de ese propósito vayan a ella,
// salvo que sean la mitad de lo que tiene: una app rara (Beats, que Nano tomó por «Trabajo») no
// convierte Media en la isla del trabajo.
private const val KIND_MIN_MEMBERS = 2

// Un nombre de app largo no aporta más a Nano y gasta tokens.
private const val LABEL_MAX_CHARS = 40
private const val NEW_NAME_MAX_CHARS = 24

// Una línea que empieza por el número de la app. Lo que va detrás varía: «=7», «: 7», «N=7» o, en el
// S26 con un prompt largo, «MutuaMás (com.mutua.mutua) - 10»; el propósito es lo último ([kindValue]).
private val KindLine = Regex("""^\s*[-*•]?\s*(\d+)\b(.*)$""")

// El último trozo de una línea: un número, «-» o una palabra.
private val LastToken = Regex("""(\d+|-|\p{L}+)\W*$""")
private val LineBreaks = Regex("""[\r\n]+""")
private val Spaces = Regex("""\s+""")
private val LeadingNumber = Regex("""^(\d+)\b""")
private val LooseNumber = Regex("""(?<![\p{L}\d])\d+""")

// Otro par «N=P» en la misma línea («1=6, 2=-, 3=14»): se parte ahí para leer cada uno.
private val PairSeparator = Regex("""[,;]\s*(?=\d+\s*=)""")
private val NoneWord = Regex("""\bnone\b""", RegexOption.IGNORE_CASE)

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
 * @param zones las islas ya repartidas (`buildZones`), ordenadas por frecencia: de ahí salen las apps
 *   que Nano clasifica de cada una. Vacío, sin ellas.
 * @param hidden claves de las apps ocultas: nunca se mandan, aunque estuvieran en [zones].
 */
fun sortIslands(
    custom: List<CustomZone>,
    devName: String,
    zones: List<Zone> = emptyList(),
    hidden: Set<String> = emptySet()
): List<SortIsland> {
    val byId = zones.associateBy { it.id }

    fun members(id: ZoneId): List<ZoneApp> =
        byId[id]?.apps.orEmpty().filter { it.key !in hidden }.take(ZONE_ISLAND_PROBES)

    return listOf(SortIsland(ZoneId.Dev, devName, members(ZoneId.Dev))) +
        custom.map { SortIsland(ZoneId.Custom(it.id), it.name, members(ZoneId.Custom(it.id))) }
}

/**
 * Todo lo que Nano clasifica: las candidatas y, después, las apps de las islas propias que no lo son
 * (para saber de qué va cada isla, [kindIslands]). Cada app, una sola vez. Las de Dev no hacen falta:
 * Dev es siempre [ZoneKind.DEV].
 */
fun sortApps(candidates: List<SortCandidate>, islands: List<SortIsland>): List<ZoneApp> {
    val seen = HashSet<String>()
    val apps = mutableListOf<ZoneApp>()
    candidates.forEach { if (seen.add(it.app.key)) apps += it.app }
    islands.filter { it.id is ZoneId.Custom }.forEach { island ->
        island.members.forEach { if (seen.add(it.key)) apps += it }
    }
    return apps
}

/**
 * La línea de una app en el prompt: «3 DAZN (com.dazn)». [number] es local al lote. Sin la categoría
 * que declara la app: en el S26 Chrome y Brave dicen «social» y Beats «productivity», y Nano la seguía.
 * El paquete de una web instalada desde Chrome («org.chromium.webapk.a1b2…») no dice nada: va «web app».
 */
private fun appLine(number: Int, app: ZoneApp): String {
    val source = if (WEBAPK_MARK in app.packageName) "web app" else app.packageName
    return "$number ${clean(app.label).take(LABEL_MAX_CHARS)} ($source)"
}

private const val WEBAPK_MARK = ".webapk."

private fun clean(text: String): String = text.replace(LineBreaks, " ").trim()

/**
 * Parte [apps] en lotes de como mucho [maxApps] apps y [maxChars] caracteres de lista: Nano comparte
 * unos 4.000 tokens entre la entrada y la salida. Un lote nunca queda vacío.
 */
fun zoneBatches(
    apps: List<ZoneApp>,
    maxApps: Int = ZONE_BATCH_MAX_APPS,
    maxChars: Int = ZONE_BATCH_MAX_CHARS
): List<List<ZoneApp>> {
    val batches = mutableListOf<List<ZoneApp>>()
    var batch = mutableListOf<ZoneApp>()
    var chars = 0
    apps.forEach { app ->
        // El número de la línea cuenta: con él se mide lo que ocupará en el prompt.
        val length = appLine(batch.size + 1, app).length + 1
        if (batch.isNotEmpty() && (batch.size >= maxApps || chars + length > maxChars)) {
            batches += batch
            batch = mutableListOf()
            chars = 0
        }
        chars += appLine(batch.size + 1, app).length + 1
        batch += app
    }
    if (batch.isNotEmpty()) batches += batch
    return batches
}

/**
 * Lo que se pide a Nano para un lote: el propósito de cada app, de la lista fija de [ZoneKind]. No ve
 * las islas: así no llena Dev con lo que no conoce, y las islas salen después de lo que es cada app
 * ([kindIslands], [kindPlan]). Las instrucciones van en inglés, que sigue mejor; las apps y los
 * propósitos van numerados y Nano solo escribe números, así que no puede inventarse ninguno.
 */
fun zoneKindPrompt(batch: List<ZoneApp>): String = buildString {
    append("Classify each phone app by its main purpose. Purposes:\n")
    ZoneKind.entries.forEachIndexed { index, kind -> append("${index + 1} ${kind.prompt}\n") }
    append("For each app write one line \"N=P\", where N is the app number and P the purpose number. ")
    append("Choose a purpose only if you know the app or its name makes the purpose obvious. ")
    append("If you are not sure, or no purpose fits, write \"N=-\": a wrong purpose is worse than none. ")
    append("Only these lines, nothing else. Example answer:\n1=6\n2=-\n3=14\nApps:")
    batch.forEachIndexed { index, app -> append("\n${appLine(index + 1, app)}") }
}

/**
 * Lee la respuesta de Nano a [zoneKindPrompt]: el propósito de cada app del lote, por su clave. Vale el
 * número del propósito o su nombre en inglés ([ZoneKind.word]); «-» y lo que no se entiende dejan la app
 * sin propósito. Los números fuera del lote se ignoran y, si una app sale dos veces, gana la primera.
 */
fun parseKinds(output: String, batch: List<ZoneApp>): Map<String, ZoneKind> {
    val kinds = LinkedHashMap<String, ZoneKind>()
    output.replace(PairSeparator, "\n").lineSequence().forEach { line ->
        val match = KindLine.matchEntire(line) ?: return@forEach
        val index = (match.groupValues[1].toIntOrNull() ?: return@forEach) - 1
        val app = batch.getOrNull(index) ?: return@forEach
        if (app.key in kinds) return@forEach
        kindValue(match.groupValues[2])?.let(::kindOf)?.let { kinds[app.key] = it }
    }
    return kinds
}

// Lo que dice una línea tras el número de la app: lo que sigue al último «=», o si no lo hay, su último
// trozo después del paquete entre paréntesis. `null` sin nada: una línea de la lista repetida tal cual
// («5 Authenticator (com.google…authenticator2)») o de la lista de propósitos no dice nada de la app.
private fun kindValue(rest: String): String? {
    if ('=' in rest) return rest.substringAfterLast('=').trim().ifEmpty { null }
    if (ZoneKind.entries.any { rest.contains(it.description) }) return null
    val tail = if (')' in rest) rest.substringAfterLast(')') else rest
    return LastToken.find(tail.trim())?.groupValues?.get(1)
}

// «7», «7 Video», «Video» o «video streaming»; `null` con «-» o con lo que no es ningún propósito.
private fun kindOf(value: String): ZoneKind? {
    LeadingNumber.find(value)?.let { return ZoneKind.entries.getOrNull(it.groupValues[1].toInt() - 1) }
    val word = normalize(value.trim(*NAME_TRIM.toCharArray()))
    if (word.isEmpty()) return null
    // «video streaming» vale como Video, pero «airline» no es AI ni «workout» es Work.
    return ZoneKind.entries.firstOrNull { normalize(it.word) == word }
        ?: ZoneKind.entries.firstOrNull { word.startsWith(normalize(it.word) + " ") }
}

/**
 * Las candidatas que [kindPlan] movería, agrupadas por su propósito, para revisar cada grupo con
 * [zoneCheckPrompt]. Solo los grupos que cambian algo: los que van a una isla que ya existe y, con
 * [newIslands], los que tienen apps para una isla nueva ([ZONE_MIN_NEW_APPS] o más).
 */
fun checkGroups(
    candidates: List<SortCandidate>,
    kinds: Map<String, ZoneKind>,
    islands: Map<ZoneKind, ZoneId>,
    newIslands: Boolean
): Map<ZoneKind, List<ZoneApp>> = candidates
    .filter { candidate ->
        val kind = kinds[candidate.app.key] ?: return@filter false
        islands[kind] != candidate.current
    }
    .groupBy({ kinds.getValue(it.app.key) }, { it.app })
    .filter { (kind, apps) -> kind in islands || (newIslands && apps.size >= ZONE_MIN_NEW_APPS) }

/**
 * La segunda mirada de Nano a un grupo: qué apps de [apps] son de verdad de [kind]. Solo se mueven
 * las que confirma. Revisar una lista corta le sale mejor que clasificar 40 de golpe, y confirmar es
 * más estricto que buscar las que sobran: así preguntado, en el S26 dejaba un seguro y Google One en
 * «Dinero».
 */
fun zoneCheckPrompt(kind: ZoneKind, apps: List<ZoneApp>): String = buildString {
    append("Group: \"${kind.prompt}\".\n")
    append("Which of these phone apps are clearly and mainly for this group? ")
    append("List only apps you know well; leave out apps you are not sure about. ")
    append("Write their numbers separated by commas, or \"none\". Only that, nothing else.\nApps:")
    apps.forEachIndexed { index, app -> append("\n${appLine(index + 1, app)}") }
}

/**
 * Lee la respuesta a [zoneCheckPrompt]: las claves de las apps que Nano confirma en el grupo. Cuenta
 * cualquier número suelto que sea de la lista (el de «Performance33», pegado a letras, no). En una línea
 * con el nombre de una app («1 Formula 1 (…)») solo cuenta el número del principio. «none» o un texto
 * sin números no confirma ninguna, y entonces ninguna se mueve: una app que se queda donde estaba
 * molesta menos que una mal puesta.
 */
fun parseConfirmed(output: String, apps: List<ZoneApp>): Set<String> {
    if (NoneWord.containsMatchIn(output)) return emptySet()
    val labels = apps.map { normalize(it.label) }.filter { it.isNotEmpty() }
    return output.lineSequence()
        .flatMap { line ->
            val named = normalize(line).let { text -> labels.any { it in text } }
            if (named) {
                listOfNotNull(LeadingNumber.find(line.trim().trimStart('-', '*', '•', ' '))?.value).asSequence()
            } else {
                LooseNumber.findAll(line).map { it.value }
            }
        }
        .mapNotNull { apps.getOrNull(it.toInt() - 1)?.key }
        .toSet()
}

/**
 * A qué isla que ya existe va cada propósito. [ZoneKind.DEV] va siempre a Dev. Una isla propia que se
 * llama como un propósito ([names], o su nombre en inglés) es la de ese propósito. Si no, una isla se
 * queda los propósitos de sus apps ([kinds] de sus [SortIsland.members]): Media con Spotify y Stremio
 * recibe la música y el vídeo. Un propósito pide al menos [KIND_MIN_MEMBERS] apps de la isla, o la
 * mitad de sus apps: una sola app conocida no decide una isla grande. Si dos islas quieren el mismo, gana la que tiene más apps de
 * él; en empate, la primera.
 */
fun kindIslands(
    islands: List<SortIsland>,
    kinds: Map<String, ZoneKind>,
    names: Map<ZoneKind, String>
): Map<ZoneKind, ZoneId> {
    val result = LinkedHashMap<ZoneKind, ZoneId>()
    result[ZoneKind.DEV] = ZoneId.Dev
    val custom = islands.filter { it.id is ZoneId.Custom }
    // Primero los nombres: el dueño ya ha dicho para qué es esa isla.
    custom.forEach { island ->
        val name = normalize(island.name)
        ZoneKind.entries
            .firstOrNull { it !in result && (normalize(it.word) == name || names[it]?.let(::normalize) == name) }
            ?.let { result[it] = island.id }
    }
    // Después, lo que tienen dentro.
    val best = HashMap<ZoneKind, Pair<ZoneId, Int>>()
    custom.forEach { island ->
        val classified = island.members.mapNotNull { kinds[it.key] }
        classified.groupingBy { it }.eachCount().forEach { (kind, count) ->
            val enough = count >= KIND_MIN_MEMBERS || count * 2 >= island.members.size
            val current = best[kind]
            if (enough && kind !in result && (current == null || count > current.second)) {
                best[kind] = island.id to count
            }
        }
    }
    best.forEach { (kind, island) -> result[kind] = island.first }
    return result
}

/**
 * A dónde va cada candidata según su propósito: a la isla de [islands] que lo tiene, o, con
 * [newIslands], a una isla nueva que se llama como él ([names]). Una app que ya está donde le toca, o
 * sin propósito, no se mueve. Las islas nuevas pequeñas se quitan después, en [finishPlan].
 */
fun kindPlan(
    candidates: List<SortCandidate>,
    kinds: Map<String, ZoneKind>,
    islands: Map<ZoneKind, ZoneId>,
    names: Map<ZoneKind, String>,
    newIslands: Boolean
): Map<String, ZoneTarget> {
    val moves = LinkedHashMap<String, ZoneTarget>()
    candidates.forEach { candidate ->
        val kind = kinds[candidate.app.key] ?: return@forEach
        val target =
            islands[kind]?.let { ZoneTarget.Existing(it) }
                ?: names[kind]?.let(::cleanName)?.takeIf { newIslands }?.let { ZoneTarget.New(it) }
                ?: return@forEach
        if (target != ZoneTarget.Existing(candidate.current)) moves[candidate.app.key] = target
    }
    return moves
}

/** Un nombre de isla limpio, o `null` si no tiene letras. */
private fun cleanName(raw: String): String? {
    val name = raw.replace(Spaces, " ").trim(*NAME_TRIM.toCharArray()).take(NEW_NAME_MAX_CHARS).trim()
    return name.takeIf { it.any(Char::isLetter) }
}

/**
 * Junta lo propuesto en un plan. Una isla nueva con menos de [minNewApps] apps se quita: una isla para
 * dos apps no ordena nada. De las que quedan, solo las [maxNew] con más apps llegan a la revisión (en
 * empate, la primera propuesta); las apps de las demás se quedan donde estaban. Una isla quitada por
 * pequeña no gasta hueco.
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
 * gasta batería ni cuota. Las apps de cada isla cuentan sin su orden, que cambia con el uso: deciden
 * qué propósitos recibe cada isla ([kindIslands]).
 */
fun sortKey(
    candidates: List<SortCandidate>,
    islands: List<SortIsland>,
    includeManual: Boolean,
    newIslands: Boolean = false
): String = buildString {
    append(includeManual).append('|').append(newIslands)
    islands.forEach { island ->
        append('\n').append(island.id.encode()).append('|').append(island.name)
        island.members.map { it.key }.sorted().forEach { append('|').append(it) }
    }
    candidates.forEach {
        append('\n').append(it.app.key).append('|').append(it.app.label).append('|').append(it.current.encode())
    }
}.let { "${it.length}:${it.hashCode()}" }
