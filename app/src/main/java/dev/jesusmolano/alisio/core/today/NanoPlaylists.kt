package dev.jesusmolano.alisio.core.today

import dev.jesusmolano.alisio.core.ai.Output
import dev.jesusmolano.alisio.core.ai.nanoOutput
import dev.jesusmolano.alisio.core.json.JsonException
import dev.jesusmolano.alisio.core.json.list
import dev.jesusmolano.alisio.core.json.number
import dev.jesusmolano.alisio.core.json.parseJson
import dev.jesusmolano.alisio.core.json.text
import dev.jesusmolano.alisio.core.json.toJson
import java.time.DayOfWeek
import java.time.LocalDate

private const val MAX_LISTENING_HISTORY = 25
private const val PROMPT_HISTORY_LIMIT = 10
private const val KEY_HISTORY_LIMIT = 5
private const val TARGET_PLAYLIST_COUNT = 4
private const val MAX_LABEL_CHARS = 28
private const val MIN_QUERY_CHARS = 3
private const val MAX_QUERY_CHARS = 64

/** Entrada compacta de reproducción local para alimentar a Gemini Nano sin salir del dispositivo. */
data class ListeningEntry(
    val artist: String,
    val title: String,
    val hour: Int,
    val audioMode: TodayAudioMode,
    val at: Long
)

/** Franja del día resumida para cachear recomendaciones de música sin llamar a Nano cada minuto. */
fun timeBucketOf(hour: Int): String = when (hour) {
    in 6..11 -> "morning"
    in 12..17 -> "afternoon"
    in 18..21 -> "evening"
    else -> "night"
}

/**
 * Añade [entry] al historial local evitando duplicados consecutivos del mismo tema y manteniendo
 * un máximo de [maxSize] registros recientes.
 */
fun recordListening(
    history: List<ListeningEntry>,
    entry: ListeningEntry,
    maxSize: Int = MAX_LISTENING_HISTORY
): List<ListeningEntry> {
    val cleanArtist = entry.artist.trim()
    val cleanTitle = entry.title.trim()
    if (cleanArtist.isEmpty() && cleanTitle.isEmpty()) return history
    val cleaned = entry.copy(artist = cleanArtist, title = cleanTitle)
    val last = history.lastOrNull()
    if (last != null &&
        last.artist.equals(cleanArtist, ignoreCase = true) &&
        last.title.equals(cleanTitle, ignoreCase = true)
    ) {
        return history
    }
    return (history + cleaned).takeLast(maxSize)
}

/** Clave estable para cachear las playlists de Nano por día, franja, modo de audio e historial reciente. */
fun playlistCacheKey(
    date: LocalDate,
    mode: TodayAudioMode,
    hour: Int,
    history: List<ListeningEntry>,
    language: String
): String {
    val recentSig =
        history.takeLast(KEY_HISTORY_LIMIT).joinToString(";") {
            "${it.artist.lowercase()}|${it.title.lowercase()}"
        }
    return "$date:${mode.name}:${timeBucketOf(hour)}:${language.lowercase()}:$recentSig"
}

/**
 * Construye el prompt para que Gemini Nano genere 4 playlists personalizadas a partir del contexto
 * actual ([mode], [hour], [dayOfWeek]) y los últimos artistas/temas escuchados ([history]).
 */
fun playlistPrompt(
    mode: TodayAudioMode,
    hour: Int,
    dayOfWeek: DayOfWeek,
    history: List<ListeningEntry>,
    language: String
): String = buildString {
    val contextLabel =
        when (mode) {
            TodayAudioMode.CAR -> "driving in car (high focus, no video)"
            TodayAudioMode.HEADPHONES_NIGHT -> "headphones late at night (relaxed, atmospheric)"
            TodayAudioMode.HEADPHONES_DAY -> "headphones during the day (personal flow)"
            TodayAudioMode.DEFAULT -> "speakers or general listening"
        }
    append("Recommend 4 diverse music playlists for a launcher card. Reply ONLY with a JSON array ")
    append("of 4 objects: [{\"label\":\"...\",\"query\":\"...\"}]. ")
    append("Each 'label' must be 1-2 short words in language code '$language', max 16 chars, no emoji. ")
    append("Each 'query' must be a concise music search phrase (artist, genre or mood mix), no URLs.\n")
    append("Context: day=$dayOfWeek, hour=$hour:00 (${timeBucketOf(hour)}), mode=$contextLabel.\n")
    append("Recent listening history:\n")
    val recent = history.takeLast(PROMPT_HISTORY_LIMIT).asReversed()
    if (recent.isEmpty()) {
        append("- (none yet; infer varied discovery mixes matching time and mode)")
    } else {
        recent.forEach { entry ->
            val track = listOf(entry.artist, entry.title).filter { it.isNotBlank() }.joinToString(" - ")
            append("- $track (${entry.hour}:00, ${entry.audioMode.name.lowercase()})\n")
        }
    }
}

