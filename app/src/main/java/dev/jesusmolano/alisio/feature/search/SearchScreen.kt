package dev.jesusmolano.alisio.feature.search

import android.content.ClipData
import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.TouchTrace
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.IMAGE_TASKS
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.REWRITE_TASKS
import dev.jesusmolano.alisio.core.ai.cleanTranscript
import dev.jesusmolano.alisio.core.ai.looksLikeCommand
import dev.jesusmolano.alisio.core.ai.offersGemini
import dev.jesusmolano.alisio.core.ai.translateTarget
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.calc.Calculation
import dev.jesusmolano.alisio.core.clip.Carrier
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.clip.copiedRecently
import dev.jesusmolano.alisio.core.clip.detectClip
import dev.jesusmolano.alisio.core.clip.findAllInText
import dev.jesusmolano.alisio.core.clip.internationalDigits
import dev.jesusmolano.alisio.core.extras.ClockCommand
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.MAX_FAVORITES
import dev.jesusmolano.alisio.core.people.initials
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.search.AppVerb
import dev.jesusmolano.alisio.core.search.FallbackTarget
import dev.jesusmolano.alisio.core.search.SearchRecents
import dev.jesusmolano.alisio.core.search.highlightRuns
import dev.jesusmolano.alisio.core.search.namesApp
import dev.jesusmolano.alisio.core.search.offersFindApps
import dev.jesusmolano.alisio.core.search.visibleOutputs
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.ai.GeminiRequest
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.ownedBy
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.system.PhoneResult
import dev.jesusmolano.alisio.feature.home.FavoritesRow
import dev.jesusmolano.alisio.feature.home.favoritePeople
import dev.jesusmolano.alisio.feature.people.ChannelButton
import dev.jesusmolano.alisio.feature.people.PersonCard
import dev.jesusmolano.alisio.feature.people.RecentPersonSheet
import dev.jesusmolano.alisio.feature.people.WHATSAPP_PACKAGE
import dev.jesusmolano.alisio.feature.people.contact
import dev.jesusmolano.alisio.feature.people.openContact
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.people.shareContact
import dev.jesusmolano.alisio.feature.settings.icon
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.followProgress
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.stableSystemBars
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private val CloseDrag = 64.dp

// Lo que hay que desplazar los resultados para que el teclado se esconda: un roce no lo quita.
private val HideKeyboardDrag = 32.dp

// Una búsqueda que tarda un fotograma o más se apunta en logcat (TouchTrace).
private const val SLOW_SEARCH_MILLIS = 16L

private const val ROW_CHANNELS = 3

// Los accesos propios que caben bajo la mejor app sin apartar la fila de Enter de la barra.
private const val BEST_APP_SHORTCUTS = 3

// Lo que tarda en empezar a salir el teclado cuando la petición ha llegado (docs/IDEAS.md §3.1).
private const val IME_RETRY_MILLIS = 150L
private const val IME_WAIT_MILLIS = 2_000L

