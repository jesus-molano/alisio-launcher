package dev.jesusmolano.alisio.feature.home

import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.TouchTrace
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.AiCandidate
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.rankActiveAi
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.day.dayBriefParts
import dev.jesusmolano.alisio.core.dock.MAX_DOCK_SLOTS
import dev.jesusmolano.alisio.core.dock.stackSwipeOwner
import dev.jesusmolano.alisio.core.gesture.Candidate
import dev.jesusmolano.alisio.core.gesture.GestureThresholds
import dev.jesusmolano.alisio.core.gesture.Haptic
import dev.jesusmolano.alisio.core.gesture.HomeAction
import dev.jesusmolano.alisio.core.gesture.HomeGesture
import dev.jesusmolano.alisio.core.gesture.HomeGestureArbiter
import dev.jesusmolano.alisio.core.gesture.StartArea
import dev.jesusmolano.alisio.core.gesture.gestureOptionsFor
import dev.jesusmolano.alisio.core.lock.encodeLockTarget
import dev.jesusmolano.alisio.core.media.nowRepeatsMusicPiece
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.core.notify.unreadShown
import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.DayPhase
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.now.WhySubject
import dev.jesusmolano.alisio.core.now.focusSlot
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.scene.NightNow
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.withoutRedundantAlarm
import dev.jesusmolano.alisio.core.today.foodDeliveryAppFor
import dev.jesusmolano.alisio.core.today.isExpensesApp
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.appmenu.AppActions
import dev.jesusmolano.alisio.feature.appmenu.AppUsage
import dev.jesusmolano.alisio.feature.appmenu.DockPlacement
import dev.jesusmolano.alisio.feature.appmenu.SlotActions
import dev.jesusmolano.alisio.feature.appmenu.rememberAppMenuSheetParts
import dev.jesusmolano.alisio.feature.people.contact
import dev.jesusmolano.alisio.feature.people.openContact
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.clipboardText
import dev.jesusmolano.alisio.feature.search.clipboardTextKey
import dev.jesusmolano.alisio.feature.search.copyToClipboard
import dev.jesusmolano.alisio.feature.search.insertEvent
import dev.jesusmolano.alisio.feature.search.openCalendar
import dev.jesusmolano.alisio.feature.search.openClip
import dev.jesusmolano.alisio.feature.search.openPlayStoreApp
import dev.jesusmolano.alisio.feature.search.openRoute
import dev.jesusmolano.alisio.feature.search.searchHint
import dev.jesusmolano.alisio.feature.today.EditNoteSheet
import dev.jesusmolano.alisio.feature.zones.ZonesViewModel
import dev.jesusmolano.alisio.feature.zones.zoneMove
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.DarkStatusIcons
import dev.jesusmolano.alisio.ui.components.FooterBottom
import dev.jesusmolano.alisio.ui.components.ImageTarget
import dev.jesusmolano.alisio.ui.components.LocalPickImage
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.SheetHeaderContent
import dev.jesusmolano.alisio.ui.components.SheetStepContent
import dev.jesusmolano.alisio.ui.components.ThreadCorner
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.blockInput
import dev.jesusmolano.alisio.ui.components.liveLookFor
import dev.jesusmolano.alisio.ui.components.nightDim
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.wallpaperVeil
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAccent
import dev.jesusmolano.alisio.ui.theme.LocalAnimationsOn
import dev.jesusmolano.alisio.ui.theme.LocalCalm
import dev.jesusmolano.alisio.ui.theme.LocalHomeNightDim
import java.time.ZoneId
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Rutas que comparten un solo [AlisioSheet] en Inicio para que pasar de una pila a su editor o al
 * Interior de una app no cierre ni vuelva a abrir la ventana ni parpadee el velo.
 */
private sealed interface HomeSheetRoute {
    data class Stack(val position: Int) : HomeSheetRoute

    data class SwipeStack(val owner: String) : HomeSheetRoute

    data class EditSwipeStack(val owner: String) : HomeSheetRoute

    data class AppMenu(val menu: MenuTarget) : HomeSheetRoute

    data class Slot(val position: Int) : HomeSheetRoute
}

private sealed interface HomeNoteSheet {
    data object New : HomeNoteSheet

    data class Edit(val note: HomeNote) : HomeNoteSheet
}

/**
 * La app cuyo Interior se abre: [slot] es su hueco del dock, o `null` si no sale del dock (una pila,
 * Trazo, Zonas o la barra). Con [startAtZone], la hoja empieza en el paso de elegir isla; con
 * [fromRecents] (Recientes de la barra), ofrece quitarla de ahí.
 */
private class MenuTarget(
    val key: String,
    val slot: Int?,
    val startAtZone: Boolean = false,
    val fromRecents: Boolean = false
)

/**
 * Interior de app que pide otra pantalla (la barra o Zonas) y abre el Inicio, que tiene la hoja.
 *
 * @param toZone empieza en el paso de elegir isla, para la acción «Mover a otra isla» de Zonas.
 * @param fromRecents la pide una fila de Recientes de la barra: la hoja ofrece «Quitar de Recientes».
 */
data class AppMenuRequest(val key: String, val toZone: Boolean = false, val fromRecents: Boolean = false)

