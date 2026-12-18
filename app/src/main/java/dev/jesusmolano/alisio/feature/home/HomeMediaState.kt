package dev.jesusmolano.alisio.feature.home

import dev.jesusmolano.alisio.core.media.PlayerSeen
import dev.jesusmolano.alisio.core.media.hiddenAfter
import dev.jesusmolano.alisio.core.media.musicPieceDelay
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.media.MediaSessions
import dev.jesusmolano.alisio.data.media.MusicStarter
import dev.jesusmolano.alisio.data.media.NowPlaying
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/**
 * Qué suena, qué enseña el reproductor y si sale la pieza «Música», para [HomeViewModel]. [media] y
 * [musicPieceShown] empiezan a escuchar (`SharingStarted.Eagerly`) al crearse, en [scope].
 */
internal class HomeMediaState(
    private val mediaSessions: MediaSessions,
    private val music: MusicStarter,
    private val playerEnabled: StateFlow<Boolean?>,
    private val scope: CoroutineScope
) {
    // Si hay un toque en la pieza o en «Reanudar» esperando a que la app suene (playMusic).
    internal val musicStarting = MutableStateFlow(false)

    // Lo último visto con el reproductor apartado a mano; `null` si está a la vista. Solo en memoria:
    // apartarlo es cosa del momento, no una preferencia. Va antes de [media], que lo lee al crearse.
    internal val playerHidden = MutableStateFlow<PlayerSeen?>(null)

    /**
     * Lo que suena y lo que enseña el reproductor a la vista, para Ahora y la pieza «Música»; `null`
     * hasta que [MediaSessions.ready] y las preferencias digan qué hay. Cada aviso solo despierta el
     * cálculo, que lee los valores actuales: `MediaSessions` publica las sesiones antes que `ready`, y
     * así un `ready` nuevo nunca se junta con sesiones viejas.
     */
    internal val media: StateFlow<MediaNow?> =
        merge(
            mediaSessions.playingApps,
            mediaSessions.playing,
            mediaSessions.watching,
            mediaSessions.ready,
            playerHidden,
            playerEnabled
        ).map { currentMedia() }
            .distinctUntilChanged()
            .stateIn(scope, SharingStarted.Eagerly, currentMedia())

    private fun currentMedia(): MediaNow? {
        val enabled = playerEnabled.value
        if (!mediaSessions.ready.value || enabled == null) return null
        // El mismo filtro que [HomeViewModel.player] y que HomeScreen con `Prefs.playerEnabled`: lo que se ve.
        val shown =
            mediaSessions.playing.value?.takeIf { enabled && hiddenAfter(playerHidden.value, it.seen()) == null }
        return MediaNow(
            playingApps = mediaSessions.playingApps.value,
            watching = mediaSessions.watching.value,
            playerApp = shown?.packageName,
            playerIsMusic = shown != null && music.isMusic(shown.packageName)
        )
    }

    /**
     * Si se enseña la pieza «Música»: solo sin nada sonando ni música a la vista en el reproductor, y
     * con el margen de [musicPieceDelay] para que no parpadee mientras la app arranca o cambia de canción.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val musicPieceShown: StateFlow<Boolean> = run {
        // El primer frame ya cuenta con la música en pausa a la vista: si no, la pieza saldría y se iría.
        var hidden = mediaSessions.playingApps.value.isNotEmpty() || media.value?.playerIsMusic == true
        // Todo sale de una sola instantánea, [media]: leer `watching` o `playingApps` de MediaSessions por
        // separado podría juntarlos con un `playerIsMusic` viejo y enseñar la pieza un instante. Con
        // `media == null` (aún sin datos) no se emite y se mantiene lo anterior.
        combine(media.filterNotNull(), musicStarting) { m, starting ->
            PieceInput(m.watching, m.playingApps.isNotEmpty(), starting, m.playerIsMusic)
        }
            .distinctUntilChanged()
            .transformLatest { (watching, playing, starting, musicShown) ->
                val wait = musicPieceDelay(watching, playing, starting, hidden, musicShown)
                if (wait == null) {
                    hidden = true
                    emit(false)
                } else {
                    // transformLatest corta la espera si vuelve a sonar algo antes de acabar.
                    delay(wait)
                    hidden = false
                    emit(true)
                }
            }.stateIn(scope, SharingStarted.Eagerly, !hidden)
    }

    /**
     * Ver [HomeViewModel.playMusic]. [launch] abre la app como cualquier otra (con su pausa y su
     * apertura en el historial) si la música no suena a tiempo.
     */
    fun playMusic(app: AppEntry, stillShown: () -> Boolean, onFailed: () -> Unit, launch: (AppEntry) -> Boolean) {
        if (musicJob?.isActive == true) return
        musicJob =
            scope.launch {
                musicStarting.value = true
                try {
                    if (!music.resume(app.component.packageName) && stillShown() && !launch(app)) onFailed()
                } finally {
                    musicStarting.value = false
                }
            }
    }

    private var musicJob: Job? = null

    /** Ver [HomeViewModel.hidePlayer]. */
    fun hidePlayer(): () -> Unit {
        val shown = mediaSessions.playing.value
        val before = playerHidden.value
        playerHidden.value = shown?.seen()
        val resumePackage = shown?.takeIf { it.playing }?.packageName
        if (resumePackage != null) mediaSessions.pause()
        return {
            playerHidden.value = before
            if (resumePackage != null) mediaSessions.play(resumePackage)
        }
    }
}

/**
 * @param playingApps los paquetes que suenan.
 * @param playerApp el paquete que enseña el reproductor a la vista, aunque esté en pausa; `null` si
 *   no se ve (apagado, apartado o sin sesiones).
 */
internal data class MediaNow(
    val playingApps: Set<String>,
    val watching: Boolean,
    val playerApp: String?,
    val playerIsMusic: Boolean
)

private data class PieceInput(
    val watching: Boolean,
    val playing: Boolean,
    val starting: Boolean,
    val musicPlayerShown: Boolean
)

internal fun NowPlaying.seen() = PlayerSeen(packageName, playing)