/**
 * Barra de §5.3: resultados apilados desde abajo, junto al teclado, con el mejor pegado a la barra.
 * Enter abre ese resultado; si no hay ninguno, pregunta a Claude (o busca en la web si no está).
 *
 * @param onClose se llama tras abrir algo; quien la muestra decide cómo cerrarla.
 * @param onOpenSettings abre los ajustes de Alisio, que también salen como resultado, en una página y,
 *   si el resultado es una opción o un grupo, con él a la vista y resaltado.
 * @param onAskContacts pide los permisos de contactos y de llamada.
 * @param onOpenZones abre Zonas, que sale como resultado y, con el campo vacío, como botón.
 * @param onAppMenu abre el Interior de una app, al mantenerla pulsada.
 * @param onRecentAppMenu lo mismo desde Recientes: el Interior ofrece además quitarla de ahí.
 * @param fromClip la abre la placa de lo copiado de Ahora: lee lo copiado aunque «Portapapeles» esté
 *   apagado y da fila a una frase aunque ya no sea reciente, porque el dueño acaba de pedirlo.
 * @param clipTask el chip de esa placa que se tocó: la barra lanza su tarea en cuanto puede.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onClose: () -> Unit,
    onOpenSettings: (page: SettingsDestination, focus: String?) -> Unit,
    onOpenZones: () -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onAskContacts: () -> Unit,
    prefs: Prefs,
    modifier: Modifier = Modifier,
    fromClip: Boolean = false,
    clipTask: GeminiTask? = null,
    onRecentAppMenu: (AppEntry) -> Unit = onAppMenu
) {
    val source by viewModel.source.collectAsStateWithLifecycle()
    // El texto vive aquí, no en un flujo: si volviera con retraso, el campo perdería letras y el cursor.
    var query by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    // Lo que había en el portapapeles al abrir la barra, si tiene acción. Vive solo mientras la barra
    // está abierta: no se guarda ni sobrevive a cerrarla (§5.8).
    var clip by remember { mutableStateOf<ClipContent?>(null) }
    // Una imagen copiada, conocida solo por su descripción (G4o). La imagen leída al tocar un chip se
    // guarda aquí para devolverla al portapapeles si se deshace «Copiar»; muere al cerrar la barra.
    var clipImage by remember { mutableStateOf<ClipImage?>(null) }
    var imageClip by remember { mutableStateOf<ClipData?>(null) }
    // La acción del portapapeles llega unos fotogramas después de abrir (hace falta el foco de la
    // ventana) y entra junto al campo: si la lista ya se viera, los recientes subirían una fila de
    // golpe. La lista aparece cuando ya se sabe si la hay; la barra entra con su fundido y no se nota.
    val readsClip = prefs.clipboardActions || fromClip
    var clipChecked by remember { mutableStateOf(!readsClip) }
    val listAlpha by animateFloatAsState(
        targetValue = if (clipChecked) 1f else 0f,
        animationSpec = AlisioMotion.fast(),
        label = "search-list"
    )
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
    // Nombre del asistente de IA elegido; `null` si no está instalado, y entonces se busca en la web.
    val assistant = remember(prefs.assistantPackage) { context.appLabel(prefs.assistantPackage) }
    val webLabel = stringResource(R.string.search_chip_web)
    val copiedMessage = stringResource(R.string.search_copied)
    val whatsappLabel = remember { context.appLabel(WHATSAPP_PACKAGE) }
    val whatsappInstalled = whatsappLabel != null
    val whatsappWithoutRows = remember(source) { whatsappInstalled && viewModel.noWhatsappRows() }
    val whatsappIcon = remember(source) { source.appIcon(WHATSAPP_PACKAGE) }
    // Las salidas llevan el icono de la app a la que mandan, para reconocerlas sin leer.
    val assistantIcon = remember(source, prefs.assistantPackage) { source.appIcon(prefs.assistantPackage) }
    val playIcon = remember(source) { source.appIcon(PLAY_STORE_PACKAGE) }
    // Gemini Nano en la barra: con su interruptor y el modelo ya en el teléfono. Pregunta solo al tocar.
    val geminiStatus by viewModel.geminiStatus.collectAsStateWithLifecycle()
    val geminiReply by viewModel.geminiReply.collectAsStateWithLifecycle()
    val geminiIntent by viewModel.geminiIntent.collectAsStateWithLifecycle()
    val geminiApps by viewModel.geminiApps.collectAsStateWithLifecycle()
    val geminiOn = prefs.geminiAnswers && geminiStatus.availability == NanoAvailability.AVAILABLE
    // Los chips de Nano bajo lo copiado (G4g): con su opción, que cuelga del general, y el modelo listo.
    val clipToolsOn = geminiOn && prefs.clipTools()
    // La imagen copiada (G4o): con su opción y el modelo listo, salvo que AICore ya haya dicho que
    // este Nano no acepta imágenes.
    val geminiImageInput by viewModel.geminiImageInput.collectAsStateWithLifecycle()
    val clipImagesOn = geminiOn && prefs.clipImages() && geminiImageInput != false
    // Lo que tiene acción en el texto sacado de la imagen: se mira una vez por respuesta, no al componer.
    val imageFound =
        remember(geminiReply) {
            (geminiReply as? GeminiReply.Done)
                ?.takeIf { it.request.task == GeminiTask.IMAGE_TEXT }
                ?.let { cleanTranscript(it.answer.text) }
                ?.let { findAllInText(it) }
                .orEmpty()
        }
    // Una mirada a AICore por apertura, sin bajar nada: el modelo puede haber llegado o irse.
    LaunchedEffect(prefs.geminiAnswers) { if (prefs.geminiAnswers) viewModel.refreshGemini() }
    val geminiApp = remember { context.appLabel(GEMINI_PACKAGE) }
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
    val rates by viewModel.rates.collectAsStateWithLifecycle()
    // La fila de la agenda dice «hoy», «mañana» o «ya ha pasado» según la hora en que se leyó: con la
    // barra abierta se vuelve a leer cada minuto para que no se quede atrás.
    val minute = rememberNow()
    val hasChannel: (Person, Channel) -> Boolean = { person, channel ->
        channel in person.channels(whatsappWithoutRows)
    }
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

    // Las favoritas salen de la misma agenda que la búsqueda: sin permiso no hay ninguna.
    val favorites =
        remember(prefs.favoritePeople, source) {
            favoritePeople(
                prefs.favoritePeople,
                source.index.mapNotNull { (it.payload as? Target.Contact)?.person }
            )
        }

    val cardChannels = selected?.let(::channelsOf).orEmpty()
    val card = selected?.takeIf { cardChannels.isNotEmpty() }

    BackHandler(enabled = selected != null) { selectedKey = null }

    // La persona de Recientes cuyo menú está abierto (al mantenerla pulsada).
    var recentMenu by remember { mutableStateOf<Person?>(null) }

    val keyboard = LocalSoftwareKeyboardController.current
    val imeVisible by rememberUpdatedState(WindowInsets.isImeVisible)
    LaunchedEffect(Unit) {
        viewModel.onOpened()
        val openedAt = SystemClock.uptimeMillis()
        TouchTrace.mark("barra abierta")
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
            try {
                snapshotFlow { windowInfo.isWindowFocused }.first { it }
                // Se lee en el hilo principal, que es donde lo pide Android, y se mira fuera: un
                // texto largo pasa por varias expresiones regulares y no debe frenar la apertura.
                val text = context.clipboardText()
                // La frase corta se pide con la opción y no con el modelo: el estado de AICore puede no
                // haber llegado aún. Si al final no está, la lista no la enseña (clipShown).
                // Y solo si es reciente: una frase de hace horas llenaría la barra vacía sin venir a cuento.
                // Desde la placa de Ahora la frase ya pasó ese filtro al volver al Inicio y vive allí 30 min.
                val sentences =
                    prefs.clipTools() &&
                        (fromClip || copiedRecently(context.clipboardCopiedAt(), System.currentTimeMillis()))
                clip =
                    text
                        ?.let { withContext(Dispatchers.Default) { detectClip(it, sentences) } }
                        // Un texto largo sirve para preguntar al asistente o para los chips de Nano
                        // (Resumir, que también pide la placa de Ahora): sin ninguno, no hay fila.
                        ?.takeUnless { it is ClipContent.LongText && assistant == null && !prefs.clipTools() }
                // Sin texto, una imagen: solo se mira la descripción, que no dispara el aviso de Android.
                // Como la frase corta, se pide con la opción y no con el modelo (clipImagesOn).
                if (text == null && prefs.clipImages()) clipImage = context.clipboardImage()
            } finally {
                clipChecked = true
            }
        }
    }
    // Al cambiar los resultados la lista vuelve al que está pegado a la barra, que es el que abre Enter;
    // si no, conservaría la posición del elemento que estaba primero antes. Lo mismo cuando llega la
    // acción del portapapeles, que se coloca ahí. Con las claves de `state` menos `minute`: el cambio de
    // minuto solo pone al día la fila de la agenda y no debe subir la lista que se está mirando. Con
    // `state.query` y no `query`: los resultados de lo escrito llegan un poco después de la tecla.
    LaunchedEffect(state.query, source, whatsappWithoutRows, quickOptions, rates, clip, clipImage) {
        listState.scrollToItem(0)
    }
    // La respuesta llega o cambia sin tocar nada: la lista vuelve a ella, junto a la barra.
    LaunchedEffect(geminiReply) { if (geminiReply != null) listState.animateScrollToItem(0) }
    LaunchedEffect(geminiIntent) { if (geminiIntent != null) listState.animateScrollToItem(0) }
    LaunchedEffect(geminiApps) { if (geminiApps != null) listState.animateScrollToItem(0) }
    // Al cerrar la barra se olvida la respuesta a la vista: la próxima vez se abre limpia.
    DisposableEffect(Unit) { onDispose { viewModel.clearGemini() } }

    // Un fallo se avisa en la barra de Alisio. Con [app], el aviso ofrece su ficha del sistema, que es
    // donde se ve si está desactivada, suspendida o sin permiso.
    fun finish(opened: Boolean, failureLabel: String, app: AppEntry? = null) {
        if (opened) {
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
            viewModel.record(target)
            onOpenSettings(target.page, target.focus)
        }

        is Target.Zones -> {
            viewModel.record(target)
            onOpenZones()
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
        onClose()
    }

    // Como abrir su ficha: sale a otra app (el selector), así que la barra se cierra si se abre.
    fun sharePerson(person: Person) =
        finish(context.shareContact(person, resources.getString(R.string.person_share)), person.name)

    // Un teléfono escrito: el marcador (Enter), SMS, WhatsApp y añadirlo a la agenda. Ninguno envía nada.
    fun dialWhatsapp(phone: ClipContent.Phone): String? =
        if (whatsappInstalled) internationalDigits(phone.text, context.phoneCountryIso()) else null

    fun fallback(query: String) {
        if (assistant != null) {
            finish(context.askAssistant(prefs.assistantPackage, query), assistant)
        } else {
            finish(context.searchWeb(prefs.webSearchPackage, query), webLabel)
        }
    }

    fun askGemini(task: GeminiTask, input: String) {
        viewModel.askGemini(GeminiRequest(task, input), numberLocale, prefs.geminiWeb)
    }

    // La petición de un chip de lo copiado: Traducir lleva su idioma, que va en la clave de la caché.
    fun clipRequest(task: GeminiTask, input: String) = GeminiRequest(
        task,
        input,
        if (task == GeminiTask.TRANSLATE) translateTarget(numberLocale.language, prefs.geminiTranslateTo) else ""
    )

    fun askClip(task: GeminiTask, input: String, fresh: Boolean = false) {
        viewModel.askGemini(clipRequest(task, input), numberLocale, web = false, fresh = fresh)
    }

    // Un chip de lo copiado: Resumir es una respuesta (con su tarjeta); los demás arreglan el texto.
    fun askClipTask(task: GeminiTask, input: String) {
        if (task == GeminiTask.SUMMARY) askGemini(task, input) else askClip(task, input)
    }

    fun continueInGemini(input: String) = finish(context.askAssistant(GEMINI_PACKAGE, input), geminiApp.orEmpty())

    fun copyResult(text: String) {
        context.copyToClipboard(text)
        copied(copiedMessage)
        onClose()
    }

    // Copia lo arreglado (o lo leído de una imagen) en lugar de lo copiado y cierra antes, para que la
    // barra de deshacer no tape el campo; deshacer llama a [restore], que vuelve a poner lo de antes y
    // solo vive en esta lambda. Sin Toast: la barra ya lo dice y Android 13+ enseña su propio aviso.
    fun copyReplacing(replacement: String, restore: () -> Unit) {
        context.copyToClipboard(replacement)
        onClose()
        undo.show(resources.getString(R.string.undo_clip_replaced), restore)
    }

    // «Describir» o «Sacar el texto» de la imagen copiada. La imagen se lee solo si hace falta preguntar
    // (no si la respuesta sale de memoria): la lectura, en el hilo principal, que es donde la pide
    // Android; la decodificación, fuera (decodeClipImage).
    fun askImage(task: GeminiTask, image: ClipImage) {
        viewModel.askGeminiImage(GeminiRequest(task, image.key), numberLocale) {
            val data = withContext(Dispatchers.Main) { context.readClipboardImage(image) }
            imageClip = data
            data?.getItemAt(0)?.uri?.let { context.decodeClipImage(it) }
        }
    }

    // Un chip de lo copiado en Ahora abre la barra con su tarea ([clipTask]). Se lanza una sola vez,
    // cuando ya se ha leído lo copiado (clipChecked) y el modelo está listo: el estado de AICore llega
    // después de abrir. Si lo copiado ya no sirve para esa tarea, la barra se queda con su fila y no pide nada.
    var clipTaskLaunched by remember { mutableStateOf(clipTask == null) }
    LaunchedEffect(clipChecked, clipToolsOn, clipImagesOn) {
        val task = clipTask
        if (clipTaskLaunched || !clipChecked || task == null) return@LaunchedEffect
        if (task in IMAGE_TASKS) {
            val image = clipImage?.takeIf { clip == null && clipImagesOn } ?: return@LaunchedEffect
            askImage(task, image)
        } else {
            val content =
                clip?.takeIf { clipToolsOn && (it is ClipContent.LongText || it is ClipContent.Sentence) }
                    ?: return@LaunchedEffect
            askClipTask(task, content.text)
        }
        clipTaskLaunched = true
    }

    // Copia algo leído en la imagen en su lugar, con deshacer que devuelve la imagen. Si la imagen ya
    // no se puede leer para guardarla, se copia sin deshacer, como un resultado.
    fun copyFromImage(image: ClipImage, text: String) {
        val original = imageClip ?: context.readClipboardImage(image)
        if (original == null) {
            copyResult(text)
            return
        }
        copyReplacing(text) {
            if (!context.restoreClip(original)) {
                undo.inform(resources.getString(R.string.search_clip_image_not_restored))
            }
        }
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
                    onClose()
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
                            onClose()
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
                onClose()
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
                onClose()
            }

            is Quick.Phone -> {
                scope.launch {
                    when (val result = viewModel.runPhone(quick.command)) {
                        // Hecho sin salir: se dice cómo ha quedado, porque la barra se cierra enseguida.
                        is PhoneResult.Done -> {
                            onClose()
                            undo.inform(resources.phoneDone(quick.command, result.on))
                        }

                        PhoneResult.Opened -> onClose()

                        PhoneResult.Failed ->
                            undo.inform(
                                resources.getString(R.string.phone_failed, resources.phoneTitle(quick.command))
                            )
                    }
                }
            }
        }
    }

    // Preguntar al asistente avisa con su nombre si falla; lo demás, con lo copiado.
    fun runClip(content: ClipContent) = finish(
        context.openClip(content, prefs.assistantPackage),
        if (content is ClipContent.LongText) assistant.orEmpty() else content.text
    )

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
        finish(viewModel.openPaused(WHATSAPP_PACKAGE, label, whatsappIcon) { context.openWhatsAppChat(digits) }, label)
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
    val currentOnClose by rememberUpdatedState(onClose)
    val pull = remember(closeDragPx, view, scope) { PullToClose(closeDragPx, view, scope) { currentOnClose() } }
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
            // Antes del fondo: la barra entera baja con el dedo, como con el gesto atrás.
            .followProgress { pull.progress }
            // Con el velo se ve el fondo de pantalla: el Inicio se desvanece con la barra abierta
            // (HomeScreen, contentAlpha), así que detrás no asoman ni el reloj ni el dock.
            .background(if (prefs.searchVeil) AlisioTokens.SearchVeil else AlisioTokens.Background)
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
        if (card != null) {
            // Con muchos canales y la letra grande la tarjeta puede no caber sobre el teclado.
            Box(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(), reverseScrolling = true),
                contentAlignment = Alignment.BottomCenter
            ) {
                val learned =
                    state.channel == null && viewModel.mainChannel(card, cardChannels.toSet(), source)?.learned == true
                PersonCard(
                    name = card.name,
                    channels = cardChannels,
                    learned = learned,
                    onForget = {
                        val restore = viewModel.forgetChannel(card)
                        undo.show(resources.getString(R.string.undo_channel_forgotten, card.name), restore)
                    },
                    onContact = { contact(card, it) },
                    onBack = { selectedKey = null },
                    onOpenContact = { finish(context.openContact(card), card.name) },
                    photo = rememberContactPhoto(card, photos),
                    favorite = isFavorite(card),
                    onToggleFavorite = { toggleFavorite(card) },
                    onCopyNumber = if (card.phone != null) ({ copyNumber(card) }) else null,
                    onShare = { sharePerson(card) }
                )
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .graphicsLayer { alpha = listAlpha }
                        // Invisible, tampoco se toca ni la lee TalkBack: abriría algo que no se ve.
                        .then(if (clipChecked) Modifier else Modifier.blockInput()),
                state = listState,
                reverseLayout = true,
                // Arriba, aire bajo la barra de estado: la última fila no se corta en seco contra ella.
                contentPadding =
                    PaddingValues(start = AlisioTokens.Outset, end = AlisioTokens.Outset, top = 16.dp, bottom = 8.dp)
            ) {
                // Con reverseLayout el primer elemento es el más cercano a la barra.
                if (state.query.isBlank()) {
                    // Una frase corta, o un texto largo sin asistente, solo sirve para los chips de
                    // Nano: sin ellos, no hay fila.
                    clip?.takeUnless { it.nanoOnly(assistant) && !clipToolsOn }?.let { content ->
                        val tools = clipToolsOn && (content is ClipContent.LongText || content is ClipContent.Sentence)
                        item(key = "clipboard") {
                            Column {
                                ClipRow(
                                    content = content,
                                    assistant = assistant,
                                    assistantIcon = assistantIcon,
                                    whatsappDigits = clipWhatsapp,
                                    whatsappIcon = whatsappIcon,
                                    // La fila de una frase no hace nada sola: todas sus acciones son chips a
                                    // la vista, también «Corregir», para no corregir sin decirlo.
                                    onClick =
                                        if (content.nanoOnly(assistant)) null else ({ runClip(content) }),
                                    onWhatsapp = ::runClipWhatsapp,
                                    // Con los chips, Resumir es el primero de ellos y el botón redondo sobra.
                                    onSummarize =
                                        if (geminiOn && !tools && content is ClipContent.LongText) {
                                            { askGemini(GeminiTask.SUMMARY, content.text) }
                                        } else {
                                            null
                                        }
                                )
                                if (tools) {
                                    ClipTools(
                                        text = content.text,
                                        summarize = content is ClipContent.LongText,
                                        onTask = { task -> askClipTask(task, content.text) },
                                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                                    )
                                }
                            }
                        }
                        // El resumen o lo arreglado, encima de lo copiado: solo si es de este texto (y,
                        // al traducir, del idioma elegido ahora).
                        val summary = GeminiRequest(GeminiTask.SUMMARY, content.text)
                        geminiReply?.takeIf { it.request == summary }?.let { reply ->
                            item(key = "clip-summary") {
                                GeminiAnswerCard(
                                    reply = reply,
                                    title = stringResource(R.string.search_gemini_summary_of),
                                    continueLabel = geminiApp,
                                    onRetry = { askGemini(GeminiTask.SUMMARY, content.text) },
                                    onCopy = { copyResult(it.text) },
                                    onContinue = { continueInGemini(content.text) }
                                )
                            }
                        }
                        geminiReply
                            ?.takeIf {
                                tools && it.request.task in REWRITE_TASKS &&
                                    it.request == clipRequest(it.request.task, content.text)
                            }
                            ?.let { reply ->
                                val task = reply.request.task
                                item(key = "clip-rewrite") {
                                    GeminiRewriteCard(
                                        reply = reply,
                                        title = rewriteTitle(task, numberLocale.language, reply.request.target),
                                        onRetry = { askClip(task, content.text) },
                                        onRetryFresh = { askClip(task, content.text, fresh = true) },
                                        onCopy = { fixed ->
                                            copyReplacing(fixed) { context.copyToClipboard(content.text) }
                                        }
                                    )
                                }
                            }
                    }
                    // La imagen copiada (G4o): su fila con los chips y, encima, lo que Nano ha visto y lo
                    // que tiene acción en su texto. Solo si la respuesta es de esta imagen (su clave).
                    clipImage?.takeIf { clip == null && clipImagesOn }?.let { image ->
                        item(key = "clip-image") { ClipImageRow(onTask = { askImage(it, image) }) }
                        geminiReply?.takeIf { it.request.task in IMAGE_TASKS && it.request.input == image.key }
                            ?.let { reply ->
                                if (imageFound.isNotEmpty()) {
                                    item(key = "clip-image-found") {
                                        FoundInImage(
                                            found = imageFound,
                                            onOpen = ::runClip,
                                            onCopy = { copyFromImage(image, it.text) }
                                        )
                                    }
                                }
                                item(key = "clip-image-reply") {
                                    GeminiImageCard(
                                        reply = reply,
                                        onRetry = { askImage(reply.request.task, image) },
                                        onCopy = { copyFromImage(image, it) }
                                    )
                                }
                            }
                    }
                    recents(
                        state,
                        prefs.searchRecents,
                        photos,
                        onOpen = ::open,
                        onAppMenu = onRecentAppMenu,
                        onPersonMenu = { recentMenu = it },
                        appOptions = prefs.searchAppOptions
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
                                onClick = onAskContacts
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
                        gemini =
                            if (geminiOn) {
                                val question = state.query.trim()
                                // Solo cuando ni la cadena Quick ni el cálculo lo han leído: lo que la
                                // agenda ya entiende no se manda a Nano.
                                val commandOffered =
                                    prefs.geminiCommands && state.quick == null && state.calculation == null &&
                                        looksLikeCommand(question, LocalDate.now())
                                GeminiSlot(
                                    reply = geminiReply?.takeIf {
                                        it.request ==
                                            GeminiRequest(GeminiTask.ANSWER, question)
                                    },
                                    offered = offersGemini(question, state.fallback),
                                    web = prefs.geminiWeb,
                                    question = question,
                                    icon = geminiIcon,
                                    continueLabel = geminiApp,
                                    onAsk = { askGemini(GeminiTask.ANSWER, question) },
                                    onCopy = { copyResult(it.text) },
                                    onContinue = { continueInGemini(question) },
                                    intent = geminiIntent?.takeIf { prefs.geminiCommands && it.query == question },
                                    intentOffered = commandOffered,
                                    onUnderstand = { viewModel.understand(question) },
                                    apps = geminiApps?.takeIf { prefs.findApps() && it.query == question },
                                    // Una orden («pon alarma a las siete») no busca apps: la entiende Gemini.
                                    appsOffered =
                                        prefs.findApps() && offersFindApps(question, state.fallback) &&
                                            !looksLikeCommand(question, LocalDate.now()),
                                    onFindApps = { viewModel.findApps(question) },
                                    // «Reintentar» no mira la memoria: lo guardado puede ser lo que falló.
                                    onRetryApps = { viewModel.findApps(question, fresh = true) },
                                    onOpenApp = { open(Target.App(it)) },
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
        recentMenu?.let { person ->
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
                onDismiss = { recentMenu = null }
            )
        }
        // Las personas favoritas, solo con el campo vacío: salen al abrir la barra y no ocupan el Inicio.
        // Un toque abre su tarjeta con los canales, como al buscarla; un roce no llama a nadie.
        if (card == null && state.query.isBlank() && favorites.isNotEmpty()) {
            FavoritesRow(
                people = favorites,
                photos = photos,
                showLabels = true,
                onOpen = { selectedKey = personKey(it.lookupKey) },
                onChannels = { selectedKey = personKey(it.lookupKey) }
            )
        }
        // Las salidas: a dónde mandar lo escrito si no está en el teléfono. Si no caben en una línea
        // pasan a otra; nunca se cortan ni se desplazan. Ninguna repite la fila de respaldo, que ya
        // manda allí lo escrito con Enter (visibleOutputs).
        val outputs =
            visibleOutputs(
                mode = prefs.searchOutputs,
                queryBlank = state.query.isBlank(),
                fallbackTarget = if (assistant != null) FallbackTarget.ASSISTANT else FallbackTarget.WEB,
                fallbackShown = card == null && state.fallback
            )
        if (outputs.any) {
            // Sin nada escrito el nombre corto basta: no hay texto que decir a dónde va.
            val typed = state.query.trim().takeIf { it.isNotEmpty() }
            FlowRow(
                Modifier.padding(horizontal = AlisioTokens.Outset, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (outputs.assistant && assistant != null) {
                    Chip(
                        assistant,
                        icon = R.drawable.ic_auto_awesome,
                        appIcon = assistantIcon,
                        contentDescription = typed?.let { stringResource(R.string.search_ask_assistant, assistant, it) }
                    ) {
                        finish(context.askAssistant(prefs.assistantPackage, state.query), assistant)
                    }
                }
                if (outputs.web) {
                    Chip(
                        webLabel,
                        icon = R.drawable.ic_search,
                        contentDescription = typed?.let { stringResource(R.string.search_ask_web, it) }
                    ) {
                        finish(context.searchWeb(prefs.webSearchPackage, state.query), webLabel)
                    }
                }
                if (outputs.play) {
                    Chip(
                        stringResource(R.string.search_chip_play),
                        icon = R.drawable.ic_open_in_new,
                        appIcon = playIcon,
                        contentDescription = typed?.let { stringResource(R.string.search_chip_play_desc, it) }
                    ) {
                        finish(context.searchPlayStore(state.query), resources.getString(R.string.search_chip_play))
                    }
                }
            }
        }
        PillTextField(
            value = state.query,
            onValueChange = {
                query = it
                selectedKey = null
            },
            placeholder = searchHint(assistant),
            onEnter = ::onEnter,
            // Lo mismo que Enter para TalkBack, solo cuando Enter hace algo. El texto es neutro: según
            // la fila, Enter abre, copia, añade una nota o manda lo escrito fuera.
            enterLabel = stringResource(R.string.search_do_enter).takeIf { enterActs },
            modifier =
                Modifier
                    .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = 12.dp)
                    .focusRequester(focusRequester),
            // Zonas y los ajustes de Alisio, siempre a la vista con el campo vacío y junto al pulgar.
            // Al escribir ceden el sitio al botón de borrar: entonces salen como resultados.
            emptyActions = {
                RoundIconButton(
                    R.drawable.ic_zones,
                    stringResource(R.string.zones_title),
                    AlisioTokens.TextSecondary,
                    onOpenZones
                )
                RoundIconButton(
                    R.drawable.ic_settings,
                    stringResource(R.string.settings_title),
                    AlisioTokens.TextSecondary,
                    onClick = { onOpenSettings(SettingsDestination.COVER, null) }
                )
            }
        )
    }
}

private const val PLAY_STORE_PACKAGE = "com.android.vending"

/**
 * Cerrar la barra deslizando hacia abajo, con el mismo movimiento que el gesto atrás (DISENO
 * §2.7): la barra baja y pierde alfa con lo arrastrado, vibra al cruzar [threshold] y al deshacerlo,
 * y al soltar se cierra si lo ha cruzado; si no, vuelve a su sitio con Follow.
 */
