package dev.jesusmolano.alisio.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.search.Usage
import dev.jesusmolano.alisio.core.search.search
import dev.jesusmolano.alisio.core.settings.Access
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.PreviewAnchor
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.settings.previewOffset
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.ContactsRepository
import dev.jesusmolano.alisio.data.settings.AlisioSettings
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.DockSlot
import dev.jesusmolano.alisio.feature.home.HomePreview
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.PreviewHint
import dev.jesusmolano.alisio.feature.home.PreviewHints
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.search.Target
import dev.jesusmolano.alisio.feature.search.alisioSettingIndexItems
import dev.jesusmolano.alisio.feature.zones.ZoneView
import dev.jesusmolano.alisio.feature.zones.ZonesViewModel
import dev.jesusmolano.alisio.ui.components.BackFollow
import dev.jesusmolano.alisio.ui.components.BackFollowLayer
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.fadingEdges
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow

// Alto de la ventana al Inicio, sin contar la barra de estado: va a su tamaño, así que solo enseña la
// parte que cambia cada página (previewAnchor).
private val PreviewHeight = 292.dp

// Lo que el Inicio tarda en fundirse con el fondo de los ajustes, dentro de la ventana.
private val PreviewFade = 72.dp

// El botón de volver se centra en la columna de los dibujos de las filas, y el título empieza
// donde empieza el texto de las filas (el segundo filo).
private val HeaderStart = AlisioTokens.Edge + (AlisioTokens.IconSlot - AlisioTokens.MinTouch) / 2
private val HeaderGap = AlisioTokens.IconGap + (AlisioTokens.IconSlot - AlisioTokens.MinTouch) / 2

// Hasta dónde se encoge el título si no cabe en una línea (letra del sistema grande), y en qué pasos.
private const val TITLE_MIN_SCALE = 0.7f
private const val TITLE_STEP_SCALE = 0.05f

// Aire al final de cada página: la barra de deshacer sale ahí y no debe tapar la última fila.
private val PageBottom = 88.dp

// Lo que queda de la ventana bajo la barra de estado con el cuerpo subido del todo: la hora con su línea
// o, en las páginas ancladas abajo, el dock y la búsqueda.
private val PreviewMinVisible = 148.dp
private val PreviewFoldedMax = 176.dp

// Lo que revealPreview deja la miniatura desplegada antes de volver a plegarla.
private const val REVEAL_HOLD_MILLIS = 1_500L

/**
 * El cuerpo de los ajustes sube sobre la miniatura antes de desplazar la página y baja cuando la
 * página ya está arriba del todo (lo que Material llama «salir hasta plegarse»).
 *
 * @param collapse cuánto ha subido el cuerpo, en píxeles; lo lee el marco para colocarlo.
 * @param drags sube con cada paso del dedo sobre el cuerpo.
 * @param limit hasta dónde puede subir ahora: cambia con el alto de la miniatura.
 */
private class SheetCollapse(
    private val collapse: MutableFloatState,
    private val drags: MutableIntState,
    private val limit: () -> Float
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y != 0f) drags.intValue++
        // Solo el dedo que sube (la página avanza) pliega antes de desplazar.
        if (available.y >= 0f) return Offset.Zero
        return Offset(0f, -move(-available.y))
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // Lo que sobra al bajar con la página ya arriba del todo despliega la miniatura.
        if (available.y <= 0f) return Offset.Zero
        return Offset(0f, -move(-available.y))
    }

    /** Sube (positivo) o baja el cuerpo dentro de su límite y devuelve lo que se ha movido. */
    private fun move(delta: Float): Float {
        val before = collapse.floatValue.coerceIn(0f, limit())
        val after = (before + delta).coerceIn(0f, limit())
        collapse.floatValue = after
        return after - before
    }
}

/**
 * Lo que la sección Zonas enseña y hace.
 *
 * @param islands las islas propias, con sus apps, en su orden.
 * @param onOpen cierra los ajustes y abre Zonas, para ver cómo queda.
 * @param editor quien crea, renombra, llena y borra las islas: lo usa la hoja de una isla.
 */
class ZoneSettings(val islands: List<ZoneView>, val onOpen: () -> Unit, val editor: ZonesViewModel)

