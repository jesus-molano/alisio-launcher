package dev.jesusmolano.alisio.data.today

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.core.today.ListeningEntry
import dev.jesusmolano.alisio.core.today.MoodPlaylist
import dev.jesusmolano.alisio.core.today.TodayAudioMode
import dev.jesusmolano.alisio.core.today.listeningFromJson
import dev.jesusmolano.alisio.core.today.listeningToJson
import dev.jesusmolano.alisio.core.today.moodPlaylistsFor
import dev.jesusmolano.alisio.core.today.parseNanoPlaylists
import dev.jesusmolano.alisio.core.today.playlistCacheKey
import dev.jesusmolano.alisio.core.today.playlistPrompt
import dev.jesusmolano.alisio.core.today.playlistsFromJson
import dev.jesusmolano.alisio.core.today.playlistsToJson
import dev.jesusmolano.alisio.core.today.recordListening
import dev.jesusmolano.alisio.data.ai.GeminiNano
import java.io.IOException
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

private val Context.musicTasteStore by preferencesDataStore("music_taste")

private const val TAG = "MusicTasteRepository"
private const val NANO_STATUS_WAIT_MILLIS = 1_500L

/**
 * Historial local reciente de música y recomendaciones cacheadas de Gemini Nano para «Hoy».
 * Todo vive en su propio DataStore sin copia en la nube ni salida del dispositivo.
 */
class MusicTasteRepository(
    context: Context,
    private val gemini: GeminiNano,
    private val clock: Clock,
    private val scope: CoroutineScope
) {
    private val store = context.applicationContext.musicTasteStore
    private val stateMutex = Mutex()
    private var history: List<ListeningEntry> = emptyList()
    private var cachedKey: String? = null
    private var loaded = false
    private var desiredEnabled = false
    private var generation = 0L
    private var generateJob: Job? = null
    private var activeKey: String? = null

    private val _playlists = MutableStateFlow<List<MoodPlaylist>?>(null)

    /** Playlists curadas por Nano para el contexto actual, o `null` si toca el respaldo determinista. */
    val playlists: StateFlow<List<MoodPlaylist>?> = _playlists.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    init {
        scope.launch { stateMutex.withLock { ensureLoadedLocked() } }
    }

    /** Registra pasivamente lo que empieza a sonar para mejorar las siguientes recomendaciones. */
    fun record(artist: String?, title: String?, hour: Int, mode: TodayAudioMode, at: Long) {
        val cleanArtist = artist?.trim().orEmpty()
        val cleanTitle = title?.trim().orEmpty()
        if (cleanArtist.isEmpty() && cleanTitle.isEmpty()) return
        scope.launch {
            val updated =
                stateMutex.withLock {
                    ensureLoadedLocked()
                    val next = recordListening(history, ListeningEntry(cleanArtist, cleanTitle, hour, mode, at))
                    if (next == history) return@withLock null
                    history = next
                    next
                } ?: return@launch
            write { it[HISTORY] = listeningToJson(updated) }
        }
    }

    /**
     * Pide a Gemini Nano 4 playlists adaptadas si el contexto ([mode], franja de [hour] e historial)
     * cambió desde la última respuesta guardada o si se pidió renovación manual ([force]).
     */
    fun refreshIfNeeded(
        mode: TodayAudioMode,
        hour: Int,
        dayOfWeek: DayOfWeek,
        enabled: Boolean,
        recentArtist: String? = null,
        force: Boolean = false
    ) {
        if (!enabled) {
            scope.launch {
                stateMutex.withLock {
                    desiredEnabled = false
                    generation++
                    generateJob?.cancel()
                    generateJob = null
                    activeKey = null
                    _busy.value = false
                    _playlists.value = null
                }
            }
            return
        }
        if (gemini.status.value.availability == NanoAvailability.UNKNOWN) {
            gemini.refresh()
        }
        val today = Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault()).toLocalDate()
        val language = Locale.getDefault().language.ifBlank { "en" }
        scope.launch {
            val launchInfo =
                stateMutex.withLock {
                    desiredEnabled = true
                    ensureLoadedLocked()
                    if (!desiredEnabled) return@withLock null
                    val currentHistory = history
                    val key = playlistCacheKey(today, mode, hour, currentHistory, language)
                    if (!force && cachedKey == key && _playlists.value != null) return@withLock null
                    if (!force && generateJob?.isActive == true && activeKey == key) return@withLock null
                    generateJob?.cancel()
                    val myGen = ++generation
                    activeKey = key
                    _busy.value = true
                    Triple(myGen, key, currentHistory)
                } ?: return@launch
            val (myGen, key, historySnapshot) = launchInfo
            val job =
                scope.launch {
                    try {
                        val status =
                            withTimeoutOrNull(NANO_STATUS_WAIT_MILLIS) {
                                gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                            }
                        if (status?.availability != NanoAvailability.AVAILABLE) return@launch
                        val fallback = moodPlaylistsFor(mode, hour, recentArtist)
                        val prompt = playlistPrompt(mode, hour, dayOfWeek, historySnapshot, language)
                        when (val result = gemini.generate(prompt, specOf(GeminiTask.PLAYLISTS))) {
                            is NanoResult.Ok -> {
                                val parsed = parseNanoPlaylists(result.text, fallback) ?: return@launch
                                val shouldPersist =
                                    stateMutex.withLock {
                                        if (generation != myGen || !desiredEnabled) return@withLock false
                                        cachedKey = key
                                        _playlists.value = parsed
                                        true
                                    }
                                if (shouldPersist) {
                                    write { prefs ->
                                        prefs[CACHE_KEY] = key
                                        prefs[PLAYLISTS] = playlistsToJson(parsed)
                                    }
                                }
                            }

                            is NanoResult.Failed, NanoResult.Yielded -> Unit
                        }
                    } finally {
                        stateMutex.withLock {
                            if (generation == myGen) _busy.value = false
                        }
                    }
                }
            stateMutex.withLock {
                if (generation == myGen) generateJob = job else job.cancel()
            }
        }
    }

    private suspend fun ensureLoadedLocked() {
        if (loaded) return
        val stored = store.data.catch { emit(emptyPreferences()) }.first()
        history = stored[HISTORY]?.let(::listeningFromJson).orEmpty()
        cachedKey = stored[CACHE_KEY]
        _playlists.value = stored[PLAYLISTS]?.let(::playlistsFromJson)
        loaded = true
    }

    private suspend fun write(change: (MutablePreferences) -> Unit) {
        try {
            store.edit(change)
        } catch (e: IOException) {
            Log.w(TAG, "No se ha podido guardar el historial musical", e)
        }
    }

    private companion object {
        val HISTORY = stringPreferencesKey("listening_history")
        val CACHE_KEY = stringPreferencesKey("playlists_cache_key")
        val PLAYLISTS = stringPreferencesKey("nano_playlists")
    }
}