@Stable
private class PullToClose(
    private val threshold: Float,
    private val view: View,
    private val scope: CoroutineScope,
    private val onClose: () -> Unit
) {
    private var pulled = 0f
    private var shown by mutableFloatStateOf(0f)
    private var settling: Job? = null

    /** Lo arrastrado sobre el umbral, de 0 a 1, para [followProgress]. */
    val progress: Float get() = shown

    /** Suma [delta] (hacia abajo, positivo) sin bajar de cero; devuelve lo que ha usado. */
    fun pull(delta: Float): Float {
        // Un arrastre nuevo mientras la barra vuelve a su sitio sigue desde donde se ve, sin salto.
        settling?.takeIf { it.isActive }?.let { job ->
            job.cancel()
            pulled = shown * threshold
        }
        settling = null
        // Sin nada arrastrado, subir es desplazar la lista: no hay nada que deshacer.
        if (pulled == 0f && delta <= 0f) return 0f
        val before = pulled
        pulled = (pulled + delta).coerceAtLeast(0f)
        val armed = pulled >= threshold
        if (armed != before >= threshold) AlisioHaptics.threshold(view, armed)
        shown = (pulled / threshold).coerceAtMost(1f)
        return pulled - before
    }

    /** El dedo se levanta: cierra si ha cruzado el umbral. Al cerrar conserva la posición mientras se desvanece. */
    fun release() {
        val was = pulled
        pulled = 0f
        // Un fling de la lista sin arrastre previo también llega aquí: entonces no hay nada que mover.
        if (was >= threshold) {
            onClose()
        } else if (was > 0f) {
            settle()
        }
    }

    /** El gesto se ha cancelado: vuelve a su sitio sin cerrar. */
    fun cancel() {
        val was = pulled
        pulled = 0f
        if (was > 0f) settle()
    }

    private fun settle() {
        settling =
            scope.launch { animate(shown, 0f, animationSpec = AlisioMotion.follow()) { value, _ -> shown = value } }
    }
}

