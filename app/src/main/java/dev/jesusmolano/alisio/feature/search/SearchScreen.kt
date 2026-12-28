package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.TouchTrace
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.AiCandidate
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.looksLikeCommand
import dev.jesusmolano.alisio.core.ai.rankActiveAi
import dev.jesusmolano.alisio.core.calc.Calculation
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.clip.detectClip
import dev.jesusmolano.alisio.core.clip.internationalDigits
import dev.jesusmolano.alisio.core.extras.ClockCommand
import dev.jesusmolano.alisio.core.lock.decodeLockTargets
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.MAX_FAVORITES
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.search.AppVerb
import dev.jesusmolano.alisio.core.search.FallbackTarget
import dev.jesusmolano.alisio.core.search.visibleOutputs
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.SystemApps
import dev.jesusmolano.alisio.data.apps.ownedBy
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.system.PhoneResult
import dev.jesusmolano.alisio.feature.home.SEARCH_FROM
import dev.jesusmolano.alisio.feature.home.SEARCH_LIST_FROM
import dev.jesusmolano.alisio.feature.home.ThreadStage
import dev.jesusmolano.alisio.feature.home.after
import dev.jesusmolano.alisio.feature.home.underlinedAt
import dev.jesusmolano.alisio.feature.people.PersonCard
import dev.jesusmolano.alisio.feature.people.RecentPersonSheet
import dev.jesusmolano.alisio.feature.people.WHATSAPP_PACKAGE
import dev.jesusmolano.alisio.feature.people.contact
import dev.jesusmolano.alisio.feature.people.openContact
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.people.shareContact
import dev.jesusmolano.alisio.feature.settings.icon
import dev.jesusmolano.alisio.ui.components.BackFollowLayer
import dev.jesusmolano.alisio.ui.components.FollowingBackHandler
import dev.jesusmolano.alisio.ui.components.FooterBottom
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.rememberBackFollow
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.rememberVoiceDictation
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// Una búsqueda que tarda un fotograma o más se apunta en logcat (TouchTrace).
private const val SLOW_SEARCH_MILLIS = 16L

private object SearchCardLayer

// Lo que tarda en empezar a salir el teclado cuando la petición ha llegado (docs/IDEAS.md §3.1).
private const val IME_RETRY_MILLIS = 150L
private const val IME_WAIT_MILLIS = 2_000L

// Paquete de la app de Gemini, para mostrar su icono en la fila de órdenes.
private const val GEMINI_PACKAGE = "com.google.android.apps.bard"

