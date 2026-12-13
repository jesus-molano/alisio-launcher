package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import android.os.Process
import android.os.UserHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.jesusmolano.alisio.AppContainer
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.intentPrompt
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.clip.copiedRecently
import dev.jesusmolano.alisio.core.day.DayBrief
import dev.jesusmolano.alisio.core.day.dayBriefPrompt
import dev.jesusmolano.alisio.core.day.dayBriefVisible
import dev.jesusmolano.alisio.core.day.validDayLine
import dev.jesusmolano.alisio.core.day.wantsDayLine
import dev.jesusmolano.alisio.core.dock.MAX_DOCK_SLOTS
import dev.jesusmolano.alisio.core.dock.mostUsed
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.glance.Place
import dev.jesusmolano.alisio.core.icons.CustomIcon
import dev.jesusmolano.alisio.core.icons.IconShape
import dev.jesusmolano.alisio.core.icons.IconStyle
import dev.jesusmolano.alisio.core.icons.PackFallback
import dev.jesusmolano.alisio.core.icons.customLabel
import dev.jesusmolano.alisio.core.lock.LockAction
import dev.jesusmolano.alisio.core.lock.LockTarget
import dev.jesusmolano.alisio.core.media.PlayerSeen
import dev.jesusmolano.alisio.core.media.hiddenAfter
import dev.jesusmolano.alisio.core.media.musicKey
import dev.jesusmolano.alisio.core.media.musicPieceDelay
import dev.jesusmolano.alisio.core.notes.noteNanoAgenda
import dev.jesusmolano.alisio.core.notify.mayReadMessages
import dev.jesusmolano.alisio.core.now.CallRecord
import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.ConnectedAudio
import dev.jesusmolano.alisio.core.now.DayLater
import dev.jesusmolano.alisio.core.now.DayPhase
import dev.jesusmolano.alisio.core.now.NowApp
import dev.jesusmolano.alisio.core.now.NowFeedback
import dev.jesusmolano.alisio.core.now.NowInput
import dev.jesusmolano.alisio.core.now.NowMusic
import dev.jesusmolano.alisio.core.now.NowNearby
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.NowView
import dev.jesusmolano.alisio.core.now.PlaceCell
import dev.jesusmolano.alisio.core.now.PlacedOpening
import dev.jesusmolano.alisio.core.now.ROUTE_LATE_MILLIS
import dev.jesusmolano.alisio.core.now.SeenApps
import dev.jesusmolano.alisio.core.now.WhySubject
import dev.jesusmolano.alisio.core.now.bluetoothCases
import dev.jesusmolano.alisio.core.now.clipOffer
import dev.jesusmolano.alisio.core.now.clipOfferShown
import dev.jesusmolano.alisio.core.now.dayLater
import dev.jesusmolano.alisio.core.now.dayPhase
import dev.jesusmolano.alisio.core.now.homeCell
import dev.jesusmolano.alisio.core.now.imageClipOffer
import dev.jesusmolano.alisio.core.now.latestSeen
import dev.jesusmolano.alisio.core.now.nearbyKind
import dev.jesusmolano.alisio.core.now.nextNowView
import dev.jesusmolano.alisio.core.now.nowNearby
import dev.jesusmolano.alisio.core.now.routeEvent
import dev.jesusmolano.alisio.core.now.routeKey
import dev.jesusmolano.alisio.core.now.sameNumber
import dev.jesusmolano.alisio.core.now.suggest
import dev.jesusmolano.alisio.core.now.validWhy
import dev.jesusmolano.alisio.core.now.whyFacts
import dev.jesusmolano.alisio.core.now.whyPrompt
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.channelKey
import dev.jesusmolano.alisio.core.people.forgetChannels
import dev.jesusmolano.alisio.core.people.openingsByPerson
import dev.jesusmolano.alisio.core.people.orderedChannels
import dev.jesusmolano.alisio.core.scene.ActiveScene
import dev.jesusmolano.alisio.core.scene.NIGHT_DOCK_MAX
import dev.jesusmolano.alisio.core.scene.NightNow
import dev.jesusmolano.alisio.core.scene.SceneAudio
import dev.jesusmolano.alisio.core.scene.SceneInput
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.activeScene
import dev.jesusmolano.alisio.core.scene.carDockKeys
import dev.jesusmolano.alisio.core.scene.fromFavorite
import dev.jesusmolano.alisio.core.scene.headphonesSince
import dev.jesusmolano.alisio.core.scene.isFlashlightApp
import dev.jesusmolano.alisio.core.scene.nightNow
import dev.jesusmolano.alisio.core.scene.sceneDockKeys
import dev.jesusmolano.alisio.core.search.Usage
import dev.jesusmolano.alisio.core.theme.MonoTint
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.core.zones.ZoneId as IslandId
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.data.ai.ReplySuggester
import dev.jesusmolano.alisio.data.ai.ReplySuggestion
import dev.jesusmolano.alisio.data.apps.AppCustomRepository
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppsRepository
import dev.jesusmolano.alisio.data.apps.CustomImages
import dev.jesusmolano.alisio.data.apps.IconPackCatalog
import dev.jesusmolano.alisio.data.apps.IconPackInfo
import dev.jesusmolano.alisio.data.apps.PackIcon
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.SystemApps
import dev.jesusmolano.alisio.data.bluetooth.BluetoothAudio
import dev.jesusmolano.alisio.data.bluetooth.PairedAudio
import dev.jesusmolano.alisio.data.calls.CallLogSource
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.day.DayBriefRepository
import dev.jesusmolano.alisio.data.db.Forgotten
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.glance.GlanceRepository
import dev.jesusmolano.alisio.data.glance.NextAlarm
import dev.jesusmolano.alisio.data.history.LaunchHistory
import dev.jesusmolano.alisio.data.home.GestureTarget
import dev.jesusmolano.alisio.data.home.HomeConfigRepository
import dev.jesusmolano.alisio.data.home.IconGestureRepository
import dev.jesusmolano.alisio.data.home.SlotConfig
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.data.home.dockAppKeys
import dev.jesusmolano.alisio.data.location.Here
import dev.jesusmolano.alisio.data.location.PlaceSource
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.lock.LockState
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.data.media.MediaSessions
import dev.jesusmolano.alisio.data.media.MusicStarter
import dev.jesusmolano.alisio.data.media.NotificationAccess
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.data.media.PendingMessage
import dev.jesusmolano.alisio.data.media.ReplySender
import dev.jesusmolano.alisio.data.notes.NotesRepository
import dev.jesusmolano.alisio.data.now.ForgottenRepository
import dev.jesusmolano.alisio.data.now.NearbySource
import dev.jesusmolano.alisio.data.now.NowFeedbackRepository
import dev.jesusmolano.alisio.data.pause.LaunchPause
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.system.PhoneControls
import dev.jesusmolano.alisio.data.usage.UsageAccess
import dev.jesusmolano.alisio.data.zones.ZonesRepository
import dev.jesusmolano.alisio.feature.people.WHATSAPP_FALLBACK_LABEL
import dev.jesusmolano.alisio.feature.people.WHATSAPP_PACKAGE
import dev.jesusmolano.alisio.feature.people.opensWhatsApp
import dev.jesusmolano.alisio.feature.people.whatsappApp
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// Las frases del porqué que se recuerdan: una por placa mantenida, en memoria.
private const val WHY_CACHE_SIZE = 8