/**
 * Ni toques ni TalkBack para lo que está y no se ve: consume cada dedo en la pasada Initial, antes que
 * las filas, y quita su semántica.
 */
private fun Modifier.blockInput(): Modifier = clearAndSetSemantics {}
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }

/** El icono de una app instalada, tal como sale en los resultados; `null` si no está. */
private fun SearchSource.appIcon(packageName: String): Bitmap? = index.firstNotNullOfOrNull { item ->
    (item.payload as? Target.App)?.app?.takeIf { it.component.packageName == packageName }?.icon
}

/**
 * Lo que la barra enseña con el campo vacío; [mode] dice si salen las apps, las personas o nada.
 * Mantener una persona abre [onPersonMenu], donde se la quita de Recientes.
 */
private fun LazyListScope.recents(
    state: SearchState,
    mode: SearchRecents,
    photos: ContactPhotos?,
    onOpen: (Target) -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onPersonMenu: (Person) -> Unit,
    appOptions: Boolean,
    personActions: @Composable RowScope.(Person) -> Unit
) {
    val apps = if (mode.showsApps) state.recents else emptyList()
    val people = if (mode.showsPeople) state.recentPeople else emptyList()
    items(apps.size, key = { apps[it].key.toString() }) { index ->
        val app = apps[index]
        ItemRow(
            title = AnnotatedString(app.label),
            icon = app.icon,
            onLongClick = { onAppMenu(app) },
            onLongClickLabel = stringResource(R.string.dock_app_menu),
            actions = if (appOptions) ({ AppOptionsButton(app.label) { onAppMenu(app) } }) else null,
            onClick = { onOpen(Target.App(app)) }
        )
    }
    if (apps.isNotEmpty()) item { SectionLabel(stringResource(R.string.search_section_recents)) }
    items(people.size, key = { personKey(people[it].lookupKey) }) { index ->
        val person = people[index]
        ItemRow(
            title = AnnotatedString(person.name),
            icon = rememberContactPhoto(person, photos),
            avatarName = person.name,
            actions = { personActions(person) },
            onLongClick = { onPersonMenu(person) },
            onLongClickLabel = stringResource(R.string.search_person_menu),
            onClick = { onOpen(Target.Contact(person)) }
        )
    }
    if (people.isNotEmpty()) item { SectionLabel(stringResource(R.string.search_section_people)) }
}