/**
 * Barra de §5.3: resultados apilados desde abajo, junto al teclado, con el mejor pegado a la barra.
 * Enter abre ese resultado; si no hay ninguno, pregunta a Claude (o busca en la web si no está).
 *
 * @param stage la línea del Inicio, que sube hasta el campo y lo subraya.
 * @param pulled donde se deja cuánto se ha tirado hacia abajo para cerrarla, de 0 a 1.
 * @param onClose se llama tras abrir algo; quien la muestra decide cómo cerrarla.
 * @param onOpenSettings abre los ajustes de Alisio, que también salen como resultado, en una página y,
 *   si el resultado es una opción o un grupo, con él a la vista y resaltado.
 * @param onAskContacts pide los permisos de contactos y de llamada.
 * @param onOpenZones abre Zonas, que sale como resultado y, con el campo vacío, como botón.
 * @param onAppMenu abre el Interior de una app, al mantenerla pulsada.
 * @param onRecentAppMenu lo mismo desde Recientes: el Interior ofrece además quitarla de ahí.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchScreen(
    stage: ThreadStage,
    pulled: MutableState<() -> Float>,
    viewModel: SearchViewModel,
    onClose: () -> Unit,
    onOpenSettings: (page: SettingsDestination, focus: String?) -> Unit,
    onOpenZones: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onAskContacts: () -> Unit,
    prefs: Prefs,
    modifier: Modifier = Modifier,
    onOpenToday: () -> Unit = {},
    onAskMicrophone: (onGranted: () -> Unit) -> Unit = {},
    onRecentAppMenu: (AppEntry) -> Unit = onAppMenu,
    startVoice: Boolean = false,
    active: Boolean = true
) {
    val source by viewModel.source.collectAsStateWithLifecycle()
    // El texto vive aquí, no en un flujo: si volviera con retraso, el campo perdería letras y el cursor.
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    // Lo que había en el portapapeles al abrir la barra, si tiene acción. Vive solo mientras la barra
    // está abierta: no se guarda ni sobrevive a cerrarla (§5.8).
    var clip by remember { mutableStateOf<ClipContent?>(null) }
    val readsClip = prefs.clipboardActions
    val windowInfo = LocalWindowInfo.current
    // Persona elegida: su tarjeta sustituye a los resultados hasta que se contacta o se vuelve atrás.
    // Se guarda su clave y no el objeto: si la agenda cambia con la tarjeta abierta, la tarjeta usa
    // el teléfono y las filas de ahora, o se cierra si el contacto ya no existe.
    var selectedKey by remember { mutableStateOf<String?>(null) }
    val selected =
        remember(selectedKey, source) {
            source.index.firstNotNullOfOrNull { item ->
                (item.payload as? Target.Contact)?.person?.takeIf { item.key == selectedKey }
            }
        }
    // Si el contacto elegido desaparece de la agenda, se olvida: no debe reaparecer su tarjeta sola
    // si una lectura posterior lo trae de vuelta.
    LaunchedEffect(selectedKey, selected) {
        if (selectedKey != null && selected == null) selectedKey = null
    }
    val contactsGranted by viewModel.contactsGranted.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val undo = LocalUndo.current
    val focusRequester = remember { FocusRequester() }
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val appOpenings by viewModel.appOpenings.collectAsStateWithLifecycle()
    val minute = rememberNow()
    val nowMillis = minute.toInstant().toEpochMilli()
    val aiCandidates =
        remember(source) {
            source.index
                .mapNotNull { (it.payload as? Target.App)?.app }
                .filter { !it.hidden && !it.hideFromSuggestions && it.user == Process.myUserHandle() }
                .map { AiCandidate(it.component.packageName, it.label, it.key.toString()) }
        }
    val rankedAi =
        remember(aiCandidates, appOpenings, prefs.assistantPackage, nowMillis) {
            rankActiveAi(aiCandidates, appOpenings, nowMillis, prefs.assistantPackage)
        }
    // Selección temporal solo en la sesión actual; si no se cambia, manda el ranking por frecencia.
    var selectedAiPackage by remember(prefs.assistantPackage) { mutableStateOf<String?>(null) }
    val activeAi =
        rankedAi.firstOrNull { it.packageName == selectedAiPackage } ?: rankedAi.firstOrNull()
    val preferredInstalledPkg =
        prefs.assistantPackage.takeIf { pkg -> aiCandidates.any { it.packageName == pkg } }
    val activeAssistantPkg = activeAi?.packageName ?: preferredInstalledPkg
    val fallbackLabel = remember(activeAssistantPkg) { activeAssistantPkg?.let { context.appLabel(it) } }
    val assistant = activeAi?.label ?: fallbackLabel
    val webLabel = stringResource(R.string.search_chip_web)
    val mapsLabel = stringResource(R.string.search_chip_maps)
    val copiedMessage = stringResource(R.string.search_copied)
    val whatsappLabel = remember { context.appLabel(WHATSAPP_PACKAGE) }
    val whatsappInstalled = whatsappLabel != null
    val whatsappWithoutRows = remember(source) { whatsappInstalled && viewModel.noWhatsappRows() }
    val whatsappIcon = remember(source) { source.appIcon(WHATSAPP_PACKAGE) }
    // Las salidas llevan el icono de la app a la que mandan, para reconocerlas sin leer.
    val assistantIcon = remember(source, activeAssistantPkg) { activeAssistantPkg?.let { source.appIcon(it) } }
    val secondaryAiChips =
        remember(rankedAi, activeAssistantPkg, source) {
            rankedAi
                .filter { it.packageName != activeAssistantPkg }
                .take(1)
                .map { AssistantChip(it.packageName, it.label, source.appIcon(it.packageName)) }
        }
    val webIcon = remember(source, prefs.webSearchPackage) { prefs.webSearchPackage?.let { source.appIcon(it) } }
    val mapsPackage by produceState<String?>(MAPS_PACKAGE) {
        value = withContext(Dispatchers.IO) { SystemApps(context).mapsPackage() } ?: MAPS_PACKAGE
    }
    val mapsIcon = remember(source, mapsPackage) { mapsPackage?.let { source.appIcon(it) } }
    val playIcon = remember(source) { source.appIcon(PLAY_STORE_PACKAGE) }
    val voice =
        rememberVoiceDictation(
            onResult = { text, isFinal ->
                query = text
                selectedKey = null
                if (isFinal) AlisioHaptics.done(view)
            },
            onAskPermission = onAskMicrophone,
            onUnavailable = { undo.inform(resources.getString(R.string.voice_unavailable)) }
        )
    fun closeSearch() {
        voice.stop()
        onClose()
    }
    LaunchedEffect(active) { if (!active) voice.stop() }
    DisposableEffect(Unit) { onDispose { voice.stop() } }
    // Gemini Nano en la barra: órdenes naturales si están activas y el modelo está en el teléfono.
    val geminiStatus by viewModel.geminiStatus.collectAsStateWithLifecycle()
    val geminiIntent by viewModel.geminiIntent.collectAsStateWithLifecycle()
    val geminiOn = prefs.geminiAnswers && geminiStatus.availability == NanoAvailability.AVAILABLE
    // Una mirada a AICore por apertura, sin bajar nada: el modelo puede haber llegado o irse.
    LaunchedEffect(prefs.geminiAnswers) { if (prefs.geminiAnswers) viewModel.refreshGemini() }
    val geminiIcon = remember(source) { source.appIcon(GEMINI_PACKAGE) }
    // Las cifras del cálculo, en el idioma de la configuración, como las respuestas (`answerText`).
    val numberLocale = resources.configuration.locales[0]
    val quickOptions =
        remember(
            prefs.homeNotes,
            prefs.phoneCommands,
            prefs.naturalAgenda,
            prefs.inlineAnswers,
            prefs.currencyRates,
            prefs.musicSearch,
            prefs.searchAppOptions,
            prefs.searchDial,
            numberLocale
        ) {
            QuickOptions(
                notes = prefs.homeNotes,
                phone = prefs.phoneCommands,
                agenda = prefs.naturalAgenda,
                answers = prefs.inlineAnswers,
                currency = prefs.currencyRates,
                musicSearch = prefs.musicSearch,
                appActions = prefs.searchAppOptions,
                dial = prefs.searchDial,
                numberLocale = numberLocale
            )
        }
    val lockedApps = remember(prefs.lockedApps) { decodeLockTargets(prefs.lockedApps) }
    val rates by viewModel.rates.collectAsStateWithLifecycle()
    val hasChannel: (Person, Channel) -> Boolean = { person, channel ->
        channel in person.channels(whatsappWithoutRows)
    }
    // La fila de la agenda dice «hoy», «mañana» o «ya ha pasado» según la hora en que se leyó: con la
    // barra abierta se vuelve a leer cada minuto para que no se quede atrás.
    // Con los tipos de cambio en la clave: la primera conversión sale en cuanto llegan, sin otra tecla.
    val searchKey = listOf(query, source, whatsappWithoutRows, quickOptions, minute, rates)
    // El resultado y la clave con la que se buscó. Al abrir se busca aquí mismo, con el campo vacío,
    // para que los recientes estén desde el primer fotograma; cada tecla busca después fuera del hilo
    // principal y, mientras tanto, se sigue viendo el resultado anterior en lugar de una lista vacía.
    var searched by remember {
        mutableStateOf(searchKey to viewModel.search(query, source, quickOptions, rates, hasChannel))
    }
    LaunchedEffect(searchKey) {
        if (searched.first == searchKey) return@LaunchedEffect
        val startedAt = SystemClock.uptimeMillis()
        val result = viewModel.searchInBackground(query, source, quickOptions, rates, hasChannel)
        val took = SystemClock.uptimeMillis() - startedAt
        // Solo las lentas, para medir con la agenda real si el índice necesita atajos. Sin lo escrito:
        // el registro no debe guardar lo que el dueño busca.
        if (took >= SLOW_SEARCH_MILLIS) TouchTrace.mark("búsqueda lenta (${query.length} letras)", took)
        searched = searchKey to result
    }
    val state = searched.second

    // Lo que abre Enter, siempre con lo que tiene el campo ahora (se lee al llamarla, no al componer):
    // si su resultado aún no ha llegado, se busca ya, en el hilo principal (§5.3: Enter nunca va una
    // letra por detrás).
    fun freshState(): SearchState {
        val key = listOf(query, source, whatsappWithoutRows, quickOptions, minute, rates)
        val last = searched
        return if (last.first == key) last.second else viewModel.search(query, source, quickOptions, rates, hasChannel)
    }
    // La petición de tipos es un efecto: va aquí y no dentro de `search`, que se ejecuta al componer.
    LaunchedEffect(state.needsRates) {
        if (state.needsRates) viewModel.requestRates()
    }
    val scope = rememberCoroutineScope()

    // Con un canal delante del nombre («wa laura»), ese canal es el primero: el del botón y el de Enter.
    fun channelsOf(person: Person, from: SearchState = state): List<Channel> {
        val ordered = viewModel.orderedChannels(person, person.channels(whatsappWithoutRows), source)
        val asked = from.channel?.takeIf { it in ordered } ?: return ordered
        return listOf(asked) + (ordered - asked)
    }

    // Por dónde sale una llamada de Gemini: WhatsApp si lo escrito lo pide y la persona lo tiene; si
    // no, la llamada de siempre. Sin teléfono, su chat de WhatsApp y no su llamada: la fila VoIP llama
    // al primer toque, y lo que sale de Nano nunca marca solo si el dueño no nombró WhatsApp.
    fun callChannel(person: Person, asked: Channel?): Channel? {
        val available = person.channels(whatsappWithoutRows)
        return asked?.takeIf { it in available }
            ?: Channel.CALL.takeIf { it in available }
            ?: Channel.WHATSAPP_CHAT.takeIf { it in available }
    }

    // Por dónde sale un mensaje de Gemini: el canal escrito si la persona lo tiene; si no, el primero
    // de mensaje en su orden de siempre (el que más usa con ella).
    fun messageChannel(person: Person, asked: Channel?): Channel? {
        val messaging = channelsOf(person).filter { it == Channel.SMS || it == Channel.WHATSAPP_CHAT }
        return asked?.takeIf { it in messaging } ?: messaging.firstOrNull()
    }

    // Los accesos del índice, para sacar los propios de la mejor app con [ownedBy], como el Interior. Una
    // app oculta solo es la mejor con su nombre entero, así que sus accesos no la delatan. Sin
    // conversaciones, que en la barra van con las personas.
    val indexShortcuts =
        remember(source) {
            source.index
                .mapNotNull { (it.payload as? Target.Shortcut)?.shortcut }
                .filterNot { it.isConversation }
        }

    // Apagadas en los ajustes, nadie pide fotos y todos los avatares son iniciales.
    val photos = viewModel.photos.takeIf { prefs.contactPhotos }

    val cardChannels = selected?.let(::channelsOf).orEmpty()
    val card = selected?.takeIf { cardChannels.isNotEmpty() }

    val cardBack = rememberBackFollow()
    FollowingBackHandler(cardBack, enabled = card != null, layer = { SearchCardLayer }) { selectedKey = null }

    // La persona de Recientes cuyo menú está abierto (al mantenerla pulsada).
    var recentMenu by remember { mutableStateOf<Person?>(null) }

    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    LaunchedEffect(Unit) {
        viewModel.onOpened()
        val openedAt = SystemClock.uptimeMillis()
        TouchTrace.mark("barra abierta")
        if (startVoice) {
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
            voice.toggle()
            return@LaunchedEffect
        }
        // Sin teclado al abrir, el campo tampoco recibe el foco: con él, Compose sacaría el teclado
        // igualmente. Un toque en el campo da el foco y saca el teclado.
        if (!prefs.searchKeyboardOnOpen) return@LaunchedEffect
        focusRequester.requestFocus()
        // Sin el foco de la ventana el sistema descarta la petición del teclado. Justo al volver al
        // Inicio la barra puede abrirse antes de que la ventana lo recupere: se pide al tenerlo.
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        keyboard?.show()
        // Si el teclado no empieza a salir enseguida, se vuelve a pedir el foco y el teclado, una vez.
        if (withTimeoutOrNull(IME_RETRY_MILLIS) { snapshotFlow { imeVisible }.first { it } } == null) {
            TouchTrace.mark("teclado pedido otra vez")
            focusRequester.requestFocus()
            keyboard?.show()
        }
        // Con un teclado físico no sale ninguno: la espera tiene tope para no quedarse colgada.
        withTimeoutOrNull(IME_WAIT_MILLIS) { snapshotFlow { imeVisible }.first { it } }?.let {
            TouchTrace.mark("teclado visible", took = SystemClock.uptimeMillis() - openedAt)
        }
    }
    // Una sola lectura por apertura, porque Android avisa al usuario en cada una. Espera al foco de la
    // ventana: sin él, Android no deja leer el portapapeles y la lectura se perdería.
    LaunchedEffect(Unit) {
        if (readsClip) {
            snapshotFlow { windowInfo.isWindowFocused }.first { it }
            // Se lee en el hilo principal, que es donde lo pide Android, y se mira fuera: un
            // texto largo pasa por varias expresiones regulares y no debe frenar la apertura.
            clip =
                context.clipboardText()
                    ?.let { withContext(Dispatchers.Default) { detectClip(it) } }
        }
    }
    LaunchedEffect(state.query, source, whatsappWithoutRows, quickOptions, rates) {
        listState.scrollToItem(0)
    }
    LaunchedEffect(clip) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.scrollToItem(0)
        }
    }
    val animationsOn = LocalAnimationsOn.current
    // La orden entendida llega sin tocar nada: la lista vuelve a ella, junto a la barra.
    LaunchedEffect(geminiIntent, animationsOn) {
        if (geminiIntent != null) {
            if (animationsOn) listState.animateScrollToItem(0) else listState.scrollToItem(0)
        }
    }
    // Al cerrar la barra se olvida la respuesta a la vista: la próxima vez se abre limpia.
    DisposableEffect(Unit) { onDispose { viewModel.clearGemini() } }

    // Un fallo se avisa en la barra de Alisio. Con [app], el aviso ofrece su ficha del sistema, que es
    // donde se ve si está desactivada, suspendida o sin permiso.
    fun finish(opened: Boolean, failureLabel: String, app: AppEntry? = null) {
        if (opened) {
            voice.stop()
            onClose()
            return
        }
        val message = resources.getString(R.string.app_launch_failed, failureLabel)
        if (app == null) {
            undo.inform(message)
        } else {
            undo.show(message, resources.getString(R.string.appmenu_quick_info)) { viewModel.openAppInfo(app) }
        }
    }

    fun open(target: Target) = when (target) {
        is Target.App -> finish(viewModel.launch(target), target.app.label, target.app)

        is Target.Shortcut -> finish(viewModel.launch(target), target.shortcut.label)

        is Target.Setting -> {
            val opened = context.openSetting(target.setting)
            if (opened) viewModel.record(target)
            finish(opened, target.label)
        }

        is Target.AlisioSettings -> {
            voice.stop()
            viewModel.record(target)
            onOpenSettings(target.page, target.focus)
        }

        is Target.Zones -> {
            voice.stop()
            viewModel.record(target)
            onOpenZones()
        }

        is Target.Today -> {
            voice.stop()
            viewModel.record(target)
            onOpenToday()
        }

        is Target.Contact -> {
            selectedKey = personKey(target.person.lookupKey)
        }
    }

    /**
     * @param direct `false` cuando no se ha tocado el botón del canal: una llamada pasa por el marcador.
     * @param text el mensaje de una orden entendida por Gemini; se escribe en la app, no se envía.
     */
    fun contact(person: Person, channel: Channel, direct: Boolean = true, text: String? = null) {
        // Apuntar va dentro: con pausa o candado, solo cuenta si al final se abre.
        val opened =
            viewModel.openChannel(channel) {
                context.contact(person, channel, direct, text).also { if (it) viewModel.recordContact(person, channel) }
            }
        finish(opened, person.name)
    }

    fun isFavorite(person: Person) = personKey(person.lookupKey) in prefs.favoritePeople

    // Con las cinco ocupadas no entra otra: se dice al dedo y con un aviso, sin abrir los ajustes.
    fun toggleFavorite(person: Person) {
        val was = isFavorite(person)
        if (!viewModel.toggleFavorite(person)) {
            AlisioHaptics.limit(view)
            undo.inform(resources.getString(R.string.person_favorites_full, MAX_FAVORITES))
            return
        }
        val message = if (was) R.string.undo_person_favorite_removed else R.string.undo_person_favorite_added
        undo.show(resources.getString(message, person.name)) { viewModel.toggleFavorite(person) }
    }

    // Desde Android 13 el sistema ya confirma lo copiado con su propio aviso: uno de Alisio lo doblaría.
    fun copied(message: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) undo.inform(message)
    }

    // Como copiar un resultado ([copied]): se cierra, porque lo copiado es para pegarlo en otra app.
    fun copyNumber(person: Person) {
        val phone = person.phone ?: return
        context.copyToClipboard(phone)
        copied(resources.getString(R.string.person_number_copied))
        closeSearch()
    }

    // Como abrir su ficha: sale a otra app (el selector), así que la barra se cierra si se abre.
    fun sharePerson(person: Person) =
        finish(context.shareContact(person, resources.getString(R.string.person_share)), person.name)

    // Un teléfono escrito: el marcador (Enter), SMS, WhatsApp y añadirlo a la agenda. Ninguno envía nada.
    fun dialWhatsapp(phone: ClipContent.Phone): String? =
        if (whatsappInstalled) internationalDigits(phone.text, context.phoneCountryIso()) else null

    fun askAi(pkg: String, name: String, prompt: String = query) {
        voice.stop()
        selectedAiPackage = pkg
        val opened =
            viewModel.openLocked(pkg, name) {
                val launched = context.askAssistant(pkg, prompt)
                if (launched) viewModel.recordAssistantLaunch(pkg)
                launched
            }
        finish(opened, name)
    }

    fun fallback(prompt: String) {
        if (assistant != null && activeAssistantPkg != null) {
            askAi(activeAssistantPkg, assistant, prompt)
        } else {
            voice.stop()
            finish(context.searchWeb(prefs.webSearchPackage, prompt), webLabel)
        }
    }

    fun copyResult(text: String) {
        context.copyToClipboard(text)
        copied(copiedMessage)
        closeSearch()
    }

    fun copyCalculation(result: Calculation) = copyResult(result.copied)

    // Las dos salidas de música pasan por la pausa de su app (`openMusic`). Si la app no sabe ponerlo
    // directamente, o no lo atiende, al menos se abre su búsqueda.
    fun playMusicSearch(quick: Quick.MusicSearch) {
        val destination = quick.destinations.first()
        val pkg = destination.app.component.packageName
        val opened =
            viewModel.openMusic(destination.app) {
                (destination.playsFromSearch && context.playFromSearch(pkg, quick.query)) ||
                    context.searchMusicIn(destination.target, pkg, quick.query)
            }
        finish(opened, destination.app.label)
    }

    fun searchMusicIn(quick: Quick.MusicSearch, destination: MusicDestination) {
        val pkg = destination.app.component.packageName
        val opened = viewModel.openMusic(destination.app) {
            context.searchMusicIn(destination.target, pkg, quick.query)
        }
        finish(opened, destination.app.label)
    }

    // Nada de esto se guarda en el historial: el título y la etiqueta son texto del usuario.
    // [fromGemini]: lo ha entendido Nano. La alarma abre entonces la pantalla del reloj antes de
    // guardarse (skipUi = false), porque la hora puede venir de palabras sin cifras.
    fun runAgenda(quick: Quick.Agenda, fromGemini: Boolean = false) {
        when (val command = quick.command) {
            is AgendaCommand.Event -> {
                if (context.insertEvent(command, quick.now.zone)) {
                    closeSearch()
                    return
                }
                // Sin editor de eventos, al menos el calendario, y se dice que hay que crearlo a mano.
                // Es el único Toast de la barra: el aviso tiene que verse encima del calendario, y la
                // barra de Alisio se queda detrás, en el Inicio.
                val opened = context.openCalendar()
                if (opened) {
                    Toast.makeText(context, resources.getString(R.string.search_event_failed), Toast.LENGTH_LONG)
                        .show()
                }
                finish(opened, resources.getString(R.string.search_calendar_app))
            }

            is AgendaCommand.Alarm -> {
                val label = command.label.ifEmpty { null }
                val opened = context.setAlarm(command.hour, command.minute, label, skipUi = !fromGemini)
                // Como la alarma sin nombre: el reloj no enseña su pantalla y el aviso confirma que vale.
                // Con su pantalla a la vista, el propio reloj ya lo confirma.
                if (opened && !fromGemini) {
                    val time = context.timeText(command.hour, command.minute)
                    val message =
                        if (label == null) {
                            resources.getString(R.string.search_alarm_set, time)
                        } else {
                            resources.getString(R.string.search_alarm_label_set, time, label)
                        }
                    undo.inform(message)
                }
                finish(opened, resources.getString(R.string.search_clock_app))
            }
        }
    }

    fun runQuick(quick: Quick) {
        when (quick) {
            is Quick.Clock -> {
                val opened = context.setClock(quick.command)
                // El reloj no enseña su pantalla (EXTRA_SKIP_UI): sin este aviso no se sabría si ha valido.
                if (opened) {
                    val done =
                        when (quick.command) {
                            is ClockCommand.Alarm -> R.string.search_alarm_set
                            is ClockCommand.Timer -> R.string.search_timer_set
                        }
                    undo.inform(resources.getString(done, context.clockValue(quick.command)))
                }
                finish(opened, resources.getString(R.string.search_clock_app))
            }

            is Quick.Agenda -> runAgenda(quick)

            // Como el cálculo: Enter copia la cifra, sin miles.
            is Quick.Answer -> copyResult(context.answerText(quick.answer, quick.query).copied)

            is Quick.MusicSearch -> playMusicSearch(quick)

            // La barra se cierra al pedirlo, como desde el Interior: si se cancela el diálogo del
            // sistema, se vuelve al Inicio.
            is Quick.AppAction ->
                when (quick.verb) {
                    AppVerb.UNINSTALL ->
                        if (viewModel.uninstall(quick.app)) {
                            closeSearch()
                        } else {
                            // La ficha también deja desinstalar, o dice por qué no se puede.
                            undo.show(
                                resources.getString(R.string.appmenu_uninstall_failed, quick.app.label),
                                resources.getString(R.string.appmenu_quick_info)
                            ) { viewModel.openAppInfo(quick.app) }
                        }

                    AppVerb.INFO -> finish(viewModel.openAppInfo(quick.app), quick.app.label)
                }

            // El marcador, como un teléfono copiado (`openClip`): nunca llama sin pasar por él.
            is Quick.Dial -> finish(context.openClip(quick.phone, prefs.assistantPackage), quick.phone.text)

            is Quick.Note -> {
                val undoNote = viewModel.addNote(quick.text)
                // La nota se ve al cerrarse la barra, bajo la hora; el aviso deja quitarla si salió mal.
                closeSearch()
                if (undoNote != null) undo.show(resources.getString(R.string.note_saved), undoNote)
            }

            // La barra se cierra en el acto: lo que suene se verá en el reproductor del Inicio.
            is Quick.Music -> {
                // La barra ya se ha cerrado cuando se mira: cuenta que Alisio siga delante.
                viewModel.playMusic(
                    quick.app,
                    stillShown = { lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
                ) {
                    undo.show(
                        resources.getString(R.string.app_launch_failed, quick.app.label),
                        resources.getString(R.string.appmenu_quick_info)
                    ) { viewModel.openAppInfo(quick.app) }
                }
                closeSearch()
            }

            is Quick.Phone -> {
                scope.launch {
                    when (val result = viewModel.runPhone(quick.command)) {
                        // Hecho sin salir: se dice cómo ha quedado, porque la barra se cierra enseguida.
                        is PhoneResult.Done -> {
                            closeSearch()
                            undo.inform(resources.phoneDone(quick.command, result.on))
                        }

                        PhoneResult.Opened -> closeSearch()

                        PhoneResult.Failed ->
                            undo.inform(
                                resources.getString(R.string.phone_failed, resources.phoneTitle(quick.command))
                            )
                    }
                }
            }
        }
    }

    fun runClip(content: ClipContent) {
        val targetPkg = activeAssistantPkg.orEmpty()
        voice.stop()
        if (content is ClipContent.LongText && activeAssistantPkg != null) {
            val label = assistant.orEmpty()
            val opened =
                viewModel.openLocked(activeAssistantPkg, label) {
                    val launched = context.openClip(content, activeAssistantPkg)
                    if (launched) viewModel.recordAssistantLaunch(activeAssistantPkg)
                    launched
                }
            finish(opened, label)
            return
        }
        val opened = context.openClip(content, targetPkg)
        finish(
            opened,
            if (content is ClipContent.LongText) assistant.orEmpty() else content.text
        )
    }

    // Las cifras para wa.me de un teléfono copiado. `null` si no hay WhatsApp o si el prefijo del país
    // no es seguro (internationalDigits): entonces el botón no sale, para no abrir el chat de otro.
    // Sobre el texto copiado y no sobre `number`, que ya no lleva el «(0)» que internationalDigits quita.
    val clipWhatsapp =
        remember(clip) {
            (clip as? ClipContent.Phone)
                ?.takeIf { whatsappInstalled }
                ?.let { internationalDigits(it.text, context.phoneCountryIso()) }
        }

    fun runClipWhatsapp(digits: String) {
        val label = whatsappLabel.orEmpty()
        finish(viewModel.openLocked(WHATSAPP_PACKAGE, label) { context.openWhatsAppChat(digits) }, label)
    }

    // Enter no hace nada solo con la barra vacía y sin nada copiado que pueda ejecutar. Lo usan la
    // vibración de onEnter y la acción de TalkBack del campo, que así no se separan. Un texto largo
    // no cuenta: mandarlo al asistente pide un toque en su fila (ClipContent.enterSafe).
    // Con `query` y no con el resultado, que puede ir una letra por detrás mientras se busca.
    val enterActs = card != null || query.isNotBlank() || clip?.enterSafe == true

    fun onEnter() {
        val current = freshState()
        val calculation = current.calculation
        val quick = current.quick
        val best = current.best
        val copied = clip
        // Enter siempre responde al dedo: «hecho» si hay algo que hacer y «límite» donde no hace nada.
        if (enterActs) AlisioHaptics.done(view) else AlisioHaptics.limit(view)
        when {
            // Enter usa el canal principal, pero nunca marca solo: una llamada se queda en el marcador.
            card != null -> contact(card, cardChannels.first(), direct = false)

            calculation != null -> copyCalculation(calculation)

            quick != null && current.quickFirst -> runQuick(quick)

            // Con la barra vacía lo único destacado es la acción del portapapeles.
            current.query.isBlank() -> if (copied != null && copied.enterSafe) runClip(copied)

            best != null && best.target is Target.Contact -> {
                val person = best.target.person
                val main = channelsOf(person, current).firstOrNull()
                if (main != null) contact(person, main, direct = false) else open(best.target)
            }

            best != null -> open(best.target)

            current.query.isNotBlank() -> fallback(current.query)
        }
    }

    val closeDragPx = with(LocalDensity.current) { CloseDrag.toPx() }
    val currentOnClose by rememberUpdatedState {
        voice.stop()
        onClose()
    }
    val pull = remember(closeDragPx, view, scope) { PullToClose(closeDragPx, view, scope) { currentOnClose() } }
    SideEffect { pulled.value = { pull.progress } }
    val hideKeyboardPx = with(LocalDensity.current) { HideKeyboardDrag.toPx() }
    val hidesKeyboard by rememberUpdatedState(prefs.searchHideKeyboardOnScroll)
    // Deslizar hacia abajo cierra la barra, igual que deslizar hacia arriba la abre. Sobre la lista
    // solo cuenta lo que ella ya no puede desplazar; el gesto termina en cada fling.
    val closeOnPullDown =
        remember(pull, hideKeyboardPx, keyboard) {
            object : NestedScrollConnection {
                // Lo que la lista ha subido hacia los resultados de arriba en este gesto.
                var scrolledUp = 0f

                // Volver hacia arriba deshace primero lo ya arrastrado, antes de desplazar la lista.
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput || available.y >= 0) return Offset.Zero
                    return Offset(0f, pull.pull(available.y))
                }

                // Lo usado se devuelve: si no, el efecto de estirar de la lista también lo recibe.
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    // Solo cuenta lo que la lista se ha desplazado de verdad: con pocos resultados el mismo
                    // gesto es el de cerrar, y esconder el teclado haría saltar la barra bajo el dedo.
                    if (hidesKeyboard && source == NestedScrollSource.UserInput && consumed.y > 0) {
                        scrolledUp += consumed.y
                        if (scrolledUp > hideKeyboardPx && imeVisible) keyboard?.hide()
                    }
                    if (source != NestedScrollSource.UserInput || available.y <= 0) return Offset.Zero
                    return Offset(0f, pull.pull(available.y))
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    scrolledUp = 0f
                    pull.release()
                    return Velocity.Zero
                }
            }
        }

    Column(
        modifier
            .fillMaxSize()
            .nestedScroll(closeOnPullDown)
            // Fuera de la lista. De paso, la barra se queda los toques: no llegan al Inicio de debajo.
            .pointerInput(pull) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, amount -> pull.pull(amount) },
                    onDragEnd = { pull.release() },
                    onDragCancel = { pull.cancel() }
                )
            }
            .windowInsetsPadding(stableSystemBars())
            .imePadding()
    ) {
        val rise = with(LocalDensity.current) { AlisioMotion.enterRise.roundToPx() }
        AnimatedContent(
            targetState = card,
            contentKey = { it?.lookupKey },
            transitionSpec = { AlisioMotion.pageChange(rise) },
            modifier =
                Modifier.weight(1f).fillMaxWidth().graphicsLayer {
                    val shown = stage.search.after(SEARCH_LIST_FROM)
                    alpha = shown
                    // Los resultados suben con la línea, que es de donde salen.
                    translationY = (1f - shown) * ListRise.toPx()
                },
            label = "search-body"
        ) { shownCard ->
            if (shownCard != null) {
                val shownChannels = remember(shownCard, source, whatsappWithoutRows) { channelsOf(shownCard) }
                // Con muchos canales y la letra grande la tarjeta puede no caber sobre el teclado.
                BackFollowLayer(cardBack, SearchCardLayer) {
                    Box(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState(), reverseScrolling = true),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        val learned =
                            state.channel == null &&
                                viewModel.mainChannel(shownCard, shownChannels.toSet(), source)?.learned == true
                        PersonCard(
                            name = shownCard.name,
                            channels = shownChannels,
                            learned = learned,
                            onForget = {
                                val restore = viewModel.forgetChannel(shownCard)
                                undo.show(resources.getString(R.string.undo_channel_forgotten, shownCard.name), restore)
                            },
                            onContact = { contact(shownCard, it) },
                            onBack = { selectedKey = null },
                            onOpenContact = { finish(context.openContact(shownCard), shownCard.name) },
                            photo = rememberContactPhoto(shownCard, photos),
                            phone = shownCard.phone,
                            whatsappIcon = whatsappIcon,
                            favorite = isFavorite(shownCard),
                            onToggleFavorite = { toggleFavorite(shownCard) },
                            onCopyNumber = if (shownCard.phone != null) ({ copyNumber(shownCard) }) else null,
                            onShare = { sharePerson(shownCard) }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    reverseLayout = true,
                    // Arriba, aire bajo la barra de estado: la última fila no se corta en seco contra ella.
                    contentPadding =
                        PaddingValues(
                            start = AlisioTokens.Outset,
                            end = AlisioTokens.Outset,
                            top = 16.dp,
                            bottom = 8.dp
                        )
                ) {
                    // Con reverseLayout el primer elemento es el más cercano a la barra.
                    if (state.query.isBlank()) {
                        clipboardItems(
                            clip = clip,
                            assistant = assistant,
                            assistantIcon = assistantIcon,
                            whatsappDigits = clipWhatsapp,
                            whatsappIcon = whatsappIcon,
                            onOpen = ::runClip,
                            onWhatsapp = ::runClipWhatsapp
                        )
                        recents(
                            state,
                            prefs.searchRecents,
                            photos,
                            onOpen = ::open,
                            onAppMenu = onRecentAppMenu,
                            onPersonMenu = { recentMenu = it },
                            appOptions = prefs.searchAppOptions,
                            lockedApps = lockedApps
                        ) { person ->
                            PersonActions(person, ::channelsOf, whatsappIcon, ::contact)
                        }
                        if (!contactsGranted) {
                            item(key = "allow-contacts") {
                                ItemRow(
                                    title = AnnotatedString(stringResource(R.string.people_allow)),
                                    leadingIcon = R.drawable.ic_contacts,
                                    subtitle = stringResource(R.string.people_allow_hint),
                                    subtitleLines = 2,
                                    onClick = onAskContacts,
                                    modifier =
                                        Modifier.animateItem(
                                            fadeInSpec = AlisioMotion.fast(),
                                            placementSpec = AlisioMotion.standard(),
                                            fadeOutSpec = AlisioMotion.exit()
                                        )
                                )
                            }
                        }
                    } else {
                        results(
                            state,
                            photos,
                            assistant,
                            assistantIcon,
                            onOpen = ::open,
                            onAppMenu = onAppMenu,
                            onCopy = ::copyCalculation,
                            onQuick = ::runQuick,
                            onMusicIn = ::searchMusicIn,
                            onFallback = ::fallback,
                            hiddenLock = prefs.hiddenLock,
                            lockedApps = lockedApps,
                            gemini =
                                if (geminiOn && prefs.geminiCommands) {
                                    val question = state.query.trim()
                                    val commandOffered =
                                        state.quick == null && state.calculation == null &&
                                            looksLikeCommand(question, LocalDate.now())
                                    GeminiSlot(
                                        icon = geminiIcon,
                                        intent = geminiIntent?.takeIf { it.query == question },
                                        intentOffered = commandOffered,
                                        onUnderstand = { viewModel.understand(question) },
                                        intentHandlers =
                                            IntentHandlers(
                                                contactsGranted = contactsGranted,
                                                photos = photos,
                                                callChannel = ::callChannel,
                                                messageChannel = ::messageChannel,
                                                onAgenda = { runAgenda(it, fromGemini = true) },
                                                // Lo que sale de Nano nunca marca solo: la llamada abre el
                                                // marcador (direct = false) y el mensaje queda sin enviar.
                                                onContact = { person, channel, text ->
                                                    contact(person, channel, direct = false, text = text)
                                                },
                                                onOpenApp = { open(Target.App(it)) },
                                                onAskContacts = onAskContacts
                                            )
                                    )
                                } else {
                                    null
                                },
                            appOptions = prefs.searchAppOptions,
                            appShortcuts = prefs.searchAppShortcuts,
                            shortcutsOf = { app -> indexShortcuts.ownedBy(app) },
                            dial =
                                DialHandlers(
                                    whatsappDigits = ::dialWhatsapp,
                                    whatsappIcon = whatsappIcon,
                                    onSms = { finish(context.messageNumber(it.number), it.text) },
                                    onWhatsapp = ::runClipWhatsapp,
                                    onAddContact = { finish(context.addContact(it.number), it.text) }
                                )
                        ) { person -> PersonActions(person, ::channelsOf, whatsappIcon, ::contact) }
                    }
                }
            }
        }
        RetainedSheet(value = recentMenu) { person, visible, onHidden ->
            // La hoja se cierra antes de cada acción: abierta taparía la barra de deshacer.
            RecentPersonSheet(
                person = person,
                favorite = isFavorite(person),
                onToggleFavorite = {
                    recentMenu = null
                    toggleFavorite(person)
                },
                onCopyNumber =
                    if (person.phone != null) {
                        {
                            recentMenu = null
                            copyNumber(person)
                        }
                    } else {
                        null
                    },
                onShare = {
                    recentMenu = null
                    sharePerson(person)
                },
                onOpenContact = {
                    recentMenu = null
                    finish(context.openContact(person), person.name)
                },
                onRemove = {
                    recentMenu = null
                    undo.show(
                        resources.getString(R.string.undo_recent_removed, person.name),
                        viewModel.removeRecent(person)
                    )
                },
                onDismiss = { recentMenu = null },
                visible = visible,
                onHidden = onHidden
            )
        }
        // Las salidas ([SearchOutputChips]). Ninguna repite la fila de respaldo, que ya manda allí lo
        // escrito con Enter (visibleOutputs).
        val outputs =
            visibleOutputs(
                mode = prefs.searchOutputs,
                queryBlank = state.query.isBlank(),
                fallbackTarget = if (assistant != null) FallbackTarget.ASSISTANT else FallbackTarget.WEB,
                fallbackShown = card == null && state.fallback
            )
        var heldOutputs by remember { mutableStateOf(outputs) }
        val showOutputs = card == null && outputs.any
        if (showOutputs) heldOutputs = outputs
        AnimatedVisibility(
            visible = showOutputs,
            enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
            exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
        ) {
            // Sin nada escrito el nombre corto basta: no hay texto que decir a dónde va. Con `query`, lo
            // que se ve en el campo, y no `state.query`, que llega una tecla tarde.
            val typed = query.trim().takeIf { it.isNotEmpty() }
            SearchOutputChips(
                outputs = if (showOutputs) outputs else heldOutputs,
                typed = typed,
                assistant = assistant,
                assistantIcon = assistantIcon,
                webIcon = webIcon,
                mapsIcon = mapsIcon,
                playIcon = playIcon,
                webLabel = webLabel,
                mapsLabel = mapsLabel,
                onAssistant = { name -> activeAssistantPkg?.let { askAi(it, name) } },
                onWeb = {
                    voice.stop()
                    finish(context.searchWeb(prefs.webSearchPackage, query), webLabel)
                },
                onMaps = {
                    voice.stop()
                    finish(context.searchMaps(query, mapsPackage), mapsLabel)
                },
                onPlay = {
                    voice.stop()
                    finish(context.searchPlayStore(query), resources.getString(R.string.search_chip_play))
                },
                secondaryAssistants = secondaryAiChips,
                onSecondaryAssistant = { pkg, name ->
                    if (query.isBlank()) {
                        selectedAiPackage = pkg
                    } else {
                        askAi(pkg, name)
                    }
                }
            )
        }
        PillTextField(
            onLine = true,
            // `query` y no `state.query`: el resultado llega después de la tecla y, si el campo leyera
            // ese valor atrasado, rehará el texto a lo de antes, perdería letras y movería el cursor.
            value = query,
            onValueChange = {
                query = it
                selectedKey = null
            },
            placeholder = if (voice.listening) stringResource(R.string.voice_listening) else searchHint(assistant),
            onEnter = ::onEnter,
            // Lo mismo que Enter para TalkBack, solo cuando Enter hace algo. El texto es neutro: según
            // la fila, Enter abre, copia, añade una nota o manda lo escrito fuera.
            enterLabel = stringResource(R.string.search_do_enter).takeIf { enterActs },
            modifier =
                Modifier
                    .padding(bottom = FooterBottom)
                    .underlinedAt { stage.fieldLine = it }
                    // El campo va siempre sobre la línea, también mientras sube desde el pie del Inicio.
                    .graphicsLayer {
                        val from = stage.homeLine()
                        translationY = (from - stage.fieldLine) * (1f - stage.search.shown)
                        alpha = (stage.search.after(SEARCH_FROM) * FIELD_FADE).coerceAtMost(1f)
                    }
                    .padding(horizontal = AlisioTokens.Outset)
                    .focusRequester(focusRequester),
            trailingAction = {
                RoundIconButton(
                    icon = if (voice.listening) R.drawable.ic_stop else R.drawable.ic_mic,
                    description = stringResource(if (voice.listening) R.string.voice_stop else R.string.voice_dictate),
                    tint = if (voice.listening) AlisioTokens.Accent else AlisioTokens.TextSecondary,
                    onClick = voice::toggle
                )
            },
            // Zonas y los ajustes de Alisio, siempre a la vista con el campo vacío y junto al pulgar.
            // Al escribir ceden el sitio al botón de borrar: entonces salen como resultados.
            emptyActions = {
                RoundIconButton(
                    R.drawable.ic_zones,
                    stringResource(R.string.zones_title),
                    AlisioTokens.TextSecondary,
                    onClick = {
                        voice.stop()
                        onOpenZones()
                    }
                )
                RoundIconButton(
                    R.drawable.ic_settings,
                    stringResource(R.string.settings_title),
                    AlisioTokens.TextSecondary,
                    onClick = {
                        voice.stop()
                        onOpenSettings(SettingsDestination.COVER, null)
                    }
                )
            }
        )
    }
}

// Lo que suben los resultados al salir.
private val ListRise = 20.dp

// El campo ya está entero al principio del camino: releva al texto del Inicio, que dice lo mismo.
private const val FIELD_FADE = 4f

private const val PLAY_STORE_PACKAGE = "com.android.vending"
private const val MAPS_PACKAGE = "com.google.android.apps.maps"

/** El icono de una app instalada, tal como sale en los resultados; `null` si no está. */
private fun SearchSource.appIcon(packageName: String): Bitmap? = index.firstNotNullOfOrNull { item ->
    (item.payload as? Target.App)?.app?.takeIf { it.component.packageName == packageName }?.icon
}

/** Texto de ayuda de la barra: nombra al asistente elegido si está instalado. */
@Composable
internal fun searchHint(assistant: String?): String = if (assistant != null) {
    stringResource(R.string.search_hint, assistant)
} else {
    stringResource(R.string.search_hint_plain)
}