/**
 * Valida la respuesta JSON de Nano y devuelve exactamente 4 [MoodPlaylist] listas para la cuadrícula
 * 2×2 (rellenando con [fallback] si Nano devolvió menos), o `null` si no hubo ninguna válida.
 */
fun parseNanoPlaylists(raw: String, fallback: List<MoodPlaylist>): List<MoodPlaylist>? {
    val cleaned = nanoOutput(raw, Output.JSON)
    val root =
        parseJsonArraySafe(cleaned)
            ?: extractJsonArraySlice(cleaned)?.let(::parseJsonArraySafe)
            ?: return null
    val seenQueries = HashSet<String>()
    val seenLabels = HashSet<String>()
    val parsed = ArrayList<MoodPlaylist>(TARGET_PLAYLIST_COUNT)
    for (item in root) {
        val map = item as? Map<*, *> ?: continue
        val label = map.text("label")?.trim().orEmpty()
        val query = map.text("query")?.trim().orEmpty()
        if (!isValidPlaylistItem(label, query)) continue
        val labelKey = label.lowercase()
        val queryKey = query.lowercase()
        if (!seenLabels.add(labelKey) || !seenQueries.add(queryKey)) continue
        parsed += MoodPlaylist(id = "nano_${parsed.size}", query = query, customLabel = label, directLabel = true)
        if (parsed.size == TARGET_PLAYLIST_COUNT) break
    }
    if (parsed.isEmpty()) return null
    for (base in fallback) {
        if (parsed.size >= TARGET_PLAYLIST_COUNT) break
        if (seenQueries.add(base.query.lowercase())) parsed += base
    }
    return parsed
}

private fun isValidPlaylistItem(label: String, query: String): Boolean {
    if (label.isEmpty() || label.length > MAX_LABEL_CHARS || '\n' in label || '\r' in label) return false
    if (query.length !in MIN_QUERY_CHARS..MAX_QUERY_CHARS || '\n' in query || '\r' in query) return false
    val lowerQuery = query.lowercase()
    return !lowerQuery.contains("http://") && !lowerQuery.contains("https://")
}

private fun parseJsonArraySafe(text: String): List<*>? = try {
    parseJson(text) as? List<*>
} catch (_: JsonException) {
    null
}

private fun extractJsonArraySlice(text: String): String? {
    val start = text.indexOf('[')
    val end = text.lastIndexOf(']')
    return if (start >= 0 && end > start) text.substring(start, end + 1) else null
}

/** Serializa el historial local de reproducción para guardarlo fuera de la copia de seguridad. */
fun listeningToJson(entries: List<ListeningEntry>): String = toJson(
    entries.map {
        mapOf(
            "artist" to it.artist,
            "title" to it.title,
            "hour" to it.hour,
            "mode" to it.audioMode.name,
            "at" to it.at
        )
    }
)

/** Lee el historial guardado con [listeningToJson]; devuelve lista vacía si está corrupto. */
fun listeningFromJson(raw: String): List<ListeningEntry> = try {
    val root = parseJson(raw) as? List<*> ?: return emptyList()
    root.mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        val mode =
            map.text("mode")?.let { name -> TodayAudioMode.entries.firstOrNull { it.name == name } }
                ?: TodayAudioMode.DEFAULT
        ListeningEntry(
            artist = map.text("artist").orEmpty(),
            title = map.text("title").orEmpty(),
            hour = map.number("hour")?.toInt() ?: 0,
            audioMode = mode,
            at = map.number("at")?.toLong() ?: 0L
        )
    }
} catch (_: JsonException) {
    emptyList()
}

/** Serializa las playlists generadas por Nano para reutilizarlas entre aperturas sin volver a inferir. */
fun playlistsToJson(items: List<MoodPlaylist>): String = toJson(
    items.map {
        mapOf(
            "id" to it.id,
            "query" to it.query,
            "label" to it.customLabel,
            "direct" to it.directLabel
        )
    }
)

/** Lee las playlists cacheadas con [playlistsToJson]; devuelve `null` si está vacío o corrupto. */
fun playlistsFromJson(raw: String): List<MoodPlaylist>? = try {
    val root = parseJson(raw) as? List<*> ?: return null
    root.mapNotNull { item ->
        val map = item as? Map<*, *> ?: return@mapNotNull null
        val id = map.text("id")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val query = map.text("query")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val label = map.text("label")
        val direct = map["direct"] as? Boolean ?: (label != null)
        MoodPlaylist(id = id, query = query, customLabel = label, directLabel = direct)
    }.takeIf { it.isNotEmpty() }
} catch (_: JsonException) {
    null
}