private fun LazyListScope.results(
    state: SearchState,
    photos: ContactPhotos?,
    assistant: String?,
    assistantIcon: Bitmap?,
    onOpen: (Target) -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onCopy: (Calculation) -> Unit,
    onQuick: (Quick) -> Unit,
    onMusicIn: (Quick.MusicSearch, MusicDestination) -> Unit,
    onFallback: (String) -> Unit,
    hiddenLock: Boolean,
    gemini: GeminiSlot?,
    appOptions: Boolean,
    appShortcuts: Boolean,
    shortcutsOf: (AppEntry) -> List<ShortcutEntry>,
    dial: DialHandlers,
    personActions: @Composable RowScope.(Person) -> Unit
) {
    val quick = state.quick
    // Los accesos propios bajo la mejor app solo si lo escrito la nombra ([namesApp]) y sin repetir
    // los que ya salen en su sección.
    val bestApp = (state.best?.target as? Target.App)?.app
    val namesBest = bestApp != null && namesApp(state.query, listOf(bestApp.label, bestApp.originalLabel))
    val bestShortcuts =
        if (appShortcuts && bestApp != null && namesBest) {
            val shown =
                state.sections
                    .flatMap { (_, results) -> results.map { it.target } }
                    .mapNotNull { (it as? Target.Shortcut)?.shortcut?.key }
                    .toSet()
            shortcutsOf(bestApp).filterNot { it.key in shown }.take(BEST_APP_SHORTCUTS)
        } else {
            emptyList()
        }
    if (quick != null && state.quickFirst) quickRow(quick, onQuick, onMusicIn, dial = dial)
    state.calculation?.let { result ->
        item(key = "calc") {
            ItemRow(
                title = AnnotatedString(result.shown),
                leadingIcon = R.drawable.ic_calculate,
                // La cuenta escrita, para comprobar de un vistazo que el resultado es de lo que se quería.
                subtitle = state.query.trim(),
                enterTarget = true,
                stateDescription = enterState(),
                numeral = true,
                onClickLabel = stringResource(R.string.search_do_copy),
                onClick = { onCopy(result) }
            )
        }
    }
    if (state.fallback) {
        item(key = "fallback") {
            val query = state.query.trim()
            val title =
                if (assistant != null) {
                    stringResource(R.string.search_ask_assistant, assistant, query)
                } else {
                    stringResource(R.string.search_ask_web, query)
                }
            ItemRow(
                title = AnnotatedString(title),
                // El icono dice a dónde va la pregunta: a la app del asistente o a un buscador.
                icon = assistantIcon.takeIf { assistant != null },
                leadingIcon = if (assistant != null) R.drawable.ic_auto_awesome else R.drawable.ic_search,
                // El título lleva lo escrito: en una línea, con la letra grande, se cortaba la pregunta.
                titleLines = 2,
                enterTarget = true,
                stateDescription = enterState(),
                onClick = { onFallback(state.query) }
            )
        }
    }
    // Encima del respaldo y sin Enter: la respuesta, si ya se ha pedido, o la oferta de pedirla. Con
    // resultados la oferta va arriba del todo (al final de la lista): no aparta la fila de Enter de la barra.
    if (gemini != null) {
        // La orden entendida va más cerca de la barra que la respuesta: si lo escrito parece una
        // orden, es lo que más probablemente se quiere. Sin Enter, como todo lo de Gemini.
        val intent = gemini.intent
        if (intent != null) {
            item(key = "gemini-intent") {
                GeminiIntentRow(
                    reply = intent,
                    handlers = gemini.intentHandlers,
                    onRetry = gemini.onUnderstand,
                    onAnswer = gemini.onAsk.takeIf { gemini.reply == null && gemini.offered }
                )
            }
        }
        // Las apps que sirven van antes que la respuesta: si lo escrito describe una app, abrirla es
        // lo que se quiere. Ni la oferta ni sus filas toman Enter, y solo se piden con un toque.
        val apps = gemini.apps
        if (apps != null) {
            item(key = "gemini-apps") {
                GeminiAppsResult(
                    reply = apps,
                    onOpen = gemini.onOpenApp,
                    onAppMenu = onAppMenu,
                    onRetry = gemini.onRetryApps
                )
            }
        }
        val reply = gemini.reply
        if (reply != null) {
            item(key = "gemini-answer") {
                GeminiAnswerCard(
                    reply = reply,
                    title = gemini.question,
                    continueLabel = gemini.continueLabel,
                    onRetry = gemini.onAsk,
                    onCopy = gemini.onCopy,
                    onContinue = gemini.onContinue
                )
            }
        }
        // Lo que aún se puede pedir, en una sola pieza (criterio 1 del dueño): tres filas de Gemini
        // seguidas tapaban el respaldo. Detrás de lo ya pedido, como las filas a las que sustituye.
        if (state.fallback && gemini.hasOffers) item(key = "gemini-offers") { GeminiOffersFor(gemini) }
    }
    // Encima del respaldo y sin Enter: lo escrito puede ser una pregunta, no una canción.
    state.musicOffer?.let { offer ->
        item(key = "music-offer") {
            MusicSearchRow(offer, enter = false, onPlay = { onQuick(offer) }, onSearchIn = { onMusicIn(offer, it) })
        }
    }
    state.sections.forEachIndexed { sectionIndex, (section, results) ->
        items(results.size, key = { "${section.name}:$it" }) { index ->
            val result = results[index]
            val best = result === state.best
            val target = result.target
            val shortcuts = if (best) bestShortcuts else emptyList()
            // La app de la fila, también la dueña de un acceso directo: mantenerlo pulsado lleva a su
            // Interior, donde se puede quitar de fijados.
            val ownerApp =
                when (target) {
                    is Target.App -> target.app
                    is Target.Shortcut -> target.shortcut.app
                    else -> null
                }
            val rowActions: (@Composable RowScope.() -> Unit)? =
                when {
                    target is Target.Contact -> ({ personActions(target.person) })

                    target is Target.App && appOptions -> {
                        val app = target.app
                        ({ AppOptionsButton(app.label) { onAppMenu(app) } })
                    }

                    else -> null
                }
            Column {
                ItemRow(
                    title = highlight(target.title, result.positions, AlisioTokens.Accent),
                    icon = if (target is Target.Contact) rememberContactPhoto(target.person, photos) else target.icon,
                    avatarName = (target as? Target.Contact)?.person?.name,
                    leadingIcon =
                        when (target) {
                            is Target.Zones -> R.drawable.ic_zones

                            is Target.Setting -> R.drawable.ic_settings

                            // Cada sección con su dibujo, para no confundirla con un ajuste del sistema.
                            is Target.AlisioSettings -> target.page.icon()

                            else -> null
                        },
                    // Con el candado, lo de una app oculta lleva el candado: abrirlo pedirá la huella.
                    titleMark = R.drawable.ic_lock.takeIf { hiddenLock && ownerApp?.hidden == true },
                    subtitle =
                        when (target) {
                            // Oculta: se dice, porque no sale en ningún otro sitio. Renombrada y encontrada
                            // por su nombre de siempre: se dice ese nombre, que es lo que se ha escrito.
                            is Target.App ->
                                when {
                                    target.app.hidden && hiddenLock -> stringResource(R.string.search_app_locked)

                                    target.app.hidden -> stringResource(R.string.search_app_hidden)

                                    target.app.renamed && result.positions.isEmpty() ->
                                        stringResource(R.string.name_original, target.app.originalLabel)

                                    else -> null
                                }

                            is Target.Shortcut -> target.shortcut.app.label

                            // Su grupo ya se llama «Ajustes».
                            is Target.Setting -> null

                            // Una sección dice de qué ajustes es y una opción, su página y su grupo; la
                            // portada ya lo lleva en el nombre. Si lo que coincidió fue otra palabra, se
                            // dice, porque el título puede no parecerse a lo escrito («velo»).
                            is Target.AlisioSettings ->
                                target.section?.let { section ->
                                    result.matched?.let {
                                        stringResource(R.string.settings_search_path_term, section, it)
                                    } ?: section
                                }

                            is Target.Zones -> null

                            is Target.Contact -> null
                        },
                    enterTarget = best,
                    stateDescription = enterState(best),
                    onClickLabel = stringResource(R.string.search_do_open),
                    onLongClick = ownerApp?.let { app -> { onAppMenu(app) } },
                    onLongClickLabel = stringResource(R.string.dock_app_menu).takeIf { ownerApp != null },
                    actions = rowActions,
                    onClick = { onOpen(target) }
                )
                AppShortcutChips(
                    labels = shortcuts.map { it.label },
                    onOpen = { onOpen(Target.Shortcut(shortcuts[it])) },
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
                )
            }
        }
        item {
            SectionLabel(
                stringResource(
                    when (section) {
                        Section.PEOPLE -> R.string.search_section_people
                        Section.APPS -> R.string.search_section_apps
                        Section.SHORTCUTS -> R.string.search_section_shortcuts
                        Section.SETTINGS -> R.string.search_section_settings
                    }
                )
            )
        }
        // Un evento débil cede Enter a la mejor sección, pero sigue a un toque justo detrás de ella.
        if (sectionIndex == 0 && quick != null && !state.quickFirst) {
            quickRow(quick, onQuick, onMusicIn, enter = false, dial = dial)
        }
    }
    // Con resultados, arriba del todo (al final de la lista): no aparta la fila de Enter de la barra.
    if (gemini != null && gemini.hasOffers && !state.fallback) {
        item(key = "gemini-offers") { GeminiOffersFor(gemini) }
    }
}

