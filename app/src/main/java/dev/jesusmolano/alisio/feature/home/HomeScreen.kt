package dev.jesusmolano.alisio.feature.home

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Process
import android.provider.AlarmClock
import android.text.format.DateFormat
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.TouchTrace
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.day.dayBriefParts
import dev.jesusmolano.alisio.core.dock.DOCK_ITEM_SPARE_DP
import dev.jesusmolano.alisio.core.dock.MAX_DOCK_SLOTS
import dev.jesusmolano.alisio.core.dock.dockIconSize
import dev.jesusmolano.alisio.core.draw.InitialPick
import dev.jesusmolano.alisio.core.draw.StrokePoint
import dev.jesusmolano.alisio.core.draw.pickByInitial
import dev.jesusmolano.alisio.core.draw.recognizeLetter
import dev.jesusmolano.alisio.core.gesture.Candidate
import dev.jesusmolano.alisio.core.gesture.GestureThresholds
import dev.jesusmolano.alisio.core.gesture.Haptic
import dev.jesusmolano.alisio.core.gesture.HomeAction
import dev.jesusmolano.alisio.core.gesture.HomeGesture
import dev.jesusmolano.alisio.core.gesture.HomeGestureArbiter
import dev.jesusmolano.alisio.core.gesture.StartArea
import dev.jesusmolano.alisio.core.gesture.gestureOptionsFor
import dev.jesusmolano.alisio.core.media.nowRepeatsMusicPiece
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.notify.unreadCountFor
import dev.jesusmolano.alisio.core.notify.unreadShown
import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.WhySubject
import dev.jesusmolano.alisio.core.now.focusSlot
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.search.filterByName
import dev.jesusmolano.alisio.core.search.moved
import dev.jesusmolano.alisio.core.text.takeGraphemes
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.DateStyle
import dev.jesusmolano.alisio.core.time.dateSkeleton
import dev.jesusmolano.alisio.data.ai.ReplySuggestion
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.apps.ShortcutEntry
import dev.jesusmolano.alisio.data.apps.toSections
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.home.StackIcon
import dev.jesusmolano.alisio.data.home.SwipeTarget
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.data.media.PendingMessage
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.appmenu.AppActions
import dev.jesusmolano.alisio.feature.appmenu.AppMenuSheet
import dev.jesusmolano.alisio.feature.appmenu.AppUsage
import dev.jesusmolano.alisio.feature.appmenu.DockPlacement
import dev.jesusmolano.alisio.feature.appmenu.SlotActions
import dev.jesusmolano.alisio.feature.people.contact
import dev.jesusmolano.alisio.feature.people.openContact
import dev.jesusmolano.alisio.feature.search.LocalNanoQuotaUntil
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.clipboardCopiedAt
import dev.jesusmolano.alisio.feature.search.clipboardImage
import dev.jesusmolano.alisio.feature.search.clipboardText
import dev.jesusmolano.alisio.feature.search.clipboardTextKey
import dev.jesusmolano.alisio.feature.search.insertEvent
import dev.jesusmolano.alisio.feature.search.openCalendar
import dev.jesusmolano.alisio.feature.search.openClip
import dev.jesusmolano.alisio.feature.search.openPlayStoreApp
import dev.jesusmolano.alisio.feature.search.openRoute
import dev.jesusmolano.alisio.feature.search.searchHint
import dev.jesusmolano.alisio.feature.search.setAlarm
import dev.jesusmolano.alisio.feature.zones.ZonesViewModel
import dev.jesusmolano.alisio.feature.zones.zoneMove
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ChipLine
import dev.jesusmolano.alisio.ui.components.ClockText
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.DrawTrail
import dev.jesusmolano.alisio.ui.components.FolderTileIcon
import dev.jesusmolano.alisio.ui.components.IconLabel
import dev.jesusmolano.alisio.ui.components.ImageTarget
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalPickImage
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SymbolTileField
import dev.jesusmolano.alisio.ui.components.SymbolTileIcon
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.TitleTextField
import dev.jesusmolano.alisio.ui.components.UnreadDot
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.clockAutoSize
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.liveLookFor
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.wallpaperVeil
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.LocalIconScale
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import kotlin.math.abs
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val DockIconSize = AlisioTokens.DockIconSize

// Ancho de un hueco del dock: el icono y un poco de aire a cada lado para que el nombre respire.
internal val DockItemWidth = DockIconSize + DOCK_ITEM_SPARE_DP.dp

// Lo que la hora, la fecha y su línea dejan libre a la derecha, además del filo: el ancho que toca
// el índice de Trazo, centrado a 24 dp del borde.
private val RailClearance = 28.dp
private val PillMinHeight = 56.dp
private val StackOrderRowMinHeight = 56.dp
private val DockHeight = 86.dp

// Recorrido hacia arriba sobre un icono del dock que abre su destino secundario.
private val SwipeOpenDrag = 40.dp
private val SwipeMaxLift = 14.dp
private const val SWIPE_LIFT_RATIO = 0.5f

private const val STACK_GLYPH_LENGTH = 2

// Plazo para deshacer una respuesta rápida antes de que salga; UndoState lo alarga con TalkBack.
private const val REPLY_UNDO_MILLIS = 4_000L
private const val TAG = "HomeScreen"