/**
 * Lo que el sistema le ha concedido a Alisio y cómo pedir cada cosa. Cada `on…` pide el acceso si
 * falta y, si ya está, abre la pantalla del sistema donde se retira.
 *
 * @param bluetoothDevice nombre del dispositivo de audio Bluetooth conectado ahora, si lo hay.
 * @param onAccessibility sin el servicio, enseña el aviso previo; con él, abre los ajustes de
 *   accesibilidad del sistema.
 */
class SettingsAccess(
    val homeRole: Boolean,
    val onHomeRole: () -> Unit,
    val contacts: Boolean,
    val onContacts: () -> Unit,
    val calendar: Boolean,
    val onCalendar: () -> Unit,
    val location: Boolean,
    val onLocation: () -> Unit,
    val bluetooth: Boolean,
    val bluetoothDevice: String?,
    val onBluetooth: () -> Unit,
    val notifications: Boolean,
    val onNotifications: () -> Unit,
    val usage: Boolean,
    val onUsage: () -> Unit,
    val accessibility: Boolean,
    val onAccessibility: () -> Unit,
    val writeSettings: Boolean = false,
    val onWriteSettings: () -> Unit = {},
    val doNotDisturb: Boolean = false,
    val onDoNotDisturb: () -> Unit = {},
    // Leer la imagen del fondo (todos los archivos): el acento del fondo cuando One UI no da sus colores.
    val wallpaperImage: Boolean = false,
    val onWallpaperImage: () -> Unit = {},
    // Para las reglas de Ahora que usan el sitio: el permiso de ubicación, aproximada o precisa, y
    // cómo pedirlo al encender una; el aviso de después solo llega si se concede.
    val placeLocation: Boolean = false,
    val preciseLocation: Boolean = false,
    val onPlaceLocation: (onGranted: () -> Unit) -> Unit = {},
    // Igual para «Devolver llamadas» con el registro de llamadas.
    val callLog: Boolean = false,
    val onCallLog: (onGranted: () -> Unit) -> Unit = {},
    // La ficha de Alisio en el sistema, donde se retiran la ubicación precisa y el registro de
    // llamadas: sus `on…` de arriba solo piden el permiso.
    val onAppDetails: () -> Unit = {}
) {
    val granted: Set<Access> =
        buildSet {
            if (homeRole) add(Access.HOME_ROLE)
            if (contacts) add(Access.CONTACTS)
            if (calendar) add(Access.CALENDAR)
            if (location) add(Access.LOCATION)
            if (preciseLocation) add(Access.PRECISE_LOCATION)
            if (callLog) add(Access.CALL_LOG)
            if (bluetooth) add(Access.BLUETOOTH)
            if (notifications) add(Access.NOTIFICATIONS)
            if (usage) add(Access.USAGE)
            if (accessibility) add(Access.ACCESSIBILITY)
            if (writeSettings) add(Access.SYSTEM_SETTINGS)
            if (doNotDisturb) add(Access.DO_NOT_DISTURB)
            if (wallpaperImage) add(Access.WALLPAPER_IMAGE)
        }
}

/**
 * Lo que comparten todas las páginas de los ajustes.
 *
 * @param hint una opción se acaba de tocar y pide a la miniatura (`HomePreview`) lo que hace falta
 *   para que se vea: su placa de Ahora, su pieza, una hora o una muestra ([PreviewHint]).
 * @param reveal lo que hace [revealPreview].
 */
internal class SettingsContext(
    val prefs: Prefs,
    val settings: AlisioSettings,
    val apps: List<AppEntry>,
    val dock: List<DockSlot>,
    val access: SettingsAccess,
    val hint: (PreviewHint) -> Unit = {},
    private val reveal: (PreviewAnchor?) -> Unit = {}
) {
    /**
     * Despliega la miniatura un momento, para ver el efecto de una opción lejos de la parte que queda
     * a la vista al plegar, y la vuelve a plegar si no se ha desplazado entretanto. Con [anchor], esa
     * parte manda mientras dura.
     */
    fun revealPreview(anchor: PreviewAnchor? = null) = reveal(anchor)
}