@Composable
private fun GeminiOffersFor(gemini: GeminiSlot) {
    GeminiOffers(gemini.icon, gemini.understandOffer, gemini.appsOffer, gemini.askOffer, gemini.web)
}

/**
 * Lo que dice TalkBack de la fila de Enter (su marca ↵ es solo un dibujo); `null` en las demás. No
 * dice el verbo: lo dice la propia fila (su onClickLabel o su subtítulo).
 */
@Composable
private fun enterState(enter: Boolean = true): String? =
    if (enter) stringResource(R.string.search_enter_target) else null

/**
 * La fila de lo que lo escrito pide hacer (alarma, nota, orden, evento). Es un resultado único: no
 * lleva etiqueta de grupo. Solo un evento débil o una búsqueda de música que se llama como el mejor
 * resultado («play store») llegan aquí sin [enter] (ver [SearchState.quickFirst]).
 */
private fun LazyListScope.quickRow(
    quick: Quick,
    onQuick: (Quick) -> Unit,
    onMusicIn: (Quick.MusicSearch, MusicDestination) -> Unit,
    enter: Boolean = true,
    dial: DialHandlers? = null
) {
    item(key = "quick") {
        val context = LocalContext.current
        when (quick) {
            is Quick.Clock -> {
                val alarm = quick.command is ClockCommand.Alarm
                ItemRow(
                    title =
                        AnnotatedString(
                            stringResource(
                                if (alarm) R.string.search_alarm_title else R.string.search_timer_title,
                                context.clockValue(quick.command)
                            )
                        ),
                    leadingIcon = if (alarm) R.drawable.ic_alarm else R.drawable.ic_timer,
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )
            }

            is Quick.Note ->
                ItemRow(
                    title = AnnotatedString(quick.text),
                    leadingIcon = R.drawable.ic_note,
                    // Lo que hará, porque el título es la nota misma.
                    subtitle = stringResource(R.string.note_add),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )

            is Quick.Music ->
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.search_music_title, quick.app.label)),
                    icon = quick.app.icon,
                    subtitle = stringResource(R.string.search_music_hint),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )

            is Quick.Phone -> {
                val resources = LocalResources.current
                ItemRow(
                    title = AnnotatedString(resources.phoneTitle(quick.command)),
                    leadingIcon = phoneIcon(quick.command),
                    subtitle = resources.phoneHint(quick.command),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )
            }

            is Quick.Agenda -> AgendaRow(quick, enter = enter, onClick = { onQuick(quick) })

            is Quick.Answer -> AnswerRow(quick, onClick = { onQuick(quick) })

            is Quick.MusicSearch ->
                MusicSearchRow(quick, enter = enter, onPlay = { onQuick(quick) }, onSearchIn = { onMusicIn(quick, it) })

            is Quick.AppAction -> {
                val app = quick.app
                val uninstall = quick.verb == AppVerb.UNINSTALL
                ItemRow(
                    title =
                        AnnotatedString(
                            stringResource(
                                when {
                                    !uninstall -> R.string.search_app_info

                                    // De una app del sistema solo se quitan las actualizaciones, como en el Interior.
                                    app.removal == Removal.UPDATES -> R.string.search_app_uninstall_updates

                                    else -> R.string.search_app_uninstall
                                },
                                app.label
                            )
                        ),
                    icon = app.icon,
                    subtitle =
                        stringResource(
                            if (uninstall) R.string.appmenu_uninstall_hint else R.string.search_app_info_hint
                        ),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )
            }

            is Quick.Dial -> DialRow(quick, dial, onCall = { onQuick(quick) })
        }
    }
}

