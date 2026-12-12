package dev.jesusmolano.alisio.feature.search

import android.content.Context
import android.graphics.Bitmap
import android.os.Process
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.jesusmolano.alisio.AppContainer
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.agenda.agendaTakesEnter
import dev.jesusmolano.alisio.core.agenda.parseAgenda
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.Named
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoIntent
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.intentPrompt
import dev.jesusmolano.alisio.core.ai.parseNanoIntent
import dev.jesusmolano.alisio.core.ai.resolveName
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.calc.Calculation
import dev.jesusmolano.alisio.core.calc.CurrencyQuery
import dev.jesusmolano.alisio.core.calc.DatedRates
import dev.jesusmolano.alisio.core.calc.NumberSymbols
import dev.jesusmolano.alisio.core.calc.calculate
import dev.jesusmolano.alisio.core.calc.convertCurrency
import dev.jesusmolano.alisio.core.calc.convertUnits
import dev.jesusmolano.alisio.core.calc.parseCurrencyQuery
import dev.jesusmolano.alisio.core.calc.percentAnswer
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.command.PhoneCommand
import dev.jesusmolano.alisio.core.command.hasMusicPrefix
import dev.jesusmolano.alisio.core.command.isMusicCommand
import dev.jesusmolano.alisio.core.command.musicSearchWins
import dev.jesusmolano.alisio.core.command.parseMusicSearch
import dev.jesusmolano.alisio.core.command.parsePhoneCommand
import dev.jesusmolano.alisio.core.command.settingId
import dev.jesusmolano.alisio.core.extras.ClockCommand
import dev.jesusmolano.alisio.core.extras.parseClockCommand
import dev.jesusmolano.alisio.core.media.MusicSearchTarget
import dev.jesusmolano.alisio.core.media.musicOffer
import dev.jesusmolano.alisio.core.notes.parseNoteCommand
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.MainChannel
import dev.jesusmolano.alisio.core.people.channelKey
import dev.jesusmolano.alisio.core.people.forgetChannels
import dev.jesusmolano.alisio.core.people.mainChannel
import dev.jesusmolano.alisio.core.people.openingsByPerson
import dev.jesusmolano.alisio.core.people.orderedChannels
import dev.jesusmolano.alisio.core.people.parseChannelPrefix
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.people.withoutContacts
import dev.jesusmolano.alisio.core.search.AppFacts
import dev.jesusmolano.alisio.core.search.AppVerb
import dev.jesusmolano.alisio.core.search.IndexItem
import dev.jesusmolano.alisio.core.search.Usage
import dev.jesusmolano.alisio.core.search.appCandidates
import dev.jesusmolano.alisio.core.search.appsKey
import dev.jesusmolano.alisio.core.search.dialable
import dev.jesusmolano.alisio.core.search.fewerCandidates
import dev.jesusmolano.alisio.core.search.findAppsPrompt
import dev.jesusmolano.alisio.core.search.findAppsQueryKey
import dev.jesusmolano.alisio.core.search.mostRecentKeys
import dev.jesusmolano.alisio.core.search.namesApp
import dev.jesusmolano.alisio.core.search.openedSince
import dev.jesusmolano.alisio.core.search.ownersOf
import dev.jesusmolano.alisio.core.search.parseAppCommand
import dev.jesusmolano.alisio.core.search.parseAppIds
import dev.jesusmolano.alisio.core.search.recentApps
import dev.jesusmolano.alisio.core.search.search
import dev.jesusmolano.alisio.core.search.toSections
import dev.jesusmolano.alisio.core.search.withoutRepeated
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.core.time.daysUntil
import dev.jesusmolano.alisio.core.time.timeIn
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.ai.GeminiRequest
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppKey
import dev.jesusmolano.alisio.data.apps.AppsRepository
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.currency.CurrencyRatesSource
import dev.jesusmolano.alisio.data.db.Forgotten
import dev.jesusmolano.alisio.data.history.LaunchHistory
import dev.jesusmolano.alisio.data.home.SlotConfig
import dev.jesusmolano.alisio.data.home.dockAppKeys
import dev.jesusmolano.alisio.data.lock.AppLock
import dev.jesusmolano.alisio.data.media.MusicStarter
import dev.jesusmolano.alisio.data.notes.NotesRepository
import dev.jesusmolano.alisio.data.now.ForgottenRepository
import dev.jesusmolano.alisio.data.pause.LaunchPause
import dev.jesusmolano.alisio.data.settings.SYSTEM_SETTINGS
import dev.jesusmolano.alisio.data.settings.SystemSetting
import dev.jesusmolano.alisio.data.system.PhoneControls
import dev.jesusmolano.alisio.data.system.PhoneResult
import dev.jesusmolano.alisio.feature.people.WHATSAPP_FALLBACK_LABEL
import dev.jesusmolano.alisio.feature.people.WHATSAPP_PACKAGE
import dev.jesusmolano.alisio.feature.people.opensWhatsApp
import dev.jesusmolano.alisio.feature.people.whatsappApp
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo que un resultado abre. */
sealed interface Target {
    class App(val app: AppEntry) : Target

    class Shortcut(val shortcut: ShortcutEntry) : Target

    class Setting(val setting: SystemSetting, val label: String) : Target

    /** Una persona de la agenda: abre su tarjeta, donde se elige el canal. */
    class Contact(val person: Person) : Target

    /**
     * Los ajustes del propio Alisio: su portada o una de sus secciones.
     *
     * @param section nombre de los ajustes cuando [page] es una sección, para decir de dónde es.
     */
    class AlisioSettings(val label: String, val page: SettingsDestination, val section: String?) : Target

    /** Zonas, la vista de islas con todas las apps. */
    class Zones(val label: String) : Target
}

enum class Section(val limit: Int) {
    PEOPLE(4),
    APPS(6),
    SHORTCUTS(4),
    SETTINGS(3)
}

class Result(val target: Target, val positions: IntArray)

/** Lo que lo escrito pide hacer en vez de buscar (§5.8). */
sealed interface Quick {
    /** Poner una alarma o un temporizador. */
    class Clock(val command: ClockCommand) : Quick

    /** Guardar una nota en el Inicio («+ comprar pan»). */
    class Note(val text: String) : Quick

    /** Una orden para el teléfono («linterna», «brillo 40»). */
    class Phone(val command: PhoneCommand) : Quick

    /** Poner la app de música por defecto («música», «music»). */
    class Music(val app: AppEntry) : Quick

    /**
     * Un evento o una alarma con nombre («mañana 9 dentista», «alarma 7:30 gimnasio»). [now] es el
     * momento en que se leyó: con él la fila dice «mañana» o «ya ha pasado» sin volver a leer el reloj.
     */
    class Agenda(val command: AgendaCommand, val now: ZonedDateTime) : Quick {
        /** Un evento con un número suelto por hora («mañana 9 dentista») puede ser otra cosa. */
        val strong: Boolean get() = (command as? AgendaCommand.Event)?.strong ?: true
    }

    /** Una respuesta al momento («10 km en millas», «hora en tokio»); [query] es lo escrito. */
    class Answer(val answer: InlineAnswer, val query: String) : Quick