// La pila abierta: cuatro columnas de filo a filo, con sitio para el nombre bajo cada icono.
private const val STACK_COLUMNS = 4
private val StackCellWidth = DockIconSize + 24.dp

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
 * @param onOpenSceneSettings abre los ajustes de Alisio en Escenas, desde la hoja de una escena.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    zones: ZonesViewModel,
    onOpenZones: () -> Unit,
    homePresses: Int,
    searchOpen: Boolean,
    prefs: Prefs,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onGrantUsage: () -> Unit,
    onGrantHomeRole: (() -> Unit)?,
    onLockScreen: (() -> Unit)?,
    onShowNotifications: (() -> Unit)?,
    modifier: Modifier = Modifier,
    menuRequest: AppMenuRequest? = null,
    onMenuRequestTaken: () -> Unit = {},
    onOpenSceneSettings: () -> Unit = {},
    onOpenClip: (GeminiTask?) -> Unit = { onOpenSearch() }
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
    // El último mensaje sin contestar con sus respuestas; el ViewModel ya mira la opción y el candado.
    val message by viewModel.message.collectAsStateWithLifecycle()
    // La placa cuyo porqué se está leyendo, con cómo ocultarla y, si es aprendida, olvidarla.
    var explaining by remember { mutableStateOf<NowExplaining?>(null) }
    val why by viewModel.why.collectAsStateWithLifecycle()

    fun explain(
        subject: WhySubject,
        title: String,
        onHide: () -> Unit,
        onForget: (() -> Unit)? = null,
        onSilence: (() -> Unit)? = null
    ) {
        explaining = NowExplaining(subject, title, onHide, onForget, onSilence)
        // Mantener es un toque: con su opción, Gemini dice el porqué (nunca sin tocar).
        viewModel.explain(subject)
    }
    // Las placas de Ahora que no son la sugerencia; el ViewModel ya mira sus opciones al leerlas.
    val brief by viewModel.dayBrief.collectAsStateWithLifecycle()
    val briefParts = remember(brief) { brief?.let { dayBriefParts(it.facts) } }
    val dayLaterRead by viewModel.dayLater.collectAsStateWithLifecycle()
    val dayLater = dayLaterRead?.takeIf { prefs.dayPhasesOn() }
    val routeRead by viewModel.route.collectAsStateWithLifecycle()
    val route = routeRead?.takeIf { prefs.nowEnabled && prefs.nowRoute }
    val clipOfferRead by viewModel.clipOffer.collectAsStateWithLifecycle()
    val clipShown = clipOfferRead
    val scene by viewModel.scene.collectAsStateWithLifecycle()
    // Una sola placa en el sitio de Ahora (focusSlot): en curso > responder > ruta > lo copiado > Tu
    // día > la sugerencia. La escena Coche deja fuera lo copiado y Tu día.
    val availableSlots =
        buildSet {
            if (live != null) add(NowSlot.LIVE)
            if (message?.message != null) add(NowSlot.REPLY)
            if (route != null) add(NowSlot.ROUTE)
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
    var sceneShown by remember { mutableStateOf(false) }
    // El alto que guarda el sitio de Ahora bajo el reproductor (ver el pie); se suelta al salir del Inicio.
    var reservedNow by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { reservedNow = 0 }
    val unread by viewModel.unread.collectAsStateWithLifecycle()
    // Lo sin leer de cada paquete que el dock enseña, con su punto o su número (prefs.unreadStyle).
    val dockUnread =
        remember(unread, prefs.unreadDots, prefs.unreadMuted) {
            if (prefs.unreadDots) unreadShown(unread, prefs.unreadMuted) else emptyMap()
        }
    val unreadNumber = prefs.unreadStyle == UnreadStyle.COUNT
    val context = LocalContext.current
    val resources = LocalResources.current
    // Lo copiado en Ahora: Android solo deja leer el portapapeles con el foco. Cada vez que el Inicio lo
    // recupera se mira la descripción, que no avisa; el texto solo se lee con una copia nueva.
    val windowInfo = LocalWindowInfo.current
    // Con «Lo copiado en el Inicio» también se mira si hay una imagen, solo por su descripción.
    val clipWatched = prefs.nowEnabled && (prefs.nowClip || prefs.nowClipToolsOn())
    LaunchedEffect(clipWatched) {
        if (!clipWatched) return@LaunchedEffect
        snapshotFlow { windowInfo.isWindowFocused }.collect { focused ->
            if (focused) {
                viewModel.onClipboard(
                    textKey = context.clipboardTextKey(),
                    imageKey = context.clipboardImage()?.key,
                    copiedAt = context.clipboardCopiedAt(),
                    clockNow = System.currentTimeMillis()
                ) { context.clipboardText() }
            }
        }
    }
    // Ignorando si se ven: con «Ocultar la barra de estado» (MainActivity) el margen de arriba valdría
    // 0, la hora subiría hasta la cámara y todo el Inicio saltaría unos 40 dp cada vez que la barra
    // asoma al deslizar desde arriba.
    val bars = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
    val density = LocalDensity.current
    val undo = LocalUndo.current
    // Una respuesta que no ha salido (la app ya no la acepta): se avisa con «Abrir» la conversación.
    // El aviso espera en ReplySender si el plazo venció con el Inicio fuera de la vista.
    val currentApps by rememberUpdatedState(apps)
    LaunchedEffect(viewModel) {
        viewModel.replyFailures.collect { failed ->
            undo.show(resources.getString(R.string.reply_failed), resources.getString(R.string.reply_open)) {
                val app = currentApps.orEmpty().firstOrNull { it.component.packageName == failed.packageName }
                viewModel.openMessage(failed, app?.label ?: failed.title, app?.icon) {
                    context.sendMessage(failed) || (app != null && viewModel.launch(app))
                }
            }
        }
    }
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
    val lightWallpaper = rememberLightWallpaper()
    // Alto real del pie (Ahora, reproductor, dock y píldora): el índice de Trazo acaba donde empieza.
    // Se mide en vez de sumar constantes porque el pie crece con la letra del sistema.
    var footerHeight by remember { mutableStateOf(0.dp) }
    // Con algo encima (Zonas, los ajustes, un trazo) el contenido del Inicio se retira: los velos de
    // esas pantallas dejan ver el fondo de pantalla, y el reloj y el dock asomarían detrás.
    var tracing by remember { mutableStateOf(false) }
    val searchOpenNow by rememberUpdatedState(searchOpen)
    val contentAlpha by animateFloatAsState(
        targetValue = if (searchOpen || tracing) 0f else 1f,
        animationSpec = AlisioMotion.standard(),
        label = "home-content"
    )
    // Posición del hueco que se está configurando y de la pila abierta.
    var editing by remember { mutableStateOf<Int?>(null) }
    var openStack by remember { mutableStateOf<Int?>(null) }
    // La app cuyo Interior está abierto: una del dock o una de una pila.
    var appMenu by remember { mutableStateOf<MenuTarget?>(null) }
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
    // Dibujar una inicial: el rastro del dedo y lo que hay que elegir.
    val trail = remember { mutableStateListOf<Offset>() }
    var initialChoice by remember { mutableStateOf<InitialChoice?>(null) }
    // Dónde acaba la hora con su línea y sus notas: por encima de ahí no se dibuja.
    var clockBottom by remember { mutableFloatStateOf(0f) }
    var homeSize by remember { mutableStateOf(IntSize.Zero) }
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(homePresses) {
        editing = null
        openStack = null
        appMenu = null
        channelsOf = null
        initialChoice = null
        sceneShown = false
    }
    // La barra pide el Interior de una app que no está en el dock: se abre aquí, donde ya están sus
    // datos y sus acciones, como el de una app de una pila.
    LaunchedEffect(menuRequest) {
        if (menuRequest != null) {
            appMenu =
                MenuTarget(
                    menuRequest.key,
                    slot = null,
                    startAtZone = menuRequest.toZone,
                    fromRecents = menuRequest.fromRecents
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
        val opened =
            when (command) {
                is AgendaCommand.Event -> {
                    context.insertEvent(command, ZoneId.systemDefault()).also { inserted ->
                        if (inserted) return@also
                        // Sin editor de eventos, al menos el calendario, como en la barra (runAgenda). Toast
                        // y no la barra de Alisio: el aviso tiene que verse encima del calendario.
                        if (context.openCalendar()) {
                            Toast.makeText(
                                context,
                                resources.getString(R.string.search_event_failed),
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            launchFailed(resources.getString(R.string.search_calendar_app))
                        }
                    }
                }

                is AgendaCommand.Alarm -> {
                    val label = command.label.ifEmpty { null }
                    context.setAlarm(command.hour, command.minute, label, skipUi = false).also { set ->
                        if (!set) launchFailed(resources.getString(R.string.search_clock_app))
                    }
                }
            }
        // Se tacha al volver del editor: su deshacer contaría el plazo con el editor delante.
        if (opened && prefs.noteStrikeOnConvert) viewModel.strikeOnReturn(note)
    }

    // Un acceso directo que falla también lleva a la ficha de su app.
    fun launch(target: SwipeTarget) {
        if (viewModel.launch(target)) return
        when (target) {
            is SwipeTarget.App -> appFailed(target.app)
            is SwipeTarget.Shortcut -> appFailed(target.shortcut.app)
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

    fun openInitial(item: InitialItem) {
        when (item) {
            is InitialItem.App -> launch(item.app)
            is InitialItem.Contact -> contactPerson(item.person, direct = false)
        }
    }

    // Lo que hace un trazo al soltarlo: abre lo más usado con esa inicial o deja elegir si empatan.
    fun onStroke(points: List<Offset>) {
        val minSize = with(density) { MinLetterSize.toPx() }
        val letter = recognizeLetter(points.map { StrokePoint(it.x, it.y) }, minSize)
        // En el registro de gestos: el emulador no vibra y así se sabe qué letra se ha leído.
        Log.d(GESTURE_TAG, "letra leída: ${letter ?: "ninguna"}")
        if (letter == null) {
            // Un trazo que no es ninguna letra no hace nada, pero lo dice al dedo.
            AlisioHaptics.limit(view)
            return
        }
        val center = Offset(points.sumOf { it.x.toDouble() }.toFloat() / points.size, points.minOf { it.y })
        val items =
            apps.orEmpty().filterNot { it.hidden }.map(InitialItem::App) + people.map(InitialItem::Contact)
        when (val pick = pickByInitial(letter, items, { it.key }, { it.label }, viewModel.usageNow())) {
            null -> {
                AlisioHaptics.limit(view)
                initialChoice = InitialChoice(letter, emptyList(), center)
            }

            is InitialPick.Open -> {
                AlisioHaptics.done(view)
                openInitial(pick.item)
            }

            is InitialPick.Choose -> {
                AlisioHaptics.step(view)
                initialChoice = InitialChoice(letter, pick.items, center)
            }
        }
    }

    // Una app oculta no se abre con un gesto: se saltaría el candado de las ocultas.
    val gestureApps = remember(apps) { apps.orEmpty().filterNot { it.hidden }.associateBy { it.key.toString() } }
    val gestureActions = prefs.gestureActions

    // Lo que hace cada gesto al ganar: deslizar arriba y la letra son fijos; el resto, lo que el dueño
    // eligió en Gestos. El detector vive lo que vive la pantalla: lee siempre la orden de ahora.
    val fire by rememberUpdatedState<(Candidate, List<Offset>) -> Unit> { candidate, stroke ->
        when (candidate) {
            Candidate.SEARCH -> onOpenSearch()

            Candidate.LETTER -> onStroke(stroke)

            else -> {
                val chosen = HomeGesture.of(candidate)?.let { gestureActions[it] }
                when (chosen?.action) {
                    HomeAction.LOCK -> lockScreen?.invoke()
                    HomeAction.NOTIFICATIONS -> showNotifications?.invoke()
                    HomeAction.SEARCH -> onOpenSearch()
                    HomeAction.ZONES -> onOpenZones()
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
            drawInitial = prefs.drawInitial,
            canLock = canLock,
            canNotify = onShowNotifications != null,
            installed = gestureApps::containsKey
        )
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
    val arbiter =
        remember {
            HomeGestureArbiter(gestureOptions, gestureThresholds) { points ->
                val minSize = with(density) { MinLetterSize.toPx() }
                recognizeLetter(points.map { StrokePoint(it.x, it.y) }, minSize) != null
            }
        }
    // Las opciones se leen al bajar el dedo: cambiarlas aquí no corta un gesto en curso.
    SideEffect {
        arbiter.options = gestureOptions
        arbiter.thresholds = gestureThresholds
    }
    val gestureScope = rememberCoroutineScope()
    val feedback = remember { GestureFeedback(gestureScope) }
    val fingers = remember { HomeFingers() }
    val systemGestures = WindowInsets.systemGestures
    // La franja de arriba es del sistema también con la barra oculta: deslizar ahí la hace asomar.
    val statusBars = WindowInsets.statusBarsIgnoringVisibility

    Box(
        modifier
            .fillMaxSize()
            .wallpaperVeil(prefs.wallpaperDim.factor, lightWallpaper)
            .onSizeChanged { homeSize = it }
            // Buscar, notificaciones, la inicial, mantener, dos toques y pellizcar comparten el
            // centro: un solo árbitro decide por intención cuál gana (docs/PLAN.md §11, «Gestos sin
            // pisarse»). Trazo, el dock y el reproductor se quedan antes sus propios gestos, salvo el
            // pellizco: con dos dedos el Inicio se queda el evento antes que ellos. Las opciones del
            // árbitro ya son las de ahora (SideEffect), y el detector guarda la primera lambda.
            .homeFingers(fingers) { arbiter.options.pinch && !searchOpenNow }
            .homeGestures(
                arbiter = arbiter,
                feedback = feedback,
                fingers = fingers,
                trail = trail,
                // Lee estados, no valores de esta composición: el detector guarda la primera lambda.
                paused = { searchOpenNow || tracing || initialChoice != null },
                areaOf = { at ->
                    val top = statusBars.getTop(density)
                    val bottom = homeSize.height - systemGestures.getBottom(density)
                    val left = systemGestures.getLeft(density, LayoutDirection.Ltr) + with(density) { 8.dp.toPx() }
                    val footerTop = homeSize.height - with(density) { footerHeight.toPx() }
                    val railStart = homeSize.width - with(density) { (AlisioTokens.Edge + RailClearance * 2).toPx() }
                    when {
                        at.y < top || at.y > bottom -> StartArea.SYSTEM

                        at.x < left -> StartArea.LEFT_EDGE

                        // La inicial solo en el hueco libre entre la hora y el pie, lejos del índice.
                        at.y > clockBottom && at.y < footerTop && at.x < railStart -> StartArea.DRAW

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
                onFire = { candidate, stroke -> fire(candidate, stroke) }
            )
    ) {
        val glanceData by viewModel.glance.collectAsStateWithLifecycle()
        val musicApp by viewModel.musicApp.collectAsStateWithLifecycle()
        val musicPieceShown by viewModel.musicPieceShown.collectAsStateWithLifecycle()
        // Recordada: una pieza nueva en cada recomposición impediría saltarse ClockAndDate.
        val musicGlance =
            remember(musicApp) { musicApp?.let { app -> MusicGlance(app.label) { playMusic(app) } } }
        // Con «Reanudar» en el sitio de Ahora, la pieza sería la misma música dos veces en pantalla.
        val nowOffersMusic =
            slot == NowSlot.HABIT &&
                now?.let { (suggestion, app) ->
                    nowRepeatsMusicPiece(
                        suggestion.rule,
                        app?.component?.packageName,
                        musicApp?.component?.packageName
                    )
                } == true
        // Recordado por lo mismo: la app elegida para la hora, la fecha y el tiempo se abre como un icono.
        val appOpener = remember(apps) { HomeAppOpener(apps.orEmpty()) { viewModel.launch(it) } }
        ClockAndDate(
            prefs = prefs,
            glance = glanceData,
            opener = appOpener,
            scene = scene?.kind,
            onScene = { sceneShown = true },
            music = musicGlance?.takeIf { musicPieceShown && !nowOffersMusic },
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
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .onGloballyPositioned { clockBottom = it.boundsInParent().bottom }
                    // La seña acaba donde empieza el pie, con el aire de una placa: las notas que no
                    // caben pasan a «+N» (NotesLine) y nunca quedan debajo de las placas. Hasta medir
                    // los dos no hay tope.
                    .then(
                        if (homeSize.height > 0 && footerHeight > 0.dp) {
                            val free = with(density) { homeSize.height.toDp() } - footerHeight - AlisioTokens.PlateGap
                            Modifier.heightIn(max = free.coerceAtLeast(0.dp))
                        } else {
                            Modifier
                        }
                    )
                    .graphicsLayer {
                        alpha = contentAlpha * feedback.homeAlpha()
                        // La hora baja un poco con la persiana: soltar ya baja las notificaciones.
                        translationY = feedback.of(Candidate.NOTIFICATIONS) * AlisioMotion.Rise.toPx()
                    }
                    .padding(
                        top = bars.calculateTopPadding() + AlisioTokens.ClockTop,
                        // Centrada, el mismo margen a los dos lados: si no, el centro caería a la izquierda.
                        start =
                            if (prefs.clockAlign == ClockAlign.CENTER) {
                                AlisioTokens.Edge + RailClearance
                            } else {
                                AlisioTokens.Edge
                            },
                        // La línea bajo la hora no llega al índice de Trazo: sus toques serían de él.
                        end = AlisioTokens.Edge + RailClearance
                    )
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = contentAlpha * feedback.homeAlpha() }
                .onSizeChanged { footerHeight = with(density) { it.height.toDp() } }
                .padding(bottom = bars.calculateBottomPadding() + 16.dp)
        ) {
            // Ahora (o lo que está en curso) y el reproductor: con el coche o los auriculares el
            // reproductor va antes (playerFirst); al acabar la escena vuelve el orden de siempre.
            // En el sitio de Ahora va una sola placa (focusSlot): en curso > responder > ruta > lo
            // copiado > Tu día > la sugerencia. Tu día, la ruta y la sugerencia cambian con la misma
            // lectura al volver y esperan invisibles con ella (NowFade): el pie y el índice de Trazo
            // se mueven una sola vez, nunca bajo el pulgar.
            val nowBlock: @Composable ColumnScope.() -> Unit = {
                val plate = message
                val pending = plate?.message
                // Lo que está en curso va antes que la sugerencia: es lo que importa en este momento.
                val liveApp = live?.let { current ->
                    apps.orEmpty().firstOrNull {
                        it.component.packageName ==
                            current.packageName
                    }
                }
                if (slot == NowSlot.LIVE && live != null) {
                    val label = liveApp?.label ?: live.packageName
                    // Con el candado, una app oculta no se delata aquí: ni su nombre ni su icono.
                    val concealed = lock.conceals(viewModel.lockTarget(live.packageName, live.user))
                    val shownLabel = if (concealed) concealedLabel else label
                    val hideLive = {
                        undo.show(resources.getString(R.string.undo_live_hidden), viewModel.hideLive(live))
                    }
                    NowEnter {
                        LiveCard(
                            live = live,
                            appLabel = shownLabel,
                            icon = liveApp?.icon?.takeUnless { concealed },
                            onOpen = {
                                val opened =
                                    viewModel.openLive(live, label, liveApp?.icon) {
                                        context.sendLive(live) || (liveApp != null && viewModel.launch(liveApp))
                                    }
                                if (!opened) launchFailed(label)
                            },
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset),
                            onDismiss = hideLive,
                            onExplain = {
                                // Callarlo es por app y explícito, aquí: la X solo lo quita mientras dure.
                                val mute = {
                                    undo.show(
                                        resources.getString(R.string.undo_live_muted, shownLabel),
                                        viewModel.muteLive(live.packageName)
                                    )
                                }
                                explain(WhySubject.Live(shownLabel), live.title, hideLive, onSilence = mute)
                            }
                        )
                    }
                    Spacer(Modifier.height(AlisioTokens.PlateGap))
                } else if (slot == NowSlot.REPLY && plate != null && pending != null) {
                    // Un mensaje sin contestar va antes que la sugerencia: se puede actuar sobre él ya.
                    val messageApp = apps.orEmpty().firstOrNull { it.component.packageName == pending.packageName }
                    val label = messageApp?.label ?: pending.packageName
                    val hideMessage = {
                        undo.show(resources.getString(R.string.undo_message_hidden), viewModel.dismissMessage(pending))
                    }
                    NowEnter {
                        MessageCard(
                            title = pending.title,
                            appLabel = label,
                            text = pending.text,
                            replies = plate.replies,
                            avatar = pending.avatar,
                            appIcon = messageApp?.icon,
                            onOpen = {
                                val opened =
                                    viewModel.openMessage(pending, label, messageApp?.icon) {
                                        context.sendMessage(pending) ||
                                            (messageApp != null && viewModel.launch(messageApp))
                                    }
                                if (!opened) launchFailed(label)
                            },
                            onReply = { reply ->
                                // El plazo de la barra, alargado si TalkBack lo pide: el envío espera lo mismo.
                                viewModel.sendReply(pending, reply, undo.timeoutFor(REPLY_UNDO_MILLIS))
                                undo.show(
                                    resources.getString(R.string.reply_sending, pending.title, reply),
                                    REPLY_UNDO_MILLIS,
                                    viewModel::cancelReply,
                                    // Si otra barra la quita, sin «Deshacer» a la vista el mensaje sale ya.
                                    onReplaced = { viewModel.flushReply(pending) }
                                )
                            },
                            onDismiss = hideMessage,
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset),
                            // Sin respuestas de la app ni de Android: Gemini, solo con un toque (o al volver,
                            // con su opción; eso lo lanza onResume).
                            suggestion = plate.suggestion.takeIf { plate.replies.isEmpty() },
                            onSuggest = { viewModel.suggestReplies(pending) },
                            fromGemini = plate.fromGemini,
                            onExplain = {
                                // Callar la app es por paquete y explícito, aquí; la X solo quita este mensaje.
                                val exclude = {
                                    undo.show(
                                        resources.getString(R.string.undo_message_app_excluded, label),
                                        viewModel.excludeMessageApp(pending.packageName)
                                    )
                                }
                                explain(WhySubject.Message(label), pending.title, hideMessage, onSilence = exclude)
                            }
                        )
                    }
                    Spacer(Modifier.height(AlisioTokens.PlateGap))
                } else if (slot == NowSlot.ROUTE && route != null) {
                    val event = route
                    val hideRoute = {
                        undo.show(resources.getString(R.string.undo_route_hidden), viewModel.dismissRoute())
                    }
                    NowFade(fresh = nowFresh) { fresh ->
                        RouteCard(
                            event = event,
                            clockFormat = prefs.clockFormat,
                            enabled = fresh,
                            // Nada se abre solo: la ruta sale con el toque.
                            onOpen = { if (!context.openRoute(event.location)) launchFailed(event.location) },
                            onDismiss = hideRoute,
                            onExplain = {
                                explain(
                                    WhySubject.Route(event),
                                    event.title.ifBlank { resources.getString(R.string.glance_event_untitled) },
                                    hideRoute
                                )
                            },
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                        )
                    }
                    Spacer(Modifier.height(AlisioTokens.PlateGap))
                } else if (slot == NowSlot.CLIP && clipShown != null) {
                    val offer = clipShown
                    val hideClip = {
                        undo.show(resources.getString(R.string.undo_clip_hidden), viewModel.closeClip(offer))
                    }
                    // Un texto o una imagen se trabajan en la barra: la placa la abre con lo copiado y,
                    // desde un chip, con su tarea. Abrirla cuenta como usarla: no vuelve a salir.
                    val openInBar = { task: GeminiTask? ->
                        viewModel.closeClip(offer)
                        onOpenClip(task)
                    }
                    NowFade(fresh = nowFresh) { fresh ->
                        ClipCard(
                            offer = offer,
                            clockFormat = prefs.clockFormat,
                            enabled = fresh,
                            onOpen = {
                                val opened =
                                    when (offer) {
                                        is ClipOffer.Place -> context.openClip(ClipContent.Address(offer.address), "")

                                        is ClipOffer.Event -> context.insertEvent(offer.event, ZoneId.systemDefault())

                                        is ClipOffer.Text, is ClipOffer.Image -> {
                                            openInBar(null)
                                            false
                                        }
                                    }
                                // Usada, ya no se ofrece; si no hay quien la abra, se queda para otro intento.
                                if (opened) {
                                    viewModel.closeClip(offer)
                                } else if (offer is ClipOffer.Place || offer is ClipOffer.Event) {
                                    launchFailed(resources.getString(R.string.now_clip))
                                }
                            },
                            onTask = { task -> openInBar(task) },
                            onDismiss = hideClip,
                            onExplain = {
                                val title =
                                    when (offer) {
                                        is ClipOffer.Place -> offer.address
                                        is ClipOffer.Event -> offer.event.title
                                        is ClipOffer.Text -> offer.preview
                                        is ClipOffer.Image -> resources.getString(R.string.search_clip_image)
                                    }
                                explain(WhySubject.Clip(offer), title, hideClip)
                            },
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                        )
                    }
                    Spacer(Modifier.height(AlisioTokens.PlateGap))
                } else if (slot == NowSlot.DAY && briefParts != null) {
                    val hideBrief = {
                        undo.show(resources.getString(R.string.undo_day_brief_hidden), viewModel.dismissDayBrief())
                    }
                    NowFade(fresh = nowFresh) { fresh ->
                        DayBriefCard(
                            parts = briefParts,
                            clockFormat = prefs.clockFormat,
                            enabled = fresh,
                            // La frase guardada solo con su opción encendida: apagarla devuelve la plantilla.
                            line = brief?.line?.takeIf { prefs.dayBriefNano() },
                            onOpen = {
                                if (!context.openCalendar()) {
                                    launchFailed(
                                        resources.getString(R.string.search_calendar_app)
                                    )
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
                    Spacer(Modifier.height(AlisioTokens.PlateGap))
                } else if (slot == NowSlot.DAY && dayLater != null) {
                    val later = dayLater
                    val hideLater = {
                        undo.show(resources.getString(R.string.undo_day_later_hidden), viewModel.dismissDayLater())
                    }
                    NowFade(fresh = nowFresh) { fresh ->
                        DayLaterCard(
                            later = later,
                            clockFormat = prefs.clockFormat,
                            enabled = fresh,
                            onOpen = {
                                if (!context.openCalendar()) {
                                    launchFailed(
                                        resources.getString(R.string.search_calendar_app)
                                    )
                                }
                            },
                            onDismiss = hideLater,
                            onExplain = {
                                explain(
                                    WhySubject.Day(later),
                                    resources.getString(R.string.settings_day_brief),
                                    hideLater
                                )
                            },
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                        )
                    }
                    Spacer(Modifier.height(AlisioTokens.PlateGap))
                } else if (slot == NowSlot.HABIT) {
                    now?.let { (suggestion, app) ->
                        val musicArt by viewModel.musicArt.collectAsStateWithLifecycle()
                        val resumesMusic = suggestion.rule == NowRule.MUSIC
                        // A quién devolver la llamada, con su foto si se puede enseñar (como en PersonCard).
                        val person =
                            if (suggestion.rule == NowRule.CALL_BACK) viewModel.callBackPerson(suggestion) else null
                        val personPhoto =
                            remember(person?.photoUri, photos) { mutableStateOf(person?.let { photos?.cached(it) }) }
                        LaunchedEffect(person?.photoUri, photos) {
                            if (person != null && personPhoto.value == null) personPhoto.value = photos?.load(person)
                        }
                        val title = nowTitle(suggestion, app, person?.name)
                        val hideNow = {
                            undo.show(resources.getString(R.string.undo_now_hidden), viewModel.dismissNow(suggestion))
                        }
                        // Lo que se busca en el mapa sin un sitio conocido, en el idioma del teléfono.
                        val mapsQuery =
                            stringResource(
                                if (suggestion.appKey == NearbyKind.FUEL.id) {
                                    R.string.now_nearby_search_fuel
                                } else {
                                    R.string.now_nearby_search_food
                                }
                            )
                        NowFade(fresh = nowFresh) { fresh ->
                            NowCard(
                                enabled = fresh,
                                suggestion = suggestion,
                                app = app,
                                // Solo la carátula de esa app: la de otra diría que se reanuda otra cosa.
                                art = app?.let { musicArt[it.component.packageName] }?.takeIf { resumesMusic },
                                personName = person?.name,
                                personPhoto = personPhoto.value,
                                onOpen = {
                                    when {
                                        // Un sitio cercano se abre en el mapa, por su nombre o como búsqueda.
                                        suggestion.rule == NowRule.NEARBY ->
                                            if (!context.openNearby(suggestion, mapsQuery)) launchFailed(title)

                                        // Llama directamente con CALL_PHONE; sin él, el marcador con el número.
                                        person != null ->
                                            if (context.contact(person, Channel.CALL)) {
                                                viewModel.recordContact(person, Channel.CALL)
                                            } else {
                                                launchFailed(person.name)
                                            }

                                        app == null -> launchFailed(title)

                                        // «Reanudar» pone la música sin abrir la app; si no suena, la abre.
                                        resumesMusic -> playMusic(app)

                                        else -> launch(app)
                                    }
                                },
                                onDismiss = hideNow,
                                // Toda sugerencia explica su porqué; solo lo aprendido se puede olvidar.
                                // «Reanudar» por los auriculares no se aprende (lleva el dispositivo).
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
                                    // Callarla es explícito, aquí: la X solo dice «ya lo he visto».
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
                                    explain(WhySubject.Suggested(suggestion, title), title, hideNow, forget, silence)
                                },
                                modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                            )
                        }
                        Spacer(Modifier.height(AlisioTokens.PlateGap))
                    }
                }
            }
            val playerBlock: @Composable ColumnScope.() -> Unit = {
                // DISENO §2: el reproductor entra subiendo 12 dp y sale desvaneciéndose. Mientras sale se
                // sigue pintando el último que hubo.
                var lastPlayer by remember { mutableStateOf(player) }
                // Apartada con el dedo, la placa ya se ha ido con él: desvanecerla la haría volver al
                // centro (PlayerBar devuelve su desplazamiento a 0) antes de irse.
                var swipedAway by remember { mutableStateOf(false) }
                if (player != null) {
                    lastPlayer = player
                    swipedAway = false
                }
                AnimatedVisibility(
                    visible = player != null,
                    enter = fadeIn(AlisioMotion.standard()) +
                        slideInVertically(AlisioMotion.standard()) { with(density) { AlisioMotion.Rise.roundToPx() } },
                    exit = if (swipedAway) ExitTransition.None else fadeOut(AlisioMotion.exit())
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
                    Column(
                        if (leaving) {
                            Modifier.pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                                            it.consume()
                                        }
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    ) {
                        PlayerBar(
                            player = if (concealed) playing.copy(appLabel = concealedLabel) else playing,
                            appIcon = playingApp?.icon?.takeUnless { concealed },
                            // Por la lista de apps siempre que se pueda: así la apertura cuenta en el historial.
                            onOpen = { if (playingApp != null) launch(playingApp) else viewModel.openPlayerApp() },
                            onToggle = viewModel::togglePlayback,
                            onNext = viewModel::skipToNext,
                            onHide = {
                                swipedAway = true
                                // Apartarlo sonando también pausa: el deshacer lo dice y lo reanuda.
                                val text =
                                    if (playing.playing) {
                                        R.string.undo_player_paused_hidden
                                    } else {
                                        R.string.undo_player_hidden
                                    }
                                undo.show(resources.getString(text), viewModel.hidePlayer())
                            },
                            modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                        )
                        Spacer(Modifier.height(AlisioTokens.PlateGap))
                    }
                }
            }
            val playerFirst = scene?.kind.playerFirst()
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
            // En el coche, el dock del coche sustituye al de siempre mientras dure la escena.
            val sceneDock = carDock.takeIf { scene?.kind == SceneKind.CAR && it.isNotEmpty() }
            // Con más huecos los iconos encogen para caber de filo a filo; sin huecos no hay dock.
            val iconSize = rememberDockIconSize(sceneDock?.size ?: dock.size)
            if (sceneDock != null) {
                CarDockRow(
                    apps = sceneDock,
                    iconSize = iconSize,
                    showLabel = prefs.dockLabels,
                    unread = dockUnread,
                    unreadNumber = unreadNumber,
                    plate = prefs.dockPlate,
                    onLaunch = ::launch,
                    // Sin posición: el Interior no ofrece las acciones de un hueco que no es del dock.
                    onMenu = { appMenu = MenuTarget(it.key.toString(), slot = null) },
                    appIcon = { app ->
                        if (prefs.liveIcons) {
                            LiveAppIcon(app, iconSize, liveApps, liveLook, nowPlaying, timers)
                        } else {
                            AppIcon(app.icon, iconSize)
                        }
                    }
                )
                Spacer(Modifier.height(AlisioTokens.PlateGap))
            } else if (dock.isNotEmpty()) {
                dockDrag.animated = AlisioMotion.animationsOn()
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
                                    .width(iconSize + DOCK_ITEM_SPARE_DP.dp)
                                    // El que se arrastra pasa por encima de los demás.
                                    .zIndex(if (dragged) 1f else 0f)
                                    .onPlaced {
                                        if (position < MAX_DOCK_SLOTS) {
                                            dockDrag.centers[position] = it.positionInParent().x + it.size.width / 2f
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
                                    override fun lift(): Boolean = !searchOpen && dockDrag.start(position, dock.size)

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
                                        onClick = { editing = position },
                                        onLongClick = { editing = position },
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
                                    val target = swipeTargets[slot.app.key.toString()]?.takeIf { prefs.dockGestures }
                                    DockItem(
                                        label = slot.app.label,
                                        description = null,
                                        onClick = { launch(slot.app) },
                                        onLongClick = { appMenu = MenuTarget(slot.app.key.toString(), position) },
                                        longClickLabel = stringResource(R.string.dock_app_menu),
                                        showLabel = showLabel,
                                        unread = unreadCountFor(listOf(slot.app.component.packageName), dockUnread),
                                        unreadNumber = unreadNumber,
                                        onPlate = prefs.dockPlate,
                                        swipe = target?.let { DockSwipe(it.label) { launch(it) } },
                                        drag = handler,
                                        actions = actions,
                                        layer = layer,
                                        iconSize = iconSize,
                                        modifier = itemModifier
                                    ) {
                                        if (prefs.liveIcons) {
                                            LiveAppIcon(slot.app, iconSize, liveApps, liveLook, nowPlaying, timers)
                                        } else {
                                            AppIcon(slot.app.icon, iconSize)
                                        }
                                    }
                                }

                                is DockSlot.Stack ->
                                    DockItem(
                                        label = slot.name,
                                        description = null,
                                        onClick = { if (slot.isEmpty) editing = position else openStack = position },
                                        onLongClick = { editing = position },
                                        longClickLabel = stringResource(R.string.dock_slot_menu),
                                        showLabel = showLabel,
                                        unread = unreadCountFor(slot.apps.map { it.component.packageName }, dockUnread),
                                        unreadNumber = unreadNumber,
                                        onPlate = prefs.dockPlate,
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
                Spacer(Modifier.height(AlisioTokens.PlateGap))
            }
            // También depende de las apps instaladas: instalar o quitar el asistente cambia el texto.
            val assistant = remember(prefs.assistantPackage, apps) { context.appLabel(prefs.assistantPackage) }
            SearchPill(
                searchHint(assistant),
                onOpenSearch,
                Modifier
                    .padding(horizontal = AlisioTokens.Outset)
                    // La píldora sube con el dedo hasta el umbral: soltar ya abre la barra.
                    .graphicsLayer { translationY = -feedback.of(Candidate.SEARCH) * AlisioMotion.Rise.toPx() }
            )
        }

        // Una app oculta no sale en Trazo: solo se llega a ella buscando su nombre.
        val sections = remember(apps) { apps.orEmpty().filterNot { it.hidden }.toSections { it.label } }
        // Al abrir la barra el índice se desvanece con el resto del Inicio en vez de quitarse de golpe,
        // y sale de la composición al acabar. Mientras tanto los toques son de la barra, que va encima.
        val traceAlpha by animateFloatAsState(
            targetValue = if (searchOpen) 0f else 1f,
            animationSpec = AlisioMotion.standard(),
            label = "trace-rail"
        )
        if (!searchOpen || traceAlpha > 0f) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = traceAlpha }) {
                Trace(
                    sections = sections,
                    mode = prefs.traceRail,
                    railTop = bars.calculateTopPadding() + 16.dp,
                    // El índice en reposo acaba donde empieza el pie; durante el trazo baja sobre él.
                    railBottom = footerHeight + AlisioTokens.PlateGap,
                    onLaunch = ::launch,
                    // Sin la opción, Trazo no marca la app al quedarse quieto: soltar siempre la abre.
                    onMenu =
                        if (prefs.traceHoldMenu) {
                            { app: AppEntry -> appMenu = MenuTarget(app.key.toString(), slot = null) }
                        } else {
                            null
                        },
                    onOpenZones = onOpenZones,
                    pressedFingers = { fingers.pressed },
                    onTracing = {
                        if (it) TouchTrace.mark("trazo")
                        tracing = it
                    },
                    leaving = searchOpen
                )
            }
        }
        // La persiana propia: la de verdad es del sistema y no se puede enseñar a medias.
        NotificationsShade(progress = { if (swipeShowsShade) feedback.of(Candidate.NOTIFICATIONS) else 0f })
        // El rastro se ve según lo probable que sea letra: un deslizar recto no pinta nada.
        DrawTrail(trail, Modifier.graphicsLayer { alpha = feedback.trail })
        InitialChooser(
            choice = initialChoice,
            photos = photos,
            onPick = {
                initialChoice = null
                AlisioHaptics.done(view)
                openInitial(it)
            },
            onDismiss = { initialChoice = null }
        )
    }

    channelsOf?.let { person ->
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
            onDismiss = { channelsOf = null }
        )
    }

    openStack?.let { position ->
        val stack = dock.getOrNull(position) as? DockSlot.Stack
        if (stack == null) {
            openStack = null
        } else {
            StackSheet(
                stack = stack,
                onLaunch = {
                    openStack = null
                    launch(it)
                },
                onLaunchShortcut = {
                    openStack = null
                    if (!viewModel.launch(it)) launchFailed(it.label)
                },
                shortcutIcon = viewModel::shortcutIcon,
                // Nunca una hoja sobre otra: el Interior sustituye a la pila abierta.
                onMenu = {
                    openStack = null
                    appMenu = MenuTarget(it.key.toString(), slot = null)
                },
                onEdit = {
                    openStack = null
                    editing = position
                },
                onDismiss = { openStack = null }
            )
        }
    }

    noteGemini?.let { state ->
        NoteAgendaSheet(
            state = state,
            onRun = { note, command ->
                viewModel.closeNoteGemini()
                runNoteAgenda(note, command)
            },
            onRetry = viewModel::understandNote,
            onDismiss = viewModel::closeNoteGemini
        )
    }

    scene?.takeIf { sceneShown }?.let { shown ->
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
            onDismiss = { sceneShown = false }
        )
    }

    explaining?.let { shown ->
        val close = {
            explaining = null
            viewModel.closeWhy()
        }
        NowWhySheet(
            subject = shown.subject,
            title = shown.title,
            why = why,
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
            onDismiss = close
        )
    }

    val defaultStackName = stringResource(R.string.stack_default_name)
    val look = rememberAppLook(viewModel)
    val pickImage = LocalPickImage.current
    appMenu?.let { menu ->
        val position = menu.slot
        val app =
            if (position != null) {
                (dock.getOrNull(position) as? DockSlot.App)?.app?.takeIf { it.key.toString() == menu.key }
            } else {
                apps.orEmpty().firstOrNull { it.key.toString() == menu.key }
            }
        if (app == null) {
            // La app se ha desinstalado o el hueco ha cambiado con la hoja abierta.
            appMenu = null
        } else {
            AppMenuSheet(
                app = app,
                apps = apps.orEmpty(),
                shortcuts = shortcuts,
                // El destino al deslizar es cosa de los iconos sueltos del dock: una app de una pila no lo tiene.
                target = swipeTargets[app.key.toString()].takeIf { position != null },
                gesturesEnabled = prefs.dockGestures && position != null,
                usage = AppUsage(usageGranted, today = { viewModel.usageToday(app) }, onGrant = onGrantUsage),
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
                                            appMenu = null
                                            moveSlot(position, slot)
                                        }
                                    )
                                } else {
                                    null
                                },
                            onChangeApp = {
                                appMenu = null
                                editing = position
                            },
                            onMakeStack = {
                                // Como en la hoja del hueco: se convierte y se pasa a elegir sus apps.
                                viewModel.makeDockStack(position, defaultStackName)
                                appMenu = null
                                editing = position
                            },
                            onClear = {
                                clearSlot(position)
                                appMenu = null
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
                                stringResource(R.string.appmenu_dock_slot_at, slot + 1, dockSlotName(dock[slot]))
                            },
                            icon = { slot, size -> DockSlotIcon(dock[slot], size) },
                            onPlace = { slot ->
                                // La hoja se cierra: el dock no se ve desde Zonas ni desde la barra, y
                                // la barra de deshacer es la que dice dónde ha quedado la app.
                                appMenu = null
                                when (val target = dock[slot]) {
                                    // Una pila no se pisa: la app entra en ella.
                                    is DockSlot.Stack -> {
                                        viewModel.toggleInStack(slot, app)
                                        undo.show(
                                            resources.getString(R.string.undo_stack_added, app.label, target.name)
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
                look = look,
                onOpenShortcut = { shortcut ->
                    appMenu = null
                    launch(SwipeTarget.Shortcut(shortcut))
                },
                // La hoja se cierra: abierta taparía la barra de deshacer, que va en la ventana de abajo.
                onUnpin = { shortcut ->
                    appMenu = null
                    val restore = viewModel.unpinShortcut(shortcut)
                    undo.show(resources.getString(R.string.undo_unpinned, shortcut.label), restore)
                },
                onSetTarget = { viewModel.setSwipeTarget(app, it) },
                actions =
                    AppActions(
                        fromPlay = { viewModel.installedFromPlay(app) },
                        onAppInfo = {
                            appMenu = null
                            viewModel.openAppInfo(app)
                        },
                        onPlayStore = {
                            appMenu = null
                            context.openPlayStoreApp(app.component.packageName)
                        },
                        onShare = {
                            appMenu = null
                            viewModel.shareStoreLink(app, resources.getString(R.string.appmenu_share_title, app.label))
                        },
                        onNotifications =
                            if (viewModel.ownProfile(app)) {
                                {
                                    appMenu = null
                                    viewModel.openNotificationSettings(app)
                                }
                            } else {
                                null
                            },
                        paused = app.component.packageName in prefs.pausedApps,
                        // Quitarla avisa con deshacer, como en Ajustes → Pausa; ponerla se ve en el interruptor.
                        onTogglePause = {
                            val wasPaused = app.component.packageName in prefs.pausedApps
                            val restore = viewModel.togglePause(app)
                            if (wasPaused) {
                                undo.show(
                                    resources.getString(R.string.undo_pause_removed, app.label),
                                    restore
                                )
                            }
                        }
                    ),
                // La hoja se cierra al pedirlo: si se cancela el diálogo, se vuelve al Inicio.
                onUninstall =
                    if (app.removal != Removal.NONE) {
                        {
                            appMenu = null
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
                onDismiss = { appMenu = null },
                startAtZone = menu.startAtZone,
                // La hoja se cierra para que se vea la barra de deshacer; la barra sigue abierta debajo.
                onRemoveRecent =
                    if (menu.fromRecents) {
                        {
                            appMenu = null
                            undo.show(
                                resources.getString(R.string.undo_recent_removed, app.label),
                                viewModel.removeRecent(app)
                            )
                        }
                    } else {
                        null
                    }
            )
        }
    }

    editing?.let { position ->
        SlotSheet(
            slot = dock.getOrNull(position) ?: DockSlot.Empty,
            apps = apps.orEmpty(),
            // Solo con el dock entero vacío: después, cada hueco se elige a mano.
            fillWith = dockSuggestions.takeIf { dock.all { it == DockSlot.Empty } }.orEmpty(),
            onFill = {
                undo.show(resources.getString(R.string.undo_dock_filled), viewModel.fillDock())
                editing = null
            },
            onPickApp = { app ->
                val replaced = dock.getOrNull(position) is DockSlot.App
                val restore = viewModel.setDockApp(position, app)
                // Sustituir una app por otra también se puede deshacer; llenar un hueco vacío no lo necesita.
                if (replaced) undo.show(resources.getString(R.string.undo_slot_replaced), restore)
                editing = null
            },
            onToggleInStack = { viewModel.toggleInStack(position, it) },
            onMakeStack = { viewModel.makeDockStack(position, defaultStackName) },
            onRenameStack = { viewModel.renameDockStack(position, it) },
            onSetStackIcon = { icon, glyph -> viewModel.setStackIcon(position, icon, glyph) },
            // La actividad pone la imagen al volver del selector, con la hoja de la pila aún abierta.
            onPickStackImage = { pickImage(ImageTarget.Stack(position)) {} },
            onReorderStack = { viewModel.reorderStack(position, it) },
            onRemoveShortcut = { viewModel.removeFromStack(position, it) },
            onClear = {
                clearSlot(position)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

/**
 * Arriba del Inicio: la hora con el formato y el tamaño elegidos, la fecha y, debajo, la línea con
 * lo que tenga algo que decir ([glancePieces]). Las tres partes abren algo al tocarlas.
 *
 * @param scene la escena que manda, o `null`: su icono ([SceneBadge]) va arriba a la derecha y
 *   [onScene] abre su hoja.
 */
@Composable
private fun ClockAndDate(
    prefs: Prefs,
    glance: GlanceData,
    opener: HomeAppOpener,
    scene: SceneKind?,
    onScene: () -> Unit,
    music: MusicGlance?,
    notes: List<HomeNote>,
    onStrikeNote: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    onNoteAgenda: ((HomeNote, AgendaCommand) -> Unit)?,
    onNoteGemini: ((HomeNote) -> Unit)?,
    onOpenFailed: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val now = rememberNow()
    val time = formatClock(now, prefs.clockFormat)
    val date = formatHomeDate(now, prefs.dateStyle)
    val noRipple = remember { MutableInteractionSource() }
    val clock =
        AlisioTokens.Clock
            .copy(fontWeight = AlisioTokens.clockWeight(prefs.clockWeight))
            .scaled(AlisioTokens.clockScale(prefs.clockSize))
            .onWallpaper()
    val pieces = glancePieces(prefs, glance, now.toInstant().toEpochMilli(), music = music, opener = opener)
    // El motivo de la escena va como icono arriba a la derecha, a la altura de la hora: no gasta un
    // renglón de la línea de piezas, que tiene un máximo y dejaría fuera las últimas (la música).
    // El icono se pinta después: encima de la columna, que ocupa todo el ancho, recibe su toque.
    // A todo el ancho: el icono queda en el borde derecho del bloque, que ya deja libre el índice de Trazo.
    Box(modifier.fillMaxWidth()) {
        ClockDateColumn(
            prefs,
            opener,
            clock,
            time,
            date,
            pieces,
            notes,
            onStrikeNote,
            onOpenLink,
            onNoteAgenda,
            onNoteGemini,
            onOpenFailed,
            noRipple
        )
        if (scene != null) SceneBadge(scene, onScene, Modifier.align(Alignment.TopEnd))
    }
}

/** La hora, la fecha, la línea de piezas y las notas, una bajo otra ([ClockAndDate]). */
@Composable
private fun ClockDateColumn(
    prefs: Prefs,
    opener: HomeAppOpener,
    clock: TextStyle,
    time: String,
    date: String?,
    pieces: List<GlancePiece>,
    notes: List<HomeNote>,
    onStrikeNote: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    onNoteAgenda: ((HomeNote, AgendaCommand) -> Unit)?,
    onNoteGemini: ((HomeNote) -> Unit)?,
    onOpenFailed: (String) -> Unit,
    noRipple: MutableInteractionSource
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val centered = prefs.clockAlign == ClockAlign.CENTER
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start
    ) {
        ClockText(
            text = time,
            style = clock,
            autoSize = clockAutoSize(clock),
            inkToEdge = !centered,
            modifier =
                Modifier.clickable(
                    interactionSource = noRipple,
                    indication = null,
                    onClickLabel = stringResource(R.string.home_open_clock),
                    role = Role.Button
                ) {
                    if (!context.openClockApp(opener, prefs.clockApp)) {
                        onOpenFailed(resources.getString(R.string.search_clock_app))
                    }
                }
        )
        val below = pieces.isNotEmpty()
        if (date != null) {
            Text(
                text = date,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium).onWallpaper(),
                modifier =
                    Modifier
                        .clickable(
                            interactionSource = noRipple,
                            indication = null,
                            onClickLabel = stringResource(R.string.home_open_calendar),
                            role = Role.Button
                        ) {
                            if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                                onOpenFailed(resources.getString(R.string.search_calendar_app))
                            }
                        }
                        // Renglón junto, por debajo del toque mínimo a elección del dueño (AlisioTokens.InfoRow).
                        .heightIn(min = AlisioTokens.InfoRow)
                        .wrapContentHeight()
                        // Sin aire delante: su tinta cae en el filo, como la de la hora. Centrada, el
                        // mismo aire a los dos lados para que no se desplace.
                        .padding(
                            top = 4.dp,
                            bottom = if (below) 0.dp else 8.dp,
                            start = if (centered) 12.dp else 0.dp,
                            end = 12.dp
                        )
            )
        }
        // Las piezas van en su renglón bajo la fecha, más pequeñas: datos de un vistazo, no una lista.
        // Sin fecha, suben bajo la hora con el aire que la fecha dejaba encima.
        if (below) {
            GlanceLine(
                pieces,
                Modifier.padding(top = if (date == null) 4.dp else 0.dp, bottom = 4.dp),
                centered = centered
            )
        }
        // Las notas siguen a la línea, con su misma letra: son lo que el dueño se ha dejado dicho.
        if (notes.isNotEmpty()) {
            NotesLine(
                notes,
                onStrikeNote,
                onOpenLink,
                agenda = onNoteAgenda != null,
                onAgenda = { note, command -> onNoteAgenda?.invoke(note, command) },
                gemini = onNoteGemini != null,
                onGemini = { onNoteGemini?.invoke(it) },
                centered = centered
            )
        }
    }
}

/**
 * La fecha del Inicio con el estilo elegido («Lunes, 16 de noviembre» o «Lun, 16 nov»), igual en su
 * miniatura y en las teselas de los ajustes; `null` si va oculta.
 */
@Composable
internal fun formatHomeDate(now: ZonedDateTime, style: DateStyle = DateStyle.LONG): String? {
    val locale = LocalConfiguration.current.locales[0]
    return remember(now.toLocalDate(), locale, style) {
        dateSkeleton(style)?.let { skeleton ->
            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            now.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }
        }
    }
}

/** La hora a una fracción de su tamaño: el interlineado va con ella para no dejar aire de más. */
internal fun TextStyle.scaled(scale: Float): TextStyle =
    if (scale == 1f) this else copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)

/**
 * Abre la app elegida en los ajustes para la hora, la fecha o el tiempo (`Prefs.clockApp`,
 * `calendarApp`, `weatherApp`) por la lista de apps, con [launch] (`HomeViewModel.launch`): así pasa
 * por el candado de las ocultas y por la pausa, como un icono. Una app oculta o que ya no está cuenta
 * como no elegida, y quien llama cae en la del sistema. [None] no abre nada: para las miniaturas.
 */
internal class HomeAppOpener(private val apps: List<AppEntry>, private val launch: (AppEntry) -> Boolean) {
    /** `true` si se ha abierto, o si espera a su pausa o a la huella; `false` para caer en la de serie. */
    fun openChosen(packageName: String?): Boolean {
        if (packageName == null) return false
        // Con perfil de trabajo, el mismo paquete sale dos veces: vale la del perfil principal, la que
        // abría antes su icono de inicio.
        val app =
            apps
                .filter { !it.hidden && it.component.packageName == packageName }
                .minByOrNull { if (it.user == Process.myUserHandle()) 0 else 1 }
                ?: return false
        return launch(app)
    }

    companion object {
        val None = HomeAppOpener(emptyList()) { false }
    }
}

/**
 * Abre la app de Reloj: la elegida en los ajustes ([chosen], `Prefs.clockApp`, por [opener]) o, sin
 * ella, oculta o si ya no está, la del sistema. `ACTION_SHOW_ALARMS` exige el permiso `SET_ALARM` (en
 * One UI falla sin él), así que solo se usa para saber qué app es el reloj y se abre por su icono de
 * inicio. Devuelve `false` si no hay nada que abrir, para que quien llama lo diga.
 */
internal fun Context.openClockApp(opener: HomeAppOpener, chosen: String?): Boolean {
    if (opener.openChosen(chosen)) return true
    // Con varias apps de reloj y ninguna predeterminada, `resolveActivity` devuelve el selector del
    // sistema (paquete «android»), que no tiene icono de inicio: se toma la primera app real.
    val clockPackage =
        packageManager.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
            .map { it.activityInfo.packageName }
            .firstOrNull { it != "android" }
    if (clockPackage == null) Log.w(TAG, "No hay app de reloj que abrir")
    return clockPackage != null && openPackage(clockPackage)
}

/**
 * Abre el calendario: el elegido en los ajustes ([chosen], `Prefs.calendarApp`, por [opener]) o, sin
 * él, oculto o si ya no está, el del sistema (`openCalendar`). Devuelve `false` si no hay nada que abrir.
 */
internal fun Context.openCalendarApp(opener: HomeAppOpener, chosen: String?): Boolean =
    opener.openChosen(chosen) || openCalendar()

/** Abre la app del sistema por su icono de inicio; `false` si ya no está instalada o no se deja abrir. */
private fun Context.openPackage(packageName: String): Boolean {
    val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
    return try {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: RuntimeException) {
        Log.w(TAG, "No se ha podido abrir $packageName", e)
        false
    }
}

/**
 * La fila del dock, igual en el Inicio y en su miniatura. Mientras carga guarda su sitio para que la
 * píldora no salte. Los huecos se reparten de filo a filo: el primer icono empieza donde empiezan el
 * reloj y la fecha.
 *
 * @param plate el dock va sobre la placa del Inicio (`LocalHomePlate`, `PillShape`), con `Outset` a
 *   cada lado como la píldora. Los iconos no se mueven de lado: el relleno de dentro descuenta ese margen.
 */
@Composable
internal fun DockRow(modifier: Modifier = Modifier, plate: Boolean = false, content: @Composable RowScope.() -> Unit) {
    val inset = AlisioTokens.Edge - (DockItemWidth - DockIconSize) / 2
    if (!plate) {
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = DockHeight)
                .padding(horizontal = inset),
            horizontalArrangement = Arrangement.SpaceBetween,
            content = content
        )
        return
    }
    // Sin borde ni sombra (DISENO §5). Centrados en alto: sin nombres, arriba dejarían la placa coja.
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = AlisioTokens.Outset)
            .background(LocalHomePlate.current.fill, AlisioTokens.PillShape)
            .heightIn(min = DockHeight)
            .padding(horizontal = inset - AlisioTokens.Outset, vertical = AlisioTokens.TightGap),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/**
 * El lado de los iconos del dock con [count] huecos ([dockIconSize]). Se mide con el ancho real de
 * la pantalla, no con el de quien dibuja: la miniatura de los ajustes reduce la densidad y debe
 * salir con el mismo tamaño relativo que el Inicio. Sigue el tamaño de icono elegido ([LocalIconScale]).
 */
@Composable
internal fun rememberDockIconSize(count: Int): Dp {
    // Las métricas de la pantalla, no `LocalDensity`: la miniatura la cambia y el ancho saldría mayor.
    val metrics = LocalResources.current.displayMetrics
    val width = metrics.widthPixels / metrics.density
    val scale = LocalIconScale.current
    return remember(count, width, scale) { dockIconSize(count, width, scale).dp }
}

/** Destino secundario de un icono del dock: [label] es lo que abre [open], para decirlo en voz alta. */
private class DockSwipe(val label: String, val open: () -> Unit)

/**
 * @param swipe con destino secundario, deslizar hacia arriba sobre el icono lo abre y el icono lleva
 *   una marca; sin él, el gesto sigue de largo y abre la barra, como en una zona vacía.
 * @param drag con él, mantener despega el hueco para arrastrarlo y [onLongClick] llega al soltar
 *   sin haberlo movido, no al vencer el plazo; sin él (el dock del coche), mantener es una
 *   pulsación larga de siempre.
 * @param actions acciones de TalkBack que se suman a la del destino secundario.
 * @param layer se aplica por dentro de los detectores, al icono y al nombre: el desplazamiento del
 *   arrastre. Por fuera movería también las coordenadas del dedo que lo provoca.
 * @param unread avisos sin leer del hueco; con alguno lleva su punto o, con [unreadNumber], el número.
 * @param onPlate el dock va sobre su placa: el nombre pierde la sombra (DISENO §3, sombra única).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DockItem(
    label: String,
    description: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    showLabel: Boolean,
    modifier: Modifier = Modifier,
    clickLabel: String? = null,
    longClickLabel: String? = null,
    unread: Int = 0,
    unreadNumber: Boolean = false,
    onPlate: Boolean = false,
    swipe: DockSwipe? = null,
    drag: DockDragHandler? = null,
    actions: List<CustomAccessibilityAction> = emptyList(),
    layer: Modifier = Modifier,
    iconSize: Dp = DockIconSize,
    icon: @Composable () -> Unit
) {
    val name = description ?: label
    // El punto no se lee solo: lo que significa va en la descripción del icono, con el número si se ve.
    val spoken =
        when {
            unread <= 0 -> name
            unreadNumber -> pluralStringResource(R.plurals.dock_unread_count, unread, name, unread)
            else -> stringResource(R.string.dock_unread, name)
        }
    val swipeAction = swipe?.let { stringResource(R.string.dock_swipe_open, it.label) }
    // El detector vive lo que vive el icono; así abre siempre el destino de ahora, no el de cuando empezó.
    val currentSwipe by rememberUpdatedState(swipe)
    val currentDrag by rememberUpdatedState(drag)
    val currentLongClick by rememberUpdatedState(onLongClick)
    val movable = drag != null
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    // El mismo origen da el clic y el pulsado del icono: el deslizar y el arrastre consumen el gesto,
    // el clic lo cancela y el icono recupera su tamaño al despegarse.
    val interactions = remember { MutableInteractionSource() }
    DockIcon(
        label = label,
        showLabel = showLabel,
        size = iconSize,
        unread = unread > 0,
        unreadCount = unread.takeIf { unreadNumber },
        swipeMark = swipe != null,
        onWallpaper = !onPlate,
        iconModifier = Modifier.graphicsLayer { translationY = lift.value }.pressScale(interactions),
        modifier =
            modifier
                .combinedClickable(
                    interactionSource = interactions,
                    indication = null,
                    onClickLabel = clickLabel,
                    onClick = onClick,
                    // Con arrastre, mantener es de dockDrag: aquí dispararía en el plazo, antes de
                    // saber si el dedo se va a mover. TalkBack la recibe en la semántica de abajo.
                    onLongClickLabel = longClickLabel.takeUnless { movable },
                    onLongClick = onLongClick.takeUnless { movable }
                )
                .then(
                    if (swipe == null) {
                        Modifier
                    } else {
                        // Va en el propio icono para ganarle el arrastre al Inicio: al consumirlo aquí,
                        // el árbitro del Inicio lo da por perdido. Solo se lo queda hacia arriba: hacia
                        // abajo, o de lado, sigue siendo del Inicio (bajar las notificaciones).
                        Modifier.pointerInput(Unit) {
                            val openAt = -SwipeOpenDrag.toPx()
                            val maxLift = SwipeMaxLift.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var claimed = false
                                // Hasta salir de la holgura no se decide; si no sale hacia arriba, no es suyo.
                                while (!claimed) {
                                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                    if (change == null || !change.pressed || change.isConsumed) return@awaitEachGesture
                                    val moved = change.position - down.position
                                    if (moved.getDistance() <= viewConfiguration.touchSlop) continue
                                    if (moved.y >= 0f || abs(moved.x) > abs(moved.y)) return@awaitEachGesture
                                    claimed = true
                                    change.consume()
                                }
                                var dragged = 0f
                                var armed = false
                                var released = false
                                val start = down.position.y
                                try {
                                    while (true) {
                                        val change =
                                            awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                        // Llega ya consumido si el sistema cancela el gesto o si un segundo
                                        // dedo lo ha vuelto pellizco (homeFingers): no se abre nada.
                                        if (change.isConsumed) break
                                        if (!change.pressed) {
                                            released = true
                                            change.consume()
                                            break
                                        }
                                        change.consume()
                                        dragged = change.position.y - start
                                        // Una sola vibración por sentido: al cruzar el umbral (soltar ya
                                        // abre el destino) y al volver atrás (soltar ya no hace nada).
                                        val nowArmed = dragged <= openAt
                                        if (nowArmed != armed) AlisioHaptics.threshold(view, nowArmed)
                                        armed = nowArmed
                                        // El icono acompaña al dedo a medio paso y con tope: se nota que
                                        // responde sin que parezca que se puede arrastrar a otro sitio.
                                        val target = (dragged * SWIPE_LIFT_RATIO).coerceIn(-maxLift, 0f)
                                        scope.launch { lift.snapTo(target) }
                                    }
                                } finally {
                                    scope.launch { lift.animateTo(0f, AlisioMotion.follow()) }
                                }
                                // Ya vibró al armarse: abrir no vuelve a vibrar.
                                if (released && armed) currentSwipe?.open?.invoke()
                            }
                        }
                    }
                )
                .then(
                    if (movable) {
                        // Por dentro del deslizar: antes del plazo se retira sin consumir, así que
                        // deslizar hacia arriba sigue siendo del detector de arriba.
                        Modifier.dockDrag(
                            view = view,
                            maxLift = SwipeMaxLift,
                            liftRatio = SWIPE_LIFT_RATIO,
                            handler = { currentDrag },
                            onHold = { currentLongClick() }
                        )
                    } else {
                        Modifier
                    }
                )
                // Sin etiqueta visible, el nombre sigue llegando a TalkBack.
                .semantics {
                    contentDescription = spoken
                    if (movable) {
                        onLongClick(longClickLabel) {
                            currentLongClick()
                            true
                        }
                    }
                    // El gesto no existe para TalkBack: el destino secundario va como acción con nombre.
                    val swipeOpen =
                        swipeAction?.let {
                            CustomAccessibilityAction(it) {
                                currentSwipe?.open?.invoke()
                                true
                            }
                        }
                    val all = listOfNotNull(swipeOpen) + actions
                    if (all.isNotEmpty()) customActions = all
                }
                .padding(vertical = 4.dp)
                .then(layer),
        icon = icon
    )
}

/**
 * El dock de la escena Coche, de solo lectura: un toque abre la app y mantener abre su Interior,
 * sin huecos vacíos, pilas, destinos al deslizar ni nada que edite el dock de siempre (`dock_slot`).
 */
@Composable
private fun CarDockRow(
    apps: List<AppEntry>,
    iconSize: Dp,
    showLabel: Boolean,
    unread: Map<String, Int>,
    unreadNumber: Boolean,
    plate: Boolean,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
    appIcon: @Composable (AppEntry) -> Unit
) {
    DockRow(plate = plate) {
        apps.forEach { app ->
            DockItem(
                label = app.label,
                description = null,
                onClick = { onLaunch(app) },
                onLongClick = { onMenu(app) },
                longClickLabel = stringResource(R.string.dock_app_menu),
                showLabel = showLabel,
                unread = unreadCountFor(listOf(app.component.packageName), unread),
                unreadNumber = unreadNumber,
                onPlate = plate,
                iconSize = iconSize,
                modifier = Modifier.width(iconSize + DOCK_ITEM_SPARE_DP.dp)
            ) { appIcon(app) }
        }
    }
}

/**
 * Un hueco del dock sin nombre ni gestos, al lado que se pida: lo que enseñan «Poner en el dock», la
 * miniatura del Inicio y las vistas previas de los ajustes.
 */
@Composable
internal fun DockSlotIcon(slot: DockSlot, size: Dp) {
    when (slot) {
        DockSlot.Empty -> VectorTileIcon(R.drawable.ic_add, size = size)
        is DockSlot.App -> AppIcon(slot.app.icon, size)
        is DockSlot.Stack -> StackSlotIcon(slot, size)
    }
}

@Composable
private fun dockSlotName(slot: DockSlot): String = when (slot) {
    DockSlot.Empty -> stringResource(R.string.dock_empty_description)
    is DockSlot.App -> slot.app.label
    is DockSlot.Stack -> slot.name
}

/** Si [app] ya está en el hueco: es su app o una de las de su pila. */
private fun DockSlot.holds(app: AppEntry): Boolean = when (this) {
    DockSlot.Empty -> false
    is DockSlot.App -> this.app.key == app.key
    is DockSlot.Stack -> apps.any { it.key == app.key }
}

/**
 * Icono de pila según su modo: carpeta con sus cuatro primeras apps, el icono de la primera o el
 * símbolo que le ha escrito el usuario. Sin apps, o sin símbolo escrito, es el dibujo de una pila.
 *
 * @param size lado del icono; el contenido se escala con él, para dibujarlo también en una vista previa.
 */
@Composable
internal fun StackSlotIcon(stack: DockSlot.Stack, size: Dp = DockIconSize) {
    when {
        stack.icon == StackIcon.IMAGE && stack.image != null -> AppIcon(stack.image, size)

        // La imagen elegida ya no está en el disco: el dibujo de imagen dice qué falta por elegir.
        stack.icon == StackIcon.IMAGE -> VectorTileIcon(R.drawable.ic_image, size = size)

        stack.icon == StackIcon.SYMBOL && stack.glyph.isNotBlank() -> SymbolTileIcon(stack.glyph, size = size)

        stack.icon == StackIcon.SYMBOL || stack.isEmpty -> VectorTileIcon(R.drawable.ic_stacks, size = size)

        // Un acceso fijado se ve con el icono de su app, como en la barra.
        stack.icon == StackIcon.FIRST_APP -> AppIcon(
            (stack.apps.firstOrNull() ?: stack.shortcuts.first().app).icon,
            size
        )

        else -> FolderTileIcon(stack.apps.map { it.icon } + stack.shortcuts.map { it.app.icon }, size = size)
    }
}

/** La píldora del pie del Inicio: tiene el aspecto del campo de la barra y la abre al tocarla. */
@Composable
internal fun SearchPill(hint: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = AlisioTokens.PillShape
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = PillMinHeight)
            .clip(shape)
            .background(LocalHomePlate.current.fill, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = LocalHomePlate.current.secondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodyLarge,
            color = LocalHomePlate.current.secondary
        )
    }
}

/**
 * Hoja con las apps de una pila, en rejilla como el dock del que sale: un toque abre la app y
 * mantenerla abre su Interior.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StackSheet(
    stack: DockSlot.Stack,
    onLaunch: (AppEntry) -> Unit,
    onLaunchShortcut: (ShortcutEntry) -> Unit,
    shortcutIcon: suspend (ShortcutEntry) -> Bitmap?,
    onMenu: (AppEntry) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    val menuLabel = stringResource(R.string.dock_app_menu)
    // Las apps y después los accesos fijados desde otras apps, en la misma rejilla.
    val cells: List<Any> = stack.apps + stack.shortcuts
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
        SheetTitle(stack.name)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            cells.chunked(STACK_COLUMNS).forEach { row ->
                // De filo a filo, como el dock: el primer icono cae bajo el título.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlisioTokens.Edge - (StackCellWidth - DockIconSize) / 2),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    row.forEach { cell ->
                        val app = cell as? AppEntry
                        val shortcut = cell as? ShortcutEntry
                        Column(
                            Modifier
                                .width(StackCellWidth)
                                .clip(AlisioTokens.RowShape)
                                .combinedClickable(
                                    role = Role.Button,
                                    onLongClickLabel = if (app != null) menuLabel else null,
                                    onLongClick = app?.let { { onMenu(it) } },
                                    onClick = {
                                        if (app !=
                                            null
                                        ) {
                                            onLaunch(app)
                                        } else if (shortcut != null) {
                                            onLaunchShortcut(shortcut)
                                        }
                                    }
                                )
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (app != null) {
                                AppIcon(app.icon, DockIconSize)
                                Spacer(Modifier.height(AlisioTokens.IconLabelGap))
                                IconLabel(app.label)
                            } else if (shortcut != null) {
                                // Su icono propio, si se deja leer; mientras tanto, el de su app.
                                val icon by produceState(shortcut.app.icon, shortcut.key) {
                                    shortcutIcon(shortcut)?.let { value = it }
                                }
                                AppIcon(icon, DockIconSize)
                                Spacer(Modifier.height(AlisioTokens.IconLabelGap))
                                IconLabel(shortcut.label)
                            }
                        }
                    }
                    // Una fila incompleta guarda los huecos: sus iconos siguen en las mismas columnas.
                    repeat(STACK_COLUMNS - row.size) { Spacer(Modifier.width(StackCellWidth)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextAction(
                stringResource(R.string.stack_edit),
                onClick = onEdit,
                modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
            )
        }
    }
}

/**
 * Hoja para configurar un hueco del dock: elegir su app, convertirlo en pila o vaciarlo. Si ya es
 * una pila, cambia su nombre y marca qué apps contiene; en ese caso elegir una app no cierra la hoja.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlotSheet(
    slot: DockSlot,
    apps: List<AppEntry>,
    fillWith: List<AppEntry>,
    onFill: () -> Unit,
    onPickApp: (AppEntry) -> Unit,
    onToggleInStack: (AppEntry) -> Unit,
    onMakeStack: () -> Unit,
    onRenameStack: (String) -> Unit,
    onSetStackIcon: (StackIcon, String) -> Unit,
    onPickStackImage: () -> Unit,
    onReorderStack: (List<AppEntry>) -> Unit,
    onRemoveShortcut: (ShortcutEntry) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val stack = slot as? DockSlot.Stack
    AlisioSheet(onDismiss = onDismiss) {
        if (stack == null) {
            val current = (slot as? DockSlot.App)?.app?.key
            SheetTitle(stringResource(R.string.slot_title))
            AppPicker(
                items = apps,
                key = { it.key.toString() },
                label = { it.label },
                icon = { it.icon },
                chosen = { it.key == current },
                onPick = onPickApp,
                modifier = Modifier.weight(1f)
            ) {
                if (fillWith.isNotEmpty()) {
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.slot_fill)),
                        // Las más usadas no salen de Gemini: la estrella queda solo para lo que hace él.
                        leadingIcon = R.drawable.ic_apps,
                        // Las apps que pondrá, no una explicación: se elige sabiendo el resultado.
                        subtitle = fillWith.joinToString(stringResource(R.string.list_separator)) { it.label },
                        onClick = onFill
                    )
                }
                ItemRow(
                    title =
                        AnnotatedString(
                            stringResource(if (current == null) R.string.slot_new_stack else R.string.slot_make_stack)
                        ),
                    leadingIcon = R.drawable.ic_stacks,
                    subtitle = stringResource(R.string.slot_make_stack_hint),
                    onClick = onMakeStack
                )
                if (current != null) {
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.picker_clear)),
                        leadingIcon = R.drawable.ic_close,
                        secondary = true,
                        onClick = onClear
                    )
                }
            }
        } else {
            StackEditor(
                stack,
                apps,
                onToggleInStack,
                onRenameStack,
                onSetStackIcon,
                onPickStackImage,
                onReorderStack,
                onRemoveShortcut,
                onClear
            )
        }
    }
}

/**
 * El contenido de la hoja de una pila: su nombre, cómo se dibuja su icono, sus apps en orden (cada
 * una con su botón de quitar), las que se pueden añadir y, al pie junto al teclado, el buscador de
 * esas. Añadir o quitar no cierra la hoja.
 */
@Composable
private fun ColumnScope.StackEditor(
    stack: DockSlot.Stack,
    apps: List<AppEntry>,
    onToggleInStack: (AppEntry) -> Unit,
    onRenameStack: (String) -> Unit,
    onSetStackIcon: (StackIcon, String) -> Unit,
    onPickImage: () -> Unit,
    onReorderStack: (List<AppEntry>) -> Unit,
    onRemoveShortcut: (ShortcutEntry) -> Unit,
    onRemove: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    // El nombre se edita en local y se guarda en cada cambio: releerlo de la base movería el cursor.
    var name by remember { mutableStateOf(stack.name) }
    var glyph by remember { mutableStateOf(stack.glyph) }
    val inStack = remember(stack.apps) { stack.apps.map { it.key }.toSet() }
    // «Añadir» solo ofrece lo que falta: lo que ya está en la pila se ve y se quita arriba.
    val addable = remember(apps, inStack, query) { apps.filter { it.key !in inStack }.filterByName(query) { it.label } }
    val symbolFocus = remember { FocusRequester() }
    // Elegir «Símbolo» lleva el teclado a su tesela; abrir la hoja de una pila que ya lo usa, no.
    var focusSymbol by remember { mutableStateOf(false) }
    LaunchedEffect(focusSymbol, stack.icon) {
        if (focusSymbol && stack.icon == StackIcon.SYMBOL) {
            symbolFocus.requestFocus()
            focusSymbol = false
        }
    }
    val symbolHint = stringResource(R.string.stack_symbol_hint)
    val addLabel = stringResource(R.string.stack_add_app)

    TitleTextField(
        value = name,
        onValueChange = {
            name = it
            if (it.isNotBlank()) onRenameStack(it.trim())
        },
        placeholder = stringResource(R.string.stack_name_hint)
    )
    Spacer(Modifier.height(AlisioTokens.SheetTitleGap - 8.dp))
    // Cada opción se enseña dibujada con las apps de esta pila, no descrita con palabras.
    Row(
        Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StackIcon.entries.forEach { mode ->
            PreviewChoice(
                label =
                    stringResource(
                        when (mode) {
                            StackIcon.FOLDER -> R.string.stack_icon_folder
                            StackIcon.FIRST_APP -> R.string.stack_icon_first
                            StackIcon.SYMBOL -> R.string.stack_icon_symbol
                            StackIcon.IMAGE -> R.string.icon_image
                        }
                    ),
                selected = stack.icon == mode,
                onClick = {
                    when {
                        // Sin imagen, o ya elegida (para cambiarla), se abre el selector de fotos; si la pila ya
                        // tuvo una, vuelve sin pedirla otra vez.
                        mode == StackIcon.IMAGE && (stack.image == null || stack.icon == StackIcon.IMAGE) ->
                            onPickImage()

                        else -> onSetStackIcon(mode, glyph)
                    }
                    if (mode == StackIcon.SYMBOL) focusSymbol = true
                },
                modifier = Modifier.weight(1f)
            ) {
                if (mode == StackIcon.SYMBOL && stack.icon == StackIcon.SYMBOL) {
                    // El símbolo se escribe en su propia tesela: no hace falta otro campo en la hoja.
                    SymbolTileField(
                        value = glyph,
                        onValueChange = {
                            // Un símbolo o un emoji: no cabe más en el icono.
                            glyph = it.takeGraphemes(STACK_GLYPH_LENGTH)
                            onSetStackIcon(StackIcon.SYMBOL, glyph)
                        },
                        description = symbolHint,
                        focusRequester = symbolFocus
                    )
                } else {
                    StackSlotIcon(DockSlot.Stack(stack.name, stack.apps, mode, glyph, stack.image, stack.shortcuts))
                }
            }
        }
    }
    LazyColumn(
        Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset, vertical = 8.dp)
    ) {
        // Al buscar, la lista es solo lo que se puede añadir: lo que ya está no se mezcla con ello.
        if (query.isBlank() && stack.apps.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.stack_order_title)) }
            item { StackOrder(stack.apps, onReorderStack, onRemove = onToggleInStack) }
        }
        // Los accesos fijados desde otras apps: se quitan de la pila, pero siguen saliendo en la barra.
        if (query.isBlank() && stack.shortcuts.isNotEmpty()) {
            item { SectionLabel(stringResource(R.string.stack_pinned_title)) }
            items(stack.shortcuts, key = { it.key }) { shortcut ->
                ItemRow(
                    title = AnnotatedString(shortcut.label),
                    icon = shortcut.app.icon,
                    subtitle = shortcut.app.label,
                    // Como en «Añadir», tocar la fila la cambia de lado: aquí, la quita.
                    onClick = { onRemoveShortcut(shortcut) },
                    actions = {
                        RoundIconButton(
                            R.drawable.ic_close,
                            stringResource(R.string.stack_remove_app, shortcut.label),
                            AlisioTokens.TextSecondary,
                            onClick = { onRemoveShortcut(shortcut) }
                        )
                    }
                )
            }
        }
        if (addable.isNotEmpty()) item { SectionLabel(stringResource(R.string.stack_add_title)) }
        items(addable, key = { it.key.toString() }) { app ->
            ItemRow(
                title = AnnotatedString(app.label),
                icon = app.icon,
                onClick = { onToggleInStack(app) },
                actions = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = addLabel,
                        tint = AlisioTokens.TextSecondary,
                        // A la altura del asa de las filas de arriba.
                        modifier = Modifier.padding(start = 12.dp).size(24.dp)
                    )
                }
            )
        }
        if (query.isBlank()) {
            // Lo que borra va lo último y se puede deshacer.
            item {
                Spacer(Modifier.height(AlisioTokens.GroupGap))
                TextAction(stringResource(R.string.slot_remove_stack), onClick = onRemove, secondary = true)
            }
        }
    }
    PillTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = stringResource(R.string.picker_search),
        leadingIcon = R.drawable.ic_search,
        modifier =
            Modifier
                .imePadding()
                .padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset, bottom = 12.dp)
    )
}