/**
 * Lo que hace falta para las acciones de un teléfono escrito, además de llamar (que es Enter).
 *
 * @param whatsappDigits las cifras para `wa.me`, o `null` sin WhatsApp o sin prefijo de país seguro
 *   (`internationalDigits`): entonces no sale su botón, como con un teléfono copiado.
 */
private class DialHandlers(
    val whatsappDigits: (ClipContent.Phone) -> String?,
    val whatsappIcon: Bitmap?,
    val onSms: (ClipContent.Phone) -> Unit,
    val onWhatsapp: (String) -> Unit,
    val onAddContact: (ClipContent.Phone) -> Unit
)

/**
 * La fila de un teléfono escrito: «Llamar al …» con Enter (abre el marcador) y, a la derecha, SMS,
 * WhatsApp si se puede y, si no es de nadie de la agenda, añadirlo a contactos. Si es de una sola
 * persona, el subtítulo dice de quién; su fila sale además en Personas.
 */
@Composable
private fun DialRow(quick: Quick.Dial, dial: DialHandlers?, onCall: () -> Unit) {
    val phone = quick.phone
    val digits = dial?.whatsappDigits?.invoke(phone)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_clip_phone, phone.text.trim())),
        leadingIcon = R.drawable.ic_channel_call,
        subtitle = quick.owner?.let { stringResource(R.string.search_dial_owner, it.name) },
        enterTarget = true,
        stateDescription = enterState(),
        onClickLabel = stringResource(R.string.search_do_call),
        onClick = onCall,
        actions =
            dial?.let { handlers ->
                {
                    RoundIconButton(
                        R.drawable.ic_channel_sms,
                        stringResource(R.string.channel_sms_to, phone.text.trim()),
                        AlisioTokens.TextSecondary,
                        { handlers.onSms(phone) }
                    )
                    if (digits != null) {
                        ChannelButton(
                            channel = Channel.WHATSAPP_CHAT,
                            personName = phone.text.trim(),
                            onClick = { handlers.onWhatsapp(digits) },
                            whatsappIcon = handlers.whatsappIcon
                        )
                    }
                    if (quick.owners.isEmpty()) {
                        RoundIconButton(
                            R.drawable.ic_add,
                            stringResource(R.string.search_dial_add_contact, phone.text.trim()),
                            AlisioTokens.TextSecondary,
                            { handlers.onAddContact(phone) }
                        )
                    }
                }
            }
    )
}

/**
 * La fila de una respuesta al momento, como la del cálculo: la cifra en `Numeral`, lo escrito (o de
 * dónde sale) en secundario y Enter copia. La usa también el ejemplo de los ajustes.
 *
 * @param enter lleva la marca de Enter; sin ella, en el ejemplo de los ajustes, donde no hay teclado.
 */
@Composable
internal fun AnswerRow(quick: Quick.Answer, onClick: () -> Unit, enter: Boolean = true) {
    val context = LocalContext.current
    val text = context.answerText(quick.answer, quick.query)
    ItemRow(
        title = AnnotatedString(text.title),
        leadingIcon = text.icon,
        subtitle = text.subtitle,
        enterTarget = enter,
        stateDescription = enterState(enter),
        numeral = true,
        onClickLabel = stringResource(R.string.search_do_copy),
        onClick = onClick
    )
}

/**
 * La fila de un evento o una alarma con nombre. Sin [enter] es un evento débil que ha cedido Enter a
 * otro resultado: sale igual, pero sin la marca. La usa también la vista previa de los ajustes.
 */
@Composable
internal fun AgendaRow(quick: Quick.Agenda, enter: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    ItemRow(
        title = AnnotatedString(context.agendaTitle(quick.command)),
        leadingIcon = agendaIcon(quick.command),
        subtitle = context.agendaSubtitle(quick.command, quick.now),
        enterTarget = enter,
        stateDescription = enterState(enter),
        onClick = onClick
    )
}

/** La hora de una alarma ([timeText]) o la duración de un temporizador («1 h 30 min»), para enseñarla. */
private fun Context.clockValue(command: ClockCommand): String = when (command) {
    is ClockCommand.Alarm -> timeText(command.hour, command.minute)

    is ClockCommand.Timer -> {
        val hours = command.seconds / 3600
        val minutes = command.seconds % 3600 / 60
        val seconds = command.seconds % 60
        listOfNotNull(
            hours.takeIf { it > 0 }?.let { getString(R.string.duration_hours, it) },
            minutes.takeIf { it > 0 }?.let { getString(R.string.duration_minutes, it) },
            seconds.takeIf { it > 0 }?.let { getString(R.string.duration_seconds, it) }
        ).joinToString(" ")
    }
}

/**
 * La fila de lo copiado, con la barra vacía. Es la de Enter salvo con un texto largo, que solo se
 * manda al asistente con un toque en ella. Un teléfono lleva además el botón de WhatsApp si hay
 * [whatsappDigits].
 *
 * @param assistant nombre del asistente; con un texto largo puede ser `null` solo con los chips de
 *   Nano a la vista (SearchScreen): entonces la fila solo enseña lo copiado.
 */
@Composable
private fun ClipRow(
    content: ClipContent,
    assistant: String?,
    assistantIcon: Bitmap?,
    whatsappDigits: String?,
    whatsappIcon: Bitmap?,
    onClick: (() -> Unit)?,
    onWhatsapp: (String) -> Unit,
    onSummarize: (() -> Unit)? = null
) {
    val enter = content.enterSafe
    ItemRow(
        // Sin toque propio (una frase), la fila solo enseña lo copiado: sus chips dicen qué se puede hacer.
        readOnly = onClick == null,
        // Un enlace dice a qué sitio lleva: Enter lo abre sin haberlo escrito.
        title = AnnotatedString(clipTitle(content, assistant.orEmpty())),
        icon = assistantIcon.takeIf { content is ClipContent.LongText },
        leadingIcon = content.icon,
        subtitle = clipSubtitle(content, assistant),
        enterTarget = enter,
        stateDescription = enterState(enter),
        // TalkBack anuncia la acción real: con un texto largo, que se manda al asistente.
        onClickLabel =
            stringResource(
                when (content) {
                    is ClipContent.LongText -> R.string.search_do_ask
                    is ClipContent.Email -> R.string.search_do_write
                    is ClipContent.Phone -> R.string.search_do_call
                    else -> R.string.search_do_open
                }
            ),
        onClick = onClick ?: {},
        actions =
            whatsappDigits?.let { digits ->
                {
                    ChannelButton(
                        channel = Channel.WHATSAPP_CHAT,
                        personName = content.text,
                        onClick = { onWhatsapp(digits) },
                        whatsappIcon = whatsappIcon
                    )
                }
            } ?: onSummarize?.let { summarize ->
                {
                    // Resumir aquí, sin salir de la barra; el toque en la fila sigue preguntando al asistente.
                    RoundIconButton(
                        R.drawable.ic_auto_awesome,
                        stringResource(R.string.search_gemini_summarize),
                        AlisioTokens.Text,
                        summarize
                    )
                }
            }
    )
}

/**
 * «En la imagen»: lo que tiene acción en el texto que Nano ha sacado de una imagen copiada
 * (`findAllInText`), con las filas de lo copiado (llamar, escribir, abrir, mapa) y un botón de copiar.
 * Ninguna es la fila de Enter: lo ha leído Nano y una cifra puede estar mal; por eso la tarjeta de
 * debajo lo avisa.
 */
@Composable
private fun FoundInImage(found: List<ClipContent>, onOpen: (ClipContent) -> Unit, onCopy: (ClipContent) -> Unit) {
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        SectionLabel(stringResource(R.string.search_gemini_in_image))
        found.forEach { content ->
            ItemRow(
                title = AnnotatedString(clipTitle(content, assistant = "")),
                leadingIcon = content.icon,
                subtitle = clipSubtitle(content),
                onClickLabel =
                    stringResource(
                        when (content) {
                            is ClipContent.Email -> R.string.search_do_write
                            is ClipContent.Phone -> R.string.search_do_call
                            else -> R.string.search_do_open
                        }
                    ),
                onClick = { onOpen(content) },
                actions = {
                    RoundIconButton(
                        R.drawable.ic_content_copy,
                        stringResource(R.string.search_copy_item, content.text),
                        AlisioTokens.TextSecondary,
                        { onCopy(content) }
                    )
                }
            )
        }
    }
}