    /**
     * Buscar [query] en la app de música y ponerlo («pon godsmack»). Se pone en el primero de
     * [destinations]; los demás se ofrecen como botones.
     *
     * @param wins si se queda Enter ([musicSearchWins]): «play store» deja Enter a la app Play Store.
     */
    class MusicSearch(val query: String, val destinations: List<MusicDestination>, val wins: Boolean) : Quick

    /** Desinstalar una app o abrir su ficha del sistema («desinstalar spotify», «info spotify»). */
    class AppAction(val verb: AppVerb, val app: AppEntry) : Quick

    /**
     * Un teléfono escrito («600 12 34 56»): Enter abre el marcador con él, nunca llama solo.
     *
     * @param owners las personas de la agenda que lo tienen; con una sola, la fila dice de quién es.
     */
    class Dial(val phone: ClipContent.Phone, val owners: List<Person>) : Quick {
        val owner: Person? get() = owners.singleOrNull()
    }
}

/**
 * En qué está «Entender con Gemini» para lo escrito en [query]. La pantalla solo lo pinta si [query]
 * sigue siendo lo escrito.
 */
sealed interface IntentReply {
    val query: String

    data class Loading(override val query: String) : IntentReply

    /** Lo entendido, ya comprobado contra lo escrito; `null` si Nano no ve ninguna acción. */
    data class Done(override val query: String, val action: IntentAction?) : IntentReply

    data class Failed(override val query: String, val reason: NanoFailure) : IntentReply
}

/**
 * Lo que la fila de «Entender con Gemini» ofrece, con los nombres ya buscados en el teléfono
 * ([resolveName]). Una lista vacía es que no hay nadie o nada con ese nombre; con varias, el dueño
 * elige. Se vuelve a buscar si cambian los contactos o las apps (al conceder Contactos, por ejemplo).
 */
sealed interface IntentAction {
    /** Una alarma, un evento o un recordatorio: la fila de la agenda de siempre. */
    data class Agenda(val quick: Quick.Agenda) : IntentAction

    /** @param channel [Channel.WHATSAPP_CALL] si lo escrito nombra WhatsApp; si no, la llamada de siempre. */
    data class Call(val name: String, val people: List<Person>, val channel: Channel?) : IntentAction

    /** @param channel el canal que nombra lo escrito; `null` para el de cada persona. */
    data class Message(val name: String, val people: List<Person>, val channel: Channel?, val text: String) :
        IntentAction

    data class OpenApp(val name: String, val apps: List<AppEntry>) : IntentAction
}

/**
 * En qué está «Buscar apps que sirvan» para lo escrito en [query]. La pantalla solo lo pinta si
 * [query] sigue siendo lo escrito.
 */
sealed interface AppsReply {
    val query: String

    data class Loading(override val query: String) : AppsReply

    /** Las apps que propone Nano, la mejor primero; vacía si ninguna sirve. */
    data class Done(override val query: String, val apps: List<AppEntry>) : AppsReply

    data class Failed(override val query: String, val reason: NanoFailure) : AppsReply
}

/** Lo que ha dicho Nano en «Buscar apps» para [query]: las claves, que se buscan en las apps de ahora. */
private sealed interface Finding {
    val query: String

    class Asking(override val query: String) : Finding

    class Found(override val query: String, val keys: List<AppKey>) : Finding

    class Failed(override val query: String, val reason: NanoFailure) : Finding
}

/** Lo que ha dicho Nano para [query], antes de buscar los nombres; [now] es cuándo se leyó. */
private sealed interface Understanding {
    val query: String

    class Asking(override val query: String) : Understanding

    class Read(override val query: String, val intent: NanoIntent?, val now: ZonedDateTime) : Understanding

    class Failed(override val query: String, val reason: NanoFailure) : Understanding
}

/**
 * Dónde se puede buscar música ([MusicSearchTarget]) y la app instalada que lo abre.
 *
 * @param playsFromSearch si la app sabe poner directamente lo pedido (`MEDIA_PLAY_FROM_SEARCH`);
 *   si no, se abre su búsqueda.
 */
class MusicDestination(val target: MusicSearchTarget, val app: AppEntry, val playsFromSearch: Boolean = false)

/**
 * Lo que pinta la barra.
 *
 * @param sections por orden de cercanía a la barra: la primera es la del mejor resultado, y dentro
 *   de cada una el primero es el mejor.
 * @param calculation resultado si lo escrito es una operación; entonces es lo que abre Enter.
 * @param quick alarma o temporizador que lo escrito pide, si no es una operación.
 * @param recents apps abiertas hace menos; solo se enseñan con la barra vacía.
 * @param recentPeople personas contactadas hace menos; también solo con la barra vacía.
 * @param channel el canal pedido delante del nombre («wa laura»): va primero en cada persona.
 * @param musicOffer poner lo escrito en la app de música cuando nada lo encuentra ([musicOffer]):
 *   sale junto al respaldo, sin quitarle Enter.
 */
class SearchState(
    val query: String = "",
    val sections: List<Pair<Section, List<Result>>> = emptyList(),
    val calculation: Calculation? = null,
    val quick: Quick? = null,
    val recents: List<AppEntry> = emptyList(),
    val recentPeople: List<Person> = emptyList(),
    val channel: Channel? = null,
    val needsRates: Boolean = false,
    val musicOffer: Quick.MusicSearch? = null
) {
    /**
     * Si [quick] es lo que abre Enter: la alarma y el temporizador empiezan por su palabra, la nota
     * por «+», las órdenes sobre una app por su verbo y las del teléfono y las respuestas al momento
     * son la frase entera; todas son inequívocas. La agenda decide con [agendaTakesEnter] y la
     * búsqueda de música con su `wins`.
     */
    val quickFirst: Boolean
        get() =
            when (quick) {
                null -> false
                is Quick.Agenda -> agendaTakesEnter(quick.strong, sections.isNotEmpty())
                is Quick.MusicSearch -> quick.wins
                else -> true
            }

    /** El resultado que abre Enter, si no hay cálculo ni manda [quick]. */
    val best: Result?
        get() = if (calculation == null && !quickFirst) sections.firstOrNull()?.second?.firstOrNull() else null

    /** Si sale la fila de respaldo («Preguntar a…»): hay algo escrito y nada lo encuentra ni se queda Enter. */
    val fallback: Boolean get() = query.isNotBlank() && calculation == null && sections.isEmpty() && !quickFirst
}

/**
 * Qué entiende la barra además de buscar, según los ajustes: notas, órdenes para el teléfono,
 * eventos o alarmas con nombre, respuestas al momento y, dentro de ellas, divisas (con red), y
 * poner música por búsqueda.
 */
class QuickOptions(
    val notes: Boolean,
    val phone: Boolean,
    val agenda: Boolean,
    val answers: Boolean,
    val currency: Boolean,
    val musicSearch: Boolean,
    // Las órdenes sobre una app («desinstalar X», «info X»), con «Acciones de app en la barra».
    val appActions: Boolean = false,
    // Un teléfono escrito como fila del marcador (`Prefs.searchDial`): quita Enter al respaldo.
    val dial: Boolean = true,
    // El idioma de las cifras del cálculo: el de la configuración, el mismo que usan las respuestas
    // (`answerText`). Con la app y el sistema en idiomas distintos, `Locale.getDefault()` podría no serlo.
    val numberLocale: Locale = Locale.getDefault()
)