/**
 * Inicio de §6: reloj y fecha arriba; abajo, el dock y la píldora de la barra. Cada hueco del dock
 * es una app o una pila con nombre; mantenerlo pulsado lo configura. Deslizar hacia arriba en una
 * zona vacía o tocar la píldora abre la barra. Trazo va en el borde derecho. Dos toques, deslizar
 * hacia abajo, mantener una zona vacía y pellizcar hacen lo elegido en `Prefs.gestureActions`; de
 * serie, bloquear y bajar las notificaciones (con el servicio de accesibilidad), los ajustes de
 * Alisio y Zonas.
 *
 * @param onGrantHomeRole pide ser la app de inicio; `null` si Alisio ya lo es.
 * @param onLockScreen bloquea la pantalla; `null` si no está el servicio de accesibilidad.
 * @param onShowNotifications baja las notificaciones; `null` en el mismo caso.
 * @param zones de dónde sale en qué isla está cada app, para «Mover a otra isla» del Interior de app.
 * @param homePresses sube cada vez que se pulsa «inicio» estando ya en Alisio; cierra las hojas abiertas.
 * @param menuRequest app cuyo Interior pide abrir otra pantalla (la barra o Zonas, al mantener una
 *   app); [onMenuRequestTaken] avisa de que ya se ha atendido.
 * @param searchOpen con la barra encima, Trazo se retira: su índice seguiría recibiendo toques y
 *   quitándole al sistema el gesto atrás del borde derecho.
 * @param stage la línea que el Inicio comparte con Hoy, Zonas y la búsqueda; aquí se dice cómo se pinta.
 * @param covered si lo que hay encima no usa la línea (los ajustes, una pausa): se va con el Inicio.
 * @param beside si lo de encima es solo Hoy: el Inicio no se desvanece, queda a su lado.
 * @param onOpenSceneSettings abre los ajustes de Alisio en Escenas, desde la hoja de una escena.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeScreen(
    viewModel: HomeViewModel,
    zones: ZonesViewModel,
    onOpenZones: () -> Unit,
    homePresses: Int,
    searchOpen: Boolean,
    stage: ThreadStage,
    prefs: Prefs,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onGrantUsage: () -> Unit,
    onGrantHomeRole: (() -> Unit)?,
    onLockScreen: (() -> Unit)?,
    onShowNotifications: (() -> Unit)?,
    modifier: Modifier = Modifier,
    covered: Boolean = false,
    beside: Boolean = false,
    menuRequest: AppMenuRequest? = null,
    onMenuRequestTaken: () -> Unit = {},
    onOpenToday: () -> Unit = {},
    onOpenSceneSettings: () -> Unit = {},
    onOpenVoiceSearch: () -> Unit = onOpenSearch,
    recentsGuardActive: Boolean = false,
    onEnableRecentsGuard: (() -> Unit)? = null
) {
    val shortcuts by viewModel.shortcuts.collectAsStateWithLifecycle()
    val swipeTargets by viewModel.swipeTargets.collectAsStateWithLifecycle()
    val usageGranted by viewModel.usageGranted.collectAsStateWithLifecycle()
    val zonesState by zones.state.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val loadedDock by viewModel.dock.collectAsStateWithLifecycle()
    val dock = loadedDock.orEmpty()
    val nowView = viewModel.now.collectAsStateWithLifecycle()
    // Aquí solo la sugerencia: si ya está al día lo lee NowFade, y ese cambio (cada salida y vuelta
    // al Inicio) no recompone el Inicio entero.
    val nowSuggestion by remember { derivedStateOf { nowView.value.shown } }
    val nowFresh = remember { derivedStateOf { nowView.value.fresh } }
    val now = nowSuggestion?.takeIf { prefs.nowEnabled }
    val liveNow by viewModel.live.collectAsStateWithLifecycle()
    // Una app recién callada se va ya, sin esperar a que el servicio vuelva a mirar los avisos.
    val live = liveNow?.takeIf { prefs.nowEnabled && prefs.liveNow && it.packageName !in prefs.liveMuted }
    // El último mensaje sin contestar para abrir su chat; el ViewModel ya mira la opción y el candado.
    val message by viewModel.message.collectAsStateWithLifecycle()
    // La placa cuyo porqué se está leyendo, con cómo ocultarla y, si es aprendida, olvidarla.
    var explaining by remember { mutableStateOf<NowExplaining?>(null) }

    fun explain(
        subject: WhySubject,
        title: String,
        onHide: () -> Unit,
        onForget: (() -> Unit)? = null,
        onSilence: (() -> Unit)? = null
    ) {
        explaining = NowExplaining(subject, title, onHide, onForget, onSilence)
    }
    // Las placas de Ahora que no son la sugerencia; el ViewModel ya mira sus opciones al leerlas.
    val brief by viewModel.dayBrief.collectAsStateWithLifecycle()
    val briefParts = remember(brief) { brief?.let { dayBriefParts(it.facts) } }
    val dayLaterRead by viewModel.dayLater.collectAsStateWithLifecycle()
    val dayLater = dayLaterRead?.takeIf { prefs.dayPhasesOn() }
    val routeRead by viewModel.route.collectAsStateWithLifecycle()
    val route = routeRead?.takeIf { prefs.nowEnabled && prefs.nowRoute }
    val mainApps = remember(apps) { apps.orEmpty().filter { !it.hidden && it.user == Process.myUserHandle() } }
    val expensesApp =
        remember(mainApps) {
            mainApps.firstOrNull { isExpensesApp(it.component.packageName, it.label) }
        }
    val clipOfferRead by viewModel.clipOffer.collectAsStateWithLifecycle()
    val clipShown = clipOfferRead?.takeUnless { it is ClipOffer.Amount && expensesApp == null }
    val scene by viewModel.scene.collectAsStateWithLifecycle()
    // La placa de la noche, solo mientras dure la Noche y con las partes que sigan encendidas: apagar
    // una opción en los ajustes la quita sin esperar a otra vuelta. Si el resumen nocturno de Tu día ya
    // enseña esa misma alarma, se omite la alarma suelta pero se conserva el aviso de carga si hace falta.
    val nightPlate by viewModel.night.collectAsStateWithLifecycle()
    val coveredNightAlarm = dayLater?.takeIf { briefParts == null && it.phase == DayPhase.EVENING }?.alarmAt
    val nightShown =
        nightPlate?.takeIf { scene?.kind == SceneKind.NIGHT }?.now?.let {
            NightNow(it.alarmAt.takeIf { prefs.nightAlarm }, it.chargePercent.takeIf { prefs.nightCharge })
        }?.takeIf { it.alarmAt != null || it.chargePercent != null }
            ?.withoutRedundantAlarm(coveredNightAlarm)
    // Una sola placa en el sitio de Ahora (focusSlot): en curso > responder > ruta > la noche > lo
    // copiado > Tu día > la sugerencia. La escena Coche deja fuera lo copiado y Tu día.
    val availableSlots =
        buildSet {
            if (live != null) add(NowSlot.LIVE)
            if (message != null) add(NowSlot.REPLY)
            if (route != null) add(NowSlot.ROUTE)
            if (nightShown != null) add(NowSlot.NIGHT)
            if (clipShown != null) add(NowSlot.CLIP)
            if (briefParts != null || dayLater != null) add(NowSlot.DAY)
            if (now != null) add(NowSlot.HABIT)
        }
    // Con la placa ya al día y a la vista, una placa que llega después (un mensaje, lo copiado tras el
    // foco) no aparta a la que se ve: el pie y Trazo se moverían bajo el pulgar (DISENO §6.1). Espera a
    // la vuelta siguiente, cuando la placa vuelve a esperar invisible. La de ahora solo se va si deja
    // de existir (contestada, cerrada, acabada). El primer dibujo no espera.
    val heldSlot = remember { mutableStateOf<NowSlot?>(null) }
    val slotDrawn = remember { mutableStateOf(false) }
    val nextSlot = focusSlot(availableSlots, scene?.kind)
    val held = heldSlot.value
    // Sin placa a la vista, la que llega ocupa un hueco vacío y no aparta nada: el pie no se mueve. Así
    // lo copiado, que se lee al recibir el foco (después del primer dibujo), sale en esta vuelta y no en
    // la siguiente.
    val heldValid = held != null && held in availableSlots && focusSlot(setOf(held), scene?.kind) == held
    val slot = if (slotDrawn.value && nowFresh.value && heldValid) held else nextSlot
    SideEffect {
        heldSlot.value = slot
        slotDrawn.value = true
    }
    val nowPlaying by viewModel.player.collectAsStateWithLifecycle()
    val player = nowPlaying?.takeIf { prefs.playerEnabled }
    val lock by viewModel.lock.collectAsStateWithLifecycle()
    val concealedLabel = stringResource(R.string.hidden_lock_concealed)
    // La escena (leída arriba, con Ahora) solo cambia al volver al Inicio (HomeViewModel.scene); su
    // hoja dice por qué y deja salir.
    val carDock by viewModel.carDock.collectAsStateWithLifecycle()
    val nightDock by viewModel.nightDock.collectAsStateWithLifecycle()
    var sceneShown by remember { mutableStateOf(false) }
    // El alto que guarda el sitio de Ahora bajo el reproductor (ver el pie); se suelta al salir del Inicio.
    var reservedNow by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { reservedNow = 0 }
    val unread by viewModel.unread.collectAsStateWithLifecycle()
    // La calma de noche con su aspecto (MainActivity la fija); fuera de la escena Noche, null.
    val nightLook = LocalCalm.current
    // Lo sin leer de cada paquete que el dock enseña, con su punto o su número (prefs.unreadStyle).
    // De noche se quitan si así se eligió, igual que en Zonas.
    val dotsOn = prefs.unreadDots && nightLook?.hideDots != true
    val dockUnread =
        remember(unread, dotsOn, prefs.unreadMuted) {
            if (dotsOn) unreadShown(unread, prefs.unreadMuted) else emptyMap()
        }
    // «Atenuar el Inicio», ya con su fundido: lo anima MainActivity para que la miniatura de los ajustes
    // sepa cuánto lleva el Inicio de debajo.
    val nightDimAlpha = LocalHomeNightDim.current
    val unreadNumber = prefs.unreadStyle == UnreadStyle.COUNT
    val context = LocalContext.current
    val resources = LocalResources.current
    // Lo copiado en Ahora: Android solo deja leer el portapapeles con el foco; el texto solo se lee con una copia nueva.
    val windowInfo = LocalWindowInfo.current
    val clipWatched = prefs.nowEnabled && prefs.nowClip
    LaunchedEffect(clipWatched) {
        if (!clipWatched) return@LaunchedEffect
        snapshotFlow { windowInfo.isWindowFocused }.collect { focused ->
            if (focused) {
                viewModel.onClipboard(textKey = context.clipboardTextKey()) { context.clipboardText() }
            }
        }
    }
    // Ignorando si se ven: con «Ocultar la barra de estado» (MainActivity) el margen de arriba valdría
    // 0, la hora subiría hasta la cámara y todo el Inicio saltaría unos 40 dp cada vez que la barra
    // asoma al deslizar desde arriba.
    val bars = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
    val density = LocalDensity.current
    val undo = LocalUndo.current
    // La nota convertida se tacha ya con el Inicio en primer plano: el plazo de deshacer empieza a la vista.
    val strikeLifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(viewModel) {
        strikeLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.noteToStrike.filterNotNull().collect {
                viewModel.takeNoteToStrike()?.let { note ->
                    undo.show(resources.getString(R.string.undo_note_struck), viewModel.removeNote(note))
                }
            }
        }
    }
    val homeInk = rememberHomeInk(prefs, LocalAccent.current)
    val lightWallpaper = rememberLightWallpaper()
    // Alto real del pie (Ahora, reproductor, dock y píldora): el índice de Trazo acaba donde empieza.
    // Se mide en vez de sumar constantes porque el pie crece con la letra del sistema.
    var footerHeight by remember { mutableStateOf(0.dp) }
    // Con algo encima (Zonas, los ajustes, un trazo) el contenido del Inicio se retira: los velos de
    // esas pantallas dejan ver el fondo de pantalla, y el reloj y el dock asomarían detrás.
    var tracing by remember { mutableStateOf(false) }
    DarkStatusIcons(on = homeInk.isDark && !searchOpen && !tracing)
    val coverAlpha by animateFloatAsState(
        targetValue = if (covered) 0f else 1f,
        animationSpec = if (covered) AlisioMotion.exit() else AlisioMotion.standard(),
        label = "home-line-cover"
    )
    val searchOpenNow by rememberUpdatedState(searchOpen)
    // Al ir a Hoy el Inicio no se desvanece: se corre a un lado con el dedo.
    val hidden = (searchOpen && !beside) || tracing
    val contentAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        // Se va con la salida rápida: la pantalla que entra (screenEnter) espera a que casi no se vea.
        // Con Standard las dos se veían a la vez y la hora salía doble al abrir los ajustes.
        animationSpec = if (hidden) AlisioMotion.exit() else AlisioMotion.standard(),
        label = "home-content"
    )
    // Hoja única para huecos, pilas y menú Interior: evita parpadeos del velo al saltar entre ellas.
    var homeSheet by remember { mutableStateOf<HomeSheetRoute?>(null) }
    val dockSuggestions by viewModel.dockSuggestions.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val nanoStatus by viewModel.nanoStatus.collectAsStateWithLifecycle()
    val noteGemini by viewModel.noteGemini.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val timers by viewModel.timers.collectAsStateWithLifecycle()
    val photos = viewModel.photos.takeIf { prefs.contactPhotos }
    val liveApps = rememberLiveApps(apps, prefs.liveIcons)
    val liveLook = liveLookFor(prefs.iconStyle)
    // La persona favorita cuyos canales se enseñan, al mantener su cara.
    var channelsOf by remember { mutableStateOf<Person?>(null) }
    var homeNoteSheet by remember { mutableStateOf<HomeNoteSheet?>(null) }
    var homeSize by remember { mutableStateOf(IntSize.Zero) }
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(homePresses) {
        homeSheet = null
        channelsOf = null
        homeNoteSheet = null
        sceneShown = false
    }
    // La barra pide el Interior de una app que no está en el dock: se abre aquí, donde ya están sus
    // datos y sus acciones, como el de una app de una pila.
    LaunchedEffect(menuRequest) {
        if (menuRequest != null) {
            homeSheet =
                HomeSheetRoute.AppMenu(
                    MenuTarget(
                        menuRequest.key,
                        slot = null,
                        startAtZone = menuRequest.toZone,
                        fromRecents = menuRequest.fromRecents
                    )
                )
            onMenuRequestTaken()
        }
    }

    // Los detectores de gestos viven lo que vive la pantalla: leen siempre la orden de ahora.
    val lockScreen by rememberUpdatedState(onLockScreen)
    val showNotifications by rememberUpdatedState(onShowNotifications)
    val canLock = onLockScreen != null

    fun launchFailed(label: String) {
        undo.inform(resources.getString(R.string.app_launch_failed, label))
    }

    // Con una app, el fallo ofrece su ficha del sistema: ahí se ve si está desactivada o suspendida.
    fun appFailed(app: AppEntry) {
        undo.show(
            resources.getString(R.string.app_launch_failed, app.label),
            resources.getString(R.string.appmenu_quick_info)
        ) { viewModel.openAppInfo(app) }
    }

    fun launch(app: AppEntry) {
        if (!viewModel.launch(app)) appFailed(app)
    }

    // Lo que sale de una nota se confirma en su app: el editor del calendario o la pantalla del reloj
    // (skipUi = false), porque la nota no enseña antes la fecha ni la hora que se ha entendido. Con
    // «Tachar la nota al convertirla», solo se tacha si se abrió el editor o el reloj, y con deshacer.
    fun runNoteAgenda(note: HomeNote, command: AgendaCommand) {
        context.runNoteAgendaCommand(
            note = note,
            command = command,
            strikeOnConvert = prefs.noteStrikeOnConvert,
            strikeOnReturn = viewModel::strikeOnReturn,
            onFailed = ::launchFailed
        )
    }

    // Una pila propia se abre en su hoja (o en su editor si está vacía); un acceso fallido lleva a su app.
    fun launchSwipe(owner: String, target: SwipeTarget) {
        when (target) {
            is SwipeTarget.App -> if (!viewModel.launch(target.app)) appFailed(target.app)

            is SwipeTarget.Shortcut -> if (!viewModel.launch(target.shortcut)) appFailed(target.shortcut.app)

            is SwipeTarget.Stack ->
                homeSheet =
                    if (target.stack.isEmpty) {
                        HomeSheetRoute.EditSwipeStack(owner)
                    } else {
                        HomeSheetRoute.SwipeStack(owner)
                    }
        }
    }

    // Reanudar la música puede tardar hasta 1,5 s sin nada que ver: la vibración dice que el toque
    // ha llegado. La app solo se abre después si el Inicio sigue delante.
    fun playMusic(app: AppEntry) {
        AlisioHaptics.done(view)
        viewModel.playMusic(app, stillShown = { lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }) {
            appFailed(app)
        }
    }

    // Vaciar un hueco se hace al primer toque y se puede deshacer: vuelve su app o su pila entera.
    fun clearSlot(position: Int) {
        val message =
            resources.getString(
                if (dock.getOrNull(
                        position
                    ) is DockSlot.Stack
                ) {
                    R.string.undo_stack_removed
                } else {
                    R.string.undo_slot_cleared
                }
            )
        undo.show(message, viewModel.clearDockSlot(position))
    }

    // El arrastre de los huecos del dock: vive con el Inicio para que el orden pendiente de Room
    // sobreviva a que el dock se recomponga.
    val dockScope = rememberCoroutineScope()
    val dockDrag = remember { DockDragState(dockScope) }

    // Mover un hueco se guarda al soltar (o con la acción de TalkBack) y se puede deshacer. La barra
    // dice el puesto nuevo, que TalkBack lee: el foco va con el hueco y no basta con oírlo moverse.
    // Con un arrastre en marcha o un soltar pendiente no se mueve nada más: dos órdenes pendientes no
    // se componen ([DockDragState]). Solo el propio soltar ([dropped]) pasa con el suyo pendiente.
    fun moveSlot(from: Int, to: Int, dropped: Boolean = false): Boolean {
        if (!dropped && dockDrag.busy) return false
        val slot = dock.getOrNull(from) ?: return false
        if (to !in dock.indices || to == from) return false
        val message =
            when (slot) {
                DockSlot.Empty -> resources.getString(R.string.undo_dock_empty_moved, to + 1)
                is DockSlot.App -> resources.getString(R.string.undo_dock_moved, slot.app.label, to + 1)
                is DockSlot.Stack -> resources.getString(R.string.undo_dock_moved, slot.name, to + 1)
            }
        undo.show(message, viewModel.moveDockSlot(from, to))
        return true
    }

    /**
     * Contacta con una persona por su canal principal. Al dibujar su inicial ([direct] `false`) una
     * llamada se queda en el marcador, como con Enter: un trazo mal leído no debe llamar a nadie.
     */
    fun contactPerson(person: Person, direct: Boolean) {
        val channel = viewModel.channelsOf(person).firstOrNull()
        // Apuntar va dentro: con pausa o candado (WhatsApp), solo cuenta si al final se abre.
        val opened =
            channel != null &&
                viewModel.openChannel(channel) {
                    context.contact(person, channel, direct).also { if (it) viewModel.recordContact(person, channel) }
                }
        if (!opened) launchFailed(person.name)
    }

    // Una app oculta no se abre con un gesto: se saltaría el candado de las ocultas.
    val gestureApps = remember(apps) { apps.orEmpty().filterNot { it.hidden }.associateBy { it.key.toString() } }
    val gestureActions = prefs.gestureActions

    // Lo que hace cada gesto al ganar: deslizar arriba es fijo; el resto, lo que el dueño eligió
    // en Gestos. El detector vive lo que vive la pantalla: lee siempre la orden de ahora.
    val fire by rememberUpdatedState<(Candidate) -> Unit> { candidate ->
        when (candidate) {
            Candidate.SEARCH -> onOpenSearch()

            Candidate.TODAY -> onOpenToday()

            else -> {
                val chosen = HomeGesture.of(candidate)?.let { gestureActions[it] }
                when (chosen?.action) {
                    HomeAction.LOCK -> lockScreen?.invoke()

                    HomeAction.NOTIFICATIONS -> showNotifications?.invoke()

                    HomeAction.SEARCH -> onOpenSearch()

                    HomeAction.ZONES -> onOpenZones()

                    HomeAction.TODAY -> onOpenToday()

                    HomeAction.ASSISTANT ->
                        context.openAssistantGesture(
                            openFallback = {
                                gestureApps.values
                                    .firstOrNull { it.component.packageName == prefs.assistantPackage }
                                    ?.let(::launch) != null
                            },
                            onFailed = ::launchFailed
                        )

                    HomeAction.SETTINGS -> onOpenSettings()

                    HomeAction.APP -> chosen.app?.let(gestureApps::get)?.let(::launch)

                    HomeAction.NONE, null -> Unit
                }
            }
        }
    }
    val gestureOptions =
        gestureOptionsFor(
            gestureActions,
            canLock = canLock,
            canNotify = onShowNotifications != null,
            installed = gestureApps::containsKey
        ).copy(swipeRight = true)
    // La persiana propia solo asoma si deslizar abajo baja las notificaciones de verdad; con otra
    // acción, la hora sigue bajando como insinuación, pero no se finge una persiana.
    val swipeShowsShade = gestureActions.swipeDown.action == HomeAction.NOTIFICATIONS
    val viewConfiguration = LocalViewConfiguration.current
    val gestureThresholds =
        GestureThresholds.of(
            density = density.density,
            touchSlop = viewConfiguration.touchSlop,
            longPressMillis = viewConfiguration.longPressTimeoutMillis,
            doubleTapMillis = viewConfiguration.doubleTapTimeoutMillis
        )
    val arbiter = remember { HomeGestureArbiter(gestureOptions, gestureThresholds) }
    // Las opciones se leen al bajar el dedo: cambiarlas aquí no corta un gesto en curso.
    SideEffect {
        arbiter.options = gestureOptions
        arbiter.thresholds = gestureThresholds
    }
    val gestureScope = rememberCoroutineScope()
    val feedback = remember { GestureFeedback(gestureScope, stage) }
    val fingers = remember { HomeFingers() }
    val systemGestures = WindowInsets.systemGestures
    // La franja de arriba es del sistema también con la barra oculta: deslizar ahí la hace asomar.
    val statusBars = WindowInsets.statusBarsIgnoringVisibility

    Box(
        modifier
            .fillMaxSize()
            .wallpaperVeil(prefs.wallpaperDim.factor, lightWallpaper, clear = { homeInk.darkness })
            .nightDim(nightDimAlpha)
            .onSizeChanged { homeSize = it }
            // Buscar, notificaciones, mantener, dos toques y pellizcar comparten el centro: un solo
            // árbitro decide por intención cuál gana (docs/PLAN.md §11, «Gestos sin pisarse»). Trazo, el
            // dock y el reproductor se quedan antes sus propios gestos, salvo el pellizco: con dos dedos
            // el Inicio se queda el evento antes que ellos. Las opciones del árbitro ya son las de ahora
            // (SideEffect), y el detector guarda la primera lambda.
            .homeFingers(fingers) { arbiter.options.pinch && !searchOpenNow }
            .homeGestures(
                arbiter = arbiter,
                feedback = feedback,
                fingers = fingers,
                // Lee estados, no valores de esta composición: el detector guarda la primera lambda.
                paused = { searchOpenNow || tracing },
                areaOf = { at ->
                    val top = statusBars.getTop(density)
                    val bottom = homeSize.height - systemGestures.getBottom(density)
                    when {
                        at.y < top || at.y > bottom -> StartArea.SYSTEM
                        else -> StartArea.FREE
                    }
                },
                onHaptic = {
                    when (it) {
                        Haptic.COMMIT -> AlisioHaptics.threshold(view, true)
                        Haptic.RELEASE -> AlisioHaptics.threshold(view, false)
                        Haptic.NONE -> Unit
                    }
                },
                onFire = { candidate -> fire(candidate) }
            )
    ) {
        val glanceData by viewModel.glance.collectAsStateWithLifecycle()
        val musicApp by viewModel.musicApp.collectAsStateWithLifecycle()
        val musicPieceShown by viewModel.musicPieceShown.collectAsStateWithLifecycle()
        // Recordada: una pieza nueva en cada recomposición impediría saltarse ClockAndDate.
        val musicGlance =
            remember(musicApp) { musicApp?.let { app -> MusicGlance(app.label) { playMusic(app) } } }
        // Con el reproductor a la vista o «Reanudar» en Ahora, la pieza sería música repetida en Inicio.
        val nowOffersMusic =
            slot == NowSlot.HABIT &&
                now?.let { (suggestion, app) ->
                    nowRepeatsMusicPiece(
                        suggestion.rule,
                        app?.component?.packageName,
                        musicApp?.component?.packageName
                    )
                } == true
        val playerShown = player != null
        // Recordado por lo mismo: la app elegida para la hora, la fecha y el tiempo se abre como un icono.
        val appOpener = remember(apps) { HomeAppOpener(apps.orEmpty()) { viewModel.launch(it) } }
        val clockFigure = remember { ClockFigure() }
        val clockTop = bars.calculateTopPadding() + AlisioTokens.ClockTop
        // El pie crece y mengua con lo que tenga Ahora: su velo lo sigue sin dar un salto.
        val veilHeight = remember { Animatable(0.dp, Dp.VectorConverter) }
        LaunchedEffect(footerHeight) {
            if (veilHeight.value ==
                0.dp
            ) {
                veilHeight.snapTo(footerHeight)
            } else {
                veilHeight.animateTo(footerHeight, AlisioMotion.standard())
            }
        }
        val footerTop = { with(density) { homeSize.height - veilHeight.value.toPx() } }
        // Sin píldora la línea no acaba en el aire: sigue por debajo de la pantalla.
        val footLift = bars.calculateBottomPadding() + FooterBottom
        val threadLift by animateDpAsState(
            targetValue = if (prefs.showSearchPill) footLift else -ThreadBeyond,
            animationSpec = AlisioMotion.line(),
            label = "thread-lift"
        )
        // Los mismos desplazamientos llevan la hora, la búsqueda y la línea mientras dura un gesto.
        val clockOrigin by rememberUpdatedState {
            with(density) {
                val drop = feedback.of(Candidate.NOTIFICATIONS) * AlisioMotion.Rise.toPx()
                Offset(AlisioTokens.Edge.toPx(), clockTop.toPx() + drop)
            }
        }
        val restLine by rememberUpdatedState { with(density) { homeSize.height - threadLift.toPx() } }
        val searchLift by rememberUpdatedState { with(density) { AlisioMotion.Rise.toPx() } }
        val footerLine by rememberUpdatedState(footerTop)
        val searchY = {
            val held = restLine() - feedback.of(Candidate.SEARCH) * searchLift()
            if (stage.fieldLine > 0f) lerp(held, stage.fieldLine, stage.search.shown) else held
        }
        val pan = { stage.today.shown * homeSize.width }
        LaunchedEffect(homeSize, footLift, density) {
            stage.footLine = with(density) { homeSize.height - footLift.toPx() }
        }
        FooterVeil(
            top = footerTop,
            color = AlisioTokens.footerVeil(prefs.plateOpacity),
            modifier =
                Modifier.graphicsLayer {
                    alpha = contentAlpha * feedback.homeAlpha() * stage.homeLeft() * (1f - stage.today.shown)
                }
        )
        ClockAndDate(
            prefs = prefs,
            ink = homeInk,
            glance = glanceData,
            opener = appOpener,
            scene = scene?.kind,
            onScene = { sceneShown = true },
            music = musicGlance?.takeIf { musicPieceShown && !nowOffersMusic && !playerShown },
            notes = if (prefs.homeNotes) notes else emptyList(),
            onStrikeNote = { note ->
                undo.show(resources.getString(R.string.undo_note_struck), viewModel.removeNote(note))
            },
            onOpenLink = { if (!context.openNoteLink(it)) launchFailed(it) },
            onOpenFailed = ::launchFailed,
            onNoteAgenda = if (prefs.noteActions) ::runNoteAgenda else null,
            // La estrella solo sale con el interruptor y el modelo en el teléfono; Nano, solo al tocarla.
            onNoteGemini =
                if (prefs.noteGemini() && nanoStatus.availability == NanoAvailability.AVAILABLE) {
                    viewModel::understandNote
                } else {
                    null
                },
            onEditNote = if (prefs.homeNotes) ({ homeNoteSheet = HomeNoteSheet.Edit(it) }) else null,
            onAddNote = if (prefs.homeNotes) ({ homeNoteSheet = HomeNoteSheet.New }) else null,
            figure = clockFigure,
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    // La seña acaba donde empieza el pie, con el aire de una placa: las notas que no
                    // caben pasan a «+N» (NotesLine) y nunca quedan debajo de las placas. Hasta medir
                    // el pie se usa una cota inicial conservadora para evitar saltos en el primer frame.
                    .then(
                        if (homeSize.height > 0) {
                            val total = with(density) { homeSize.height.toDp() }
                            val free =
                                if (footerHeight > 0.dp) {
                                    total - footerHeight - AlisioTokens.PlateGap
                                } else {
                                    total * 0.55f
                                }
                            Modifier.heightIn(max = free.coerceAtLeast(0.dp))
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer {
                        alpha = contentAlpha * feedback.homeAlpha() * stage.homeLeft()
                        translationX = pan()
                        // La hora baja un poco con la persiana: soltar ya baja las notificaciones.
                        translationY = feedback.of(Candidate.NOTIFICATIONS) * AlisioMotion.Rise.toPx()
                    }
                    .padding(
                        top = clockTop,
                        start = AlisioTokens.Edge,
                        // La línea bajo la hora no llega al índice de Trazo: sus toques serían de él.
                        end = AlisioTokens.Edge + RailClearance
                    )
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer {
                    alpha = contentAlpha * feedback.homeAlpha() * stage.homeLeft()
                    translationX = pan()
                }
                .onSizeChanged { footerHeight = with(density) { it.height.toDp() } }
                .padding(bottom = bars.calculateBottomPadding() + FooterBottom)
        ) {
            // Ahora (o lo que está en curso) y el reproductor: con el coche o los auriculares el
            // reproductor va antes (playerFirst); al acabar la escena vuelve el orden de siempre.
            // En el sitio de Ahora va una sola placa (focusSlot): en curso > responder > ruta > lo
            // copiado > Tu día > la sugerencia. Tu día, la ruta y la sugerencia cambian con la misma
            // lectura al volver y esperan invisibles con ella (NowFade): el pie y el índice de Trazo
            // se mueven una sola vez, nunca bajo el pulgar.
            val sceneDock =
                when {
                    scene?.kind == SceneKind.CAR -> carDock
                    scene?.kind == SceneKind.NIGHT && prefs.nightDock -> nightDock
                    else -> emptyList()
                }.takeIf { it.isNotEmpty() }
            val hasDock = sceneDock != null || dock.isNotEmpty()
            val showPill = prefs.showSearchPill
            val playerFirst = scene?.kind.playerFirst()
            val nowGap = if ((!playerFirst && player != null) || hasDock || showPill) AlisioTokens.PlateGap else 0.dp
            val playerGap = if ((playerFirst && slot != null) || hasDock || showPill) AlisioTokens.PlateGap else 0.dp
            val nowBlock: @Composable ColumnScope.() -> Unit = {
                val pending = message
                // Lo que está en curso va antes que la sugerencia: es lo que importa en este momento.
                // Salida congelada con fundido (DISENO §6.1): bloquea toques y TalkBack mientras sale
                // y no anima altura en Ahora.
                var heldLive by remember { mutableStateOf(live) }
                var heldPending by remember { mutableStateOf(pending) }
                var heldRoute by remember { mutableStateOf(route) }
                var heldNightShown by remember { mutableStateOf(nightShown) }
                var heldClipShown by remember { mutableStateOf(clipShown) }
                var heldBriefParts by remember { mutableStateOf(briefParts) }
                var heldDayLater by remember { mutableStateOf(dayLater) }
                var heldNow by remember { mutableStateOf(now) }
                if (live != null) heldLive = live
                if (pending != null) heldPending = pending
                if (route != null) heldRoute = route
                if (nightShown != null) heldNightShown = nightShown
                if (clipShown != null) heldClipShown = clipShown
                if (briefParts != null) heldBriefParts = briefParts
                if (dayLater != null) heldDayLater = dayLater
                if (now != null) heldNow = now
                val renderSlot: @Composable (NowSlot, Boolean) -> Unit = { renderedSlot, exitingSlot ->
                    val activeLive = live.takeUnless { exitingSlot } ?: heldLive
                    val activePending = pending.takeUnless { exitingSlot } ?: heldPending
                    val activeRoute = route.takeUnless { exitingSlot } ?: heldRoute
                    val activeNight = nightShown.takeUnless { exitingSlot } ?: heldNightShown
                    val activeClip = clipShown.takeUnless { exitingSlot } ?: heldClipShown
                    val activeBrief = briefParts.takeUnless { exitingSlot } ?: heldBriefParts
                    val activeLater = dayLater.takeUnless { exitingSlot } ?: heldDayLater
                    val activeNow = now.takeUnless { exitingSlot } ?: heldNow
                    when (renderedSlot) {
                        NowSlot.LIVE -> if (activeLive != null) {
                            val activeLiveApp =
                                apps.orEmpty().firstOrNull {
                                    it.component.packageName == activeLive.packageName
                                }
                            val label = activeLiveApp?.label ?: activeLive.packageName
                            // Con el candado, una app oculta no se delata aquí: ni su nombre ni su icono.
                            val concealed =
                                lock.conceals(viewModel.lockTarget(activeLive.packageName, activeLive.user))
                            val shownLabel = if (concealed) concealedLabel else label
                            val hideLive = {
                                undo.show(
                                    resources.getString(R.string.undo_live_hidden),
                                    viewModel.hideLive(activeLive)
                                )
                            }
                            LiveCard(
                                live = activeLive,
                                appLabel = shownLabel,
                                icon = activeLiveApp?.icon?.takeUnless { concealed },
                                onOpen = {
                                    val opened =
                                        viewModel.openLive(activeLive, label, activeLiveApp?.icon) {
                                            context.sendLive(activeLive) ||
                                                (activeLiveApp != null && viewModel.launch(activeLiveApp))
                                        }
                                    if (!opened) launchFailed(label)
                                },
                                modifier = Modifier.padding(horizontal = AlisioTokens.Outset),
                                onDismiss = hideLive,
                                onExplain = {
                                    val mute = {
                                        undo.show(
                                            resources.getString(R.string.undo_live_muted, shownLabel),
                                            viewModel.muteLive(activeLive.packageName)
                                        )
                                    }
                                    explain(WhySubject.Live(shownLabel), activeLive.title, hideLive, onSilence = mute)
                                }
                            )
                        }

                        NowSlot.REPLY -> if (activePending != null) {
                            val messageApp =
                                apps.orEmpty().firstOrNull { it.component.packageName == activePending.packageName }
                            val label = messageApp?.label ?: activePending.packageName
                            val hideMessage = {
                                undo.show(
                                    resources.getString(R.string.undo_message_hidden),
                                    viewModel.dismissMessage(activePending)
                                )
                            }
                            MessageCard(
                                title = activePending.title,
                                appLabel = label,
                                text = activePending.text,
                                avatar = activePending.avatar,
                                appIcon = messageApp?.icon,
                                onOpen = {
                                    val opened =
                                        viewModel.openMessage(activePending, label, messageApp?.icon) {
                                            context.sendMessage(activePending) ||
                                                (messageApp != null && viewModel.launch(messageApp))
                                        }
                                    if (!opened) launchFailed(label)
                                },
                                onDismiss = hideMessage,
                                modifier = Modifier.padding(horizontal = AlisioTokens.Outset),
                                onExplain = {
                                    val exclude = {
                                        undo.show(
                                            resources.getString(R.string.undo_message_app_excluded, label),
                                            viewModel.excludeMessageApp(activePending.packageName)
                                        )
                                    }
                                    explain(
                                        WhySubject.Message(label),
                                        activePending.title,
                                        hideMessage,
                                        onSilence = exclude
                                    )
                                }
                            )
                        }

                        NowSlot.ROUTE -> if (activeRoute != null) {
                            val hideRoute = {
                                undo.show(resources.getString(R.string.undo_route_hidden), viewModel.dismissRoute())
                            }
                            NowFade(fresh = nowFresh) { fresh ->
                                RouteCard(
                                    event = activeRoute,
                                    clockFormat = prefs.clockFormat,
                                    enabled = fresh && !exitingSlot,
                                    onOpen = {
                                        if (!context.openRoute(activeRoute.location)) {
                                            launchFailed(activeRoute.location)
                                        }
                                    },
                                    onDismiss = hideRoute,
                                    onExplain = {
                                        explain(
                                            WhySubject.Route(activeRoute),
                                            activeRoute.title.ifBlank {
                                                resources.getString(R.string.glance_event_untitled)
                                            },
                                            hideRoute
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                                )
                            }
                        }

                        NowSlot.NIGHT -> if (activeNight != null) {
                            val alarm = nightPlate?.alarm
                            val hideNight = {
                                undo.show(resources.getString(R.string.undo_night_hidden), viewModel.dismissNight())
                            }
                            NowFade(fresh = nowFresh) { fresh ->
                                NightCard(
                                    night = activeNight,
                                    clockFormat = prefs.clockFormat,
                                    enabled = fresh && !exitingSlot,
                                    onOpen = {
                                        if (activeNight.alarmAt != null) {
                                            context.openAlarm(alarm, appOpener, prefs.clockApp)
                                        } else {
                                            context.openBatteryUsage()
                                        }
                                    },
                                    onDismiss = hideNight,
                                    onExplain = {
                                        explain(
                                            WhySubject.Night(activeNight),
                                            resources.getString(R.string.settings_scene_night),
                                            hideNight
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                                )
                            }
                        }

                        NowSlot.CLIP -> if (activeClip != null) {
                            val hideClip = {
                                undo.show(
                                    resources.getString(R.string.undo_clip_hidden),
                                    viewModel.closeClip(activeClip)
                                )
                            }
                            NowFade(fresh = nowFresh) { fresh ->
                                ClipCard(
                                    offer = activeClip,
                                    clockFormat = prefs.clockFormat,
                                    enabled = fresh && !exitingSlot,
                                    onOpen = {
                                        val opened =
                                            when (activeClip) {
                                                is ClipOffer.Place -> context.openClip(
                                                    ClipContent.Address(activeClip.address),
                                                    ""
                                                )

                                                is ClipOffer.Event -> context.insertEvent(
                                                    activeClip.event,
                                                    ZoneId.systemDefault()
                                                )

                                                is ClipOffer.Amount ->
                                                    expensesApp?.let { viewModel.launch(it) } ?: false
                                            }
                                        if (opened) {
                                            viewModel.closeClip(activeClip)
                                        } else {
                                            launchFailed(resources.getString(R.string.now_clip))
                                        }
                                    },
                                    onDismiss = hideClip,
                                    onExplain = {
                                        val title =
                                            when (activeClip) {
                                                is ClipOffer.Place -> activeClip.address
                                                is ClipOffer.Event -> activeClip.event.title
                                                is ClipOffer.Amount -> activeClip.display
                                            }
                                        explain(WhySubject.Clip(activeClip), title, hideClip)
                                    },
                                    modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                                )
                            }
                        }

                        NowSlot.DAY -> if (activeBrief != null) {
                            val hideBrief = {
                                undo.show(
                                    resources.getString(R.string.undo_day_brief_hidden),
                                    viewModel.dismissDayBrief()
                                )
                            }
                            NowFade(fresh = nowFresh) { fresh ->
                                DayBriefCard(
                                    parts = activeBrief,
                                    clockFormat = prefs.clockFormat,
                                    enabled = fresh && !exitingSlot,
                                    line = brief?.line?.takeIf { prefs.dayBriefNano() },
                                    onOpen = {
                                        if (!context.openCalendar()) {
                                            launchFailed(resources.getString(R.string.search_calendar_app))
                                        }
                                    },
                                    onDismiss = hideBrief,
                                    onLongPress = {
                                        explain(
                                            WhySubject.Day(null),
                                            resources.getString(R.string.settings_day_brief),
                                            hideBrief
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                                )
                            }
                        } else if (activeLater != null) {
                            val hideLater = {
                                undo.show(
                                    resources.getString(R.string.undo_day_later_hidden),
                                    viewModel.dismissDayLater()
                                )
                            }
                            NowFade(fresh = nowFresh) { fresh ->
                                DayLaterCard(
                                    later = activeLater,
                                    clockFormat = prefs.clockFormat,
                                    enabled = fresh && !exitingSlot,
                                    onOpen = {
                                        if (!context.openCalendar()) {
                                            launchFailed(resources.getString(R.string.search_calendar_app))
                                        }
                                    },
                                    onDismiss = hideLater,
                                    onExplain = {
                                        explain(
                                            WhySubject.Day(activeLater),
                                            resources.getString(R.string.settings_day_brief),
                                            hideLater
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                                )
                            }
                        }

                        NowSlot.HABIT -> activeNow?.let { (suggestion, app) ->
                            val musicArt by viewModel.musicArt.collectAsStateWithLifecycle()
                            val resumesMusic = suggestion.rule == NowRule.MUSIC
                            val person =
                                if (suggestion.rule == NowRule.CALL_BACK) viewModel.callBackPerson(suggestion) else null
                            val personPhoto =
                                remember(person?.photoUri, photos) {
                                    mutableStateOf(person?.let { photos?.cached(it) })
                                }
                            LaunchedEffect(person?.photoUri, photos) {
                                if (person != null && personPhoto.value == null) {
                                    personPhoto.value = photos?.load(person)
                                }
                            }
                            val title = nowTitle(suggestion, app, person?.name)
                            val hideNow = {
                                undo.show(
                                    resources.getString(R.string.undo_now_hidden),
                                    viewModel.dismissNow(suggestion)
                                )
                            }
                            val mapsQuery =
                                stringResource(
                                    if (suggestion.appKey == NearbyKind.FUEL.id) {
                                        R.string.now_nearby_search_fuel
                                    } else {
                                        R.string.now_nearby_search_food
                                    }
                                )
                            val foodApp =
                                remember(mainApps, prefs.foodDeliveryApp) {
                                    val installed = mainApps.mapTo(HashSet()) { it.component.packageName }
                                    foodDeliveryAppFor(prefs.foodDeliveryApp, installed)?.let { pkg ->
                                        mainApps.firstOrNull { it.component.packageName == pkg }
                                    }
                                }
                            NowFade(fresh = nowFresh) { fresh ->
                                NowCard(
                                    enabled = fresh && !exitingSlot,
                                    suggestion = suggestion,
                                    app = app,
                                    art = app?.let { musicArt[it.component.packageName] }?.takeIf { resumesMusic },
                                    personName = person?.name,
                                    personPhoto = personPhoto.value,
                                    foodAppLabel = foodApp?.label,
                                    secondaryAction =
                                        if (suggestion.rule == NowRule.NEARBY &&
                                            suggestion.appKey == NearbyKind.FOOD.id &&
                                            foodApp != null
                                        ) {
                                            {
                                                val orderLabel =
                                                    stringResource(R.string.today_meal_order, foodApp.label)
                                                Chip(
                                                    label = foodApp.label,
                                                    appIcon = foodApp.icon,
                                                    contentDescription = orderLabel,
                                                    enabled = fresh && !exitingSlot,
                                                    onClick = { launch(foodApp) }
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    onOpen = {
                                        when {
                                            suggestion.rule == NowRule.NEARBY ->
                                                if (!context.openNearby(suggestion, mapsQuery)) launchFailed(title)

                                            person != null ->
                                                if (context.contact(person, Channel.CALL)) {
                                                    viewModel.recordContact(person, Channel.CALL)
                                                } else {
                                                    launchFailed(person.name)
                                                }

                                            app == null -> launchFailed(title)

                                            resumesMusic -> playMusic(app)

                                            else -> launch(app)
                                        }
                                    },
                                    onDismiss = hideNow,
                                    onExplain = {
                                        val forget =
                                            if (app != null &&
                                                suggestion.rule.learned &&
                                                !(resumesMusic && suggestion.device != null)
                                            ) {
                                                {
                                                    undo.show(
                                                        resources.getString(R.string.undo_now_forgotten, app.label),
                                                        viewModel.forgetNow(suggestion)
                                                    )
                                                }
                                            } else {
                                                null
                                            }
                                        val silence =
                                            if (app != null && suggestion.rule.silenceable) {
                                                {
                                                    undo.show(
                                                        resources.getString(R.string.undo_now_silenced),
                                                        viewModel.silenceNow(suggestion)
                                                    )
                                                }
                                            } else {
                                                null
                                            }
                                        explain(
                                            WhySubject.Suggested(suggestion, title),
                                            title,
                                            hideNow,
                                            forget,
                                            silence
                                        )
                                    },
                                    modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                                )
                            }
                        }
                    }
                }
                AnimatedContent(
                    targetState = slot,
                    transitionSpec = {
                        (fadeIn(AlisioMotion.standard()) togetherWith fadeOut(AlisioMotion.exit())) using null
                    },
                    contentAlignment = Alignment.BottomStart,
                    label = "now-slot"
                ) { shownSlot ->
                    val exitingSlot = shownSlot != slot
                    Box(if (exitingSlot) Modifier.blockInput() else Modifier) {
                        Column {
                            if (shownSlot != null) {
                                renderSlot(shownSlot, exitingSlot)
                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                            }
                        }
                    }
                }
            }
            val playerBlock: @Composable ColumnScope.() -> Unit = {
                // DISENO §2: el reproductor anima su alto (solo él) y desliza fuera antes de ocultarse.
                var lastPlayer by remember { mutableStateOf(player) }
                if (player != null) lastPlayer = player
                AnimatedVisibility(
                    visible = player != null,
                    enter = fadeIn(AlisioMotion.standard()) +
                        expandVertically(AlisioMotion.standard(), expandFrom = Alignment.Bottom),
                    exit = fadeOut(AlisioMotion.exit()) +
                        shrinkVertically(AlisioMotion.standard(), shrinkTowards = Alignment.Bottom)
                ) {
                    val playing = lastPlayer ?: return@AnimatedVisibility
                    val playingApp = apps.orEmpty().firstOrNull { it.component.packageName == playing.packageName }
                    // Igual que En curso: con el candado, el reproductor no dice qué app oculta suena.
                    val concealed =
                        lock.conceals(
                            playingApp?.let { viewModel.lockTarget(it) }
                                ?: viewModel.lockTarget(playing.packageName, null)
                        )
                    val leaving = player == null
                    // Mientras se desvanece, la placa ya no es de ninguna sesión: no atiende toques.
                    Column(if (leaving) Modifier.blockInput() else Modifier) {
                        PlayerBar(
                            player = if (concealed) playing.copy(appLabel = concealedLabel) else playing,
                            appIcon = playingApp?.icon?.takeUnless { concealed },
                            // Por la lista de apps siempre que se pueda: así la apertura cuenta en el historial.
                            onOpen = { if (playingApp != null) launch(playingApp) else viewModel.openPlayerApp() },
                            onToggle = viewModel::togglePlayback,
                            onNext = viewModel::skipToNext,
                            onHide = {
                                // Apartarlo sonando también pausa: el deshacer lo dice y lo reanuda.
                                val text =
                                    if (playing.playing) {
                                        R.string.undo_player_paused_hidden
                                    } else {
                                        R.string.undo_player_hidden
                                    }
                                undo.show(resources.getString(text), viewModel.hidePlayer())
                            },
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset),
                            visible = !leaving,
                            onAudioOutput = {
                                context.openAudioOutput(playing.packageName) {
                                    undo.inform(resources.getString(R.string.player_audio_output_failed))
                                }
                            }
                        )
                        if (playerGap > 0.dp) Spacer(Modifier.height(playerGap))
                    }
                }
            }
            // Fuera de la rama: si la escena acaba con el Inicio delante, la rama deja de componerse y
            // el alto guardado seguiría ahí cuando la escena vuelva sin pasar por ON_STOP.
            LaunchedEffect(playerFirst) { if (!playerFirst) reservedNow = 0 }
            if (playerFirst) {
                playerBlock()
                // Con el reproductor encima, el sitio de Ahora queda entre él y el dock: si su placa se va
                // (contestada, acabada, oculta) el reproductor bajaría bajo el pulgar. Mientras el Inicio
                // está a la vista, el sitio guarda el alto mayor que ha tenido; al salir se suelta. En el
                // orden de siempre no hace falta: Ahora va encima y al irse no mueve nada de lo de abajo.
                val reserving = player != null
                LaunchedEffect(reserving) { if (!reserving) reservedNow = 0 }
                Column(
                    Modifier
                        .onSizeChanged { if (reserving) reservedNow = maxOf(reservedNow, it.height) }
                        .heightIn(min = with(density) { (if (reserving) reservedNow else 0).toDp() }),
                    verticalArrangement = Arrangement.Bottom
                ) { nowBlock() }
            } else {
                nowBlock()
                playerBlock()
            }
            // Con más huecos los iconos encogen para caber de filo a filo; sin huecos no hay dock.
            val iconSize = rememberDockIconSize(sceneDock?.size ?: dock.size)
            val animationsOn = LocalAnimationsOn.current
            if (loadedDock == null) {
                Spacer(Modifier.height(86.dp))
                if (showPill) Spacer(Modifier.height(AlisioTokens.PlateGap))
            } else {
                Crossfade(
                    targetState = sceneDock != null,
                    animationSpec = AlisioMotion.standard(),
                    label = "home-dock-switch"
                ) { isSceneDock ->
                    if (isSceneDock && sceneDock != null) {
                        Column {
                            SceneDockRow(
                                apps = sceneDock,
                                iconSize = iconSize,
                                showLabel = prefs.dockLabels,
                                unread = dockUnread,
                                unreadNumber = unreadNumber,
                                plate = prefs.dockPlate,
                                onLaunch = ::launch,
                                // Sin posición: el Interior no ofrece las acciones de un hueco que no es del dock.
                                onMenu = {
                                    homeSheet =
                                        HomeSheetRoute.AppMenu(MenuTarget(it.key.toString(), slot = null))
                                },
                                appIcon = { app ->
                                    if (prefs.liveIcons) {
                                        LiveAppIcon(app, iconSize, liveApps, liveLook, nowPlaying, timers)
                                    } else {
                                        AppIcon(app.icon, iconSize)
                                    }
                                }
                            )
                            if (showPill) Spacer(Modifier.height(AlisioTokens.PlateGap))
                        }
                    } else if (dock.isNotEmpty()) {
                        dockDrag.animated = animationsOn
                        val identities = dock.map { it.identity() }
                        // El dock ya trae el orden del último soltar: desde aquí los huecos se cuentan en su sitio nuevo.
                        val settled = dockDrag.expected == identities
                        val currentSettled by rememberUpdatedState(settled)
                        // Un solo efecto espera el orden nuevo con su plazo: si llega, el plazo ya no corre y no
                        // puede dejarlo todo a cero en mitad de las animaciones de asentar.
                        LaunchedEffect(dockDrag.expected) {
                            if (dockDrag.expected == null) return@LaunchedEffect
                            val arrived =
                                withTimeoutOrNull(DOCK_SETTLE_TIMEOUT_MILLIS) {
                                    snapshotFlow { currentSettled }.first { it }
                                }
                            if (arrived != null) dockDrag.settle() else dockDrag.giveUp()
                        }
                        val keys = dock.compositionKeys()
                        val moveLeft = stringResource(R.string.dock_move_left)
                        val moveRight = stringResource(R.string.dock_move_right)
                        Column {
                            DockRow(plate = prefs.dockPlate) {
                                dock.forEachIndexed { position, slot ->
                                    key(keys[position]) {
                                        val dragged = dockDrag.isDragged(position, settled)
                                        val scale by animateFloatAsState(
                                            targetValue = if (dragged && dockDrag.lifted) DOCK_DRAG_SCALE else 1f,
                                            animationSpec = AlisioMotion.follow(),
                                            label = "dock-drag-scale"
                                        )
                                        val itemModifier =
                                            Modifier
                                                .width(dockCellWidth(iconSize))
                                                // El que se arrastra pasa por encima de los demás.
                                                .zIndex(if (dragged) 1f else 0f)
                                                .onPlaced {
                                                    if (position < MAX_DOCK_SLOTS) {
                                                        dockDrag.centers[position] =
                                                            it.positionInParent().x + it.size.width / 2f
                                                    }
                                                }
                                        val layer =
                                            Modifier.graphicsLayer {
                                                translationX = dockDrag.offsetOf(position, settled)
                                                translationY = if (dragged) dockDrag.liftY else 0f
                                                scaleX = scale
                                                scaleY = scale
                                            }
                                        val handler =
                                            object : DockDragHandler {
                                                // Con la barra abierta los toques son suyos; con un hueco no hay orden.
                                                override fun lift(): Boolean =
                                                    !searchOpen && dockDrag.start(position, dock.size)

                                                override fun drag(dx: Float, lift: Float) {
                                                    if (dockDrag.drag(dx, lift)) AlisioHaptics.step(view)
                                                }

                                                override fun release(dropped: Boolean) {
                                                    if (!dropped) {
                                                        dockDrag.cancel()
                                                        return
                                                    }
                                                    val (from, to) = dockDrag.drop(identities) ?: return
                                                    AlisioHaptics.done(view)
                                                    moveSlot(from, to, dropped = true)
                                                }
                                            }
                                        // TalkBack mueve de uno en uno, sin arrastre; en los extremos no hay acción.
                                        val actions =
                                            listOfNotNull(
                                                CustomAccessibilityAction(moveLeft) {
                                                    moveSlot(position, position - 1)
                                                }.takeIf { position > 0 },
                                                CustomAccessibilityAction(moveRight) {
                                                    moveSlot(position, position + 1)
                                                }.takeIf { position < dock.lastIndex }
                                            )
                                        val showLabel = prefs.dockLabels
                                        when (slot) {
                                            DockSlot.Empty ->
                                                DockItem(
                                                    label = "",
                                                    description = stringResource(R.string.dock_empty_description),
                                                    onClick = { homeSheet = HomeSheetRoute.Slot(position) },
                                                    onLongClick = { homeSheet = HomeSheetRoute.Slot(position) },
                                                    clickLabel = stringResource(R.string.dock_empty_action),
                                                    longClickLabel = stringResource(R.string.dock_slot_menu),
                                                    // Un hueco vacío no tiene nombre que enseñar.
                                                    showLabel = false,
                                                    drag = handler,
                                                    actions = actions,
                                                    layer = layer,
                                                    iconSize = iconSize,
                                                    modifier = itemModifier
                                                ) { VectorTileIcon(R.drawable.ic_add, size = iconSize) }

                                            is DockSlot.App -> {
                                                // Con los gestos apagados el destino sigue guardado, pero el icono no lo anuncia.
                                                val owner = slot.app.key.toString()
                                                val target = swipeTargets[owner]?.takeIf { prefs.dockGestures }
                                                DockItem(
                                                    label = slot.app.label,
                                                    description = null,
                                                    onClick = { launch(slot.app) },
                                                    onLongClick = {
                                                        homeSheet = HomeSheetRoute.AppMenu(MenuTarget(owner, position))
                                                    },
                                                    longClickLabel = stringResource(R.string.dock_app_menu),
                                                    showLabel = showLabel,
                                                    unread = unreadCountFor(
                                                        listOf(slot.app.component.packageName),
                                                        dockUnread
                                                    ),
                                                    unreadNumber = unreadNumber,
                                                    onPlate = prefs.dockPlate,
                                                    swipe = target?.let {
                                                        DockSwipe(it.label, it) { launchSwipe(owner, it) }
                                                    },
                                                    drag = handler,
                                                    actions = actions,
                                                    layer = layer,
                                                    iconSize = iconSize,
                                                    modifier = itemModifier
                                                ) {
                                                    if (prefs.liveIcons) {
                                                        LiveAppIcon(
                                                            slot.app,
                                                            iconSize,
                                                            liveApps,
                                                            liveLook,
                                                            nowPlaying,
                                                            timers
                                                        )
                                                    } else {
                                                        AppIcon(slot.app.icon, iconSize)
                                                    }
                                                }
                                            }

                                            is DockSlot.Stack -> {
                                                val owner = stackSwipeOwner(position)
                                                val target = swipeTargets[owner]?.takeIf { prefs.dockGestures }
                                                DockItem(
                                                    label = slot.name,
                                                    description = null,
                                                    onClick = {
                                                        homeSheet =
                                                            if (slot.isEmpty) {
                                                                HomeSheetRoute.Slot(position)
                                                            } else {
                                                                HomeSheetRoute.Stack(position)
                                                            }
                                                    },
                                                    onLongClick = { homeSheet = HomeSheetRoute.Slot(position) },
                                                    longClickLabel = stringResource(R.string.dock_slot_menu),
                                                    showLabel = showLabel,
                                                    unread = unreadCountFor(
                                                        slot.apps.map { it.component.packageName },
                                                        dockUnread
                                                    ),
                                                    unreadNumber = unreadNumber,
                                                    onPlate = prefs.dockPlate,
                                                    swipe = target?.let {
                                                        DockSwipe(it.label, it) { launchSwipe(owner, it) }
                                                    },
                                                    drag = handler,
                                                    actions = actions,
                                                    layer = layer,
                                                    iconSize = iconSize,
                                                    modifier = itemModifier
                                                ) { StackSlotIcon(slot, iconSize) }
                                            }
                                        }
                                    }
                                }
                            }
                            if (showPill) Spacer(Modifier.height(AlisioTokens.PlateGap))
                        }
                    }
                }
            }
            if (showPill) {
                val appOpenings by viewModel.appOpenings.collectAsStateWithLifecycle()
                val nowMillis = rememberNow().toInstant().toEpochMilli()
                val assistant =
                    remember(prefs.assistantPackage, mainApps, appOpenings, nowMillis) {
                        val candidates =
                            mainApps.map { AiCandidate(it.component.packageName, it.label, it.key.toString()) }
                        rankActiveAi(candidates, appOpenings, nowMillis, prefs.assistantPackage).firstOrNull()?.label
                            ?: context.appLabel(prefs.assistantPackage)
                    }
                SearchPill(
                    searchHint(assistant),
                    onOpenSearch,
                    Modifier
                        .padding(horizontal = AlisioTokens.Outset)
                        // El texto va siempre sobre su línea: con el dedo hasta el umbral y, al soltar, hasta
                        // el campo de la búsqueda, que lo releva en el mismo sitio.
                        .graphicsLayer { translationY = searchY() - restLine() },
                    onVoiceClick = onOpenVoiceSearch
                )
            }
        }

        // Una app oculta no sale en Trazo: solo se llega a ella buscando su nombre.
        val sections = remember(apps) { apps.orEmpty().filterNot { it.hidden }.toSections { it.label } }
        // El índice no pasa de la esquina donde la línea de la hora empieza a bajar: con el pie alto
        // las letras se juntan en vez de cruzarla.
        val railTop by remember(clockTop, density) {
            derivedStateOf { clockTop + with(density) { clockFigure.baseline.toDp() } + ThreadCorner + RailLineGap }
        }
        // Al abrir la barra el índice se desvanece con el resto del Inicio en vez de quitarse de golpe,
        // y sale de la composición al acabar. Mientras tanto los toques son de la barra, que va encima.
        val traceAlpha by animateFloatAsState(
            targetValue = if (searchOpen && !beside) 0f else 1f,
            animationSpec = if (searchOpen && !beside) AlisioMotion.exit() else AlisioMotion.standard(),
            label = "trace-rail"
        )
        // Con Hoy al lado se va andando con el Inicio, y sale de la composición cuando ya no se ve.
        val arriving by remember(stage) { derivedStateOf { stage.today.value < 1f } }
        if (!searchOpen || (if (beside) arriving else traceAlpha > 0f)) {
            Box(
                Modifier.matchParentSize().graphicsLayer {
                    alpha = traceAlpha
                    translationX = pan()
                }
            ) {
                Trace(
                    sections = sections,
                    mode = prefs.traceRail,
                    railTop = railTop,
                    // El índice en reposo acaba donde empieza el pie; durante el trazo baja sobre él.
                    railBottom = footerHeight + AlisioTokens.PlateGap,
                    onLaunch = ::launch,
                    // Sin la opción, Trazo no marca la app al quedarse quieto: soltar siempre la abre.
                    onMenu =
                        if (prefs.traceHoldMenu) {
                            { app: AppEntry ->
                                homeSheet = HomeSheetRoute.AppMenu(MenuTarget(app.key.toString(), slot = null))
                            }
                        } else {
                            null
                        },
                    onOpenZones = onOpenZones,
                    pressedFingers = { fingers.pressed },
                    onTracing = {
                        if (it) TouchTrace.mark("trazo")
                        tracing = it
                    },
                    leaving = searchOpen,
                    unread = dockUnread,
                    unreadNumber = unreadNumber,
                    closeSignal = homePresses,
                    thread = stage.trace,
                    ink = homeInk
                )
            }
        }
        // Los velos de Hoy, Zonas y la búsqueda van aquí, bajo la línea y sobre un Inicio que se va.
        val searchGround = if (prefs.searchVeil) AlisioTokens.SearchVeil else AlisioTokens.Background
        StageVeil(
            stage,
            today = AlisioTokens.ZonesVeil,
            zones = AlisioTokens.zonesGround(prefs.zonesPlateOpacity()),
            ground = searchGround
        )
        val scene =
            remember(stage, homeInk, clockFigure) {
                HomeThreadScene(
                    figure = clockFigure,
                    ink = homeInk,
                    clockOrigin = { clockOrigin() },
                    searchY = { restLine() - feedback.of(Candidate.SEARCH) * searchLift() },
                    footerTop = { footerLine() },
                    stage = stage
                )
            }
        SideEffect {
            stage.alpha = { coverAlpha * feedback.homeAlpha() }
            stage.homeLine = scene.searchY
            stage.viewportHeight = homeSize.height.toFloat()
            stage.ink = homeInk
            stage.undo.query = { stage.undoContext(density) }
            stage.painter = { shadow -> drawHomeThread(scene, shadow) }
        }
        // La persiana propia: la de verdad es del sistema y no se puede enseñar a medias.
        NotificationsShade(progress = { if (swipeShowsShade) feedback.of(Candidate.NOTIFICATIONS) else 0f })
    }

    RetainedSheet(value = channelsOf) { person, visible, onHidden ->
        FavoriteChannelsSheet(
            person = person,
            channels = remember(person) { viewModel.channelsOf(person) },
            onContact = { channel ->
                channelsOf = null
                val opened =
                    viewModel.openChannel(channel) {
                        context.contact(person, channel).also { if (it) viewModel.recordContact(person, channel) }
                    }
                if (!opened) launchFailed(person.name)
            },
            onOpenContact = {
                channelsOf = null
                if (!context.openContact(person)) launchFailed(person.name)
            },
            onCopyNumber = person.phone?.let { phone ->
                {
                    channelsOf = null
                    context.copyToClipboard(phone)
                    undo.inform(resources.getString(R.string.person_number_copied))
                }
            },
            onDismiss = { channelsOf = null },
            visible = visible,
            onHidden = onHidden
        )
    }

    RetainedSheet(value = homeNoteSheet) { sheet, visible, onHidden ->
        when (sheet) {
            is HomeNoteSheet.Edit ->
                EditNoteSheet(
                    note = sheet.note,
                    onSave = { newText ->
                        homeNoteSheet = null
                        viewModel.updateNote(sheet.note, newText)?.let { restore ->
                            undo.show(resources.getString(R.string.undo_note_updated), restore)
                        }
                    },
                    onDismiss = { homeNoteSheet = null },
                    visible = visible,
                    onHidden = onHidden
                )

            HomeNoteSheet.New ->
                EditNoteSheet(
                    note = null,
                    onSave = { newText ->
                        homeNoteSheet = null
                        viewModel.addNote(newText)?.let { restore ->
                            undo.show(resources.getString(R.string.undo_note_added), restore)
                        }
                    },
                    onDismiss = { homeNoteSheet = null },
                    visible = visible,
                    onHidden = onHidden
                )
        }
    }

    RetainedSheet(value = noteGemini) { state, visible, onHidden ->
        NoteAgendaSheet(
            state = state,
            onRun = { note, command ->
                viewModel.closeNoteGemini()
                runNoteAgenda(note, command)
            },
            onRetry = viewModel::understandNote,
            onDismiss = viewModel::closeNoteGemini,
            visible = visible,
            onHidden = onHidden
        )
    }

    RetainedSheet(value = scene?.takeIf { sceneShown }) { shown, visible, onHidden ->
        SceneSheet(
            scene = shown,
            prefs = prefs,
            onExit = {
                sceneShown = false
                // Salir vale hasta la próxima conexión o la próxima noche: un toque de más se deshace aquí.
                viewModel.dismissScene()?.let { restore ->
                    undo.show(
                        resources.getString(R.string.undo_scene_left, resources.getString(shown.kind.reason())),
                        restore
                    )
                }
            },
            onSettings = {
                sceneShown = false
                onOpenSceneSettings()
            },
            onDismiss = { sceneShown = false },
            visible = visible,
            onHidden = onHidden
        )
    }

    RetainedSheet(value = explaining) { shown, visible, onHidden ->
        val close = { explaining = null }
        NowWhySheet(
            subject = shown.subject,
            title = shown.title,
            clockFormat = prefs.clockFormat,
            // Se cierra antes para que se vea la barra de deshacer.
            onHide = {
                close()
                shown.onHide()
            },
            onForget = shown.onForget?.let { forget ->
                {
                    close()
                    forget()
                }
            },
            onSilence = shown.onSilence?.let { silence ->
                {
                    close()
                    silence()
                }
            },
            onDismiss = close,
            visible = visible,
            onHidden = onHidden
        )
    }

    val defaultStackName = stringResource(R.string.stack_default_name)
    val look = rememberAppLook(viewModel)
    val pickImage = LocalPickImage.current
    var heldHomeSheet by remember { mutableStateOf<HomeSheetRoute?>(null) }
    if (homeSheet != null) heldHomeSheet = homeSheet
    val currentHomeSheet by rememberUpdatedState(homeSheet)
    val shownRoute = homeSheet ?: heldHomeSheet
    // HashMap plano (sin estado de snapshot): escribir durante la composición no relanza recomposiciones.
    val partsCache = remember { HashMap<HomeSheetRoute, StackSheetParts>() }
    if (heldHomeSheet == null && partsCache.isNotEmpty()) partsCache.clear()
    if (shownRoute != null) {
        val liveParts: StackSheetParts? =
            when {
                homeSheet == null -> null

                shownRoute is HomeSheetRoute.Stack -> {
                    val position = shownRoute.position
                    val stack = dock.getOrNull(position) as? DockSlot.Stack
                    if (stack == null) {
                        LaunchedEffect(shownRoute) { if (currentHomeSheet == shownRoute) homeSheet = null }
                        null
                    } else {
                        val resolved = stack.toResolved()
                        StackSheetParts(
                            onDismiss = { homeSheet = null },
                            onBack = null,
                            expanded = false,
                            dismissFromContent = true,
                            header = { StackSheetHeader(resolved) { homeSheet = HomeSheetRoute.Slot(position) } },
                            body = {
                                StackSheetBody(
                                    stack = resolved,
                                    onLaunch = {
                                        homeSheet = null
                                        launch(it)
                                    },
                                    onLaunchShortcut = {
                                        homeSheet = null
                                        if (!viewModel.launch(it)) launchFailed(it.label)
                                    },
                                    shortcutIcon = viewModel::shortcutIcon,
                                    onMenu = {
                                        homeSheet = HomeSheetRoute.AppMenu(MenuTarget(it.key.toString(), slot = null))
                                    },
                                    unread = dockUnread,
                                    unreadNumber = unreadNumber
                                )
                            }
                        )
                    }
                }

                shownRoute is HomeSheetRoute.SwipeStack -> {
                    val owner = shownRoute.owner
                    val stack = (swipeTargets[owner] as? SwipeTarget.Stack)?.stack
                    if (stack == null) {
                        LaunchedEffect(shownRoute) { if (currentHomeSheet == shownRoute) homeSheet = null }
                        null
                    } else {
                        StackSheetParts(
                            onDismiss = { homeSheet = null },
                            onBack = null,
                            expanded = false,
                            dismissFromContent = true,
                            header = { StackSheetHeader(stack) { homeSheet = HomeSheetRoute.EditSwipeStack(owner) } },
                            body = {
                                StackSheetBody(
                                    stack = stack,
                                    onLaunch = {
                                        homeSheet = null
                                        launch(it)
                                    },
                                    onLaunchShortcut = {
                                        homeSheet = null
                                        if (!viewModel.launch(it)) launchFailed(it.label)
                                    },
                                    shortcutIcon = viewModel::shortcutIcon,
                                    onMenu = {
                                        homeSheet = HomeSheetRoute.AppMenu(MenuTarget(it.key.toString(), slot = null))
                                    },
                                    unread = dockUnread,
                                    unreadNumber = unreadNumber
                                )
                            }
                        )
                    }
                }

                shownRoute is HomeSheetRoute.EditSwipeStack -> {
                    val owner = shownRoute.owner
                    val stack = (swipeTargets[owner] as? SwipeTarget.Stack)?.stack
                    if (stack == null) {
                        LaunchedEffect(shownRoute) { if (currentHomeSheet == shownRoute) homeSheet = null }
                        null
                    } else {
                        rememberSwipeStackSheetParts(
                            owner = owner,
                            stack = stack,
                            apps = apps.orEmpty(),
                            actions = rememberSwipeStackActions(owner, viewModel),
                            onDismiss = { homeSheet = null }
                        )
                    }
                }

                shownRoute is HomeSheetRoute.AppMenu -> {
                    val menu = shownRoute.menu
                    val position = menu.slot
                    val app =
                        if (position != null) {
                            (dock.getOrNull(position) as? DockSlot.App)?.app?.takeIf { it.key.toString() == menu.key }
                        } else {
                            apps.orEmpty().firstOrNull { it.key.toString() == menu.key }
                        }
                    if (app == null) {
                        // La app se ha desinstalado o el hueco ha cambiado con la hoja abierta.
                        LaunchedEffect(shownRoute) { if (currentHomeSheet == shownRoute) homeSheet = null }
                        null
                    } else {
                        val menuParts =
                            rememberAppMenuSheetParts(
                                app = app,
                                apps = apps.orEmpty(),
                                shortcuts = shortcuts,
                                // El destino al deslizar es cosa de los iconos sueltos del dock: una app de una pila no lo tiene.
                                target = swipeTargets[app.key.toString()].takeIf { position != null },
                                gesturesEnabled = prefs.dockGestures && position != null,
                                usage = AppUsage(usageGranted, today = {
                                    viewModel.usageToday(app)
                                }, onGrant = onGrantUsage),
                                slot =
                                    position?.let {
                                        SlotActions(
                                            position = position,
                                            // Con un solo hueco no hay orden; con el arrastre del dock comparte moveSlot y su deshacer.
                                            move =
                                                if (dock.size > 1) {
                                                    DockPlacement(
                                                        slots = dock.size,
                                                        holds = { slot -> slot == position },
                                                        description = { slot ->
                                                            stringResource(
                                                                R.string.appmenu_dock_slot_at,
                                                                slot + 1,
                                                                dockSlotName(dock[slot])
                                                            )
                                                        },
                                                        icon = { slot, size -> DockSlotIcon(dock[slot], size) },
                                                        onPlace = { slot ->
                                                            // Se cierra para que se vea la barra de deshacer, que dice el puesto nuevo.
                                                            homeSheet = null
                                                            moveSlot(position, slot)
                                                        }
                                                    )
                                                } else {
                                                    null
                                                },
                                            onChangeApp = { homeSheet = HomeSheetRoute.Slot(position) },
                                            onMakeStack = {
                                                // Como en la hoja del hueco: se convierte y se pasa a elegir sus apps.
                                                viewModel.makeDockStack(position, defaultStackName)
                                                homeSheet = HomeSheetRoute.Slot(position)
                                            },
                                            onClear = {
                                                clearSlot(position)
                                                homeSheet = null
                                            }
                                        )
                                    },
                                // Desde Zonas, la barra o una pila, la app no tiene hueco propio: se le ofrecen todos.
                                dock =
                                    if (position == null && dock.isNotEmpty()) {
                                        DockPlacement(
                                            slots = dock.size,
                                            holds = { slot -> dock[slot].holds(app) },
                                            description = { slot ->
                                                stringResource(
                                                    R.string.appmenu_dock_slot_at,
                                                    slot + 1,
                                                    dockSlotName(dock[slot])
                                                )
                                            },
                                            icon = { slot, size -> DockSlotIcon(dock[slot], size) },
                                            onPlace = { slot ->
                                                // La hoja se cierra: el dock no se ve desde Zonas ni desde la barra, y
                                                // la barra de deshacer es la que dice dónde ha quedado la app.
                                                homeSheet = null
                                                when (val target = dock[slot]) {
                                                    // Una pila no se pisa: la app entra en ella.
                                                    is DockSlot.Stack -> {
                                                        viewModel.toggleInStack(slot, app)
                                                        undo.show(
                                                            resources.getString(
                                                                R.string.undo_stack_added,
                                                                app.label,
                                                                target.name
                                                            )
                                                        ) { viewModel.toggleInStack(slot, app) }
                                                    }

                                                    else ->
                                                        undo.show(
                                                            resources.getString(R.string.undo_dock_placed, app.label),
                                                            viewModel.setDockApp(slot, app)
                                                        )
                                                }
                                            }
                                        )
                                    } else {
                                        null
                                    },
                                onGrantHomeRole = onGrantHomeRole,
                                zones = zoneMove(zonesState, app) { zones.move(app, it) },
                                shortcutIcon = viewModel::shortcutIcon,
                                locked = encodeLockTarget(viewModel.lockTarget(app)) in prefs.lockedApps,
                                lockAvailable = remember { viewModel.hiddenLockAvailable() },
                                onToggleLock = { lockOn -> viewModel.setAppLocked(app, lockOn) },
                                paused = app.key.toString() in prefs.pausedApps,
                                onTogglePause = { pauseOn -> viewModel.setAppPaused(app, pauseOn) },
                                recentsGuardActive = recentsGuardActive,
                                onEnableRecentsGuard = onEnableRecentsGuard,
                                look = look,
                                onOpenShortcut = { shortcut ->
                                    homeSheet = null
                                    if (!viewModel.launch(shortcut)) appFailed(shortcut.app)
                                },
                                // La hoja se cierra: abierta taparía la barra de deshacer, que va en la ventana de abajo.
                                onUnpin = { shortcut ->
                                    homeSheet = null
                                    val restore = viewModel.unpinShortcut(shortcut)
                                    undo.show(resources.getString(R.string.undo_unpinned, shortcut.label), restore)
                                },
                                onSetTarget = { target ->
                                    val owner = app.key.toString()
                                    val replacingStack = swipeTargets[owner] is SwipeTarget.Stack
                                    val restore = viewModel.setSwipeTarget(owner, target)
                                    if (replacingStack) {
                                        undo.show(
                                            resources.getString(R.string.undo_stack_removed),
                                            restore
                                        )
                                    }
                                },
                                swipeStack =
                                    if (position != null) {
                                        rememberSwipeStackActions(app.key.toString(), viewModel)
                                    } else {
                                        null
                                    },
                                actions =
                                    AppActions(
                                        fromPlay = { viewModel.installedFromPlay(app) },
                                        onAppInfo = {
                                            homeSheet = null
                                            viewModel.openAppInfo(app)
                                        },
                                        onPlayStore = {
                                            homeSheet = null
                                            context.openPlayStoreApp(app.component.packageName)
                                        },
                                        onShare = {
                                            homeSheet = null
                                            viewModel.shareStoreLink(
                                                app,
                                                resources.getString(R.string.appmenu_share_title, app.label)
                                            )
                                        },
                                        onNotifications =
                                            if (viewModel.ownProfile(app)) {
                                                {
                                                    homeSheet = null
                                                    viewModel.openNotificationSettings(app)
                                                }
                                            } else {
                                                null
                                            }
                                    ),
                                // La hoja se cierra al pedirlo: si se cancela el diálogo, se vuelve al Inicio.
                                onUninstall =
                                    if (app.removal != Removal.NONE) {
                                        {
                                            homeSheet = null
                                            if (!viewModel.uninstall(app)) {
                                                // La ficha también deja desinstalar, o dice por qué no se puede.
                                                undo.show(
                                                    resources.getString(R.string.appmenu_uninstall_failed, app.label),
                                                    resources.getString(R.string.appmenu_quick_info)
                                                ) { viewModel.openAppInfo(app) }
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                onDismiss = { homeSheet = null },
                                startAtZone = menu.startAtZone,
                                // La hoja se cierra para que se vea la barra de deshacer; la barra sigue abierta debajo.
                                onRemoveRecent =
                                    if (menu.fromRecents) {
                                        {
                                            homeSheet = null
                                            undo.show(
                                                resources.getString(R.string.undo_recent_removed, app.label),
                                                viewModel.removeRecent(app)
                                            )
                                        }
                                    } else {
                                        null
                                    }
                            )
                        StackSheetParts(
                            onDismiss = menuParts.onDismiss,
                            onBack = menuParts.onBack,
                            expanded = true,
                            dismissFromContent = menuParts.dismissFromContent,
                            header = menuParts.header,
                            body = menuParts.body
                        )
                    }
                }

                shownRoute is HomeSheetRoute.Slot -> {
                    val position = shownRoute.position
                    val stackOwner = stackSwipeOwner(position)
                    val stackSwipeActions = rememberSwipeStackActions(stackOwner, viewModel)
                    rememberSlotSheetParts(
                        position = position,
                        slot = dock.getOrNull(position) ?: DockSlot.Empty,
                        apps = apps.orEmpty(),
                        shortcuts = shortcuts,
                        // Solo con el dock entero vacío: después, cada hueco se elige a mano.
                        fillWith = dockSuggestions.takeIf { dock.all { it == DockSlot.Empty } }.orEmpty(),
                        gesturesEnabled = prefs.dockGestures,
                        swipeTarget = swipeTargets[stackOwner],
                        shortcutIcon = viewModel::shortcutIcon,
                        onFill = {
                            undo.show(resources.getString(R.string.undo_dock_filled), viewModel.fillDock())
                            homeSheet = null
                        },
                        onPickApp = { app ->
                            val replaced = dock.getOrNull(position) is DockSlot.App
                            val restore = viewModel.setDockApp(position, app)
                            // Sustituir una app por otra también se puede deshacer; llenar un hueco vacío no lo necesita.
                            if (replaced) undo.show(resources.getString(R.string.undo_slot_replaced), restore)
                            homeSheet = null
                        },
                        onToggleInStack = { viewModel.toggleInStack(position, it) },
                        onMakeStack = { viewModel.makeDockStack(position, defaultStackName) },
                        onRenameStack = { viewModel.renameDockStack(position, it) },
                        onSetStackIcon = { icon, glyph -> viewModel.setStackIcon(position, icon, glyph) },
                        // La actividad pone la imagen al volver del selector, con la hoja de la pila aún abierta.
                        onPickStackImage = { pickImage(ImageTarget.Stack(position)) {} },
                        onReorderStack = { viewModel.reorderStack(position, it) },
                        onRemoveShortcut = { viewModel.removeFromStack(position, it) },
                        onSetSwipeTarget = { target ->
                            val replacingStack = swipeTargets[stackOwner] is SwipeTarget.Stack
                            val restore = viewModel.setSwipeTarget(stackOwner, target)
                            if (replacingStack) undo.show(resources.getString(R.string.undo_stack_removed), restore)
                        },
                        swipeStack = stackSwipeActions,
                        onClear = {
                            clearSlot(position)
                            homeSheet = null
                        },
                        onDismiss = { homeSheet = null }
                    )
                }

                else -> null
            }
        if (liveParts != null) partsCache[shownRoute] = liveParts
        val parts = liveParts ?: partsCache[shownRoute]
        if (parts != null) {
            // Mantiene `expanded = true` fijo para no recrear el SheetState entre rutas; las pilas
            // cortas siguen midiendo solo su contenido.
            AlisioSheet(
                onDismiss = parts.onDismiss,
                expanded = true,
                onBack = parts.onBack,
                dismissFromContent = parts.dismissFromContent,
                visible = homeSheet != null,
                onHidden = {
                    if (currentHomeSheet == null) {
                        heldHomeSheet = null
                        partsCache.clear()
                    }
                },
                header = {
                    SheetHeaderContent(shownRoute) { route ->
                        Column(Modifier.fillMaxWidth()) { (partsCache[route] ?: parts).header(this) }
                    }
                }
            ) {
                SheetStepContent(shownRoute, modifier = Modifier.weight(1f, fill = false)) { route ->
                    Column(Modifier.fillMaxWidth()) { (partsCache[route] ?: parts).body(this) }
                }
            }
        } else if (homeSheet == null) {
            LaunchedEffect(shownRoute) {
                if (currentHomeSheet == null) {
                    heldHomeSheet = null
                    partsCache.clear()
                }
            }
        }
    }
}

/** Lanza el asistente de voz del sistema o, si no hay ninguno asignado, la app asistente elegida. */
private fun Context.openAssistantGesture(openFallback: () -> Boolean, onFailed: (String) -> Unit) {
    val systemIntents =
        listOf(
            Intent(Intent.ACTION_VOICE_COMMAND).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    for (intent in systemIntents) {
        try {
            startActivity(intent)
            return
        } catch (_: RuntimeException) {}
    }
    if (!openFallback()) onFailed(getString(R.string.settings_assistant))
}

/** Abre el selector de salida de audio del sistema o, si no responde, los ajustes de Bluetooth. */
private fun Context.openAudioOutput(packageName: String, onFailed: () -> Unit) {
    val intents =
        listOf(
            Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
                .putExtra("package_name", packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    for (intent in intents) {
        try {
            startActivity(intent)
            return
        } catch (_: RuntimeException) {}
    }
    onFailed()
}
