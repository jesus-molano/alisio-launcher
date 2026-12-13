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
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.NanoIntent
import dev.jesusmolano.alisio.core.ai.NanoResult
import dev.jesusmolano.alisio.core.ai.intentPrompt
import dev.jesusmolano.alisio.core.ai.parseNanoIntent
import dev.jesusmolano.alisio.core.ai.specOf
import dev.jesusmolano.alisio.core.calc.DatedRates
import dev.jesusmolano.alisio.core.command.PhoneCommand
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.MainChannel
import dev.jesusmolano.alisio.core.people.channelKey
import dev.jesusmolano.alisio.core.people.forgetChannels
import dev.jesusmolano.alisio.core.people.mainChannel
import dev.jesusmolano.alisio.core.people.openingsByPerson
import dev.jesusmolano.alisio.core.people.orderedChannels
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.search.AppFacts
import dev.jesusmolano.alisio.core.search.Usage
import dev.jesusmolano.alisio.core.search.appCandidates
import dev.jesusmolano.alisio.core.search.appsKey
import dev.jesusmolano.alisio.core.search.fewerCandidates
import dev.jesusmolano.alisio.core.search.findAppsPrompt
import dev.jesusmolano.alisio.core.search.findAppsQueryKey
import dev.jesusmolano.alisio.core.search.mostRecentKeys
import dev.jesusmolano.alisio.core.search.openedSince
import dev.jesusmolano.alisio.core.search.parseAppIds
import dev.jesusmolano.alisio.core.search.recentApps
import dev.jesusmolano.alisio.core.time.Clock
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.ai.GeminiRequest
import dev.jesusmolano.alisio.data.ai.NanoStatus
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.AppKey
import dev.jesusmolano.alisio.data.apps.AppsRepository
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
import dev.jesusmolano.alisio.data.system.PhoneControls
import dev.jesusmolano.alisio.data.system.PhoneResult
import dev.jesusmolano.alisio.feature.people.WHATSAPP_FALLBACK_LABEL
import dev.jesusmolano.alisio.feature.people.WHATSAPP_PACKAGE
import dev.jesusmolano.alisio.feature.people.opensWhatsApp
import dev.jesusmolano.alisio.feature.people.whatsappApp
import dev.jesusmolano.alisio.feature.settings.SettingTexts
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
    private val settingTexts: SettingTexts,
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
                    val action = understanding.intent?.let { intentAction(it, understanding.now, people, apps) }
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
    private val settingItems = locales.map { settingIndexItems(text, settingTexts) }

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
            indexItems(apps, shortcuts, people, settingItems, lockOn)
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
    ): SearchState = searchNow(query, source, options, rates, hasChannel, { music.app.value }, clock)

    /**
     * Pide los tipos de cambio si han caducado ([CurrencyRatesSource.request]). La llama la pantalla
     * cuando [SearchState.needsRates] pasa a cierto, nunca la búsqueda. No espera: si llegan, [rates]
     * cambia y la pantalla vuelve a buscar.
     */
    fun requestRates() = currencyRates.request()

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

        is Target.AlisioSettings ->
            history.record(LaunchHistory.TYPE_SETTING, alisioSettingsKey(target.page, target.focus))

        is Target.Zones -> history.record(LaunchHistory.TYPE_SETTING, ZONES_KEY)

        // Se apunta con su canal, en `recordContact`.
        is Target.Contact -> Unit
    }

    companion object {
        private const val RECENT_APPS = 4
        private const val RECENT_PEOPLE = 3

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
                    SettingTexts(context),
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