/** @param music dónde buscar música, con la app de música por defecto delante ([musicDestinations]). */
class SearchSource(
    val index: List<IndexItem<Target>>,
    val usage: Usage,
    val recents: List<AppEntry>,
    val recentPeople: List<Person>,
    val music: List<MusicDestination>
)

class SearchViewModel(
    private val appsRepository: AppsRepository,
    private val history: LaunchHistory,
    private val contacts: ContactsRepository,
    private val pause: LaunchPause,
    private val clock: Clock,
    locales: StateFlow<String>,
    private val forgotten: ForgottenRepository,
    private val notes: NotesRepository,
    private val phone: PhoneControls,
    private val music: MusicStarter,
    private val currencyRates: CurrencyRatesSource,
    private val gemini: GeminiNano,
    appLock: AppLock,
    private val text: (Int) -> String,
    private val playsFromSearch: (packageName: String) -> Boolean,
    dock: Flow<List<SlotConfig>?>,
    recentsSkipDock: Flow<Boolean>,
    private val toggleFavoriteKey: (String) -> Boolean
) : ViewModel() {
    /** Los tipos de cambio guardados; la pantalla los pasa a [search] y vuelve a buscar si cambian. */
    val rates: StateFlow<DatedRates?> = currencyRates.rates

    /** La respuesta de Gemini a la vista; la pantalla solo la pinta si es de lo que hay escrito o copiado. */
    val geminiReply: StateFlow<GeminiReply?> = gemini.reply

    /** Si Gemini Nano está en el teléfono: sin él la barra no ofrece preguntarle. */
    val geminiStatus: StateFlow<NanoStatus> = gemini.status

    /** Mira si el modelo está; la llama la pantalla al abrirse con la opción encendida. */
    fun refreshGemini() = gemini.refresh()

    /** Pregunta a Gemini Nano. Solo la llama un toque del dueño; los interruptores los mira la pantalla. */
    fun askGemini(request: GeminiRequest, locale: Locale, web: Boolean, fresh: Boolean = false) =
        gemini.ask(request, locale, web, fresh)

    /** Si Nano acepta imágenes en este teléfono (`null` si aún no se ha probado). */
    val geminiImageInput: StateFlow<Boolean?> = gemini.imageInput

    /** Pregunta a Nano por la imagen copiada que lee [load]. Solo con un toque en «Describir» o «Sacar el texto». */
    fun askGeminiImage(request: GeminiRequest, locale: Locale, load: suspend () -> Bitmap?) =
        gemini.askImage(request, locale, load)

    private val intentFlow = MutableStateFlow<Understanding?>(null)
    private var intentJob: Job? = null

    /**
     * Lo que Gemini ha entendido de una orden, con las personas y las apps ya buscadas; la pantalla
     * solo lo pinta si es de lo que hay escrito. Se recalcula al cambiar los contactos o las apps: al
     * conceder Contactos, la fila pasa de pedir el permiso a enseñar a la persona.
     */
    val geminiIntent: StateFlow<IntentReply?> =
        combine(intentFlow, contacts.people, appsRepository.apps) { understanding, people, apps ->
            when (understanding) {
                null -> null

                is Understanding.Asking -> IntentReply.Loading(understanding.query)

                is Understanding.Failed -> IntentReply.Failed(understanding.query, understanding.reason)

                is Understanding.Read -> {
                    val action = understanding.intent?.let { action(it, understanding.now, people, apps) }
                    IntentReply.Done(understanding.query, action)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Pide a Gemini Nano que entienda [query] como una alarma, un evento, un recordatorio, una llamada,
     * un mensaje o abrir una app ([intentPrompt]) y lo comprueba contra lo escrito con
     * [parseNanoIntent]. Solo la llama un toque en «Entender con Gemini», nunca Enter; los
     * interruptores los mira la pantalla. Una petición nueva cancela la anterior.
     */
    fun understand(query: String) {
        intentJob?.cancel()
        intentFlow.value = Understanding.Asking(query)
        intentJob =
            viewModelScope.launch {
                val result =
                    gemini.generateCached(GeminiRequest(GeminiTask.INTENT, query), intentPrompt(query, actions = true))
                // La fecha se lee al llegar la respuesta: con la caché, la misma salida vale otro día.
                val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), ZoneId.systemDefault())
                intentFlow.value =
                    when (result) {
                        is NanoResult.Ok -> Understanding.Read(query, parseNanoIntent(result.text, query, now), now)

                        is NanoResult.Failed -> Understanding.Failed(query, result.reason)

                        // Las órdenes de la barra no ceden (specOf); si pasara, es como si estuviera ocupado.
                        NanoResult.Yielded -> Understanding.Failed(query, NanoFailure.BUSY)
                    }
            }
    }

    /**
     * Busca en el teléfono los nombres que ha copiado Nano. Las personas, solo entre las que se pueden
     * llamar o escribir. Las apps, solo entre las visibles: una oculta, en pausa o que el sistema pide
     * no sugerir no se resuelve nunca, ni con el candado apagado (la búsqueda normal solo la da con su
     * nombre entero, y una orden no debe saltarse esa regla).
     */
    private fun action(
        intent: NanoIntent,
        now: ZonedDateTime,
        people: List<Person>,
        apps: List<AppEntry>?
    ): IntentAction = when (intent) {
        is NanoIntent.Agenda -> IntentAction.Agenda(Quick.Agenda(intent.command, now))

        is NanoIntent.Call ->
            IntentAction.Call(
                intent.contact,
                resolveName(intent.contact, people.map { Named(listOf(it.name), it, it.canCall) }),
                intent.channel
            )

        is NanoIntent.Message ->
            IntentAction.Message(
                intent.contact,
                resolveName(intent.contact, people.map { Named(listOf(it.name), it, it.canMessage) }),
                intent.channel,
                intent.text
            )

        is NanoIntent.OpenApp ->
            IntentAction.OpenApp(
                intent.name,
                resolveName(
                    intent.name,
                    apps.orEmpty().map { app ->
                        Named(
                            listOf(app.label, app.originalLabel).distinct(),
                            app,
                            visible = !app.hidden && !app.suspended && !app.hideFromSuggestions
                        )
                    }
                )
            )
    }

    private val findingFlow = MutableStateFlow<Finding?>(null)
    private var findingJob: Job? = null

    /**
     * Las apps que Nano propone para lo escrito. Se buscan otra vez en las apps de ahora al cambiar la
     * lista: una app que se oculta, se pone en pausa o se quita mientras tanto deja de salir.
     */
    val geminiApps: StateFlow<AppsReply?> =
        combine(findingFlow, appsRepository.apps) { finding, apps ->
            when (finding) {
                null -> null

                is Finding.Asking -> AppsReply.Loading(finding.query)

                is Finding.Failed -> AppsReply.Failed(finding.query, finding.reason)

                is Finding.Found -> {
                    val byKey = apps.orEmpty().associateBy { it.key }
                    val found =
                        finding.keys.mapNotNull { byKey[it] }
                            .filter { !it.hidden && !it.suspended && !it.hideFromSuggestions }
                    AppsReply.Done(finding.query, found)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Pide a Gemini Nano qué apps instaladas sirven para [query] («algo para editar fotos»). Solo la
     * llama un toque en «Buscar apps que sirvan», nunca Enter ni el teclado; los interruptores los mira
     * la pantalla. Nano ve una lista con ids cortos ([appCandidates], sin ocultas ni en pausa) y solo
     * devuelve ids, que [parseAppIds] comprueba. Antes de pedir se mira la memoria, cuya clave lleva
     * [appsKey]; si no, la lista se recorta hasta que quepa ([GeminiNano.fits]). Una petición nueva
     * cancela la anterior.
     *
     * @param fresh no mira la memoria: «Reintentar» tras una salida que no se ha podido leer.
     */
    fun findApps(query: String, fresh: Boolean = false) {
        findingJob?.cancel()
        findingFlow.value = Finding.Asking(query)
        findingJob =
            viewModelScope.launch {
                val apps = appsRepository.apps.value.orEmpty()
                // El id es la posición en esta foto de la lista: la respuesta se traduce con la misma foto.
                val facts =
                    apps.mapIndexed { index, app ->
                        AppFacts(
                            id = index,
                            label = app.label,
                            packageName = app.component.packageName,
                            category = app.category,
                            hidden = app.hidden,
                            suspended = app.suspended,
                            unsuggested = app.hideFromSuggestions
                        )
                    }
                var candidates = appCandidates(query, facts)
                if (candidates.isEmpty()) {
                    findingFlow.value = Finding.Found(query, emptyList())
                    return@launch
                }
                val request =
                    GeminiRequest(GeminiTask.FIND_APPS, findAppsQueryKey(query), target = appsKey(facts).toString())
                val cached = if (fresh) null else gemini.cached(request)
                val result =
                    if (cached != null) {
                        NanoResult.Ok(cached)
                    } else {
                        val spec = specOf(GeminiTask.FIND_APPS)
                        var prompt = findAppsPrompt(query, candidates)
                        // Solo se recorta si AICore dice que no cabe; si no lo sabe decir, se pide tal cual.
                        while (gemini.fits(prompt, spec) == false) {
                            candidates = fewerCandidates(candidates) ?: break
                            prompt = findAppsPrompt(query, candidates)
                        }
                        gemini.generateCached(request, prompt, fresh)
                    }
                findingFlow.value =
                    when (result) {
                        is NanoResult.Ok ->
                            parseAppIds(result.text, candidates)
                                ?.let { ids -> Finding.Found(query, ids.map { apps[it].key }) }
                                ?: Finding.Failed(query, NanoFailure.NO_ANSWER)

                        is NanoResult.Failed -> Finding.Failed(query, result.reason)

                        // Buscar apps no cede (specOf); si pasara, es como si estuviera ocupado.
                        NanoResult.Yielded -> Finding.Failed(query, NanoFailure.BUSY)
                    }
            }
    }

    /** Al cerrar la barra: la próxima vez se abre sin la respuesta, la orden ni las apps de antes. */
    fun clearGemini() {
        gemini.clear()
        intentJob?.cancel()
        intentFlow.value = null
        findingJob?.cancel()
        findingFlow.value = null
    }

    private val usage = MutableStateFlow(Usage.NONE)

    // Los nombres van resueltos dentro del índice y este ViewModel sobrevive a un cambio de idioma
    // del sistema: se vuelven a pedir cada vez que cambia `AppContainer.locales`.
    private val settingItems = locales.map { settingItems() }

    private fun settingItems(): List<IndexItem<Target>> {
        val alisioSettingsLabel = text(R.string.settings_title)
        val zonesLabel = text(R.string.zones_title)
        return SYSTEM_SETTINGS.map { setting ->
            val label = text(setting.label)
            IndexItem<Target>(setting.key, label, Target.Setting(setting, label), setting.synonyms, SETTING_WEIGHT)
        } +
            // La portada y cada sección: quien escribe «acento» o «pausa» llega a su página sin recorrerlos.
            ALISIO_PAGES.map { page ->
                val label = text(page.label)
                val cover = page.destination == SettingsDestination.COVER
                IndexItem<Target>(
                    key = alisioSettingsKey(page.destination),
                    label = label,
                    payload = Target.AlisioSettings(label, page.destination, alisioSettingsLabel.takeIf { !cover }),
                    synonyms = page.synonyms,
                    weight = SETTING_WEIGHT
                )
            } +
            // Zonas hace de cajón de apps: se encuentra también por los nombres de siempre.
            IndexItem<Target>(
                key = ZONES_KEY,
                label = zonesLabel,
                payload = Target.Zones(zonesLabel),
                synonyms =
                    listOf("zonas", "zones", "islas", "islands", "todas las apps", "all apps", "cajón", "drawer"),
                weight = SETTING_WEIGHT
            )
    }

    // Solo si está encendido: desbloquear no debe rehacer el índice.
    private val lockOn = appLock.state.map { it.enabled }.distinctUntilChanged()

    private val index =
        combine(
            appsRepository.apps,
            appsRepository.shortcuts,
            contacts.people,
            settingItems,
            lockOn
        ) { apps, shortcuts, people, settingItems, lockOn ->
            // Una conversación con alguien de la agenda es esa persona: solo sale su tarjeta. Las demás
            // conversaciones (un grupo, alguien sin guardar) van con las personas, no con las acciones.
            val (conversations, actions) = shortcuts.partition { it.isConversation }
            // Con el candado, los accesos directos de una app oculta se tratan como ella: solo salen
            // con su nombre entero. Si no, una búsqueda a medias delataría la app escondida.
            fun exact(shortcut: ShortcutEntry) = lockOn && shortcut.app.hidden
            people.map { IndexItem<Target>(personKey(it.lookupKey), it.name, Target.Contact(it)) } +
                conversations
                    .withoutContacts(people.map { it.name }) { it.label }
                    .map {
                        IndexItem<Target>(
                            it.key,
                            it.label,
                            Target.Shortcut(it),
                            weight = CONVERSATION_WEIGHT,
                            exactOnly = exact(it)
                        )
                    } +
                apps.orEmpty().map { app ->
                    // El nombre de la app sigue encontrándola aunque se vea con otro. Una oculta solo sale con
                    // uno de los dos nombres entero.
                    IndexItem<Target>(
                        key = app.key.toString(),
                        label = app.label,
                        payload = Target.App(app),
                        synonyms = if (app.renamed) listOf(app.originalLabel) else emptyList(),
                        exactOnly = app.hidden,
                        synonymsAreNames = true
                    )
                } +
                actions.map {
                    IndexItem<Target>(
                        it.key,
                        it.label,
                        Target.Shortcut(it),
                        weight = SHORTCUT_WEIGHT,
                        exactOnly = exact(it)
                    )
                } +
                settingItems
        }

    // Lo quitado a mano de Recientes, por clave de app o de persona, y desde cuándo.
    private val removedRecents = forgotten.marks.map { forgotten.marksOf(Forgotten.KIND_RECENT) }.distinctUntilChanged()

    private val recents =
        combine(appsRepository.apps, history.openings, dock, recentsSkipDock, removedRecents) {
                apps,
                openings,
                slots,
                skipDock,
                removed
            ->
            // Una app oculta no sale en Recientes aunque se haya abierto, ni una que el sistema pide no
            // sugerir (docs/IDEAS.md §2.8).
            val byKey =
                apps.orEmpty().filterNot { it.hidden || it.hideFromSuggestions }.associateBy { it.key.toString() }
            recentApps(openings, byKey, slots.orEmpty().dockAppKeys(), skipDock, RECENT_APPS, removed)
        }

    private val recentPeople =
        combine(contacts.people, history.openings, removedRecents) { people, openings, removed ->
            val byKey = people.associateBy { personKey(it.lookupKey) }
            openingsByPerson(openings).openedSince(removed).mostRecentKeys().mapNotNull(byKey::get).take(RECENT_PEOPLE)
        }

    /**
     * Quita a [person] de las personas recientes hasta que se la vuelva a contactar, sin tocar su
     * historial ni su puesto en la búsqueda. Devuelve cómo deshacerlo. Las apps se quitan desde el
     * Interior (`HomeViewModel.removeRecent`).
     */
    fun removeRecent(person: Person): () -> Unit = forgotten.forget(Forgotten.KIND_RECENT, personKey(person.lookupKey))

    /**
     * Pone o quita a [person] de las favoritas de la barra. `false` si ya hay cinco y no cabe otra
     * (`AlisioSettings.toggleFavorite`).
     */
    fun toggleFavorite(person: Person): Boolean = toggleFavoriteKey(personKey(person.lookupKey))

    // Del perfil principal, como la app de música por defecto (`MusicStarter.app`). Si cada destino
    // sabe poner lo pedido se pregunta aquí, fuera del hilo principal: son consultas al sistema.
    // Sin las ocultas: la oferta sale con cualquier consulta y enseñaría su nombre y su icono.
    private val musicDestinations =
        combine(appsRepository.apps, music.app) { apps, musicApp ->
            musicDestinations(
                apps.orEmpty().filter { it.user == Process.myUserHandle() && !it.hidden },
                musicApp?.component?.packageName
            ).map { MusicDestination(it.target, it.app, playsFromSearch(it.app.component.packageName)) }
        }.flowOn(Dispatchers.Default)

    /** Si hay permiso para leer la agenda; sin él, la barra ofrece concederlo. */
    val contactsGranted: StateFlow<Boolean> = contacts.granted

    /** Las fotos de las personas, que la pantalla pide una a una según las pinta. */
    val photos: ContactPhotos = contacts.photos

    /** Todo lo que hace falta para buscar; cambia al instalar apps o al abrir la barra, no al teclear. */
    val source: StateFlow<SearchSource> =
        combine(index, usage, recents, recentPeople, musicDestinations, ::SearchSource)
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                SearchSource(emptyList(), Usage.NONE, emptyList(), emptyList(), emptyList())
            )

    /**
     * [search] fuera del hilo principal, para cada tecla: recorre el índice entero (§5.3) y con una
     * agenda grande no debe frenar la interfaz. La pantalla sigue enseñando el resultado anterior
     * hasta que llega este, y Enter no lo espera: si aún no es el de lo escrito, llama a [search].
     */
    suspend fun searchInBackground(
        query: String,
        source: SearchSource,
        options: QuickOptions,
        rates: DatedRates?,
        hasChannel: (Person, Channel) -> Boolean
    ): SearchState = withContext(Dispatchers.Default) { search(query, source, options, rates, hasChannel) }

    /**
     * Busca en el momento, sin pasar por un flujo. Solo lee, así que vale en cualquier hilo: la pantalla
     * lo llama al abrir y en Enter si el resultado de [searchInBackground] va una letra por detrás.
     */
    fun search(
        query: String,
        source: SearchSource,
        options: QuickOptions,
        rates: DatedRates?,
        hasChannel: (Person, Channel) -> Boolean
    ): SearchState {
        // «+ texto» es una nota antes que cualquier otra cosa: el «+» del principio no busca nada.
        if (options.notes) {
            parseNoteCommand(query)?.let { note ->
                return SearchState(query, quick = Quick.Note(note), recents = source.recents)
            }
        }
        // «wa laura»: solo las personas que tienen ese canal, buscadas por lo que va detrás del verbo.
        // Si nadie lo tiene, lo escrito se busca tal cual (puede ser una app que empieza así).
        parseChannelPrefix(query)?.let { prefix ->
            val people =
                search(source.index, prefix.name, source.usage)
                    .filter { hit ->
                        val person = (hit.item.payload as? Target.Contact)?.person
                        person != null && hasChannel(person, prefix.channel)
                    }
                    .take(Section.PEOPLE.limit)
                    .map { Result(it.item.payload, it.positions) }
            if (people.isNotEmpty()) {
                return SearchState(
                    query,
                    listOf(Section.PEOPLE to people),
                    recents = source.recents,
                    channel = prefix.channel
                )
            }
        }
        val calculated = calculate(query, NumberSymbols.of(options.numberLocale))
        // Un teléfono tecleado tal cual («+34600123456») no es una cuenta aunque se pueda leer como tal.
        val dial = if (options.dial) dialable(query, calculated != null) else null
        val calculation = calculated.takeIf { dial == null }
        // Una conversión de divisas escrita con el interruptor encendido: la pantalla pide los tipos
        // con [requestRates]. Buscar solo lee: [search] corre en el hilo principal o fuera de él.
        val currency =
            if (calculation == null && options.answers && options.currency) parseCurrencyQuery(query) else null
        // Una operación gana a todo: lo que se lee como cuenta no se interpreta además como orden.
        // La agenda va la última: «alarma 7:30» sin etiqueta sigue siendo del reloj, y las órdenes
        // del teléfono son frases cerradas que nunca llevan fecha. Las respuestas van justo antes
        // que ella: «días hasta 25 dic» no es un evento llamado «días hasta» (docs/PLAN.md, fase 7).
        // Quién tiene el teléfono escrito: sale en Personas, aunque su nombre no se parezca a lo escrito.
        val owners =
            if (dial == null) {
                emptyList()
            } else {
                ownersOf(dial.number, source.index.mapNotNull { (it.payload as? Target.Contact)?.person }) { it.phones }
            }
        // El teléfono va primero: solo lleva cifras y separadores, así que ninguna otra orden lo lee.
        val quick =
            if (calculation == null) {
                dial?.let { Quick.Dial(it, owners) }
                    ?: parseClockCommand(query)?.let(Quick::Clock)
                    ?: parsePhoneCommand(query)?.takeIf { options.phone }?.let(Quick::Phone)
                    ?: appAction(query, options, source)
                    ?: music.app.value?.takeIf { isMusicCommand(query) }?.let(Quick::Music)
                    ?: answer(query, options, currency, rates)?.let { Quick.Answer(it, query) }
                    ?: if (options.agenda) agenda(query) else null
            } else {
                null
            }
        // La orden ya abre su ajuste: «wifi» no enseña además la fila del ajuste Wi‑Fi. Se quita antes
        // de repartir en secciones para que no ocupe el sitio de otro ajuste.
        val repeated = (quick as? Quick.Phone)?.command?.settingId
        val found =
            search(source.index, query, source.usage)
                .withoutRepeated(repeated) { (it.item.payload as? Target.Setting)?.setting?.commandId }
                .toSections(sectionOf = { sectionOf(it.item.payload) }, limitOf = Section::limit)
                .map { (section, hits) -> section to hits.map { Result(it.item.payload, it.positions) } }
        // Los dueños del número ocupan Personas, sin letras en acento: no coincide el nombre, sino el número.
        val sections =
            if (owners.isEmpty()) {
                found
            } else {
                val people = owners.take(Section.PEOPLE.limit).map { Result(Target.Contact(it), IntArray(0)) }
                listOf(Section.PEOPLE to people) + found.filterNot { it.first == Section.PEOPLE }
            }
        // La búsqueda de música va la última de la cadena: «pon wifi» o «pon alarma 7» ya son otra
        // orden, y «pon mañana 9 dentista» lo suele tomar antes la agenda como evento «pon dentista».
        // Necesita las secciones para saber si deja Enter al mejor resultado.
        val musicSearch =
            if (calculation == null && quick == null) musicSearch(query, options, source, sections) else null
        // Sin prefijo y sin nada más que enseñar, se ofrece igual, pero sin Enter (lo escrito puede ser
        // una pregunta para el respaldo). Con prefijo, si `parseMusicSearch` la ha rechazado, es otra
        // orden escrita a medias («pon alarma 7»), no música. Tampoco mientras se esperan los tipos de
        // cambio: la fila sería la conversión en cuanto lleguen.
        val offer =
            if (calculation == null && quick == null && musicSearch == null && currency == null) {
                musicOffer(
                    query,
                    options.musicSearch,
                    nothingElse = sections.isEmpty() && !hasMusicPrefix(query),
                    hasDestination = source.music.isNotEmpty()
                )
                    ?.let { Quick.MusicSearch(it, source.music, wins = false) }
            } else {
                null
            }
        return SearchState(
            query,
            sections,
            calculation,
            quick ?: musicSearch,
            source.recents,
            source.recentPeople,
            needsRates = currency != null,
            musicOffer = offer
        )
    }

    /**
     * Lee «desinstalar spotify» o «info spotify» si la opción está encendida. Solo con una app que lo
     * escrito nombre entera o por su principio ([namesApp]): la fila se queda Enter, y unas letras
     * sueltas podrían señalar otra. Sin nada que quitar ([Removal.NONE]) no hay fila de desinstalar.
     */
    private fun appAction(query: String, options: QuickOptions, source: SearchSource): Quick.AppAction? {
        if (!options.appActions) return null
        val command = parseAppCommand(query) ?: return null
        val app =
            search(source.index, command.name, source.usage)
                .firstNotNullOfOrNull { (it.item.payload as? Target.App)?.app }
                ?.takeIf { namesApp(command.name, listOf(it.label, it.originalLabel)) }
                ?: return null
        if (command.verb == AppVerb.UNINSTALL && app.removal == Removal.NONE) return null
        return Quick.AppAction(command.verb, app)
    }

    /** Lee «pon godsmack» si la opción está encendida y hay dónde ponerlo. */
    private fun musicSearch(
        query: String,
        options: QuickOptions,
        source: SearchSource,
        sections: List<Pair<Section, List<Result>>>
    ): Quick.MusicSearch? {
        if (!options.musicSearch || source.music.isEmpty()) return null
        val text = parseMusicSearch(query) { rest -> options.agenda && agenda(rest) != null } ?: return null
        val bestTitle = sections.firstOrNull()?.second?.firstOrNull()?.target?.title
        return Quick.MusicSearch(text, source.music, wins = musicSearchWins(query, bestTitle))
    }

    /**
     * Pide los tipos de cambio si han caducado ([CurrencyRatesSource.request]). La llama la pantalla
     * cuando [SearchState.needsRates] pasa a cierto, nunca la búsqueda. No espera: si llegan, [rates]
     * cambia y la pantalla vuelve a buscar.
     */
    fun requestRates() = currencyRates.request()

    /**
     * Lee lo escrito como respuesta al momento. Las unidades van antes que las divisas: «libra» es
     * las dos cosas y la otra mitad decide («10 libras a kg» frente a «10 libras a euros»).
     */
    private fun answer(
        query: String,
        options: QuickOptions,
        currency: CurrencyQuery?,
        rates: DatedRates?
    ): InlineAnswer? {
        if (!options.answers) return null
        convertUnits(query)?.let { return InlineAnswer.Units(it) }
        percentAnswer(query)?.let { return InlineAnswer.Percent(it) }
        // Sin tipos todavía no hay fila; lo demás se sigue leyendo, aunque una divisa nunca es una hora.
        if (currency != null && rates != null) {
            convertCurrency(currency, rates.rates)?.let { return InlineAnswer.Money(it, rates.date) }
        }
        val now = Instant.ofEpochMilli(clock.now())
        timeIn(query, now)?.let { return InlineAnswer.Time(it) }
        return daysUntil(query, now.atZone(ZoneId.systemDefault()).toLocalDate())?.let(InlineAnswer::Days)
    }

    /** Lee lo escrito como evento o alarma con nombre, con la hora y la zona de ahora. */
    private fun agenda(query: String): Quick.Agenda? {
        val now = ZonedDateTime.ofInstant(Instant.ofEpochMilli(clock.now()), ZoneId.systemDefault())
        return parseAgenda(query, now)?.let { Quick.Agenda(it, now) }
    }

    /** Guarda una nota para el Inicio. */
    fun addNote(text: String) = notes.add(text)

    /**
     * Pone la app de música sin abrirla ([MusicStarter.resume]); si en 1,5 s no suena, la abre como
     * un resultado más. [onFailed] avisa si ni eso. Sigue aunque la barra ya se haya cerrado.
     *
     * Como en `HomeViewModel.playMusic`: una orden a la vez, y la app solo se abre si Alisio sigue a
     * la vista ([stillShown]).
     */
    fun playMusic(app: AppEntry, stillShown: () -> Boolean, onFailed: () -> Unit) {
        if (musicJob?.isActive == true) return
        musicJob =
            viewModelScope.launch {
                if (!music.resume(app.component.packageName) && stillShown() && !launch(Target.App(app))) onFailed()
            }
    }

    private var musicJob: Job? = null

    /**
     * Abre la búsqueda de música en [app] con [action], pasando por su pausa ([LaunchPause.open]):
     * «pon …» hacia YouTube espera lo mismo que abrir YouTube. No se apunta en el historial.
     */
    fun openMusic(app: AppEntry, action: () -> Boolean): Boolean = pause.open(app, action)

    /**
     * Abre [packageName] con [action] pasando por su pausa, como cualquier app: el WhatsApp de un
     * teléfono copiado espera lo mismo que abrir WhatsApp. No se apunta en el historial. El intent
     * se abre en el perfil principal, así que el candado (E11) la mira como la app de ese perfil.
     */
    fun openPaused(packageName: String, label: String, icon: Bitmap?, action: () -> Boolean): Boolean =
        pause.open(packageName, user = null, label, icon, action)

    /**
     * Contacta por [channel] con [action]. Los canales de WhatsApp pasan por la puerta de WhatsApp
     * ([openPaused]): con la app oculta y el candado, el botón de una persona no se la salta.
     */
    fun openChannel(channel: Channel, action: () -> Boolean): Boolean {
        if (!channel.opensWhatsApp) return action()
        val app = whatsappApp(appsRepository.apps.value)
        return openPaused(WHATSAPP_PACKAGE, app?.label ?: WHATSAPP_FALLBACK_LABEL, app?.icon, action)
    }

    /** Da una orden al teléfono y dice cómo ha ido. */
    suspend fun runPhone(command: PhoneCommand): PhoneResult = phone.run(command)

    /** Pide al sistema desinstalar [app]; lo confirma su diálogo. `false` si no se ha podido pedir. */
    fun uninstall(app: AppEntry): Boolean = appsRepository.uninstall(app)

    /** Abre la ficha de [app] en los ajustes del sistema. */
    fun openAppInfo(app: AppEntry): Boolean = appsRepository.openDetails(app)

    /**
     * Al abrir la barra: la frecencia se calcula para este momento. Cada persona lleva además la
     * suma de sus canales, que es lo que la ordena entre los resultados. Del canal aprendido de cada
     * persona se deja fuera lo olvidado ([forgetChannels]); su puesto en la barra no cambia.
     */
    fun onOpened() {
        opened = true
        val openings = history.openings.value
        val channels = forgetChannels(openings, forgotten.marksOf(Forgotten.KIND_CHANNEL))
        usage.value = Usage.from(channels + openingsByPerson(openings), clock.now(), ZoneId.systemDefault())
    }

    // Olvidar un canal con la barra abierta tiene que verse en el acto: se recalcula al guardarse.
    private var opened = false

    init {
        viewModelScope.launch { forgotten.marks.drop(1).collect { if (opened) onOpened() } }
    }

    /**
     * Olvida el canal aprendido de [person] (docs/IDEAS.md §2.6): el botón principal vuelve al de por
     * defecto hasta que se aprenda otro. Devuelve cómo deshacerlo.
     */
    fun forgetChannel(person: Person): () -> Unit =
        forgotten.forget(Forgotten.KIND_CHANNEL, personKey(person.lookupKey))

    /** Ningún contacto tiene filas de WhatsApp: señal de que WhatsApp ya no las escribe (riesgo de §9). */
    fun noWhatsappRows(): Boolean = contacts.people.value.none { it.whatsappRows.isNotEmpty() }

    /** Canal principal de [person], según lo aprendido. */
    fun mainChannel(person: Person, channels: Set<Channel>, source: SearchSource): MainChannel? =
        mainChannel(person.lookupKey, channels, source.usage.frecency)

    /** Sus canales en el orden en que se enseñan: el principal primero. */
    fun orderedChannels(person: Person, channels: Set<Channel>, source: SearchSource): List<Channel> =
        orderedChannels(person.lookupKey, channels, source.usage.frecency)

    /** Apunta el canal usado: de ahí sale el canal aprendido y el orden de las personas. */
    fun recordContact(person: Person, channel: Channel) =
        history.record(LaunchHistory.TYPE_CONTACT, channelKey(person.lookupKey, channel))

    /** Abre una app o un acceso directo y lo apunta. Devuelve `false` si no se ha podido abrir. */
    fun launch(target: Target): Boolean = when (target) {
        // Con pausa ([LaunchPause.open]), abrir y apuntar esperan a que se confirme.
        is Target.App -> pause.open(target.app) { appsRepository.launch(target.app).also { if (it) record(target) } }

        is Target.Shortcut ->
            pause.open(target.shortcut) { appsRepository.launch(target.shortcut).also { if (it) record(target) } }

        // Los ajustes los abre la pantalla, que es quien tiene el contexto de la actividad.
        is Target.Setting -> false

        is Target.AlisioSettings -> false

        is Target.Zones -> false

        // A una persona se la contacta desde su tarjeta, por un canal.
        is Target.Contact -> false
    }

    fun record(target: Target) = when (target) {
        is Target.App -> history.record(LaunchHistory.TYPE_APP, target.app.key.toString())

        is Target.Shortcut -> history.record(LaunchHistory.TYPE_SHORTCUT, target.shortcut.key)

        is Target.Setting -> history.record(LaunchHistory.TYPE_SETTING, target.setting.key)

        is Target.AlisioSettings -> history.record(LaunchHistory.TYPE_SETTING, alisioSettingsKey(target.page))

        is Target.Zones -> history.record(LaunchHistory.TYPE_SETTING, ZONES_KEY)

        // Se apunta con su canal, en `recordContact`.
        is Target.Contact -> Unit
    }

    private fun sectionOf(target: Target) = when (target) {
        is Target.App -> Section.APPS

        is Target.Shortcut -> if (target.shortcut.isConversation) Section.PEOPLE else Section.SHORTCUTS

        is Target.Setting -> Section.SETTINGS

        is Target.AlisioSettings -> Section.SETTINGS

        // Es donde están las apps, no un ajuste: sale con ellas.
        is Target.Zones -> Section.APPS

        is Target.Contact -> Section.PEOPLE
    }

    companion object {
        private const val RECENT_APPS = 4
        private const val RECENT_PEOPLE = 3
        private const val ALISIO_SETTINGS_KEY = "setting:alisio"
        private const val ZONES_KEY = "alisio:zones"

        /** La portada conserva la clave de siempre, para no perder su historial; cada sección añade la suya. */
        private fun alisioSettingsKey(page: SettingsDestination): String =
            if (page == SettingsDestination.COVER) ALISIO_SETTINGS_KEY else ALISIO_SETTINGS_KEY + ":" + page.id

        /**
         * Una página de los ajustes de Alisio como resultado de la barra.
         *
         * @param synonyms las opciones que hay dentro, en español y en inglés: se encuentra por ellas.
         */
        private class AlisioPage(val destination: SettingsDestination, val label: Int, val synonyms: List<String>)

        private val ALISIO_PAGES =
            listOf(
                AlisioPage(
                    SettingsDestination.COVER,
                    R.string.settings_title,
                    listOf(
                        "ajustes de alisio", "alisio settings", "launcher", "configuración", "preferences",
                        "copia", "backup", "exportar", "importar", "export", "import", "bienvenida", "welcome"
                    )
                ),
                AlisioPage(
                    SettingsDestination.LOOK,
                    R.string.settings_appearance,
                    listOf(
                        "aspecto", "apariencia", "look", "appearance", "acento", "accent", "color propio",
                        "custom color", "color del día", "day color", "velo", "veil", "fondo de pantalla",
                        "wallpaper", "fondos que rotan", "rotating wallpapers", "tipografía", "letra", "fuente", "font",
                        "opacidad", "transparencia", "translúcido", "opacity", "transparency", "see-through",
                        "barra de estado", "status bar", "tono de la noche", "night tone"
                    )
                ),
                AlisioPage(
                    SettingsDestination.ICONS,
                    R.string.settings_icons,
                    listOf(
                        "iconos", "icons", "estilo de iconos", "icon style", "monocromo", "monochrome",
                        "paquete de iconos", "icon pack", "iconos vivos", "live icons", "icono propio", "custom icon",
                        "cambiar icono", "change icon",
                        // Forma de los iconos (E12).
                        "forma de los iconos", "icon shape", "forma", "shape", "redondeada", "rounded",
                        "suave", "squircle", "círculo", "circle", "redondos", "round icons"
                    )
                ),
                AlisioPage(
                    SettingsDestination.HOME,
                    R.string.settings_home,
                    listOf(
                        "inicio", "home screen", "hora", "reloj",
                        "clock", "formato de la hora", "time format", "12 h", "24 h", "junto a la hora",
                        "next to the time", "alarma", "batería", "battery", "tiempo", "weather", "salida del sol",
                        "puesta del sol", "sunrise", "sunset", "evento", "event", "uso del teléfono", "screen time",
                        "notas", "notes", "sugerencia", "ahora", "suggestion", "en curso", "reproductor", "player",
                        "bluetooth", "apps de cada sitio", "apps for this place", "sitios cercanos",
                        "places nearby", "devolver llamadas", "return calls",
                        "respuestas rápidas", "quick replies", "responder", "reply", "mensajes", "messages",
                        "tu día", "your day", "resumen del día", "day summary",
                        // Sin «ruta» ni «mañana» sueltas, que son búsquedas de mapas y de agenda, ni
                        // «portapapeles», que lleva a Búsqueda.
                        "más en ahora", "more in now",
                        "ruta en el coche", "directions in the car", "lo copiado", "what you copied",
                        "por qué sale", "why it shows", "tu día a lo largo del día", "your day through the day",
                        // Sin «música» suelta: esta página saldría al buscar una canción o una app de música.
                        "app de música", "music app"
                    )
                ),
                AlisioPage(
                    SettingsDestination.DOCK,
                    R.string.settings_dock,
                    listOf(
                        "dock", "huecos del dock", "dock slots", "orden del dock", "reorder dock",
                        "mover", "move", "reordenar", "reorder",
                        "nombres en el dock", "dock labels", "puntos", "no leído", "unread", "dots",
                        "deslizar sobre el dock", "swipe on the dock"
                    )
                ),
                AlisioPage(
                    SettingsDestination.GESTURES,
                    R.string.settings_gestures,
                    listOf(
                        "gestos", "gestures", "índice de letras", "letter index", "trazo", "trace",
                        "dibujar la inicial", "draw the initial",
                        "deslizar", "swipe", "pellizcar", "pinch", "dos toques", "double tap", "bloquear", "lock",
                        "bajar las notificaciones", "pull down notifications"
                    )
                ),
                AlisioPage(
                    SettingsDestination.SEARCH,
                    R.string.settings_search,
                    listOf(
                        "búsqueda", "barra", "search", "asistente", "assistant", "búsqueda web", "web search",
                        "portapapeles", "clipboard", "personas", "people", "fotos de contacto", "contact photos",
                        "personas en la barra", "favoritos", "favorites",
                        "órdenes", "commands", "órdenes del teléfono", "phone commands",
                        "crear evento", "create event", "recordatorio", "reminder", "lenguaje natural",
                        "natural language", "alarma con nombre", "alarm label", "respuestas al instante",
                        "quick answers", "cálculos", "conversiones", "unidades", "units", "divisas", "currency",
                        "cambio de moneda",
                        // Sin nombres de apps ni «canción»: esta página saldría al buscar Spotify.
                        "exchange rate", "poner música", "play music", "buscar música", "music search"
                    )
                ),
                // Todo lo de Gemini Nano: el panel tiene su propia página (sus funciones ya no salen
                // en Búsqueda, Inicio ni Zonas).
                AlisioPage(
                    SettingsDestination.GEMINI,
                    R.string.settings_gemini_page,
                    listOf(
                        "gemini", "nano", "gemini nano", "ia", "ai", "inteligencia artificial",
                        "artificial intelligence", "assistant on the phone", "clave de la api", "api key",
                        "resumir", "summarize", "responder aquí", "answer here", "entender con gemini",
                        "understand with gemini", "buscar antes en internet", "search the internet first",
                        "buscar apps por lo que hacen", "find apps by what they do",
                        "corregir", "fix text", "traducir", "translate", "reescribir", "rewrite", "traducir a",
                        "translate to", "imagen copiada", "copied image", "describir imagen", "describe image",
                        "sacar el texto", "get the text", "sugerir respuestas", "suggest replies",
                        "frase de gemini", "gemini sentence", "tu día en una frase", "your day in one sentence",
                        "resumir con gemini", "summarize with gemini",
                        "por qué, con gemini", "why, with gemini",
                        "ordenar con gemini", "sort with gemini", "apps que gemini no lee",
                        "apps gemini doesn't read"
                    )
                ),
                AlisioPage(
                    SettingsDestination.ZONES,
                    R.string.settings_islands,
                    listOf(
                        "islas propias", "nueva isla", "your islands", "new island", "ajustes de zonas",
                        "nombres en zonas", "zones labels",
                        "apps ocultas", "hidden apps", "ocultar apps", "hide apps",
                        "huella", "fingerprint", "candado", "app lock",
                        "ordenar con gemini", "sort with gemini", "ordenar zonas", "sort zones", "ordenar apps",
                        "sort apps", "deshacer el último orden", "undo the last sort"
                    )
                ),
                AlisioPage(
                    SettingsDestination.PAUSE,
                    R.string.settings_pause,
                    listOf(
                        "pausa", "pause", "esperar", "delay", "apps con pausa", "veces hoy", "times today",
                        "uso de hoy", "today's use", "today’s use"
                    )
                ),
                AlisioPage(
                    SettingsDestination.PERMISSIONS,
                    R.string.settings_permissions,
                    listOf(
                        "permisos", "permissions", "accesos", "access", "accesibilidad", "accessibility",
                        "notificaciones", "notifications", "acceso a uso", "usage access", "app de inicio",
                        "default home", "permiso de calendario", "calendar permission", "ubicación aproximada",
                        "approximate location", "ubicación", "location", "modificar ajustes del sistema",
                        "modify system settings"
                    )
                ),
                AlisioPage(
                    SettingsDestination.SCENES,
                    R.string.settings_scenes,
                    listOf(
                        "escenas", "scenes", "coche", "car", "modo coche", "car mode", "dock del coche", "car dock",
                        "conducir", "driving", "noche", "night", "calma", "calm", "modo noche", "night mode",
                        "auriculares", "cascos", "headphones", "earbuds", "tono de la noche", "night tone"
                    )
                )
            )

        // Por debajo de 1 para que, a igual coincidencia, ganen la app y la persona de la agenda.
        private const val CONVERSATION_WEIGHT = 0.95
        private const val SHORTCUT_WEIGHT = 0.85
        private const val SETTING_WEIGHT = 0.8

        fun factory(container: AppContainer, context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SearchViewModel(
                    container.appsRepository,
                    container.launchHistory,
                    container.contacts,
                    container.launchPause,
                    container.clock,
                    container.locales,
                    container.forgotten,
                    container.notes,
                    container.phoneControls,
                    container.music,
                    container.currencyRates,
                    container.gemini,
                    container.appLock,
                    // El contexto de la aplicación: sus recursos siguen el idioma actual del sistema.
                    context::getString,
                    context::supportsPlayFromSearch,
                    container.homeConfig.dock,
                    // Sin leer aún las preferencias vale su valor de serie: Recientes no espera al disco.
                    container.settings.prefs.map { it?.recentsSkipDock ?: false }.distinctUntilChanged(),
                    container.settings::toggleFavorite
                )
            }
        }
    }
}

// Quién puede salir en una orden de llamar o de escribir: sin teléfono ni fila de WhatsApp, la fila
// no tendría por dónde contactar.
private val Person.canCall: Boolean get() = phone != null || Channel.WHATSAPP_CALL in whatsappRows
private val Person.canMessage: Boolean get() = phone != null || Channel.WHATSAPP_CHAT in whatsappRows