/**
 * Ajustes de Alisio (docs/DISENO.md §6.9): una portada con sus secciones y una subpágina por
 * sección, nunca una lista única. Las páginas con `hasPreview` llevan arriba el Inicio en miniatura,
 * que cambia con cada opción; el resto ocupa toda la pantalla. Cada opción se aplica al tocarla.
 *
 * @param page la página que se enseña; la lleva quien llama para que el gesto atrás vuelva de una
 *   subpágina a la portada y para que la barra pueda abrir una sección concreta.
 * @param onNavigate abre otra página, de la portada o de un requisito.
 * @param onOpenGemini abre el panel de Gemini en una sección desde un enlace de otra página: quien
 *   llama recuerda esa página en [trail], para que volver lleve a ella y no a la portada.
 * @param onOpenFocus abre la página de una opción o de un grupo del registro desde un enlace, que
 *   entra en [trail], con [focus] puesto en él.
 * @param onBack el botón de volver de una subpágina: a la última página de [trail] o a la portada.
 * @param focus la opción o el grupo del registro (`core/settings/SettingOption.kt`) que [page] lleva
 *   a la vista y resalta al entrar: un resultado de la barra, una sección de Gemini o un requisito.
 * @param trail el camino de vuelta: sus páginas conservan su desplazamiento.
 * @param returning si [page] se alcanzó volviendo: entonces sigue donde se dejó.
 * @param onClose cierra los ajustes: es el botón de volver de la portada.
 * @param home de dónde salen las apps, el dock y los destinos al deslizar que se enseñan y se cambian.
 * @param contacts la agenda, para enseñar una foto real al elegir entre fotos e iniciales.
 * @param gemini Gemini Nano: si está en el teléfono y su descarga.
 * @param onWallpaper abre el selector de fotos y pone la elegida de fondo.
 * @param backup guarda la configuración en un archivo o la carga de uno.
 * @param wallpaper elige la carpeta de los fondos que rotan y pasa al siguiente.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    page: SettingsDestination,
    back: BackFollow,
    onNavigate: (SettingsDestination) -> Unit,
    onOpenGemini: (GeminiSection) -> Unit,
    onOpenFocus: (String) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    home: HomeViewModel,
    zones: ZoneSettings,
    prefs: Prefs,
    settings: AlisioSettings,
    access: SettingsAccess,
    contacts: ContactsRepository,
    gemini: GeminiNano,
    onWallpaper: () -> Unit,
    backup: BackupActions,
    wallpaper: WallpaperActions,
    modifier: Modifier = Modifier,
    focus: String? = null,
    trail: List<SettingsDestination> = emptyList(),
    returning: Boolean = false
) {
    // El desplazamiento de las páginas del camino de vuelta y de la portada. Se poda al cambiar de
    // página, antes de componer la nueva: una página a la que se llega hacia delante empieza arriba;
    // una a la que se vuelve sigue donde se dejó. La que sale guarda su estado en su propio remember.
    val scrolls = remember { mutableMapOf<SettingsDestination, ScrollState>() }
    val collapses = remember { mutableMapOf<SettingsDestination, Float>() }
    var lastPage by remember { mutableStateOf(page) }
    // Una mirada barata a AICore al abrir los ajustes y al volver a ellos: la portada, los enlaces al
    // panel y «Ordenar con Gemini» de Zonas dependen del estado de Nano, que si no se queda en
    // «Mirando…» hasta abrir el panel (GeminiModelRow también mira, al entrar en él).
    LifecycleResumeEffect(gemini) {
        gemini.refresh()
        onPauseOrDispose {}
    }
    remember(page) {
        if (!returning) {
            scrolls.remove(page)
            collapses.remove(page)
        }
        val keep = (trail + SettingsDestination.COVER + page).toSet()
        scrolls.keys.retainAll(keep)
        collapses.keys.retainAll(keep)
    }
    val loadedApps by home.apps.collectAsStateWithLifecycle()
    val loadedDock by home.dock.collectAsStateWithLifecycle()
    val swipeTargets by home.swipeTargets.collectAsStateWithLifecycle()
    val glance by home.glance.collectAsStateWithLifecycle()
    val musicApp by home.musicApp.collectAsStateWithLifecycle()
    val notes by home.notes.collectAsStateWithLifecycle()
    val carDock by home.carDock.collectAsStateWithLifecycle()
    val nightDock by home.nightDock.collectAsStateWithLifecycle()
    // La escena que enseña la miniatura en la página Escenas: solo la elige su tesela y no se guarda.
    var previewScene by remember { mutableStateOf<SceneKind?>(null) }
    val apps = loadedApps.orEmpty()
    val dock = loadedDock.orEmpty()
    // Lo que han pedido a la miniatura las opciones tocadas en esta página; al cambiar de página, nada.
    var hints by remember { mutableStateOf(PreviewHints()) }
    val screenContext = LocalContext.current
    val screenResources = LocalResources.current
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val settingIndexItems =
        remember(screenResources) {
            val settingTexts = SettingTexts(screenContext)
            alisioSettingIndexItems(screenResources::getString, settingTexts)
        }
    LaunchedEffect(page) {
        searchOpen = false
        searchQuery = ""
    }
    LaunchedEffect(page, focus) {
        if (page == SettingsDestination.SCENES && focus != null) previewScene = null
    }
    BackHandler(enabled = searchOpen) {
        searchOpen = false
        searchQuery = ""
    }
    LaunchedEffect(page) { hints = PreviewHints() }
    // La parte de la miniatura que manda mientras dura un revealPreview con ancla propia.
    var revealAnchor by remember { mutableStateOf<PreviewAnchor?>(null) }
    val revealRequests = remember { Channel<PreviewAnchor?>(Channel.CONFLATED) }
    val context =
        remember(prefs, settings, apps, dock, access) {
            SettingsContext(
                prefs,
                settings,
                apps,
                dock,
                access,
                hint = { hints = hints.with(it) },
                reveal = { revealRequests.trySend(it) }
            )
        }
    // La sugerencia de muestra es una app que no está ya en el dock: así no sale dos veces en la miniatura.
    val sampleApp =
        remember(apps, dock) {
            val inDock = dock.dockApps().mapTo(HashSet()) { it.key }
            apps.firstOrNull { it.key !in inDock } ?: apps.firstOrNull()
        }
    // Ignorando si se ve: con la barra de estado oculta (MainActivity) el margen no cambia cuando asoma.
    val statusBar = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    // Lo que mide la miniatura por dentro (HomePreview lo mide: la línea bajo la hora, las notas, Ahora,
    // las caras y el dock cambian con cada opción, con la letra y con el tamaño de la hora). Hasta la
    // primera medida vale el alto de siempre.
    var measured by remember { mutableStateOf<Dp?>(null) }
    // Lo que mide su pie (el reproductor, el dock y la píldora): las páginas ancladas abajo lo dejan
    // entero a la vista al plegar, porque es lo que cambian sus opciones.
    var footer by remember { mutableStateOf(0.dp) }
    // Con el mismo ritmo que la ventana: si el pie cambiara de golpe (otra letra con la página plegada),
    // el cuerpo y la miniatura saltarían en vez de seguir la animación.
    val footerAnimated by animateDpAsState(footer, AlisioMotion.standard(), label = "settings-footer")
    // La ventana incluye la barra de estado: el fondo de pantalla llega hasta arriba, como en el Inicio.
    // Un alto o un relleno negativo cierra la app: el tope protege si la curva llegara a pasarse del destino.
    val showingPreview = page.hasPreview && !searchOpen
    val windowAnimated by animateDpAsState(
        targetValue = if (showingPreview) statusBar + minOf(measured ?: PreviewHeight, PreviewHeight) else 0.dp,
        animationSpec = AlisioMotion.standard(),
        label = "settings-window"
    )
    val window = windowAnimated.coerceAtLeast(0.dp)
    val density = LocalDensity.current
    val rise = with(density) { AlisioMotion.enterRise.roundToPx() }
    // Con la línea, las notas y las caras la miniatura llega a pasar de media pantalla: al desplazar la
    // página, el cuerpo sube sobre ella como una hoja y baja al volver arriba. Así las opciones tienen
    // sitio sin quitar la vista previa. Lo que queda a la vista depende de la página (previewAnchor):
    // la hora, o el pie, con un tope para no robar media pantalla.
    val anchor = revealAnchor ?: page.previewAnchor
    val foldedVisible =
        if (anchor == PreviewAnchor.BOTTOM) {
            footerAnimated.coerceIn(PreviewMinVisible, PreviewFoldedMax)
        } else {
            PreviewMinVisible
        }
    val contentPx = with(density) { (measured ?: PreviewHeight).toPx() }
    val windowPx = with(density) { (window - statusBar).coerceAtLeast(0.dp).toPx() }
    // De una página a otra la vista recorre el Inicio, del reloj al pie, en vez de cambiar de golpe.
    val anchorShown by animateFloatAsState(
        targetValue = if (anchor == PreviewAnchor.BOTTOM) 1f else 0f,
        animationSpec = AlisioMotion.line(),
        label = "settings-anchor"
    )
    val maxCollapse =
        with(density) { (window - statusBar - foldedVisible).coerceAtLeast(0.dp).toPx() }
    val collapse = remember { mutableFloatStateOf(0f) }
    val limit by rememberUpdatedState(maxCollapse)
    // Cuenta los arrastres del dedo en el cuerpo: revealPreview no vuelve a plegar si ha habido alguno.
    val drags = remember { mutableIntStateOf(0) }
    val bodyScroll = remember { SheetCollapse(collapse, drags) { limit } }
    // Al llegar a una opción de una página con miniatura, la hoja se pliega a la vez que la página
    // la busca: queda sitio para la fila y la miniatura sigue enseñando lo que cambia.
    val folding = focus != null && page.hasPreview && !returning
    LaunchedEffect(page) {
        if (lastPage != page) {
            collapses[lastPage] = collapse.floatValue
            lastPage = page
        }
        val mark = drags.intValue
        val saved = if (returning) collapses[page] else null
        val target = saved?.coerceIn(0f, limit) ?: if (folding) limit else 0f
        if (folding && saved == null) withFrameNanos {}
        if (drags.intValue == mark && collapse.floatValue != target) {
            animate(collapse.floatValue, target, animationSpec = AlisioMotion.standard()) { value, _ ->
                if (drags.intValue == mark) collapse.floatValue = value
            }
        }
    }
    LaunchedEffect(page) {
        // Lo que pidió la página anterior no vale para esta.
        while (revealRequests.tryReceive().isSuccess) {}
        // El plegado al que volver mientras dura un despliegue. Un toque dentro de él cancela el
        // anterior (collectLatest) con la miniatura ya abierta: leer collapse daría 0 y no se volvería
        // a plegar. Solo vale si el dedo no ha movido el cuerpo entretanto.
        var pending: Float? = null
        var pendingMark = 0
        try {
            revealRequests.receiveAsFlow().collectLatest { requested ->
                revealAnchor = requested
                val before = pending?.takeIf { drags.intValue == pendingMark } ?: collapse.floatValue
                val mark = drags.intValue
                pending = before
                pendingMark = mark
                // Desde donde está ahora y no desde [before]: con un toque repetido ya está abierta.
                animate(collapse.floatValue, 0f, animationSpec = AlisioMotion.standard()) { value, _ ->
                    collapse.floatValue =
                        value
                }
                delay(REVEAL_HOLD_MILLIS)
                // Con la miniatura entera a la vista las dos anclas colocan igual: cambiar aquí no salta.
                revealAnchor = null
                if (drags.intValue == mark && before > 0f) {
                    animate(0f, before.coerceAtMost(limit), animationSpec = AlisioMotion.standard()) { value, _ ->
                        collapse.floatValue = value
                    }
                }
                pending = null
            }
        } finally {
            revealAnchor = null
        }
    }
    val shown = with(density) { collapse.floatValue.coerceAtMost(maxCollapse).toDp() }

    Box(
        modifier
            .fillMaxSize()
            // La pantalla se queda los toques: no llegan al Inicio de debajo.
            .pointerInput(Unit) {}
    ) {
        if (window > 0.dp) {
            HomePreview(
                prefs = prefs,
                dock = dock,
                swipeOwners = swipeTargets.keys,
                sampleApp = sampleApp,
                notificationsGranted = access.notifications,
                glance = glance,
                modifier = Modifier.fillMaxWidth().height(window),
                notes = notes,
                onContentHeight = { content, bottom ->
                    measured = content
                    footer = bottom
                },
                musicLabel = musicApp?.label,
                musicIcon = musicApp?.icon,
                // Se lee al dibujar: el pliegue cambia en cada evento del dedo.
                contentOffset = {
                    previewOffset(contentPx, windowPx - collapse.floatValue.coerceAtMost(maxCollapse), anchorShown)
                },
                scene = previewScene.takeIf { page == SettingsDestination.SCENES },
                carDock = carDock,
                nightDock = nightDock,
                hints = hints,
                // En Ahora y en Escenas lo que cambia es la placa de Ahora: al plegar queda entera a la vista.
                footerWithNow = page == SettingsDestination.NOW || page == SettingsDestination.SCENES
            )
        }
        // El Inicio se funde con la página en vez de cortarse contra una hoja.
        val ground = AlisioTokens.Background
        if (window > 0.dp) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(
                            0,
                            (window - PreviewFade - collapse.floatValue.coerceAtMost(maxCollapse).toDp()).roundToPx()
                        )
                    }
                    .height(PreviewFade)
                    .background(
                        Brush.verticalGradient(
                            0f to ground.copy(alpha = 0f),
                            0.45f to ground.copy(alpha = 0.36f),
                            0.8f to ground.copy(alpha = 0.88f),
                            1f to ground
                        )
                    )
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = (window - shown).coerceAtLeast(0.dp))
                .background(AlisioTokens.Background)
                .navigationBarsPadding()
                // Con el teclado abierto al escribir, el final de la página sigue siendo alcanzable.
                .imePadding()
                .nestedScroll(bodyScroll)
        ) {
            // Sin ventana, el cuerpo llega arriba del todo y deja libre la barra de estado.
            Spacer(Modifier.height((statusBar - window).coerceAtLeast(0.dp)))
            AnimatedContent(
                targetState = page,
                transitionSpec = { AlisioMotion.pageChange(rise) },
                label = "settings-page"
            ) { shown ->
                // Atrás desde una subpágina la baja con el dedo y deja quieta la miniatura de arriba.
                BackFollowLayer(back, shown) {
                    // Una página que vuelve con su desplazamiento no salta otra vez a su opción.
                    val restored = remember(shown) { scrolls.containsKey(shown) }
                    // La llegada es de esta entrada a la página: la que sale conserva la suya.
                    val anchors = remember(shown) { SettingAnchors(focus.takeUnless { restored || shown != page }) }
                    SettingAnchorScope(anchors, onOpenFocus) {
                        Column(Modifier.fillMaxSize()) {
                            val cover = shown == SettingsDestination.COVER
                            val scroll = remember(shown) { scrolls.getOrPut(shown) { ScrollState(0) } }
                            val searchScroll = remember(shown, searchOpen) { ScrollState(0) }
                            val showSearchResults = searchOpen && searchQuery.isNotBlank() && shown == page
                            Header(
                                title = stringResource(shown.title()),
                                backLabel =
                                    stringResource(if (cover) R.string.settings_close else R.string.appmenu_back),
                                onBack = {
                                    if (searchOpen) {
                                        searchOpen = false
                                        searchQuery = ""
                                    } else if (cover) {
                                        onClose()
                                    } else {
                                        onBack()
                                    }
                                },
                                actions = {
                                    RoundIconButton(
                                        icon = if (searchOpen) R.drawable.ic_close else R.drawable.ic_search,
                                        description =
                                            stringResource(
                                                if (searchOpen) {
                                                    R.string.settings_search_close
                                                } else {
                                                    R.string.settings_search_open
                                                }
                                            ),
                                        tint = AlisioTokens.Text,
                                        onClick = {
                                            searchOpen = !searchOpen
                                            if (!searchOpen) searchQuery = ""
                                        }
                                    )
                                    DefaultsAction(shown, settings)
                                }
                            )
                            AnimatedContent(
                                targetState = showSearchResults,
                                transitionSpec = { AlisioMotion.contentChange() },
                                modifier = Modifier.weight(1f),
                                label = "settings-search-body"
                            ) { showingResults ->
                                if (showingResults) {
                                    val matches =
                                        remember(searchQuery, settingIndexItems) {
                                            search(settingIndexItems, searchQuery, Usage.NONE)
                                                .mapNotNull { it.item.payload as? Target.AlisioSettings }
                                                .filter { it.page != SettingsDestination.COVER || it.focus != null }
                                        }
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .fadingEdges(searchScroll, ground)
                                            .verticalScroll(searchScroll)
                                            .padding(horizontal = AlisioTokens.Outset)
                                            .padding(bottom = PageBottom)
                                    ) {
                                        if (matches.isEmpty()) {
                                            Note(stringResource(R.string.settings_search_empty))
                                        } else {
                                            SettingsBlock {
                                                matches.forEach { target ->
                                                    ItemRow(
                                                        title = AnnotatedString(target.label),
                                                        leadingIcon = target.page.icon(),
                                                        subtitle = target.section,
                                                        onClick = {
                                                            collapses[page] = collapse.floatValue
                                                            val focusId = target.focus
                                                            if (focusId != null) {
                                                                onOpenFocus(focusId)
                                                            } else {
                                                                onNavigate(target.page)
                                                            }
                                                            if (target.page == page) {
                                                                searchOpen = false
                                                                searchQuery = ""
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .fadingEdges(scroll, ground)
                                            .verticalScroll(scroll)
                                            .padding(horizontal = AlisioTokens.Outset)
                                            .padding(bottom = PageBottom)
                                    ) {
                                        when (shown) {
                                            SettingsDestination.COVER ->
                                                CoverPage(context, zones, backup, gemini, home, onNavigate)

                                            SettingsDestination.LOOK -> LookPage(context, home, onWallpaper, wallpaper)

                                            SettingsDestination.ICONS -> IconsPage(context, home)

                                            SettingsDestination.HOME -> HomePage(context, home, gemini, onOpenGemini)

                                            SettingsDestination.NOW -> NowPage(context, home, gemini, onOpenGemini)

                                            SettingsDestination.DOCK -> DockPage(context, home)

                                            SettingsDestination.GESTURES -> GesturesPage(context)

                                            SettingsDestination.GEMINI -> GeminiPage(context, gemini)

                                            SettingsDestination.SEARCH ->
                                                SearchPage(context, contacts, home, gemini, onOpenGemini)

                                            SettingsDestination.ZONES ->
                                                ZonesPage(context, zones, home, gemini, onOpenGemini)

                                            SettingsDestination.PERMISSIONS -> PermissionsPage(context)

                                            SettingsDestination.SCENES ->
                                                ScenesPage(context, home, zones, previewScene) {
                                                    previewScene = it
                                                }

                                            SettingsDestination.TODAY ->
                                                TodayPage(context, home, gemini, onOpenFocus, onOpenGemini)
                                        }
                                    }
                                }
                            }
                            AnimatedVisibility(
                                visible = searchOpen && shown == page,
                                enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                                exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
                            ) {
                                val searchFocus = remember { FocusRequester() }
                                LaunchedEffect(Unit) { searchFocus.requestFocus() }
                                PillTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = stringResource(R.string.settings_search_hint),
                                    leadingIcon = R.drawable.ic_search,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .background(AlisioTokens.Background)
                                            .padding(horizontal = AlisioTokens.Outset, vertical = 10.dp)
                                            .focusRequester(searchFocus)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** El nombre de cada página: su título y, en la portada, el de su fila. */