/**
 * Lo que la lista de resultados necesita de Gemini para lo escrito.
 *
 * @param reply la respuesta, solo si es de [question]; `null` si no se ha pedido.
 * @param offered si se ofrece preguntarle ([offersGemini]).
 * @param intent lo entendido como orden, solo si es de [question]; `null` si no se ha pedido.
 * @param intentOffered si se ofrece «Entender con Gemini» ([looksLikeCommand]).
 * @param apps las apps que sirven, solo si son de [question]; `null` si no se han pedido.
 * @param appsOffered si se ofrece «Buscar apps que sirvan» ([offersFindApps]).
 * @param onRetryApps vuelve a preguntar sin mirar la memoria de respuestas.
 * @param web «Buscar antes en internet» encendido: la oferta de responder dice que sale a la red.
 */
private class GeminiSlot(
    val reply: GeminiReply?,
    val offered: Boolean,
    val web: Boolean,
    val question: String,
    val icon: Bitmap?,
    val continueLabel: String?,
    val onAsk: () -> Unit,
    val onCopy: (GeminiAnswer) -> Unit,
    val onContinue: () -> Unit,
    val intent: IntentReply?,
    val intentOffered: Boolean,
    val onUnderstand: () -> Unit,
    val apps: AppsReply?,
    val appsOffered: Boolean,
    val onFindApps: () -> Unit,
    val onRetryApps: () -> Unit,
    val onOpenApp: (AppEntry) -> Unit,
    val intentHandlers: IntentHandlers
) {
    // Lo que aún se puede pedir: lo ya pedido sale con su resultado y deja de ofrecerse.
    val understandOffer: (() -> Unit)? get() = onUnderstand.takeIf { intent == null && intentOffered }
    val appsOffer: (() -> Unit)? get() = onFindApps.takeIf { apps == null && appsOffered }
    val askOffer: (() -> Unit)? get() = onAsk.takeIf { reply == null && offered }
    val hasOffers: Boolean get() = understandOffer != null || appsOffer != null || askOffer != null
}

/** Lo copiado que solo usan los chips de Nano: una frase corta, o un texto largo sin asistente al que preguntar. */
private fun ClipContent.nanoOnly(assistant: String?): Boolean =
    this is ClipContent.Sentence || (this is ClipContent.LongText && assistant == null)

/** Lo que hará la fila del portapapeles. Un enlace nombra su sitio, para verlo antes de abrirlo. */
@Composable
private fun clipTitle(content: ClipContent, assistant: String): String = when (content) {
    is ClipContent.Url -> stringResource(R.string.search_clip_url, content.host)

    is ClipContent.Email -> stringResource(R.string.search_clip_email, content.address)

    is ClipContent.Tracking -> stringResource(R.string.search_clip_tracking, stringResource(content.carrier.label))

    is ClipContent.Phone -> stringResource(R.string.search_clip_phone, content.text)

    is ClipContent.Address -> stringResource(R.string.search_clip_address)

    // Sin asistente, la fila solo enseña lo copiado, como la de una frase: lo hacen sus chips.
    is ClipContent.LongText ->
        if (assistant.isEmpty()) {
            stringResource(R.string.search_clip_sentence)
        } else {
            stringResource(R.string.search_clip_ask, assistant)
        }

    is ClipContent.Sentence -> stringResource(R.string.search_clip_sentence)
}

/** El segundo renglón: lo copiado, salvo donde el título ya lo dice o no cabe (un texto largo). */
@Composable
private fun clipSubtitle(content: ClipContent, assistant: String? = null): String? = when (content) {
    is ClipContent.Url -> content.text

    is ClipContent.Email -> null

    is ClipContent.Tracking -> stringResource(R.string.search_clip_tracking_sub, content.code)

    is ClipContent.Phone -> null

    is ClipContent.Address -> content.text

    // Sin asistente no se envía nada al tocar: se enseña lo copiado, como en una frase.
    is ClipContent.LongText ->
        if (assistant == null) {
            content.text
        } else {
            pluralStringResource(R.plurals.search_clip_ask_sub, content.words, content.words)
        }

    is ClipContent.Sentence -> content.text
}

private val ClipContent.icon: Int
    @DrawableRes get() =
        when (this) {
            is ClipContent.Url -> R.drawable.ic_link
            is ClipContent.Email -> R.drawable.ic_mail
            is ClipContent.Tracking -> R.drawable.ic_package
            is ClipContent.Phone -> R.drawable.ic_channel_call
            is ClipContent.Address -> R.drawable.ic_place
            is ClipContent.LongText -> R.drawable.ic_article
            is ClipContent.Sentence -> R.drawable.ic_text_fields
        }

/** El nombre que se enseña de cada transportista. Un S10 se sigue en Correos (`trackingUrl`). */
internal val Carrier.label: Int
    @StringRes get() =
        when (this) {
            Carrier.UPS -> R.string.carrier_ups
            Carrier.CORREOS, Carrier.UPU_S10 -> R.string.carrier_correos
            Carrier.DHL -> R.string.carrier_dhl
            Carrier.SEUR -> R.string.carrier_seur
            Carrier.AMAZON -> R.string.carrier_amazon
        }

internal val Target.title: String
    get() =
        when (this) {
            is Target.App -> app.label
            is Target.Shortcut -> shortcut.label
            is Target.Setting -> label
            is Target.AlisioSettings -> label
            is Target.Zones -> label
            is Target.Contact -> person.name
        }

private val Target.icon
    get() =
        when (this) {
            is Target.App -> app.icon
            is Target.Shortcut -> shortcut.app.icon
            is Target.Setting -> null
            is Target.AlisioSettings -> null
            is Target.Zones -> null
            is Target.Contact -> null
        }

/** Pinta en acento los tramos del título que coinciden con lo escrito ([highlightRuns]). */
private fun highlight(title: String, positions: IntArray, accent: Color): AnnotatedString = buildAnnotatedString {
    append(title)
    highlightRuns(positions, title).forEach { run ->
        addStyle(SpanStyle(color = accent), run.first, run.last + 1)
    }
}

/** Texto de ayuda de la barra: nombra al asistente elegido si está instalado. */
@Composable
internal fun searchHint(assistant: String?): String = if (assistant != null) {
    stringResource(R.string.search_hint, assistant)
} else {
    stringResource(R.string.search_hint_plain)
}

/**
 * El botón ⋮ de una fila de app: abre su Interior, lo mismo que mantenerla pulsada, pero a la vista.
 * Sin él, desinstalar o ver la ficha desde la barra dependía de conocer el gesto.
 */
@Composable
internal fun AppOptionsButton(label: String, onClick: () -> Unit) {
    RoundIconButton(
        icon = R.drawable.ic_more_vert,
        description = stringResource(R.string.search_app_options, label),
        tint = AlisioTokens.TextSecondary,
        onClick = onClick
    )
}

/**
 * Los accesos propios de la mejor app, en chips bajo su fila y dentro de la misma pieza, como las
 * herramientas de lo copiado ([ClipToolRow]). Solo texto: el icono de la app ya va en la fila.
 */
@Composable
internal fun AppShortcutChips(labels: List<String>, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    if (labels.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { index, label -> Chip(label = label, onClick = { onOpen(index) }) }
    }
}

/**
 * Los primeros canales de una persona como botones dentro de su fila: se contacta con un toque, sin
 * abrir la tarjeta. El primero es el principal; el resto de canales está en la tarjeta.
 */
@Composable
private fun PersonActions(
    person: Person,
    channelsOf: (Person) -> List<Channel>,
    whatsappIcon: Bitmap?,
    onContact: (Person, Channel, Boolean) -> Unit
) {
    channelsOf(person).take(ROW_CHANNELS).forEachIndexed { index, channel ->
        ChannelButton(
            channel = channel,
            personName = person.name,
            onClick = { onContact(person, channel, true) },
            whatsappIcon = whatsappIcon,
            main = index == 0
        )
    }
}