/**
 * Las apps de la pila en su orden, que es el de la hoja y el del icono de carpeta. Se reordenan
 * arrastrando el asa de la derecha; TalkBack ofrece «subir» y «bajar» en el asa.
 *
 * El orden se lleva en local mientras dura el arrastre y se guarda al soltar: escribir en cada
 * cruce de fila haría saltar la lista con cada respuesta de la base de datos.
 */
@Composable
private fun StackOrder(apps: List<AppEntry>, onReorder: (List<AppEntry>) -> Unit, onRemove: (AppEntry) -> Unit) {
    var order by remember(apps) { mutableStateOf(apps) }
    var dragging by remember { mutableStateOf<AppEntry?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    // Alto real de una fila: con la letra del sistema grande crece, y el arrastre cuenta en filas.
    var rowHeightPx by remember { mutableFloatStateOf(0f) }
    val moveUp = stringResource(R.string.stack_move_up)
    val moveDown = stringResource(R.string.stack_move_down)
    val view = LocalView.current

    fun move(app: AppEntry, by: Int): Boolean {
        val index = order.indexOf(app)
        val target = index + by
        if (index < 0 || target !in order.indices) return false
        order = order.moved(index, target)
        return true
    }

    Column {
        order.forEach { app ->
            key(app.key.toString()) {
                val isDragging = dragging === app
                val handle = stringResource(R.string.stack_drag, app.label)
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = StackOrderRowMinHeight)
                            .onSizeChanged { rowHeightPx = it.height.toFloat() }
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer { translationY = if (isDragging) offset else 0f }
                            .background(
                                // Opaca mientras se arrastra: pasa por encima de las otras filas.
                                if (isDragging) {
                                    AlisioTokens.Fill.compositeOver(
                                        AlisioTokens.Surface
                                    )
                                } else {
                                    Color.Transparent
                                },
                                AlisioTokens.RowShape
                            )
                            .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(app.icon, AlisioTokens.IconSlot)
                    Spacer(Modifier.width(AlisioTokens.IconGap))
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = AlisioTokens.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    RoundIconButton(
                        R.drawable.ic_close,
                        stringResource(R.string.stack_remove_app, app.label),
                        AlisioTokens.TextSecondary,
                        onClick = { onRemove(app) }
                    )
                    // Con una sola app no hay orden que cambiar.
                    if (order.size > 1) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .semantics {
                                    contentDescription = handle
                                    customActions =
                                        listOf(
                                            CustomAccessibilityAction(moveUp) {
                                                move(app, -1).also { if (it) onReorder(order) }
                                            },
                                            CustomAccessibilityAction(moveDown) {
                                                move(app, 1).also { if (it) onReorder(order) }
                                            }
                                        )
                                }
                                .pointerInput(app.key) {
                                    detectDragGestures(
                                        onDragStart = {
                                            AlisioHaptics.dragStart(view)
                                            dragging = app
                                            offset = 0f
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            offset += amount.y
                                            // Al pasar de media fila, la app cambia de puesto y el arrastre sigue desde ahí.
                                            val step =
                                                when {
                                                    rowHeightPx <= 0f -> 0
                                                    offset > rowHeightPx / 2 -> 1
                                                    offset < -rowHeightPx / 2 -> -1
                                                    else -> 0
                                                }
                                            if (step != 0 && move(app, step)) {
                                                offset -= step * rowHeightPx
                                                AlisioHaptics.step(view)
                                            }
                                        },
                                        onDragEnd = {
                                            dragging = null
                                            offset = 0f
                                            onReorder(order)
                                        },
                                        onDragCancel = {
                                            dragging = null
                                            offset = 0f
                                            order = apps
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_drag_indicator),
                                contentDescription = null,
                                tint = AlisioTokens.TextSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * La placa de Ahora al volver al Inicio. Mientras [fresh] es falso (la sugerencia es la de antes de
 * salir y aún no se ha mirado qué se abrió fuera), se queda en su sitio con alfa 0 y sin TalkBack,
 * para no enseñar la vieja ni mover el reproductor y el dock; [content] recibe si ya está al día para
 * apagar sus toques, y así un gesto del Inicio que empiece ahí sigue llegando a su sitio. Con el
 * cálculo nuevo aparece con un fundido; si ya no hay sugerencia, quien la llama la quita. La alfa va
 * en `graphicsLayer`: el fundido no recompone ni vuelve a medir (docs/IDEAS.md §3.1).
 */
@Composable
private fun NowFade(fresh: State<Boolean>, content: @Composable (fresh: Boolean) -> Unit) {
    val isFresh = fresh.value
    val alpha = remember { Animatable(if (isFresh) 1f else 0f) }
    LaunchedEffect(isFresh) {
        if (isFresh) alpha.animateTo(1f, AlisioMotion.standard()) else alpha.snapTo(0f)
    }
    val waiting = if (isFresh) Modifier else Modifier.clearAndSetSemantics {}
    Box(Modifier.graphicsLayer { this.alpha = alpha.value }.then(waiting)) { content(isFresh) }
}

/**
 * Entrada de En curso y de la respuesta rápida, que llegan por un aviso y no esperan a la vuelta como
 * [NowFade]: aparecen con el mismo fundido `Standard`, solo alfa. El alto no se anima, porque un pie
 * que crece poco a poco se seguiría moviendo bajo el pulgar (DISENO §6.1). No hay salida a juego:
 * una placa que se fundiera al irse seguiría tocable con datos caducados (DISENO §6.1).
 */
@Composable
private fun NowEnter(content: @Composable () -> Unit) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, AlisioMotion.standard()) }
    Box(Modifier.graphicsLayer { this.alpha = alpha.value }) { content() }
}

/**
 * Placa de Ahora: una sola sugerencia con su motivo. Tocarla abre la app; el aspa la oculta seis
 * horas (la app, con cualquier regla), y al tercer descarte no vuelve a salir. No lleva la palabra
 * «Ahora» a la vista: va en lo que lee TalkBack. Con [enabled] apagado no atiende toques.
 */
@Composable
internal fun NowCard(
    suggestion: NowSuggestion,
    app: AppEntry?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onExplain: (() -> Unit)? = null,
    art: Bitmap? = null,
    enabled: Boolean = true,
    personName: String? = null,
    personPhoto: Bitmap? = null
) {
    // La hora compartida avanza cada minuto: el «hace cuánto» no se queda parado.
    val nowMillis = rememberNow().toInstant().toEpochMilli()
    val reason =
        when (suggestion.rule) {
            NowRule.NEW_VERSION -> {
                val minutes = ((nowMillis - suggestion.since) / 60_000L).coerceAtLeast(0)
                if (minutes < 60) {
                    stringResource(R.string.now_reason_new_version_minutes, minutes.toInt())
                } else {
                    stringResource(R.string.now_reason_new_version_hours, (minutes / 60).toInt())
                }
            }

            NowRule.BLUETOOTH -> stringResource(R.string.now_reason_bluetooth, suggestion.device.orEmpty())

            // Con los auriculares recién puestos el motivo es la conexión, no la costumbre.
            NowRule.MUSIC ->
                suggestion.device?.let { stringResource(R.string.now_reason_bluetooth, it) }
                    ?: stringResource(R.string.now_reason_music)

            NowRule.HABIT -> stringResource(R.string.now_reason_habit)

            NowRule.PLACE -> stringResource(R.string.now_reason_place)

            NowRule.NEARBY -> nearbyReason(suggestion)

            NowRule.CALL_BACK -> callBackReason(suggestion, nowMillis)
        }
    NowPlate(
        // La carátula de lo último que sonó, como en el reproductor: se reconoce qué se va a reanudar.
        // Una persona lleva su foto o sus iniciales; lo que no es una app, el icono de la que lo abre
        // (el mapa) o, sin ella, un dibujo.
        icon = {
            val bitmap = art ?: app?.icon
            when {
                suggestion.rule == NowRule.CALL_BACK ->
                    Avatar(personName.orEmpty(), AlisioTokens.IconSlot, photo = personPhoto)

                bitmap != null -> AppIcon(bitmap, AlisioTokens.IconSlot)

                else -> VectorTileIcon(R.drawable.ic_place, size = AlisioTokens.IconSlot)
            }
        },
        title = nowTitle(suggestion, app, personName),
        reason = reason,
        onOpen = onOpen,
        onLongPress = onExplain,
        modifier = modifier,
        enabled = enabled
    ) {
        RoundIconButton(
            R.drawable.ic_close,
            stringResource(R.string.now_dismiss),
            LocalHomePlate.current.secondary,
            onDismiss,
            iconSize = AlisioTokens.PlateIconSize,
            enabled = enabled
        )
    }
}

/** El título de la placa de Ahora: el nombre de la app, «Reanudar …» o lo que propone si no es una app. */
@Composable
private fun nowTitle(suggestion: NowSuggestion, app: AppEntry?, personName: String?): String = when (suggestion.rule) {
    NowRule.MUSIC -> stringResource(R.string.now_music_title, app?.label.orEmpty())

    NowRule.CALL_BACK -> stringResource(R.string.now_call_back_title, personName ?: suggestion.number.orEmpty())

    NowRule.NEARBY ->
        stringResource(
            if (suggestion.appKey == NearbyKind.FUEL.id) R.string.now_nearby_fuel else R.string.now_nearby_food
        )

    else -> app?.label.orEmpty()
}

/**
 * El motivo de un sitio cercano: su nombre y a cuánto está («La Tasca, a 250 m») o, sin uno conocido,
 * que se busca en el mapa.
 */
@Composable
private fun nearbyReason(suggestion: NowSuggestion): String {
    val spot = suggestion.spot ?: return stringResource(R.string.now_nearby_search)
    return stringResource(R.string.now_nearby_spot, spot.name, spot.meters)
}

/** El motivo de devolver una llamada: cuántas perdidas y hace cuánto la última («Llamada perdida · hace 20 min»). */
@Composable
private fun callBackReason(suggestion: NowSuggestion, nowMillis: Long): String {
    val count = suggestion.evidence.coerceAtLeast(1)
    val minutes = ((nowMillis - suggestion.since) / 60_000L).coerceAtLeast(0).toInt()
    val ago =
        if (minutes < 60) {
            stringResource(R.string.now_call_back_minutes, minutes)
        } else {
            stringResource(R.string.now_call_back_hours, minutes / 60)
        }
    return pluralStringResource(R.plurals.now_call_back_missed, count, count) +
        stringResource(R.string.list_separator) + ago
}

/**
 * Abre un sitio cercano en la app de mapas: el conocido, buscado por su nombre junto a sus
 * coordenadas (así sale su ficha y no un alfiler suelto); sin él, la búsqueda [query] alrededor de
 * donde esté el teléfono, que la hace la propia app de mapas. Devuelve `false` si no hay quien la abra.
 */
private fun Context.openNearby(suggestion: NowSuggestion, query: String): Boolean {
    val spot = suggestion.spot
    val uri =
        if (spot != null) {
            "geo:${spot.latitude},${spot.longitude}?q=${Uri.encode(spot.name)}"
        } else {
            "geo:0,0?q=${Uri.encode(query)}"
        }
    return try {
        startActivity(Intent(Intent.ACTION_VIEW, uri.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: RuntimeException) {
        // Sin app de mapas o una que se niega (SecurityException): que no cierre Alisio, como `open` y `contact`.
        false
    }
}

/**
 * Ahora en vivo (docs/IDEAS.md §2.7): lo que está en curso en otra app, con su título y su motivo
 * («En curso · Maps»). La cuenta atrás avanza con el minuto compartido, sin un bucle propio. Como
 * toda placa de Ahora, la X la oculta ([onDismiss]) y mantenerla abre el porqué ([onExplain]).
 */
@Composable
internal fun LiveCard(
    live: LiveNow,
    appLabel: String,
    icon: Bitmap?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    onExplain: (() -> Unit)? = null
) {
    val nowMillis = rememberNow().toInstant().toEpochMilli()
    val detail =
        live.countdownTo?.let { until ->
            val minutes = ((until - nowMillis + 59_999L) / 60_000L).coerceAtLeast(0).toInt()
            pluralStringResource(R.plurals.now_live_left, minutes, minutes)
        } ?: live.text
    val reason = listOfNotNull(stringResource(R.string.now_live_reason, appLabel), detail)
        .joinToString(stringResource(R.string.list_separator))
    NowPlate(
        icon = {
            if (icon !=
                null
            ) {
                AppIcon(icon, AlisioTokens.IconSlot)
            } else {
                VectorTileIcon(R.drawable.ic_schedule, size = AlisioTokens.IconSlot)
            }
        },
        title = live.title,
        reason = reason,
        onOpen = onOpen,
        modifier = modifier,
        onLongPress = onExplain
    ) { onDismiss?.let { DismissButton(R.string.now_live_dismiss, it) } }
}

/**
 * Respuesta rápida en el sitio de Ahora: quién escribe, la app y el mensaje en una línea, y debajo
 * las respuestas en chips que se envían con plazo para deshacer. Los chips van en una sola fila que
 * no se desplaza ni salta de línea (DISENO §5): cada uno encoge con puntos suspensivos y TalkBack
 * lee la respuesta entera. Esa fila mide siempre 48 dp, así la placa no cambia de alto mientras dura.
 *
 * Sin [replies], la fila es la de Gemini ([SuggestChip]): «Sugerir respuestas», mientras piensa, o
 * por qué no ha dado ninguna; al llegar, sus respuestas ocupan la misma fila sin mover el pie.
 *
 * @param avatar la foto del remitente; sin ella, [appIcon] o, sin nada, sus iniciales.
 * @param suggestion con [replies] vacía, en qué está la petición a Gemini; `null` sin pedir.
 * @param onSuggest pide respuestas a Gemini (también «Reintentar»).
 * @param fromGemini [replies] las ha escrito Gemini, no la app ni Android.
 * @param onExplain mantenerla abre la hoja del porqué, como en las demás placas de Ahora.
 */
@Composable
internal fun MessageCard(
    title: String,
    appLabel: String,
    text: String?,
    replies: List<String>,
    avatar: Bitmap?,
    appIcon: Bitmap?,
    onOpen: () -> Unit,
    onReply: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    suggestion: ReplySuggestion? = null,
    onSuggest: () -> Unit = {},
    fromGemini: Boolean = false,
    onExplain: (() -> Unit)? = null
) {
    val reason = listOfNotNull(appLabel, text).joinToString(stringResource(R.string.list_separator))
    NowPlate(
        icon = {
            when {
                avatar == null && appIcon != null -> AppIcon(appIcon, AlisioTokens.IconSlot)

                // La foto o, sin foto ni icono de la app, las iniciales de quien escribe.
                else -> Avatar(title, AlisioTokens.IconSlot, photo = avatar)
            }
        },
        title = title,
        reason = reason,
        onOpen = onOpen,
        modifier = modifier,
        onLongPress = onExplain,
        below = {
            // Mínimo y no fijo: con la letra grande un chip pasa de 48 dp y no se recorta. El alto sigue
            // estable entre estados porque todos usan el mismo Chip.
            val chipRow =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = AlisioTokens.MinTouch)
                    .padding(horizontal = AlisioTokens.ChipRowInset)
            if (replies.isEmpty()) {
                Row(chipRow, verticalAlignment = Alignment.CenterVertically) { SuggestChip(suggestion, onSuggest) }
            } else {
                val replyDescription =
                    if (fromGemini) R.string.reply_chip_gemini_description else R.string.reply_chip_description
                // Una respuesta a medias no dice qué se enviará: la que no cabe entera se queda fuera.
                ChipLine(chipRow) {
                    replies.forEachIndexed { index, reply ->
                        // Las de Gemini se distinguen de las de la app: ✦ en la primera y TalkBack lo dice
                        // en todas, porque las ha escrito una IA y conviene leerlas antes de enviarlas.
                        Chip(
                            label = reply,
                            icon = R.drawable.ic_auto_awesome.takeIf { fromGemini && index == 0 },
                            contentDescription = stringResource(replyDescription, title, reply),
                            onClick = { onReply(reply) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(AlisioTokens.ChipRowInset))
        }
    ) {
        RoundIconButton(
            R.drawable.ic_close,
            stringResource(R.string.reply_dismiss),
            LocalHomePlate.current.secondary,
            onDismiss,
            iconSize = AlisioTokens.PlateIconSize
        )
    }
}

/**
 * La fila de Gemini en [MessageCard]: «Sugerir respuestas» sin pedir; mientras piensa, el mismo chip
 * con la rueda y sin toque; «Reintentar» tras un fallo que se arregla esperando un poco. Si Gemini no
 * ha dado nada que valga o Android lo ha parado por batería, no hay chip (repetir no serviría): un
 * renglón dice por qué, con la hora de la cuota si se sabe ([LocalNanoQuotaUntil]). Ningún estado se
 * atenúa, porque ninguno está desactivado. TalkBack lee los cambios sin mover el foco.
 */
@Composable
private fun RowScope.SuggestChip(suggestion: ReplySuggestion?, onSuggest: () -> Unit) {
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    val quotaUntil = LocalNanoQuotaUntil.current
    val context = LocalContext.current
    // Sin chip: el motivo en un renglón de la misma fila de 48 dp, así la placa no cambia de alto.
    val notice =
        when {
            suggestion is ReplySuggestion.Done -> stringResource(R.string.reply_suggest_none)

            (suggestion as? ReplySuggestion.Failed)?.reason == NanoFailure.QUOTA ->
                if (quotaUntil > System.currentTimeMillis()) {
                    stringResource(
                        R.string.reply_suggest_paused_until,
                        DateFormat.getTimeFormat(context).format(Date(quotaUntil))
                    )
                } else {
                    stringResource(R.string.reply_suggest_paused)
                }

            else -> null
        }
    if (notice != null) {
        Text(
            text = notice,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomePlate.current.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = live.weight(1f, fill = false).padding(horizontal = 8.dp)
        )
        return
    }
    val failed = stringResource(R.string.search_gemini_failed)
    val retry = stringResource(R.string.search_gemini_retry)
    when (suggestion) {
        null -> Chip(
            label = stringResource(R.string.reply_suggest),
            icon = R.drawable.ic_auto_awesome,
            onClick = onSuggest,
            modifier = live.weight(1f, fill = false)
        )

        ReplySuggestion.Loading -> Chip(
            label = stringResource(R.string.search_gemini_thinking),
            busy = true,
            onClick = {},
            modifier = live.weight(1f, fill = false)
        )

        else -> Chip(
            label = retry,
            icon = R.drawable.ic_auto_awesome,
            contentDescription = stringResource(R.string.two_sentences, failed, retry),
            onClick = onSuggest,
            modifier = live.weight(1f, fill = false)
        )
    }
}

/**
 * La placa de Ahora: icono, título y motivo, y al final lo que haga falta (descartar). Mantenerla
 * explica por qué sale, si se puede ([onLongPress]); para TalkBack es una acción con nombre.
 *
 * @param below una fila bajo el título, dentro de la placa y fuera de su toque (los chips de
 *   respuesta de [MessageCard]). Sin ella la placa es la de siempre.
 */
@Composable
internal fun NowPlate(
    icon: @Composable () -> Unit,
    title: String,
    reason: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    enabled: Boolean = true,
    below: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    val shape = AlisioTokens.CardShape
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LocalHomePlate.current.fill, shape)
    ) {
        val spoken = stringResource(R.string.now_description, title, reason)
        NowPlateRow(icon, onOpen, onLongPress, enabled, onClickLabel = null, trailing) {
            Column(Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AlisioTokens.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalHomePlate.current.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        below?.invoke()
    }
}

/**
 * La misma placa con un solo texto de hasta [maxLines] renglones en lugar de título y motivo, como
 * Tu día, que ocupa el sitio de Ahora: comparten material, alto y espaciado con [NowPlate].
 *
 * @param spoken lo que lee TalkBack en lugar de [text].
 * @param onClickLabel lo que hace el toque, para TalkBack.
 */
@Composable
internal fun NowTextPlate(
    icon: @Composable () -> Unit,
    text: String,
    spoken: String,
    maxLines: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    onLongPress: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    val shape = AlisioTokens.CardShape
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LocalHomePlate.current.fill, shape)
    ) {
        NowPlateRow(icon, onOpen, onLongPress, enabled, onClickLabel, trailing) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = AlisioTokens.Text,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }
            )
        }
    }
}

/** La fila tocable de [NowPlate] y [NowTextPlate]: icono, [body] y lo de detrás. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NowPlateRow(
    icon: @Composable () -> Unit,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    enabled: Boolean,
    onClickLabel: String?,
    trailing: @Composable () -> Unit,
    body: @Composable RowScope.() -> Unit
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = LocalHomePlate.current.rowMinHeight)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = onClickLabel,
                    onLongClickLabel = stringResource(R.string.now_why),
                    onLongClick = onLongPress,
                    onClick = onOpen
                )
                .padding(LocalHomePlate.current.rowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(AlisioTokens.IconGap))
        body()
        trailing()
    }
}

/**
 * Abre lo que está en curso por la pantalla que la propia notificación abre. Alisio cede su permiso
 * de abrir actividades, como con la alarma (`pendingIntentOptions`); si el sistema no lo deja,
 * devuelve `false` y quien llama abre la app por su icono.
 */
private fun Context.sendLive(live: LiveNow): Boolean = sendNotificationIntent(live.open)

/** Lo mismo con la conversación de una respuesta rápida. */
private fun Context.sendMessage(message: PendingMessage): Boolean = sendNotificationIntent(message.open)

private fun Context.sendNotificationIntent(open: PendingIntent?): Boolean {
    if (open == null) return false
    return try {
        open.send(this, 0, null, null, null, null, pendingIntentOptions())
        true
    } catch (e: PendingIntent.CanceledException) {
        Log.w("HomeScreen", "La notificación ya no abre nada", e)
        false
    }
}

/**
 * La hoja del porqué abierta ([NowWhySheet]): de qué placa, su título y cómo corregirla. [onHide] hace
 * lo mismo que la X de la placa; [onForget] solo existe en lo aprendido y [onSilence] en lo que es una app.
 */
private class NowExplaining(
    val subject: WhySubject,
    val title: String,
    val onHide: () -> Unit,
    val onForget: (() -> Unit)?,
    val onSilence: (() -> Unit)? = null
)