internal fun SettingsDestination.title(): Int = when (this) {
    SettingsDestination.COVER -> R.string.settings_title
    SettingsDestination.LOOK -> R.string.settings_appearance
    SettingsDestination.ICONS -> R.string.settings_icons
    SettingsDestination.HOME -> R.string.settings_home
    SettingsDestination.NOW -> R.string.settings_now
    SettingsDestination.DOCK -> R.string.settings_dock
    SettingsDestination.GESTURES -> R.string.settings_gestures
    SettingsDestination.GEMINI -> R.string.settings_gemini_page
    SettingsDestination.SEARCH -> R.string.settings_search
    SettingsDestination.ZONES -> R.string.settings_zones
    SettingsDestination.PERMISSIONS -> R.string.settings_permissions
    SettingsDestination.SCENES -> R.string.settings_scenes
    SettingsDestination.TODAY -> R.string.settings_today_panel
}

/**
 * Cabecera fija de una página: volver, su título y, al final, sus acciones ([actions], «De serie»),
 * que no se van al desplazar.
 */
@Composable
private fun Header(title: String, backLabel: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    val style = MaterialTheme.typography.headlineLarge
    Row(
        Modifier.fillMaxWidth().padding(start = HeaderStart, end = AlisioTokens.Edge, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIconButton(R.drawable.ic_arrow_back, backLabel, AlisioTokens.Text, onBack)
        Spacer(Modifier.width(HeaderGap))
        Text(
            text = title,
            style = style,
            color = AlisioTokens.Text,
            maxLines = 1,
            autoSize =
                TextAutoSize.StepBased(
                    minFontSize = style.fontSize * TITLE_MIN_SCALE,
                    maxFontSize = style.fontSize,
                    stepSize = style.fontSize * TITLE_STEP_SCALE
                ),
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        actions()
    }
}