class HomeViewModel(
    private val appsRepository: AppsRepository,
    private val homeConfig: HomeConfigRepository,
    private val iconGestures: IconGestureRepository,
    private val history: LaunchHistory,
    private val nowFeedback: NowFeedbackRepository,
    private val bluetoothAudio: BluetoothAudio,
    private val notificationAccess: NotificationAccess,
    private val mediaSessions: MediaSessions,
    private val usageAccess: UsageAccess,
    private val pause: LaunchPause,
    private val clock: Clock,
    private val glanceSource: GlanceRepository,
    private val appCustom: AppCustomRepository,
    private val images: CustomImages,
    private val iconPacks: IconPackCatalog,
    zones: ZonesRepository,
    private val forgotten: ForgottenRepository,
    private val contacts: ContactsRepository,
    private val notesSource: NotesRepository,
    private val music: MusicStarter,
    // Si el Inicio enseña el reproductor (`Prefs.playerEnabled`); `null` hasta leer las preferencias.
    private val playerEnabled: StateFlow<Boolean?>,
    // `Prefs.nowEnabled` y `Prefs.liveNow`, para el tic de minuto de Ahora; `null` hasta leerlas.
    private val nowEnabled: StateFlow<Boolean?>,
    private val liveNowEnabled: StateFlow<Boolean?>,
    private val appLock: AppLock,
    private val settings: AlisioSettings,
    private val places: PlaceSource,
    private val nearby: NearbySource,
    private val systemApps: SystemApps,
    private val callLog: CallLogSource,
    private val gemini: GeminiNano,
    private val replySender: ReplySender,
    private val replySuggester: ReplySuggester,
    private val dayBriefs: DayBriefRepository,
    private val phoneControls: PhoneControls
) : ViewModel() {
    /** La app de música por defecto; la usan la pieza «Música» y la sugerencia «Reanudar». */
    val musicApp: StateFlow<AppEntry?> = music.app

    /** Los paquetes que cuentan como apps de música, para ponerlas primero al elegir una. */
    fun musicPackages(): Set<String> = music.musicPackages()

    /** La última carátula guardada de cada app de música: la lleva la sugerencia «Reanudar». */
    val musicArt: StateFlow<Map<String, Bitmap>> = music.lastArt

    // Si hay un toque en la pieza o en «Reanudar» esperando a que la app suene (playMusic).
    private val musicStarting = MutableStateFlow(false)

    // Lo último visto con el reproductor apartado a mano; `null` si está a la vista. Solo en memoria:
    // apartarlo es cosa del momento, no una preferencia. Va antes de [media], que lo lee al crearse.
    private val playerHidden = MutableStateFlow<PlayerSeen?>(null)

    // La escena que manda ([scene]). Va aquí arriba porque la regla de música la lee al construirse.
    private val _scene = MutableStateFlow<ActiveScene?>(null)

    /**
     * Lo que suena y lo que enseña el reproductor a la vista, para Ahora y la pieza «Música»; `null`
     * hasta que [MediaSessions.ready] y las preferencias digan qué hay. Cada aviso solo despierta el
     * cálculo, que lee los valores actuales: `MediaSessions` publica las sesiones antes que `ready`, y
     * así un `ready` nuevo nunca se junta con sesiones viejas.
     */
    private val media: StateFlow<MediaNow?> =
        merge(
            mediaSessions.playingApps,
            mediaSessions.playing,
            mediaSessions.watching,
            mediaSessions.ready,
            playerHidden,
            playerEnabled
        ).map { currentMedia() }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, currentMedia())

    private fun currentMedia(): MediaNow? {
        val enabled = playerEnabled.value
        if (!mediaSessions.ready.value || enabled == null) return null
        // El mismo filtro que [player] y que HomeScreen con `Prefs.playerEnabled`: lo que se ve.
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
     * @param playingApps los paquetes que suenan.
     * @param playerApp el paquete que enseña el reproductor a la vista, aunque esté en pausa; `null` si
     *   no se ve (apagado, apartado o sin sesiones).
     */
    private data class MediaNow(
        val playingApps: Set<String>,
        val watching: Boolean,
        val playerApp: String?,
        val playerIsMusic: Boolean
    )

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
            }.stateIn(viewModelScope, SharingStarted.Eagerly, !hidden)
    }

    private data class PieceInput(
        val watching: Boolean,
        val playing: Boolean,
        val starting: Boolean,
        val musicPlayerShown: Boolean
    )

    /**
     * Pone la app de música sin abrirla ([MusicStarter.resume]); si en 1,5 s no suena, la abre como
     * cualquier otra app (con su pausa y su apertura en el historial). [onFailed] avisa si ni eso.
     *
     * Mientras espera, otro toque no hace nada: si no, saldrían dos órdenes y dos aperturas. La app
     * solo se abre si el Inicio sigue a la vista ([stillShown]): si el dueño se ha ido a otra app en
     * ese tiempo, la de música no debe ponerse delante.
     */
    fun playMusic(app: AppEntry, stillShown: () -> Boolean, onFailed: () -> Unit) {
        if (musicJob?.isActive == true) return
        musicJob =
            viewModelScope.launch {
                musicStarting.value = true
                try {
                    if (!music.resume(app.component.packageName) && stillShown() && !launch(app)) onFailed()
                } finally {
                    musicStarting.value = false
                }
            }
    }

    private var musicJob: Job? = null

    /** Las notas del Inicio, la más reciente primero. */
    val notes: StateFlow<List<HomeNote>> = notesSource.notes

    /** Tacha una nota. Devuelve cómo deshacerlo. */
    fun removeNote(note: HomeNote): () -> Unit = notesSource.remove(note)

    // «Tachar la nota al convertirla» (G4e): la UndoBar cuenta en reloj real y seguiría contando con
    // el editor delante, así que la nota se tacha al volver (onHomeStopped arma, onHomeStarted publica).
    private var strikePending: HomeNote? = null
    private var strikeArmed = false
    private val strikeReady = MutableStateFlow<HomeNote?>(null)

    /** La nota convertida que toca tachar ya, con el Inicio otra vez a la vista; `null` si ninguna. */
    val noteToStrike: StateFlow<HomeNote?> = strikeReady.asStateFlow()

    /** Tacha [note] cuando el dueño vuelva del editor del calendario o del reloj. */
    fun strikeOnReturn(note: HomeNote) {
        strikePending = note
        strikeArmed = false
    }

    /** Recoge la nota de [noteToStrike] para tacharla una sola vez. */
    fun takeNoteToStrike(): HomeNote? = strikeReady.value.also { strikeReady.value = null }

    /** Si Gemini Nano está en el teléfono: sin él, ninguna nota ofrece «Entender con Gemini». */
    val nanoStatus: StateFlow<NanoStatus> = gemini.status

    private val noteGeminiFlow = MutableStateFlow<NoteGemini?>(null)
    private var noteGeminiJob: Job? = null

    // La salida de Nano por nota y texto, solo mientras vive el Inicio: tocar otra vez la misma nota
    // no vuelve a gastar batería ni cuota. Un fallo no se guarda, así «Reintentar» sí pregunta.
    private val noteGeminiCache = mutableMapOf<Pair<Long, String>, String>()

    /** Lo que Gemini ha entendido de la nota tocada; `null` con la hoja cerrada. */
    val noteGemini: StateFlow<NoteGemini?> = noteGeminiFlow

    /**
     * Pide a Gemini Nano el evento o la alarma de [note] ([intentPrompt]) y lo comprueba con
     * [noteNanoAgenda], que lee el día desde que se escribió la nota. Solo la llama un toque en el
     * icono de la nota; los interruptores y el modelo los mira la pantalla.
     */
    fun understandNote(note: HomeNote) {
        noteGeminiJob?.cancel()
        val key = note.id to note.text
        noteGeminiCache[key]?.let {
            noteGeminiFlow.value = noteGeminiDone(note, it)
            return
        }
        noteGeminiFlow.value = NoteGemini.Loading(note)
        noteGeminiJob =
            viewModelScope.launch {
                val result = gemini.generate(intentPrompt(note.text), specOf(GeminiTask.INTENT))
                noteGeminiFlow.value =
                    when (result) {
                        is NanoResult.Ok -> {
                            noteGeminiCache[key] = result.text
                            noteGeminiDone(note, result.text)
                        }

                        is NanoResult.Failed -> NoteGemini.Failed(note, result.reason)

                        // INTENT no cede (specOf); si pasara, es como si estuviera ocupado.
                        NanoResult.Yielded -> NoteGemini.Failed(note, NanoFailure.BUSY)
                    }
            }
    }

    /** Al cerrar la hoja: una petición a medias se cancela y no se guarda. */
    fun closeNoteGemini() {
        noteGeminiJob?.cancel()
        noteGeminiFlow.value = null
    }

    // La fecha se lee al llegar la respuesta: con la caché, la misma salida puede llegar ya pasada.
    private fun noteGeminiDone(note: HomeNote, raw: String): NoteGemini.Done {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), zone)
        val written = Instant.ofEpochMilli(note.createdAt).atZone(zone)
        return NoteGemini.Done(note, noteNanoAgenda(raw, note.text, written, now), now)
    }

    /** La agenda: las iniciales dibujadas y la elección de favoritas en los ajustes las encuentran. */
    val people: StateFlow<List<Person>> = contacts.people

    /** Si hay permiso para leer la agenda; sin él no hay caras favoritas ni iniciales de personas. */
    val contactsGranted: StateFlow<Boolean> = contacts.granted

    val photos: ContactPhotos = contacts.photos

    /** Cuándo acaba cada cuenta atrás en curso, por paquete: el reloj del dock la enseña. */
    val timers: StateFlow<Map<String, Long>> = notificationAccess.timers

    /**
     * Cuánto se usa cada app y cada persona ahora mismo (frecencia, §5.3), para elegir qué abre una
     * inicial dibujada. Se calcula al pedirlo: solo hace falta al acabar un trazo.
     */
    fun usageNow(): Map<String, Double> {
        val openings = history.openings.value
        val channels = forgetChannels(openings, forgotten.marksOf(Forgotten.KIND_CHANNEL))
        return Usage.from(channels + openingsByPerson(openings), clock.now(), ZoneId.systemDefault()).frecency
    }

    /** Los canales de [person] que se pueden usar, el principal primero, según lo aprendido. */
    fun channelsOf(person: Person): List<Channel> {
        // Sin ninguna fila de WhatsApp en la agenda es que WhatsApp ya no las escribe (§9): se ofrece igual.
        val noRows = contacts.people.value.none { it.whatsappRows.isNotEmpty() }
        return orderedChannels(person.lookupKey, person.channels(noRows), usageNow())
    }

    /** Apunta el canal usado, igual que desde la barra: de ahí sale el canal aprendido. */
    fun recordContact(person: Person, channel: Channel) =
        history.record(LaunchHistory.TYPE_CONTACT, channelKey(person.lookupKey, channel))

    /** Lo que está en curso (docs/IDEAS.md §2.7), si «En curso» está encendido y hay algo. */
    val live: StateFlow<LiveNow?> = notificationAccess.live

    init {
        // Al callar o devolver una app, el servicio vuelve a elegir: si había otra cosa en curso, sale.
        viewModelScope.launch {
            settings.prefs.map { it?.liveMuted }.filterNotNull().distinctUntilChanged().drop(1).collect {
                notificationAccess.refreshLive()
            }
        }
    }

    /** La X de En curso: lo oculta mientras dure su aviso. Devuelve cómo deshacerlo. */
    fun hideLive(live: LiveNow): () -> Unit {
        notificationAccess.hideLive(live.key)
        return { notificationAccess.unhideLive(live.key) }
    }

    /** «No enseñar lo que está en curso de esta app», desde la hoja del porqué. Devuelve cómo deshacerlo. */
    fun muteLive(packageName: String): () -> Unit {
        settings.setLiveMuted(packageName, true)
        return { settings.setLiveMuted(packageName, false) }
    }

    // Por app, la última vez que el sistema la vio en primer plano: se lee al volver al Inicio y
    // solo vive en memoria (docs/IDEAS.md §3, P4). Va con el número de su lectura en un solo valor:
    // así ningún cálculo de Ahora lleva la lectura nueva con lo visto de antes (`nowFreshFrom`).
    private val seen = MutableStateFlow(SeenApps(emptyMap(), 0))

    // Cuántas lecturas de `seen` se han pedido. Una que acaba tarde no pisa a otra más nueva (latestSeen).
    private var seenRequests = 0

    /** Lo que puede decir la línea bajo la hora; qué se enseña lo decide el Inicio con la hora de cada minuto. */
    val glance: StateFlow<GlanceData> = glanceSource.data

    /** Ciudades que se llaman así, para fijar el tiempo; `null` sin red. */
    suspend fun searchPlaces(name: String, language: String): List<Place>? = glanceSource.searchPlaces(name, language)

    val shortcuts: StateFlow<List<ShortcutEntry>> = appsRepository.shortcuts

    /** Si hay acceso a uso; sin él, el Interior de app ofrece concederlo en lugar del uso de hoy. */
    val usageGranted: StateFlow<Boolean> = usageAccess.granted

    /**
     * Destino secundario por clave de app. Un destino que ya no existe (app desinstalada, acceso
     * directo que su app ha retirado) no sale aquí, pero sigue guardado por si vuelve.
     */
    val swipeTargets: StateFlow<Map<String, SwipeTarget>> =
        combine(appsRepository.apps, appsRepository.shortcuts, iconGestures.targets) { apps, shortcuts, targets ->
            if (targets.isEmpty()) return@combine emptyMap()
            val appByKey = apps.orEmpty().associateBy { it.key.toString() }
            val shortcutByKey = shortcuts.associateBy { it.key }
            buildMap {
                targets.forEach { (owner, target) ->
                    val resolved =
                        when (target) {
                            is GestureTarget.App -> appByKey[target.appKey]?.let(SwipeTarget::App)
                            is GestureTarget.Shortcut -> shortcutByKey[target.key]?.let(SwipeTarget::Shortcut)
                        }
                    if (resolved != null) put(owner, resolved)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /**
     * Lo que suena o lo último que sonó; `null` sin sesiones, sin acceso a notificaciones o si se ha
     * apartado con [hidePlayer] y nada ha vuelto a sonar ([hiddenAfter]).
     */
    val player: StateFlow<NowPlaying?> =
        combine(mediaSessions.playing, playerHidden) { playing, hidden ->
            playing.takeIf { hiddenAfter(hidden, it?.seen()) == null }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Las apps con alguna sugerencia de Ahora silenciada para siempre, para poder devolverlas. */
    val silencedSuggestions: StateFlow<List<AppEntry>> =
        combine(appsRepository.apps, nowFeedback.feedback) { apps, feedback ->
            val silenced = feedback.filterValues { it.silenced }.keys.mapTo(HashSet()) { it.second }
            apps.orEmpty().filter { it.key.toString() in silenced }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Las apps más abiertas, para rellenar de un toque un dock vacío. Vacía sin historial: recién
     * instalado no hay nada que proponer. Una app oculta no se propone.
     */
    val dockSuggestions: StateFlow<List<AppEntry>> =
        combine(appsRepository.apps, history.openings) { apps, openings ->
            val byKey = apps.orEmpty().filterNot {
                it.hidden || it.hideFromSuggestions
            }.associateBy { it.key.toString() }
            mostUsed(openings, byKey.keys, MAX_DOCK_SLOTS).mapNotNull(byKey::get)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        // El recuerdo de lo oculto avanza con cada cambio de sesión: así «pausa y vuelve a sonar» se
        // distingue de «sigue sonando».
        viewModelScope.launch {
            mediaSessions.playing.collect { playing -> playerHidden.update { hiddenAfter(it, playing?.seen()) } }
        }
    }

    /** Notificaciones sin leer por paquete, para los puntos del dock. */
    val unread: StateFlow<Map<String, Int>> = notificationAccess.unread

    /** `null` mientras se carga la primera vez. */
    val apps: StateFlow<List<AppEntry>?> = appsRepository.apps

    /**
     * `null` hasta tener las apps y la configuración: pintar antes enseñaría huecos vacíos un instante.
     * Una app desinstalada deja su hueco vacío y desaparece de su pila, sin tocar lo guardado.
     */
    // Solo los fijados, que son los que puede haber en una pila, y solo cuando cambian: los demás
    // accesos directos cambian con cada mensaje de una app de chat y no deben repintar el dock.
    private val pinnedShortcuts =
        appsRepository.shortcuts
            .map { all -> all.filter { it.info.isPinned } }
            .distinctUntilChanged { old, new -> old.map { it.key to it.label } == new.map { it.key to it.label } }

    val dock: StateFlow<List<DockSlot>?> =
        combine(
            appsRepository.apps,
            pinnedShortcuts,
            homeConfig.dock,
            ::resolveSlots
        ).flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Los ocho huecos, también los que el número elegido oculta: para la vista previa de cada número. */
    val allSlots: StateFlow<List<DockSlot>?> =
        combine(appsRepository.apps, pinnedShortcuts, homeConfig.allSlots, ::resolveSlots)
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Fuera del hilo principal: la imagen de una pila se lee del disco la primera vez. */
    private fun resolveSlots(
        apps: List<AppEntry>?,
        shortcuts: List<ShortcutEntry>,
        slots: List<SlotConfig>?
    ): List<DockSlot>? {
        if (apps == null || slots == null) return null
        val byKey = apps.associateBy { it.key.toString() }
        val shortcutByKey = shortcuts.associateBy { it.key }
        return slots.map { slot ->
            when (slot) {
                SlotConfig.Empty -> DockSlot.Empty

                is SlotConfig.App -> byKey[slot.appKey]?.let(DockSlot::App) ?: DockSlot.Empty

                is SlotConfig.Stack ->
                    DockSlot.Stack(
                        name = slot.name,
                        apps = slot.appKeys.mapNotNull(byKey::get),
                        icon = slot.icon,
                        glyph = slot.glyph,
                        image = slot.image?.let(images::load),
                        // Uno que su app ya no publica no sale, pero sigue guardado por si vuelve.
                        shortcuts = slot.appKeys.mapNotNull(shortcutByKey::get)
                    )
            }
        }
    }

    // Agrupado aparte porque `combine` solo admite cinco flujos con tipo. Los casos de Bluetooth se
    // cuentan aquí para dejar fuera antes lo que se haya olvidado de cada app. El conectado cuenta como
    // coche también si es el elegido en la escena Coche (`carDevice`), aunque no se anuncie como tal:
    // con el coche la regla propone cualquier app; con otro dispositivo, solo audio.
    private val bluetoothInput =
        combine(
            bluetoothAudio.connected,
            settings.prefs.map { it?.carDevice }.distinctUntilChanged(),
            history.bluetoothOpenings,
            forgotten.marks
        ) { connected, carDevice, openings, marks ->
            val kept =
                openings.filter { opening ->
                    val since = marks[NowRule.BLUETOOTH.id to opening.key]
                    since == null || opening.at >= since
                }
            val current =
                connected?.let { audio ->
                    val chosenCar = carDevice != null && audio.address == carDevice
                    if (chosenCar) audio.copy(car = true) else audio
                }
            current to bluetoothCases(kept)
        }

    // Lo que no es el historial ni el dock: las apps de Dev, lo olvidado, lo visto fuera de Alisio y
    // el sitio donde está el teléfono con lo que se suele abrir en cada uno. Cada lectura de `seen` es
    // un valor nuevo, aunque repita lo visto: es el pulso que recalcula la sugerencia con la hora de
    // ahora al volver al Inicio. Se escribe tras la ubicación y las llamadas ([refreshNow]); lo que
    // llegue aún más tarde ya no cambia la placa por otra ([nextNowView]).
    private val learnedInput =
        combine(zones.assignments, forgotten.marks, seen, places.here, history.placedOpenings) {
                assignments,
                marks,
                seenApps,
                here,
                placed
            ->
            NowExtras(
                devKeys = assignments.orEmpty().filterValues { it == IslandId.Dev }.keys,
                forgotten =
                    marks.mapNotNull { (id, since) -> NowRule.parse(id.first)?.let { (it to id.second) to since } }
                        .toMap(),
                seenAt = seenApps.at,
                generation = seenApps.generation,
                here = here?.cell,
                placedOpenings = placed
            )
        }

    private class NowExtras(
        val devKeys: Set<String>,
        val forgotten: Map<Pair<NowRule, String>, Long>,
        val seenAt: Map<String, Long>,
        val generation: Int,
        val here: PlaceCell?,
        val placedOpenings: Map<String, List<PlacedOpening>>
    )

    // La app de música y lo que suena, para la regla de música y para no proponer lo que ya suena;
    // `null` mientras no se sepa qué suena ([media]). Las horas de empezar a sonar están en el
    // historial y se leen con él. Un toque en «Reanudar» cuenta ya como sonando: la placa se va con
    // el toque y no espera a que la app suene, como la pieza «Música» (musicPieceShown).
    // Con la escena Auriculares, la regla de música propone «Reanudar» sin costumbre previa: desde
    // cuándo están conectados y su nombre, para el motivo. Sigue a la escena, así que salir de ella
    // también quita la propuesta.
    private val headphonesNow =
        _scene.map { scene ->
            if (scene?.kind != SceneKind.HEADPHONES) return@map null
            val since = headphonesSince(bluetoothAudio.all.value, settings.prefs.value?.carDevice) ?: return@map null
            since to scene.device
        }

    private val musicInput =
        combine(
            musicApp,
            music.lastPlayedAt,
            music.playedAt,
            combine(musicStarting, headphonesNow, ::Pair),
            media
        ) { app, lastPlayed, playedAt, (starting, headphones), current ->
            current?.let {
                MusicNow(
                    app,
                    it.playingApps.isNotEmpty() || starting,
                    lastPlayed,
                    playedAt,
                    it,
                    headphones?.first,
                    headphones?.second
                )
            }
        }

    /**
     * @param app la app de música por defecto; `null` sin ninguna.
     * @param playedAt por paquete, cuándo sonó por última vez ([MusicStarter.playedAt]).
     * @param headphonesSince con la escena Auriculares, desde cuándo están conectados; si no, `null`.
     */
    private class MusicNow(
        val app: AppEntry?,
        val playing: Boolean,
        val lastPlayedAt: Long?,
        val playedAt: Map<String, Long>,
        val media: MediaNow,
        val headphonesSince: Long?,
        val headphones: String?
    )

    // Las apps que atienden las sugerencias que no son una app (el mapa, el marcador), para su icono.
    // Se resuelven fuera del hilo principal al volver al Inicio: la predeterminada puede cambiar.
    // `data class`: si no cambian, no vuelven a calcular Ahora ni a mirar si toca preguntar a Overpass.
    private val handlers = MutableStateFlow(NowHandlers(maps = null, dialer = null))

    private data class NowHandlers(val maps: String?, val dialer: String?)

    // «Sitios cercanos»: si está encendida, dónde se está, si el coche está conectado y cuándo llega
    // una respuesta nueva de Overpass. Qué se propone se decide con la hora del recálculo. El coche es
    // el que se anuncia como tal ([ConnectedAudio.car]) o el elegido en la escena Coche (`carDevice`),
    // aunque se hayan conectado después unos auriculares.
    private val nearbyInput =
        combine(
            settings.prefs.map { (it?.nowEnabled == true && it.nowNearby) to it?.carDevice }.distinctUntilChanged(),
            places.here,
            combine(bluetoothAudio.connected, bluetoothAudio.all, ::Pair),
            nearby.version,
            handlers
        ) { (on, carDevice), here, (connected, all), _, found ->
            val car = connected?.car == true || (carDevice != null && all.any { it.address == carDevice })
            NearbyRaw(on, here, car, found)
        }

    private class NearbyRaw(val on: Boolean, val here: Here?, val car: Boolean, val handlers: NowHandlers)

    // Las llamadas leídas al volver al Inicio. Una sin contacto en el registro (guardado después, o
    // un registro que no apuntó la clave) se reconoce por el número si se puede leer la agenda.
    private val callInput =
        combine(callLog.recent, contacts.people) { recent, people ->
            recent.calls.map { call ->
                if (call.contactKey != null) return@map call
                val key = people.firstOrNull { person -> person.phone?.let { sameNumber(it, call.number) } == true }
                key?.let { CallRecord(call.number, it.lookupKey, call.kind, call.at) } ?: call
            }
        }

    /**
     * El dock del coche ya resuelto ([carDockKeys]): lo elegido o, si no queda nada instalado, Maps y
     * la app de música. Vacío si ni eso: entonces el Inicio deja el dock de siempre. Una app oculta no
     * sale, aunque se eligiera antes de ocultarla o sea Maps: el dock la sacaría a la vista sin huella.
     * Va antes de [nowInputs], que lo usa.
     */
    val carDock: StateFlow<List<AppEntry>> =
        combine(
            appsRepository.apps,
            settings.prefs.map { it?.carApps.orEmpty() }.distinctUntilChanged(),
            musicApp
        ) { apps, chosen, musicNow ->
            val visible = apps.orEmpty().filterNot { it.hidden }
            val byKey = visible.associateBy { it.key.toString() }
            val maps = visible.firstOrNull { it.component.packageName == MAPS_PACKAGE }
            carDockKeys(chosen, byKey.keys, maps?.key?.toString(), musicNow?.key?.toString()).mapNotNull(byKey::get)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // El reloj del sistema, para proponerlo en el dock de la noche. Se pregunta una vez, fuera del hilo
    // principal, y solo con el dock de la noche encendido: apagado no hace falta saberlo.
    private val clockPackage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            settings.prefs.first { it?.nightDock == true }
            clockPackage.value = withContext(Dispatchers.IO) { systemApps.clockPackage() }
        }
    }

    /**
     * Lo que propone el dock de la noche sin elegir nada: el reloj (el despertador), la música y una
     * app de linterna si hay alguna instalada ([isFlashlightApp]), sin apps ocultas. Los ajustes las
     * ponen primero al elegir.
     */
    val nightSuggestions: StateFlow<List<AppEntry>> =
        combine(appsRepository.apps, musicApp, clockPackage) { apps, musicNow, clock ->
            val visible = apps.orEmpty().filterNot { it.hidden }
            listOfNotNull(
                visible.firstOrNull { it.component.packageName == clock },
                musicNow?.takeIf { music -> visible.any { it.key == music.key } },
                visible.firstOrNull { isFlashlightApp(it.component.packageName, it.label) }
            ).distinctBy { it.key }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * El dock de la noche ya resuelto ([sceneDockKeys]): lo elegido o, si no queda nada instalado, lo
     * propuesto ([nightSuggestions]). Vacío si ni eso: entonces el Inicio deja el dock de siempre. Como
     * en el del coche, una app oculta no sale.
     */
    val nightDock: StateFlow<List<AppEntry>> =
        combine(
            appsRepository.apps,
            settings.prefs.map { it?.nightApps.orEmpty() }.distinctUntilChanged(),
            nightSuggestions
        ) { apps, chosen, suggested ->
            val byKey = apps.orEmpty().filterNot { it.hidden }.associateBy { it.key.toString() }
            sceneDockKeys(
                chosen,
                byKey.keys,
                suggested.map {
                    it.key.toString()
                },
                NIGHT_DOCK_MAX
            ).mapNotNull(byKey::get)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Las claves del dock que se ve: con la escena Coche, el del coche (HomeScreen lo pone en su sitio)
    // además del guardado; de noche, el de la noche si está encendido. Ahora no propone lo que ya está a
    // un toque en él.
    private val visibleDockKeys =
        combine(
            homeConfig.dock,
            _scene,
            carDock,
            nightDock,
            settings.prefs.map { it?.nightDock == true }.distinctUntilChanged()
        ) { slots, scene, car, night, nightOn ->
            slots?.let {
                val sceneKeys =
                    when {
                        scene?.kind == SceneKind.CAR -> car
                        scene?.kind == SceneKind.NIGHT && nightOn -> night
                        else -> emptyList()
                    }.map { app -> app.key.toString() }
                it.dockAppKeys() + sceneKeys
            }
        }

    private val nowInputs =
        combine(
            visibleDockKeys,
            nowFeedback.feedback,
            bluetoothInput,
            learnedInput,
            combine(musicInput, nearbyInput, callInput, ::Triple)
        ) { dockKeys, feedback, bt, extras, (musicNow, nearbyRaw, calls) ->
            NowInputs(dockKeys, feedback, bt.first, bt.second, extras, musicNow, nearbyRaw, calls)
        }

    /** @param dockKeys las apps del dock que se ve ([visibleDockKeys]); `null` hasta leer el guardado. */
    private class NowInputs(
        val dockKeys: Set<String>?,
        val feedback: Map<Pair<NowRule, String>, NowFeedback>,
        val bluetooth: ConnectedAudio?,
        val bluetoothOpenings: Map<String, Map<String, Int>>,
        val extras: NowExtras,
        val music: MusicNow?,
        val nearby: NearbyRaw,
        val calls: List<CallRecord>
    )

    /**
     * La persona de «Devolver la llamada», con el número que llamó: la de la agenda (con su foto) si
     * se puede leer y, si no, el nombre que el registro guardó con la llamada.
     */
    fun callBackPerson(suggestion: NowSuggestion): Person {
        val number = suggestion.number.orEmpty()
        val known = contacts.people.value.firstOrNull { it.lookupKey == suggestion.appKey }
        val name = known?.name ?: callLog.recent.value.names[suggestion.appKey] ?: number
        return Person(suggestion.appKey, name, number, known?.whatsappRows.orEmpty(), known?.photoUri)
    }

    /**
     * Lo que «Sitios cercanos» propone ahora: el tipo de sitio ([nearbyKind]) y, con la ubicación
     * precisa y una respuesta guardada de esta celda, el más cercano ([nowNearby]). La casa sale de
     * las celdas de «Sueles abrirla aquí»; sin esa regla no se conoce.
     */
    private fun nearbyNow(
        raw: NearbyRaw,
        placed: Map<String, List<PlacedOpening>>,
        now: Long,
        zone: ZoneId
    ): NowNearby? {
        if (!raw.on) return null
        val home = homeCell(now, zone, placed)
        val kind = nearbyKind(now, zone, raw.here?.cell, home, raw.car) ?: return null
        val precise = raw.here?.takeIf { it.precise }
        return nowNearby(
            now,
            zone,
            kind,
            precise?.latitude,
            precise?.longitude,
            precise?.let {
                nearby.cached(it.cell, kind)
            }
        )
    }

    init {
        // La consulta a Overpass sale de aquí, cuando llega la ubicación leída al volver al Inicio: solo
        // con la precisa (con la aproximada la distancia no diría nada) y si toca (`nearbyQueryDue`).
        viewModelScope.launch {
            nearbyInput.collect { raw ->
                val here = raw.here?.takeIf { raw.on && it.precise } ?: return@collect
                val now = clock.now()
                // El coche o los auriculares también pasan por aquí con el Inicio sin verse, y `here` no
                // caduca sola: una celda de hace horas preguntaría por otro sitio y gastaría la consulta.
                if (now - here.at !in 0..NEARBY_HERE_MAX_AGE_MILLIS) return@collect
                val zone = ZoneId.systemDefault()
                val kind = nearbyKind(now, zone, here.cell, homeCell(now, zone, history.placedOpenings.value), raw.car)
                if (kind != null) nearby.fetchIfDue(here.cell, kind, zone)
            }
        }
    }

    /**
     * La sugerencia calculada, con lo que la ha dado: [input] sirve para ver con el tic de minuto si
     * ha caducado. [generation] es la lectura de lo visto fuera de Alisio con la que se calculó. La
     * app es `null` en lo que no es una app (un sitio cercano, una llamada) si no hay mapa o marcador.
     * [owner] reúne lo que solo cambia con un toque del dueño (descartes, olvidos, el dock que se ve):
     * si cambia, la placa puede pasar a otra sugerencia con el Inicio a la vista ([nextNowView]).
     */
    private class NowComputed(
        val input: NowInput?,
        val shown: Pair<NowSuggestion, AppEntry?>?,
        val generation: Int,
        val owner: Any?
    )

    // A partir de qué lectura de `seen` vale la sugerencia: al salir del Inicio pasa a la siguiente,
    // y hasta que llega la placa espera invisible (NowView.fresh). Empieza en 1, la lectura del primer
    // refreshNow de onResume: en frío, lo calculado sin lo visto fuera, sin ubicación ni llamadas, no
    // se enseña para cambiar al momento.
    private val nowFreshFrom = MutableStateFlow(1)

    // La hora de cada minuto en punto, solo con el Inicio a la vista ([onHomeStarted]); 0 sin tic.
    private val nowClock = MutableStateFlow(0L)
    private var nowClockJob: Job? = null

    // Los paquetes de música (`countsAsMusic`) en una sola consulta al sistema y fuera del hilo
    // principal: nowComputed corre en él y no debe preguntar app por app con `isMusic`.
    private val musicPackages =
        appsRepository.apps
            .map { music.musicPackages() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.IO)

    private val nowComputed =
        combine(appsRepository.apps, history.openings, nowInputs, musicPackages) { apps, openings, inputs, audio ->
            val generation = inputs.extras.generation
            val dockKeys = inputs.dockKeys
            val sound = inputs.music
            val owner = Triple(inputs.feedback, inputs.extras.forgotten, dockKeys)
            if (apps == null || dockKeys == null || sound == null) {
                return@combine NowComputed(null, null, generation, owner)
            }
            // Las sesiones dicen el paquete; se tapan todas sus copias (perfil de trabajo, Carpeta segura).
            val keysByPackage = apps.groupBy({ it.component.packageName }, { it.key.toString() })
            val heard = sound.media
            // Una app oculta no se sugiere: Ahora la sacaría a la vista sin que nadie la busque. Tampoco
            // una en pausa por Bienestar digital ni una que el sistema pide no sugerir (docs/IDEAS.md §2.8).
            val shown = apps.filterNot { it.hidden || it.suspended || it.hideFromSuggestions }
            val byKey = shown.associateBy { it.key.toString() }
            val nowMillis = clock.now()
            val zone = ZoneId.systemDefault()
            val input =
                NowInput(
                    now = nowMillis,
                    zone = zone,
                    apps = shown.map { NowApp(it.key.toString(), it.updatedAt) },
                    openings = openings,
                    dockKeys = dockKeys,
                    bluetooth = inputs.bluetooth,
                    bluetoothOpenings = inputs.bluetoothOpenings,
                    feedback = inputs.feedback,
                    newVersionKeys = inputs.extras.devKeys,
                    seenAt = inputs.extras.seenAt,
                    forgotten = inputs.extras.forgotten,
                    here = inputs.extras.here,
                    placedOpenings = inputs.extras.placedOpenings,
                    music =
                        sound.app?.let {
                            NowMusic(
                                appKey = it.key.toString(),
                                starts = openings[musicKey(it.component.packageName)].orEmpty(),
                                playing = sound.playing,
                                lastPlayedAt = sound.lastPlayedAt,
                                watching = heard.watching,
                                headphonesSince = sound.headphonesSince,
                                headphones = sound.headphones
                            )
                        },
                    nearby = nearbyNow(inputs.nearby, inputs.extras.placedOpenings, nowMillis, zone),
                    calls = inputs.calls,
                    // Solo hacen falta las aprendidas con el dispositivo conectado: son las únicas que la
                    // regla de Bluetooth puede proponer.
                    audioKeys =
                        inputs.bluetooth?.let { connected ->
                            inputs.bluetoothOpenings[connected.name].orEmpty().keys.filterTo(HashSet()) { key ->
                                byKey[key]?.let { it.component.packageName in audio } == true
                            }
                        }.orEmpty(),
                    inUse =
                        (heard.playingApps + listOfNotNull(heard.playerApp))
                            .flatMapTo(HashSet()) { keysByPackage[it].orEmpty() },
                    playerShown = heard.playerApp != null,
                    playerIsMusic = heard.playerIsMusic,
                    playedAt =
                        buildMap {
                            sound.playedAt.forEach { (packageName, at) ->
                                keysByPackage[packageName].orEmpty().forEach { put(it, at) }
                            }
                        }
                )
            val handlers = inputs.nearby.handlers
            val result: Pair<NowSuggestion, AppEntry?>? =
                suggest(input)?.let { suggestion ->
                    when (suggestion.rule) {
                        // No es una app: lleva el icono de la app de mapas, si está a la vista.
                        NowRule.NEARBY -> suggestion to shown.firstOrNull { it.component.packageName == handlers.maps }

                        // Una persona: la placa lleva su foto o sus iniciales; la app es el marcador.
                        NowRule.CALL_BACK ->
                            suggestion to shown.firstOrNull { it.component.packageName == handlers.dialer }

                        else -> byKey[suggestion.appKey]?.let { suggestion to it }
                    }
                }
            NowComputed(input, result, generation, owner)
        }

    /**
     * La sugerencia de Ahora con su app ([NowView.shown]), o `null` si ninguna regla tiene nada que
     * proponer. Se recalcula al volver al Inicio y al cambiar lo que la alimenta. Con el Inicio a la
     * vista, lo que cambia sin un toque del dueño (el tic de minuto, un dispositivo Bluetooth, una
     * respuesta de Overpass) solo retira la placa o rehace la misma, y al volver la placa de antes
     * espera sin cambiar ([nextNowView]).
     *
     * También espera mientras no se sepa qué suena: en frío, proponer antes de escuchar las sesiones
     * sacaría la app que ya suena y la placa se iría al instante.
     */
    val now: StateFlow<NowView<AppEntry?>> =
        combine(nowComputed, nowClock, nowFreshFrom) { computed, at, freshFrom -> Triple(computed, at, freshFrom) }
            .scan(Pair<NowView<AppEntry?>, Any?>(NowView(null, fresh = false), NO_OWNER)) {
                    (previous, owner),
                    (computed, at, freshFrom)
                ->
                val byOwner = computed.owner != owner
                nextNowView(previous, computed.shown, computed.input, computed.generation, freshFrom, at, byOwner) to
                    computed.owner
            }.map { it.first }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, NowView(null, fresh = false))

    // Si el tic de minuto sirve de algo: hay placa de sugerencia y el Inicio la enseña, igual que
    // HomeScreen (Ahora encendido y, con «En curso» encendido, nada en curso delante).
    private val nowTickWanted =
        combine(now, nowEnabled, liveNowEnabled, live) { view, enabled, liveEnabled, current ->
            view.shown != null && enabled == true && !(liveEnabled == true && current != null)
        }.distinctUntilChanged()

    /**
     * El Inicio vuelve a estar a la vista: se recalcula la sugerencia para la hora de ahora, el
     * historial mueve su límite de 90 días y se mira qué se ha abierto fuera de Alisio mientras tanto.
     * La sugerencia se recalcula al llegar esa lectura, no antes: con la de antes saldría un momento
     * la app que se acaba de abrir desde una notificación. La lectura se da por hecha tras la
     * ubicación, las llamadas y las apps de mapa y marcador (como mucho [NOW_READS_WAIT_MILLIS]): si
     * no, la placa cambiaría por otra bajo el pulgar al llegar cada una.
     */
    fun refreshNow() {
        history.refresh()
        val generation = ++seenRequests
        refreshScene()
        // Solo lee la ubicación si una regla encendida la necesita.
        val place = places.refresh()
        // El registro de llamadas, igual: solo con su regla encendida y solo ahora, al volver.
        val calls = callLog.refresh()
        // El mapa y el marcador solo los usan «Sitios cercanos» y «Devolver llamadas»: apagadas, no se
        // pregunta al sistema en cada vuelta.
        val prefs = settings.prefs.value
        val handlersWanted = prefs != null && prefs.nowEnabled && (prefs.nowNearby || prefs.nowCallBack)
        val resolving =
            if (handlersWanted) {
                viewModelScope.launch {
                    handlers.value =
                        withContext(Dispatchers.IO) {
                            NowHandlers(systemApps.mapsPackage(), systemApps.dialerPackage())
                        }
                }
            } else {
                null
            }
        // Tu día: la guardada o, la primera vuelta del día, una nueva (calendario y tiempo).
        var brief: DayBrief? = null
        val briefRead = if (prefs?.dayBrief == true) viewModelScope.launch { brief = dayBriefs.forHome() } else null
        // Tu día de la tarde o de la noche y la ruta con el coche: una sola lectura del calendario.
        var ahead = NowAhead(null, null)
        val aheadRead = prefs?.let { viewModelScope.launch { ahead = readAhead(it) } }
        // La placa de la noche: la alarma y la batería, leídas ahora y no seguidas.
        var nightRead: NightPlate? = null
        val nightJob = prefs?.let { viewModelScope.launch { nightRead = readNight(it) } }
        // Lo copiado caduca al volver, no con el Inicio a la vista: nada se retira bajo el pulgar.
        clipCheck.value = clock.now()
        viewModelScope.launch {
            // Sin acceso a uso vuelve vacío sin esperar: la placa no se retrasa.
            val byPackage = usageAccess.lastForeground(clock.now() - SEEN_WINDOW_MILLIS)
            // Una ubicación que tarda más sigue llegando después, con la celda de antes mientras tanto.
            withTimeoutOrNull(NOW_READS_WAIT_MILLIS) {
                listOfNotNull(place, calls, resolving, briefRead, aheadRead, nightJob).joinAll()
            }
            val apps = appsRepository.apps.value.orEmpty()
            val at =
                apps.mapNotNull { app ->
                    byPackage[app.component.packageName]?.let { app.key.toString() to it }
                }.toMap()
            // Tu día cambia justo antes que Ahora, con la misma lectura: el pie se mueve una sola vez,
            // mientras las dos placas esperan invisibles (NowFade). Si su lectura tarda más, no aparece
            // después bajo el pulgar: ya queda guardada y sale en la próxima vuelta.
            _dayBrief.value =
                when {
                    briefRead == null -> null
                    briefRead.isCompleted -> brief
                    else -> _dayBrief.value?.takeIf { dayBriefVisible(zonedNow(), it, dismissedOn = null) }
                }
            // Igual que Tu día: si la lectura tarda, no sale después bajo el pulgar.
            val read = ahead.takeIf { aheadRead?.isCompleted == true }
            _dayLater.value = read?.later
            _route.value = read?.route
            _night.value = nightRead.takeIf { nightJob?.isCompleted == true }
            seen.update { latestSeen(it, SeenApps(at, generation)) }
            // La frase de Gemini se pide después, sin esperarla: la placa ya está a la vista con la
            // plantilla y no cambia bajo el pulgar. La frase sale en la vuelta siguiente.
            brief?.takeIf { briefRead?.isCompleted == true && settings.prefs.value?.dayBriefNano() == true }
                ?.let(::writeDayLine)
        }
    }

    private var dayLineJob: Job? = null

    // Si el Inicio está a la vista (entre onHomeStarted y onHomeStopped): AICore no atiende fuera.
    private var homeVisible = false

    /**
     * Pide a Gemini Nano la frase de Tu día ([dayBriefPrompt]) y la guarda validada ([validDayLine])
     * para la próxima vuelta (decisión D1: al volver, con su interruptor, en primer plano). Espera un
     * momento a saber si el modelo está, porque `onResume` lo mira justo después de [refreshNow]. Cede
     * ante la barra ([GeminiTask.DAY_BRIEF] es `yields`) y respeta la cuota de `GeminiNano.generate`;
     * ni la cuota ni ceder gastan intento, el resto sí (`MAX_DAY_LINE_TRIES` en `core/day`).
     */
    private fun writeDayLine(brief: DayBrief) {
        if (!wantsDayLine(brief) || dayLineJob?.isActive == true) return
        dayLineJob =
            viewModelScope.launch {
                val status =
                    withTimeoutOrNull(NANO_STATUS_WAIT_MILLIS) {
                        gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                    }
                if (status?.availability != NanoAvailability.AVAILABLE || !homeVisible) return@launch
                val zone = ZoneId.systemDefault()
                val prompt = dayBriefPrompt(brief.facts, brief.date, zone, Locale.getDefault().language)
                when (val result = gemini.generate(prompt, specOf(GeminiTask.DAY_BRIEF))) {
                    is NanoResult.Ok ->
                        dayBriefs.saveLine(
                            brief,
                            validDayLine(result.text, brief.facts, brief.date, zone),
                            counted = true
                        )

                    is NanoResult.Failed ->
                        dayBriefs.saveLine(brief, null, counted = result.reason != NanoFailure.QUOTA)

                    NanoResult.Yielded -> Unit
                }
            }
    }

    private val _dayBrief = MutableStateFlow<DayBrief?>(null)

    /**
     * La placa de Tu día que enseña el Inicio, o `null`. Solo cambia al volver al Inicio, con Ahora
     * ([refreshNow]), o con un toque del dueño (cerrarla, apagarla): nada se mueve bajo el pulgar,
     * tampoco cuando pasa su plazo con el Inicio a la vista.
     */
    val dayBrief: StateFlow<DayBrief?> = _dayBrief.asStateFlow()

    init {
        // Apagar Tu día la quita al momento y borra lo guardado (lleva títulos del calendario).
        // Encenderlo es un toque del dueño: si hoy toca placa, sale ya, sin esperar a otra vuelta.
        viewModelScope.launch {
            settings.prefs.filterNotNull().map {
                it.dayBrief
            }.distinctUntilChanged().withIndex().collect { (index, on) ->
                if (!on) {
                    _dayBrief.value = null
                    // Al arrancar apagado no hay nada que borrar: se borró al apagarlo.
                    if (index > 0) dayBriefs.clear()
                } else if (index > 0) {
                    _dayBrief.value = dayBriefs.forHome()
                }
            }
        }
    }

    /** «Ocultar hasta mañana»: la quita y devuelve cómo deshacerlo. */
    fun dismissDayBrief(): () -> Unit {
        val shown = _dayBrief.value ?: return {}
        _dayBrief.value = null
        viewModelScope.launch { dayBriefs.dismiss(zonedNow().toLocalDate()) }
        return {
            _dayBrief.value = shown
            viewModelScope.launch { dayBriefs.undismiss() }
        }
    }

    private fun zonedNow(): ZonedDateTime = Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault())

    /** Lo leído del calendario al volver para las placas de Ahora que no son la sugerencia. */
    private class NowAhead(val later: DayLater?, val route: CalendarEvent?)

    // Lo cerrado con la X: solo en memoria, porque vale para esta franja o esta repetición del evento.
    private val dismissedLater = MutableStateFlow<Set<String>>(emptySet())
    private val dismissedRoutes = MutableStateFlow<Set<String>>(emptySet())

    private val _dayLater = MutableStateFlow<DayLater?>(null)
    private val _route = MutableStateFlow<CalendarEvent?>(null)

    /**
     * Tu día pasada la mañana (`core/now/NowFocus.kt`), o `null`. Como la placa de la mañana, solo
     * cambia al volver al Inicio ([refreshNow]) o con un toque del dueño.
     */
    val dayLater: StateFlow<DayLater?> = _dayLater.asStateFlow()

    /** El evento al que ofrecer la ruta con el coche conectado, o `null`. Cambia al volver al Inicio. */
    val route: StateFlow<CalendarEvent?> = _route.asStateFlow()

    /**
     * Lee el calendario una vez, solo si hace falta: Tu día por la tarde o por la noche con su opción,
     * o la ruta con su opción y el coche elegido conectado. Sin ninguna de las dos, no pregunta nada.
     */
    private suspend fun readAhead(prefs: Prefs): NowAhead {
        val zoned = zonedNow()
        val nowMillis = zoned.toInstant().toEpochMilli()
        val phase = dayPhase(zoned)
        val wantsDay = prefs.dayPhasesOn() && (phase == DayPhase.AFTERNOON || phase == DayPhase.EVENING)
        val car = prefs.carDevice
        val wantsRoute = prefs.nowEnabled && prefs.nowRoute && car != null &&
            bluetoothAudio.all.value.any { it.address == car }
        if (!wantsDay && !wantsRoute) return NowAhead(null, null)
        // Hasta el final de mañana: la noche cuenta lo de mañana y la ruta mira tres horas.
        val until = zoned.toLocalDate().plusDays(2).atStartOfDay(zoned.zone).toInstant().toEpochMilli()
        val events = glanceSource.queryInstances(nowMillis - ROUTE_LATE_MILLIS, until)
        val later =
            if (wantsDay && phase != null) {
                val alarm = withContext(Dispatchers.IO) { glanceSource.nextClockAlarm()?.at }
                dayLater(phase, events, alarm, nowMillis, zoned.zone)?.takeIf { it.key !in dismissedLater.value }
            } else {
                null
            }
        val route = if (wantsRoute) routeEvent(events, nowMillis, dismissedRoutes.value) else null
        return NowAhead(later, route)
    }

    /** La X de Tu día de la tarde o de la noche: no vuelve en esta franja. Devuelve cómo deshacerlo. */
    fun dismissDayLater(): () -> Unit {
        val shown = _dayLater.value ?: return {}
        _dayLater.value = null
        dismissedLater.update { it + shown.key }
        return {
            dismissedLater.update { it - shown.key }
            _dayLater.value = shown
        }
    }

    /** La X de la ruta: esta repetición del evento no vuelve. Devuelve cómo deshacerlo. */
    fun dismissRoute(): () -> Unit {
        val shown = _route.value ?: return {}
        val key = routeKey(shown)
        _route.value = null
        dismissedRoutes.update { it + key }
        return {
            dismissedRoutes.update { it - key }
            _route.value = shown
        }
    }

    /**
     * La placa de Ahora en la escena Noche (`core/scene/NightNow.kt`).
     *
     * @param alarm la alarma con lo que la abre en su reloj, si la placa la enseña.
     * @param trigger la noche en la que se leyó: la X la oculta solo esa noche.
     */
    class NightPlate(val now: NightNow, val alarm: NextAlarm?, val trigger: String)

    // Las noches cuya placa se cerró con la X, por el trigger de la escena: solo en memoria, como las
    // demás placas, porque vale para esta noche.
    private val dismissedNights = MutableStateFlow<Set<String>>(emptySet())
    private val _night = MutableStateFlow<NightPlate?>(null)

    /** La placa de la noche, o `null`. Como Tu día y la ruta, solo cambia al volver al Inicio o con la X. */
    val night: StateFlow<NightPlate?> = _night.asStateFlow()

    /**
     * Lee la alarma y la batería una vez, solo en la escena Noche y con alguna de sus dos opciones: sin
     * ellas no pregunta nada. Sin sondeo: la batería no se sigue con el Inicio a la vista.
     */
    private suspend fun readNight(prefs: Prefs): NightPlate? {
        val scene = _scene.value
        val wanted = prefs.nightAlarm || prefs.nightCharge
        if (scene?.kind != SceneKind.NIGHT || !wanted || scene.trigger in dismissedNights.value) return null
        val alarm = if (prefs.nightAlarm) withContext(Dispatchers.IO) { glanceSource.nextClockAlarm() } else null
        val battery = if (prefs.nightCharge) glanceSource.batteryNow() else null
        val read =
            nightNow(
                prefs.nightAlarm,
                alarm?.at,
                prefs.nightCharge,
                battery?.percent,
                battery?.charging == true,
                clock.now()
            ) ?: return null
        return NightPlate(read, alarm?.takeIf { read.alarmAt != null }, scene.trigger)
    }

    /** La X de la placa de la noche: no vuelve esta noche. Devuelve cómo deshacerlo. */
    fun dismissNight(): () -> Unit {
        val shown = _night.value ?: return {}
        _night.value = null
        dismissedNights.update { it + shown.trigger }
        return {
            dismissedNights.update { it - shown.trigger }
            _night.value = shown
        }
    }

    // La última copia mirada, por su clave: el texto solo se lee una vez por copia (Android lo avisa).
    private var lastClipKey: String? = null

    /** Lo copiado entendido y cuándo lo vio el Inicio por primera vez. */
    private class ClipSeen(val offer: ClipOffer?, val seenAt: Long)

    private val clipSeen = MutableStateFlow<ClipSeen?>(null)
    private val closedClips = MutableStateFlow<Set<String>>(emptySet())

    // La hora de la última vuelta: con ella caduca lo copiado ([CLIP_OFFER_MILLIS]).
    private val clipCheck = MutableStateFlow(0L)

    /**
     * Lo copiado que Ahora ofrece («Ir a…», «Crear evento»), o `null`: con su opción encendida, en su
     * plazo y sin usar ni descartar. Nunca abre nada solo: hace falta tocar la placa.
     */
    val clipOffer: StateFlow<ClipOffer?> =
        combine(
            clipSeen,
            closedClips,
            clipCheck,
            settings.prefs,
            combine(gemini.status, gemini.imageInput, ::Pair)
        ) { seen, closed, at, prefs, (nano, images) ->
            seen?.offer?.takeIf {
                // La copia vista tras la última vuelta (el foco llega después de onResume) cuenta desde que se vio.
                prefs != null && clipOfferAllowed(it, prefs, nano.availability == NanoAvailability.AVAILABLE, images) &&
                    clipOfferShown(it, seen.seenAt, maxOf(at, seen.seenAt), closed)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Cada clase de oferta con su opción: la dirección y la fecha con «Lo copiado»; el texto y la imagen
    // con «Lo copiado en el Inicio» (la imagen, además, con «Imágenes copiadas»). Sus chips los hace
    // Nano en la barra, que no lanza nada sin el modelo listo (SearchScreen, `clipToolsOn`): sin él, o
    // con un Nano que rechaza imágenes, la placa abriría una barra vacía y gastaría la copia.
    private fun clipOfferAllowed(offer: ClipOffer, prefs: Prefs, nanoReady: Boolean, images: Boolean?): Boolean =
        when (offer) {
            is ClipOffer.Place, is ClipOffer.Event -> prefs.nowEnabled && prefs.nowClip
            is ClipOffer.Text -> prefs.nowClipToolsOn() && nanoReady
            is ClipOffer.Image -> prefs.nowClipToolsOn() && prefs.clipImages() && nanoReady && images != false
        }

    /**
     * El Inicio tiene el foco y el portapapeles guarda la copia de texto [textKey] o la imagen
     * [imageKey] (su hora; las dos `null` sin nada que mirar, y ninguna si Android la marca como
     * sensible). Si es una copia nueva y su opción está encendida, lee el texto con [read] en este
     * hilo, que es donde lo pide Android, y lo entiende fuera de él. La imagen no se lee: basta su
     * descripción. La misma copia no se vuelve a mirar.
     *
     * @param copiedAt y [clockNow] cuándo se copió y la hora, en el reloj de pared
     *   (`System.currentTimeMillis`), que es el de `ClipDescription.getTimestamp`: el texto y la imagen
     *   para Nano solo cuentan si se copiaron hace poco (`copiedRecently`).
     */
    fun onClipboard(textKey: String?, imageKey: String?, copiedAt: Long?, clockNow: Long, read: () -> String?) {
        val prefs = settings.prefs.value ?: return
        val places = prefs.nowEnabled && prefs.nowClip
        val tools = prefs.nowClipToolsOn()
        if (!places && !tools) return
        val key = textKey ?: imageKey
        if (key == null) {
            clipSeen.value = null
            lastClipKey = null
            return
        }
        if (key == lastClipKey) return
        lastClipKey = key
        val fresh = copiedRecently(copiedAt, clockNow)
        val seenAt = clock.now()
        if (textKey == null) {
            clipSeen.value = ClipSeen(imageClipOffer(key, tools && prefs.clipImages(), copiedAt, clockNow), seenAt)
            return
        }
        // Sin «Lo copiado», una copia vieja no da nada: ni se lee, porque Android avisa de cada lectura.
        // La oferta de la copia anterior tampoco sigue: el portapapeles ya guarda otra.
        if (!places && !fresh) {
            clipSeen.value = null
            return
        }
        val text = read() ?: return
        viewModelScope.launch {
            val offer =
                withContext(Dispatchers.Default) {
                    clipOffer(text, key, zonedNow(), places, tools, copiedAt, clockNow)
                }
            clipSeen.value = ClipSeen(offer, seenAt)
        }
    }

    /** Usada o descartada: esa copia no se vuelve a ofrecer. Devuelve cómo deshacerlo. */
    fun closeClip(offer: ClipOffer): () -> Unit {
        closedClips.update { it + offer.key }
        return { closedClips.update { it - offer.key } }
    }

    private val whyFlow = MutableStateFlow<WhyLine?>(null)

    /** La frase de Gemini del porqué que enseña la hoja, o `null` sin pedirla (sin opción o sin modelo). */
    val why: StateFlow<WhyLine?> = whyFlow.asStateFlow()

    private var whyJob: Job? = null

    // Las frases ya dichas por hechos: volver a mantener la misma placa no vuelve a llamar a Nano.
    private val whyCache = object : LinkedHashMap<String, String?>(WHY_CACHE_SIZE, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String?>?) = size > WHY_CACHE_SIZE
    }

    /**
     * Mantener una placa: con «Por qué, con Gemini» y el modelo listo, Gemini Nano dice el porqué en
     * una frase ([whyPrompt]) validada con [validWhy]. Es un toque del dueño (decisión D1); cede ante
     * la barra ([GeminiTask.NOW_WHY] es `yields`) y respeta la cuota de `GeminiNano.generate`.
     */
    fun explain(subject: WhySubject) {
        whyJob?.cancel()
        whyFlow.value = null
        if (settings.prefs.value?.nowWhyNano() != true) return
        val facts = whyFacts(subject, clock.now(), ZoneId.systemDefault())
        val key = facts.joinToString("\n")
        if (whyCache.containsKey(key)) {
            whyFlow.value = whyCache[key]?.let { WhyLine.Said(it) } ?: WhyLine.Unsaid
            return
        }
        whyJob =
            viewModelScope.launch {
                val status =
                    withTimeoutOrNull(NANO_STATUS_WAIT_MILLIS) {
                        gemini.status.first { it.availability != NanoAvailability.UNKNOWN }
                    }
                if (status?.availability != NanoAvailability.AVAILABLE) return@launch
                whyFlow.value = WhyLine.Asking
                val result = gemini.generate(whyPrompt(facts, Locale.getDefault().language), specOf(GeminiTask.NOW_WHY))
                whyFlow.value =
                    when (result) {
                        is NanoResult.Ok -> {
                            val line = validWhy(result.text, facts)
                            whyCache[key] = line
                            line?.let { WhyLine.Said(it) } ?: WhyLine.Unsaid
                        }

                        // Un fallo o ceder no se guarda: la próxima vez se vuelve a pedir.
                        else -> WhyLine.Unsaid
                    }
            }
    }

    /** La hoja del porqué se cierra: lo que se estuviera pidiendo ya no hace falta. */
    fun closeWhy() {
        whyJob?.cancel()
        whyFlow.value = null
    }

    // Los triggers de las escenas de las que se ha salido. Solo en memoria: «hasta la próxima vez» es
    // hasta otra conexión u otra noche, y guardarlo en Prefs lo llevaría a la copia de la configuración.
    private val dismissedScenes = MutableStateFlow<Set<String>>(emptySet())

    // Si la escena ya se ha decidido con las preferencias leídas: antes, `_scene` vale null sin querer
    // decir «fuera de la Noche», y «No molestar» no debe apagarse por eso al arrancar de madrugada.
    // Va antes del init que llama a refreshScene al crearse.
    private val sceneDecided = MutableStateFlow(false)

    /**
     * La escena que manda en el Inicio (`core/scene`), o `null`. Solo cambia al volver al Inicio
     * ([refreshNow], [refreshScene]), al tocar una opción de escenas, al salir de ella o con la página
     * de Escenas abierta, que tapa el Inicio: nada se
     * mueve bajo el dedo si el coche conecta con el Inicio a la vista (PLAN §1).
     */
    val scene: StateFlow<ActiveScene?> = _scene

    /**
     * Los dispositivos de audio conectados ahora. La página de Escenas los sigue mientras está abierta
     * para decidir otra vez la escena ([refreshScene]) cuando se conecta uno, sin esperar al Inicio.
     */
    val sceneAudio: StateFlow<List<SceneAudio>> get() = bluetoothAudio.all

    init {
        // Encender o apagar una escena es un toque del dueño: se aplica en el acto. Solo las opciones
        // de escenas: el resto de Prefs cambia también sin tocar nada (la última música que sonó).
        viewModelScope.launch {
            settings.prefs.map { it?.sceneOptions() }.distinctUntilChanged().collect { refreshScene() }
        }
        // «No molestar» de noche: solo al entrar o salir de la escena (que solo cambia al volver al
        // Inicio o con un toque) o al tocar su interruptor; nunca en segundo plano. Quién lo encendió
        // se guarda, porque el proceso puede morir durante la noche (PhoneControls.sceneDnd).
        viewModelScope.launch {
            combine(
                sceneDecided,
                _scene.map { it?.kind == SceneKind.NIGHT },
                settings.prefs.map { it?.nightDnd == true }
            ) { decided, night, on -> if (decided) night && on else null }
                .filterNotNull()
                .distinctUntilChanged()
                .collect { wanted ->
                    val ours = settings.prefs.value?.nightDndOurs == true
                    val now = withContext(Dispatchers.IO) { phoneControls.sceneDnd(wanted, ours) }
                    if (now != ours) settings.setNightDndOurs(now)
                }
        }
    }

    /** Vuelve a decidir la escena con lo conectado y la hora de ahora: al volver o pulsar «inicio». */
    fun refreshScene() {
        val prefs = settings.prefs.value ?: return
        val now = Instant.ofEpochMilli(clock.now()).atZone(ZoneId.systemDefault())
        val input =
            SceneInput(
                audio = bluetoothAudio.all.value,
                carAddress = prefs.carDevice,
                carOn = prefs.sceneCar,
                nightOn = prefs.sceneNight,
                headphonesOn = prefs.sceneHeadphones,
                date = now.toLocalDate(),
                minuteOfDay = now.hour * 60 + now.minute,
                nightFrom = prefs.nightFrom,
                nightUntil = prefs.nightUntil
            )
        _scene.value = activeScene(input, dismissedScenes.value)
        sceneDecided.value = true
    }

    /**
     * «Salir hasta la próxima vez»: esta conexión o esta noche ya no vuelve; la siguiente que aplique, sí.
     * Devuelve cómo deshacerlo, o `null` si no había escena.
     */
    fun dismissScene(): (() -> Unit)? {
        val shown = _scene.value ?: return null
        dismissedScenes.update { it + shown.trigger }
        refreshScene()
        return {
            dismissedScenes.update { it - shown.trigger }
            refreshScene()
        }
    }

    /** Abre los ajustes de «No molestar» del sistema desde Escenas › Noche. */
    fun openDndSettings(): Boolean = phoneControls.openDndSettings()

    /** Los dispositivos de audio enlazados, para elegir el coche en los ajustes. */
    fun pairedAudio(): List<PairedAudio> = bluetoothAudio.paired()

    /**
     * El Inicio se ve (`onStart`): un tic cada minuto en punto retira la sugerencia que caduque con
     * él a la vista. Solo mientras se ve (Alisio no trabaja en segundo plano, §7) y solo con una
     * placa que retirar: sin ella, cada tic volvería a calcular la sugerencia para nada.
     */
    fun onHomeStarted() {
        homeVisible = true
        // Se vuelve del editor tras convertir una nota: ahora sí se tacha, con su deshacer a la vista.
        if (strikeArmed) {
            strikeReady.value = strikePending
            strikePending = null
            strikeArmed = false
        }
        if (nowClockJob?.isActive == true) return
        nowClockJob =
            viewModelScope.launch {
                nowTickWanted.collectLatest { wanted ->
                    if (!wanted) return@collectLatest
                    while (true) {
                        val at = clock.now()
                        nowClock.value = at
                        delay(MINUTE_MILLIS - at % MINUTE_MILLIS)
                    }
                }
            }
    }

    /**
     * El Inicio deja de verse (`onStop`): se para el tic y la placa de Ahora queda pendiente de la
     * lectura que hará [refreshNow] al volver.
     */
    fun onHomeStopped() {
        homeVisible = false
        if (strikePending != null) strikeArmed = true
        // Una frase de Tu día a medias se cancela sin gastar intento: se pedirá en otra vuelta.
        dayLineJob?.cancel()
        // AICore no atiende fuera de primer plano: el porqué a medias se deja.
        whyJob?.cancel()
        nowClockJob?.cancel()
        nowClockJob = null
        nowFreshFrom.value = seenRequests + 1
    }

    /**
     * Olvida lo que ha llevado a sugerir [suggestion] (docs/IDEAS.md §2.6): la costumbre o el
     * dispositivo dejan de contar hasta que se vuelvan a aprender. Devuelve cómo deshacerlo.
     */
    fun forgetNow(suggestion: NowSuggestion): () -> Unit = forgotten.forget(suggestion.rule.id, suggestion.appKey)

    /**
     * Quita [app] de Recientes en la barra hasta que se vuelva a abrir; el historial no se borra (la
     * barra filtra con `openedSince`). Devuelve cómo deshacerlo.
     */
    fun removeRecent(app: AppEntry): () -> Unit = forgotten.forget(Forgotten.KIND_RECENT, app.key.toString())

    /**
     * Contacta por [channel] con [action]. Los canales de WhatsApp pasan por la puerta de WhatsApp
     * (`LaunchPause.open`, perfil principal, donde se abre el intent): con la app oculta y el
     * candado encendido, el canal de una persona pide la huella como abrir la app.
     */
    fun openChannel(channel: Channel, action: () -> Boolean): Boolean {
        if (!channel.opensWhatsApp) return action()
        val app = whatsappApp(appsRepository.apps.value)
        return pause.open(WHATSAPP_PACKAGE, user = null, app?.label ?: WHATSAPP_FALLBACK_LABEL, app?.icon, action)
    }

    /** Abre lo que está en curso por su propia pantalla, con la pausa de su app si la lleva. */
    fun openLive(live: LiveNow, label: String, icon: Bitmap?, send: () -> Boolean): Boolean =
        pause.open(live.packageName, live.user, label, icon, send)

    /**
     * El mensaje al que ofrecer respuesta rápida, o `null`. Se vuelve a filtrar aquí con las
     * opciones y el candado de ahora: una app recién excluida u ocultada no espera a otra lectura.
     * Sin respuestas de la app ni de Android, la placa solo sale si Gemini puede sugerirlas («Sugerir
     * respuestas»); si no, sería una copia de la notificación. En la escena Noche, con «Solo mensajes
     * de favoritas», solo sale el de una persona favorita ([fromFavorite], por su nombre en la agenda).
     */
    val message: StateFlow<MessagePlate?> =
        combine(
            notificationAccess.message,
            combine(settings.prefs, _scene, contacts.people, ::Triple),
            appLock.state,
            gemini.status,
            replySuggester.state
        ) { message, (prefs, scene, people), lock, status, _ ->
            val favoritesOnly = scene?.kind == SceneKind.NIGHT && prefs?.nightFavoriteMessages == true
            val readable =
                message?.takeIf {
                    prefs?.quickRepliesOn() == true &&
                        (
                            !favoritesOnly ||
                                fromFavorite(
                                    it.title,
                                    people.filter { person -> person.lookupKey in prefs.favoritePeople }
                                        .map { person -> person.name }
                                )
                            ) &&
                        mayReadMessages(
                            appLock.target(it.packageName, it.user),
                            prefs.notificationAiExcluded,
                            lock.enabled,
                            lock.locked,
                            lock.known
                        )
                } ?: return@combine null
            if (readable.replies.isNotEmpty()) return@combine MessagePlate(readable, readable.replies, null)
            val nano =
                prefs?.quickRepliesNano() == true &&
                    status.availability == NanoAvailability.AVAILABLE &&
                    readable.conversation.isNotEmpty()
            if (!nano) return@combine null
            // Lo guardado sale al momento: volver con el mismo mensaje no vuelve a preguntar.
            val suggestion = replySuggester.suggestionFor(readable.replyKey)
            MessagePlate(readable, (suggestion as? ReplySuggestion.Done)?.replies.orEmpty(), suggestion)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** «Sugerir respuestas» (o «Reintentar»): Gemini Nano propone respuestas para [message]. */
    fun suggestReplies(message: PendingMessage) = replySuggester.suggest(message)

    /** Los envíos que no han salido, para avisar con «Abrir» aunque llegue tarde. */
    val replyFailures: Flow<PendingMessage> = replySender.failures

    /**
     * Envía [text] a [message] al acabar [delayMillis], el plazo de la barra de deshacer. Mientras
     * tanto la placa se va: un segundo toque no puede enviar dos veces.
     */
    fun sendReply(message: PendingMessage, text: String, delayMillis: Long) {
        notificationAccess.hideMessage(message.key, message.postedAt)
        replySender.schedule(message, text, delayMillis)
    }

    /** La barra de [message] se fue antes del plazo (otra la sustituyó): ya no se puede deshacer, sale ya. */
    fun flushReply(message: PendingMessage) = replySender.flush(message)

    /** «Deshacer» de un envío: no sale y la placa vuelve. */
    fun cancelReply() {
        replySender.cancel()?.let { notificationAccess.unhideMessage(it.key) }
    }

    /**
     * La X de la placa: ese mensaje no vuelve hasta que llegue otro de la misma conversación. Devuelve
     * cómo deshacerlo, como las demás placas de Ahora.
     */
    fun dismissMessage(message: PendingMessage): () -> Unit {
        notificationAccess.hideMessage(message.key, message.postedAt)
        return { notificationAccess.unhideMessage(message.key) }
    }

    /**
     * «No ofrecer respuestas de esta app», desde la hoja del porqué: la añade a las apps cuyos avisos
     * Alisio no lee (`Prefs.notificationAiExcluded`), la misma lista de Ajustes → Gemini. Devuelve cómo
     * deshacerlo.
     */
    fun excludeMessageApp(packageName: String): () -> Unit {
        settings.setNotificationAiExcluded(packageName, true)
        return { settings.setNotificationAiExcluded(packageName, false) }
    }

    /** Abre la conversación por la notificación, con el candado y la pausa de su app si la lleva. */
    fun openMessage(message: PendingMessage, label: String, icon: Bitmap?, send: () -> Boolean): Boolean =
        pause.open(message.packageName, message.user, label, icon, send)

    /** La X de la placa: oculta la sugerencia solo esta vez. Devuelve cómo deshacerlo. */
    fun dismissNow(suggestion: NowSuggestion): () -> Unit =
        nowFeedback.dismiss(suggestion.rule, suggestion.appKey, clock.now())

    /** «No volver a sugerirla», desde la hoja del porqué. Devuelve cómo deshacerlo. */
    fun silenceNow(suggestion: NowSuggestion): () -> Unit =
        nowFeedback.silence(suggestion.rule, suggestion.appKey, clock.now())

    /**
     * Abre la app y lo apunta en el historial. Devuelve `false` si no se ha podido abrir. Si la app
     * lleva pausa ([LaunchPause.open]), abrir y apuntar esperan a que la pausa se confirme.
     */
    fun launch(app: AppEntry): Boolean = pause.open(app) {
        val launched = appsRepository.launch(app)
        if (launched) history.record(LaunchHistory.TYPE_APP, app.key.toString())
        launched
    }

    /** Abre el acceso directo y lo apunta en el historial, igual que desde la barra. */
    fun launch(shortcut: ShortcutEntry): Boolean = pause.open(shortcut) {
        val launched = appsRepository.launch(shortcut)
        if (launched) history.record(LaunchHistory.TYPE_SHORTCUT, shortcut.key)
        launched
    }

    fun launch(target: SwipeTarget): Boolean = when (target) {
        is SwipeTarget.App -> launch(target.app)
        is SwipeTarget.Shortcut -> launch(target.shortcut)
    }

    /** Fija el destino secundario del icono de [app]; `null` lo quita. */
    fun setSwipeTarget(app: AppEntry, target: SwipeTarget?) {
        val owner = app.key.toString()
        when (target) {
            null -> iconGestures.clear(owner)

            is SwipeTarget.App -> iconGestures.set(owner, GestureTarget.App(target.app.key.toString()))

            is SwipeTarget.Shortcut -> {
                val shortcut = target.shortcut
                // La serie de usuario es la de la app dueña del acceso directo, no la del icono.
                val serial = shortcut.app.key.userSerial
                iconGestures.set(owner, GestureTarget.Shortcut(shortcut.info.`package`, shortcut.info.id, serial))
            }
        }
    }

    /** Tiempo de uso de hoy, o `null` sin acceso a uso o si la app es de otro perfil. */
    suspend fun usageToday(app: AppEntry): Long? = // El sistema solo da el uso del perfil en el que corre Alisio.
        if (app.user == Process.myUserHandle()) usageAccess.todayMillis(app.component.packageName) else null

    fun openAppInfo(app: AppEntry): Boolean = appsRepository.openDetails(app)

    fun uninstall(app: AppEntry): Boolean = appsRepository.uninstall(app)

    suspend fun installedFromPlay(app: AppEntry): Boolean = appsRepository.installedFromPlay(app)

    fun ownProfile(app: AppEntry): Boolean = appsRepository.ownProfile(app)

    fun openNotificationSettings(app: AppEntry): Boolean = appsRepository.openNotificationSettings(app)

    fun shareStoreLink(app: AppEntry, title: String): Boolean = appsRepository.shareStoreLink(app, title)

    /**
     * Pone o quita la pausa antes de abrir de la app, que va por paquete. Devuelve cómo deshacerlo.
     */
    fun togglePause(app: AppEntry): () -> Unit {
        val packageName = app.component.packageName
        settings.togglePauseFor(packageName)
        return { settings.togglePauseFor(packageName) }
    }

    /**
     * Quita un acceso fijado a Alisio. Devuelve cómo deshacerlo: volver a fijarlo, que el sistema
     * solo admite mientras la app lo siga publicando.
     */
    fun unpinShortcut(shortcut: ShortcutEntry): () -> Unit {
        appsRepository.unpin(shortcut)
        val pin = Triple(shortcut.info.`package`, shortcut.info.id, shortcut.app.key.userSerial)
        return { appsRepository.repin(listOf(pin)) }
    }

    suspend fun shortcutIcon(shortcut: ShortcutEntry): Bitmap? = appsRepository.shortcutIcon(shortcut)

    /** Los iconos de [apps] en otro estilo o forma, para la vista previa de cada opción en los ajustes. */
    suspend fun previewIcons(
        style: IconStyle,
        shape: IconShape,
        apps: List<AppEntry>,
        fallback: PackFallback,
        mono: MonoTint? = null
    ): List<Bitmap> = appsRepository.previewIcons(style, shape, apps, fallback, mono)

    suspend fun uncoveredApps(style: IconStyle.Pack, apps: List<AppEntry>, limit: Int): List<AppEntry> =
        appsRepository.uncoveredApps(style, apps, limit)

    /** Las apps cuyo icono del sistema más cambia frente al de color: la muestra de «Del sistema». */
    suspend fun systemSampleApps(apps: List<AppEntry>, shape: IconShape, limit: Int): List<AppEntry> =
        appsRepository.systemSampleApps(apps, shape, limit)

    /** Las apps con capa monocroma propia: la muestra del color del Monocromo. */
    suspend fun monochromeLayerApps(apps: List<AppEntry>, limit: Int): List<AppEntry> =
        appsRepository.monochromeLayerApps(apps, limit)

    fun togglePlayback() = mediaSessions.toggle()

    fun skipToNext() = mediaSessions.skipToNext()

    /**
     * Aparta el reproductor del Inicio y pausa lo que suena: es la forma de «cerrar» la música que
     * Alisio puso sin abrir la app, que entonces no sale en Recientes. Sigue oculto hasta que algo
     * vuelva a sonar (`hiddenAfter`: apartado sonando, la pausa no lo devuelve). Devuelve cómo
     * deshacerlo: el reproductor vuelve y, si sonaba, la misma sesión reanuda.
     */
    fun hidePlayer(): () -> Unit {
        val shown = mediaSessions.playing.value
        val before = playerHidden.value
        playerHidden.value = shown?.seen()
        val wasPlaying = shown?.playing == true
        if (wasPlaying) mediaSessions.pause()
        return {
            playerHidden.value = before
            if (wasPlaying && shown != null) mediaSessions.play(shown.packageName)
        }
    }

    private fun NowPlaying.seen() = PlayerSeen(packageName, playing)

    /** Devuelve al motor de Ahora una app silenciada. */
    fun restoreSuggestion(app: AppEntry) = nowFeedback.restore(app.key.toString())

    /** Llena los huecos vacíos del dock con las apps más abiertas. Devuelve cómo deshacerlo. */
    fun fillDock(): () -> Unit = homeConfig.fill(dockSuggestions.value.map { it.key.toString() })

    /** Para una app que suena pero no tiene icono de inicio en la lista. */
    fun openPlayerApp(): Boolean {
        val playing = mediaSessions.playing.value ?: return false
        // Las sesiones multimedia no dicen de qué perfil son: cuenta el principal (lockTarget).
        return pause.open(playing.packageName, user = null, playing.appLabel, icon = null) { mediaSessions.openApp() }
    }

    fun setDockApp(position: Int, app: AppEntry) = homeConfig.setApp(position, app.key.toString())

    fun makeDockStack(position: Int, name: String) = homeConfig.makeStack(position, name)

    fun renameDockStack(position: Int, name: String) = homeConfig.renameStack(position, name)

    fun setStackIcon(position: Int, icon: StackIcon, glyph: String) = homeConfig.setStackIcon(position, icon, glyph)

    /** Cambia el icono de [app]; `null` vuelve al suyo. Devuelve cómo deshacerlo. */
    fun setAppIcon(app: AppEntry, icon: CustomIcon?): () -> Unit = appCustom.setIcon(app.key.toString(), icon)

    /** Cambia el nombre de [app] (ver [customLabel]); vacío o el original vuelven al suyo. Devuelve cómo deshacerlo. */
    fun setAppLabel(app: AppEntry, label: String): () -> Unit =
        appCustom.setLabel(app.key.toString(), customLabel(label, app.originalLabel))

    /** Oculta o vuelve a enseñar [app] en Zonas, Trazo, Recientes y Ahora. Devuelve cómo deshacerlo. */
    fun setAppHidden(app: AppEntry, hidden: Boolean): () -> Unit = appCustom.setHidden(app.key.toString(), hidden)

    /** El candado de las apps ocultas, para callar el reproductor y En curso y para los ajustes. */
    val lock: StateFlow<LockState> = appLock.state

    /** La app que abriría lo que suena o lo que está en curso; `null` es el perfil principal. */
    fun lockTarget(packageName: String, user: UserHandle?): LockTarget = appLock.target(packageName, user)

    fun lockTarget(app: AppEntry): LockTarget = appLock.target(app)

    /**
     * Vuelve a mostrar [app] después de la huella, si el candado la pide. [onShown] recibe cómo
     * deshacerlo, para la barra de «Deshacer».
     */
    fun unhideApp(app: AppEntry, onShown: (() -> Unit) -> Unit) {
        appLock.guard(LockAction.UNHIDE_APP, appLock.target(app), app.label) {
            onShown(setAppHidden(app, false))
            true
        }
    }

    /** Enseña la lista de ocultas, pidiendo antes la huella si el candado está encendido. */
    fun revealHiddenList() {
        appLock.guard(LockAction.SEE_HIDDEN_LIST, null, null) { true }
    }

    /** Enciende o apaga el candado; siempre después de la huella o el PIN. */
    fun toggleHiddenLock(toggle: () -> Unit) {
        appLock.guard(LockAction.TOGGLE_LOCK, null, null) {
            toggle()
            true
        }
    }

    /** «Probar»: el diálogo real del candado, sin abrir nada. */
    fun previewHiddenLock() = appLock.preview()

    /** Si hay huella fuerte o bloqueo de pantalla; sin ellos el candado no se puede encender. */
    fun hiddenLockAvailable(): Boolean = appLock.available()

    /** El dibujo de cada paquete de iconos instalado que tiene uno para [app]. */
    suspend fun packIconsFor(app: AppEntry): List<PackIcon> = iconPacks.iconsFor(app.component)

    suspend fun iconPacks(): List<IconPackInfo> = iconPacks.installed()

    /** Todos los dibujos de un paquete, por su nombre en él. */
    suspend fun packDrawables(packageName: String): List<String> = iconPacks.names(packageName)

    suspend fun packIcon(packageName: String, drawable: String): Bitmap? = iconPacks.iconAsync(packageName, drawable)

    fun clearDockSlot(position: Int) = homeConfig.clear(position)

    /**
     * Lleva el hueco [from] a [to] con lo que tenga (app, pila o nada) y corre los de en medio. Lo
     * usan el arrastre del dock y las acciones de TalkBack. Devuelve cómo deshacerlo.
     */
    fun moveDockSlot(from: Int, to: Int): () -> Unit = homeConfig.move(from, to)

    fun reorderStack(position: Int, apps: List<AppEntry>) =
        homeConfig.reorderStack(position, apps.map { it.key.toString() })

    fun toggleInStack(position: Int, app: AppEntry) = homeConfig.toggleInStack(position, app.key.toString())

    /** Quita de la pila un acceso directo fijado en ella. Sigue fijado: sigue saliendo en la barra. */
    fun removeFromStack(position: Int, shortcut: ShortcutEntry) = homeConfig.toggleInStack(position, shortcut.key)

    /** El rol de inicio da acceso a los accesos directos: hay que volver a leerlos al obtenerlo. */
    fun onHomeRoleGranted() = appsRepository.reload()

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                HomeViewModel(
                    container.appsRepository,
                    container.homeConfig,
                    container.iconGestures,
                    container.launchHistory,
                    container.nowFeedback,
                    container.bluetoothAudio,
                    container.notificationAccess,
                    container.mediaSessions,
                    container.usageAccess,
                    container.launchPause,
                    container.clock,
                    container.glance,
                    container.appCustom,
                    container.customImages,
                    container.iconPacks,
                    container.zones,
                    container.forgotten,
                    container.contacts,
                    container.notes,
                    container.music,
                    container.settings.playerEnabled,
                    container.settings.nowEnabled,
                    container.settings.liveNowEnabled,
                    container.appLock,
                    container.settings,
                    container.places,
                    container.nearby,
                    container.systemApps,
                    container.callLog,
                    container.gemini,
                    container.replySender,
                    container.replySuggester,
                    container.dayBriefs,
                    container.phoneControls
                )
            }
        }

        // Hacia atrás desde ahora, lo que se mira de fuera de Alisio: basta un día para «hoy», para
        // la versión nueva (24 h) y para la conexión Bluetooth en curso.
        private const val SEEN_WINDOW_MILLIS = 24L * 60 * 60 * 1000
        private const val MINUTE_MILLIS = 60_000L

        // Google Maps: con la música, el dock del coche cuando no se ha elegido nada.
        private const val MAPS_PACKAGE = "com.google.android.apps.maps"

        // Cuánto vale la ubicación leída al volver al Inicio para preguntar a Overpass: lo mismo que
        // para apuntarla junto a una apertura (`PlaceSource`).
        private const val NEARBY_HERE_MAX_AGE_MILLIS = 15 * 60 * 1_000L

        // Lo que se espera a la ubicación y a las llamadas antes de enseñar Ahora al volver. Lo que
        // tarde más ya no cambia la placa por otra (nextNowView).
        private const val NOW_READS_WAIT_MILLIS = 1_500L

        // Al volver en frío el estado del modelo aún no se sabe: se espera esto a que AICore conteste.
        private const val NANO_STATUS_WAIT_MILLIS = 3_000L

        // Lo que el dueño ha tocado antes del primer cálculo: nada, distinto de cualquier valor real.
        private val NO_OWNER = Any()
    }
}

/** Las opciones de Prefs que deciden la escena: si cambia alguna, la escena se vuelve a decidir. */
private fun Prefs.sceneOptions(): List<Any?> =
    listOf(sceneCar, carDevice, sceneNight, nightFrom, nightUntil, sceneHeadphones)
