package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.day.DayBriefParts
import dev.jesusmolano.alisio.core.day.DayEvent
import dev.jesusmolano.alisio.core.day.DayWeather
import dev.jesusmolano.alisio.core.dock.stackSwipeOwner
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.glance.GlanceItem
import dev.jesusmolano.alisio.core.glance.WeatherKind
import dev.jesusmolano.alisio.core.notify.UnreadStyle
import dev.jesusmolano.alisio.core.now.ClipOffer
import dev.jesusmolano.alisio.core.now.DayLater
import dev.jesusmolano.alisio.core.now.DayPhase
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSlot
import dev.jesusmolano.alisio.core.now.NowSpot
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.focusSlot
import dev.jesusmolano.alisio.core.scene.NightNow
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.core.scene.normalizeNightDim
import dev.jesusmolano.alisio.core.theme.calmAccent
import dev.jesusmolano.alisio.core.time.ClockAlign
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.wallpaper.veilOver
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.searchHint
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ClockFigure
import dev.jesusmolano.alisio.ui.components.DarkStatusIcons
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.components.liveLookFor
import dev.jesusmolano.alisio.ui.components.nightDim
import dev.jesusmolano.alisio.ui.components.rememberAccentColor
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.components.stableStatusBars
import dev.jesusmolano.alisio.ui.components.wallpaperVeil
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAccent
import dev.jesusmolano.alisio.ui.theme.LocalCalm
import dev.jesusmolano.alisio.ui.theme.LocalHomeNightDim
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.dayAccentColor
import dev.jesusmolano.alisio.ui.theme.nightAccentColor
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

/** Los avisos de muestra del contador de no leídos, en la miniatura y en las teselas de los ajustes. */
internal const val SAMPLE_UNREAD_COUNT = 3

// Por encima de la hora, bajo la búsqueda y, como mínimo, entre los dos: el Inicio sin su hueco central.
private val PreviewTopGap = 8.dp
private val PreviewBottomGap = 24.dp
private val PreviewMiddleGap = 40.dp

// Lo que tarda en desvanecerse arriba lo que sube, y hasta dónde ya no se ve: la barra de estado.
private val PreviewTopFade = 104.dp
private const val PREVIEW_CLEAR_UNTIL = 0.35f

// Lo que le queda al temporizador de muestra de «En curso».
private const val SAMPLE_LIVE_MILLIS = 12 * 60_000L

// Tu día de muestra: el primer evento dentro de dos horas, en punto; mañana suena a las 7:00.
private const val SAMPLE_DAY_EVENT_MILLIS = 2 * 60 * 60_000L

// La ruta de muestra va a un evento dentro de 40 minutos; la tarde de Tu día, a uno dentro de 20.
private const val SAMPLE_ROUTE_MILLIS = 40 * 60_000L

// La placa de la noche de muestra: la alarma suena dentro de siete horas y queda poca batería.
private const val SAMPLE_NIGHT_ALARM_MILLIS = 7 * 60 * 60_000L
private const val SAMPLE_NIGHT_BATTERY = 23
private const val SAMPLE_DAY_LATER_MILLIS = 20 * 60_000L
private const val SAMPLE_ROUND_MILLIS = 60 * 60_000L
private const val SAMPLE_ALARM_HOUR = 7
private const val SAMPLE_MAX = 16
private const val SAMPLE_MIN = 8

// Lo que dura el halo de la placa o la pieza de la opción recién tocada.
private const val GLOW_MILLIS = 1_500L

/**
 * El Inicio de verdad, a su tamaño, para los ajustes: las mismas piezas ([ThreadClock], [NowCard],
 * [PlayerBar], [DockRow], [SearchPill] y el hilo que las une) sobre el fondo de pantalla real, con las
 * opciones de [prefs]. Solo falta su hueco central: por la ventana se ve la parte que cambia la página.
 * Cambia en cuanto cambia una opción. No se puede tocar y TalkBack solo lee su nombre.
 *
 * Va sin fondo propio en lo alto de la pantalla: debajo se ve el Inicio real, que con los ajustes
 * abiertos solo conserva el fondo y su velo.
 *
 * @param swipeOwners claves de las apps y pilas del dock con destino al deslizar: llevan su marca.
 * @param sampleApp la app que hace de sugerencia de Ahora; sin ninguna no hay sugerencia que enseñar.
 * @param notificationsGranted sin el acceso a notificaciones el Inicio real no tiene reproductor ni
 *   puntos, y la miniatura tampoco los enseña aunque estén encendidos.
 * @param onContentHeight recibe el alto que necesita la miniatura para que nada se pise, medido;
 *   quien la pone le da ese alto (más la barra de estado). Recibe también el del pie (el
 *   reproductor, el dock y la píldora, con su aire; sin Ahora ni En curso), para saber cuánto dejar a
 *   la vista al plegarla.
 * @param musicLabel el nombre de la app de música por defecto, para la pieza «Música».
 * @param contentOffset cuánto sube el contenido dentro de la ventana, en píxeles (`previewOffset`): lo
 *   que lleva de la hora al pie. Se lee al dibujar.
 * @param scene la escena que se enseña (la tesela elegida en Ajustes → Escenas), o ninguna: su
 *   pieza del motivo, el orden del pie y, en el coche, [carDock] en lugar del dock; de noche, con
 *   su dock encendido, [nightDock].
 * @param hints lo que han pedido las opciones recién tocadas ([PreviewHints]): la placa de Ahora que
 *   manda aunque otra de más prioridad esté encendida (sin ella, [focusSlot]), la regla de la
 *   sugerencia, la pieza que pasa delante, la hora de muestra, el velo de noche que se elige y el
 *   punto de no leído sin acceso. La placa o la pieza pedida lleva un halo de acento un momento.
 * @param musicIcon el icono de la app de música por defecto, para el reproductor de muestra.
 * @param footerWithNow el pie que se da a [onContentHeight] incluye la placa de Ahora: en las páginas
 *   cuyas opciones la cambian, queda entera a la vista al plegar.
 */
@Composable
fun HomePreview(
    prefs: Prefs,
    dock: List<DockSlot>,
    swipeOwners: Set<String>,
    sampleApp: AppEntry?,
    notificationsGranted: Boolean,
    glance: GlanceData,
    modifier: Modifier = Modifier,
    notes: List<HomeNote> = emptyList(),
    onContentHeight: ((content: Dp, footer: Dp) -> Unit)? = null,
    musicLabel: String? = null,
    contentOffset: () -> Float = { 0f },
    scene: SceneKind? = null,
    carDock: List<AppEntry> = emptyList(),
    nightDock: List<AppEntry> = emptyList(),
    hints: PreviewHints = PreviewHints(),
    musicIcon: Bitmap? = null,
    footerWithNow: Boolean = false
) {
    val context = LocalContext.current
    val description = stringResource(R.string.settings_preview)
    val density = LocalDensity.current
    val assistant = remember(prefs.assistantPackage) { context.appLabel(prefs.assistantPackage) }
    val nightLook = if (scene == SceneKind.NIGHT) prefs.nightLook() else null
    val homeNightDim = LocalHomeNightDim.current
    val clipAddress = stringResource(R.string.settings_preview_clip_address)
    val routeTitle = stringResource(R.string.settings_preview_day_brief_event)
    val unreadCount = SAMPLE_UNREAD_COUNT.takeIf { prefs.unreadStyle == UnreadStyle.COUNT }
    val laterTitle = stringResource(R.string.settings_preview_day_later_event)
    val dotsOn = prefs.unreadDots && nightLook?.hideDots != true
    // Un punto de muestra en cada app que lo tenga encendido: así se ve cuáles calla «Silenciar».
    // Con la pista UnreadSample sale también sin el acceso, para elegir su estilo antes de darlo.
    val dotted =
        remember(dock, dotsOn, prefs.unreadMuted, notificationsGranted, hints.unreadSample) {
            if (!dotsOn || !(notificationsGranted || hints.unreadSample)) {
                emptySet()
            } else {
                dock.indices.filterTo(HashSet()) { i -> dock[i].packages().any { it !in prefs.unreadMuted } }
            }
        }
    // El halo de la placa o la pieza que pidió la última pista: dura un momento y se apaga solo.
    var glowing by remember { mutableStateOf<PreviewGlow?>(null) }
    LaunchedEffect(hints.stamp) {
        glowing = hints.glow
        if (hints.glow != null) {
            delay(GLOW_MILLIS)
            glowing = null
        }
    }
    val liveApps = rememberLiveApps(null, prefs.liveIcons)
    val liveLook = liveLookFor(prefs.iconStyle)
    // Iconos como los del dock del Inicio: con su dato vivo si «Iconos vivos» está encendido.
    val dockIcon: @Composable (AppEntry, Dp) -> Unit = { app, size ->
        if (prefs.liveIcons) {
            LiveAppIcon(app, size, liveApps, liveLook, player = null, timers = emptyMap())
        } else {
            AppIcon(app.icon, size)
        }
    }
    // El acento con la prioridad de `rememberActivityAccent`: la escena Noche solo lo cambia con
    // «Acento suave» (la calma); si no, el de los ajustes, salvo que el color del día lo recalcule a
    // la hora de muestra.
    val nightAccent = nightAccentColor(prefs.nightAccent, prefs.customNightAccent)
    val chosenAccent = rememberAccentColor(prefs.accent, prefs.customAccent)
    val realNow = rememberNow()
    // Con una hora de muestra, todo lo que depende de la hora (reloj, piezas, placas, acento) la usa.
    val now = hints.sampleTime?.let { realNow.with(it) } ?: realNow
    val accent =
        when {
            nightLook?.softAccent == true -> Color(calmAccent(nightAccent.toArgb(), AlisioTokens.OnAccent.toArgb()))

            prefs.dayAccent && hints.sampleTime != null -> {
                val place = prefs.weatherPlace
                dayAccentColor(
                    day = chosenAccent,
                    night = nightAccent,
                    now = now,
                    latitude = place?.latitude ?: glance.location?.latitude,
                    longitude = place?.longitude ?: glance.location?.longitude
                )
            }

            else -> LocalAccent.current
        }
    // El velo de noche que se está eligiendo manda sobre el guardado mientras se arrastra.
    val nightVeil = nightLook?.let { look -> hints.nightDimDraft?.let { normalizeNightDim(it) / 100f } ?: look.dim }
    // Lo que miden de verdad la columna de arriba y la de abajo, en píxeles de pantalla.
    var topPx by remember { mutableIntStateOf(0) }
    var bottomPx by remember { mutableIntStateOf(0) }
    var nowPx by remember { mutableIntStateOf(0) }
    if (onContentHeight != null && topPx > 0 && bottomPx > 0) {
        val content = with(density) { (topPx + bottomPx).toDp() } + PreviewTopGap + PreviewBottomGap + PreviewMiddleGap
        // El pie que queda a la vista al plegar: reproductor, dock y píldora. Ahora o En curso solo
        // cuentan con [footerWithNow]: con ellos y la letra grande el cuerpo apenas subiría. La columna
        // de Ahora ya lleva su separación (PlateGap) debajo de la placa.
        val footerPx = if (footerWithNow) bottomPx else (bottomPx - nowPx).coerceAtLeast(0)
        val footer = with(density) { footerPx.toDp() } + PreviewMiddleGap + PreviewBottomGap
        LaunchedEffect(content, footer) { onContentHeight(content, footer) }
    }
    val ink = rememberHomeInk(prefs, accent, hints.lineDraft)
    DarkStatusIcons(on = ink.isDark)
    Box(
        modifier
            .wallpaperVeil(
                prefs.wallpaperDim.factor,
                rememberLightWallpaper(),
                overHome = true,
                clear = { ink.darkness }
            )
            // El Inicio de debajo funde su velo de noche al abrir y cerrar los ajustes (allí no hay calma):
            // aquí va solo lo que le falte en cada fotograma, o se vería un doble velo durante el fundido.
            .nightDim { veilOver(nightVeil ?: 0f, under = homeNightDim()) }
            .clearAndSetSemantics { contentDescription = description }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                // Al ir de la hora al pie, lo que sube se desvanece bajo la barra de estado: sin corte.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    val fade = PreviewTopFade.toPx()
                    val hidden = (contentOffset() / fade).coerceIn(0f, 1f)
                    if (hidden > 0f) {
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 1f - hidden),
                                PREVIEW_CLEAR_UNTIL to Color.Black.copy(alpha = 1f - hidden),
                                1f to Color.Black,
                                endY = fade
                            ),
                            size = Size(size.width, fade),
                            blendMode = BlendMode.DstIn
                        )
                    }
                }
                // Como el Inicio: con la barra de estado oculta no sube hasta la cámara.
                .windowInsetsPadding(stableStatusBars())
        ) {
            // De noche, la calma con el aspecto elegido, como en el Inicio (los ajustes la apagan).
            // Las placas con la opacidad y la densidad de estas Prefs, que pueden ser las de una
            // tesela.
            CompositionLocalProvider(
                LocalCalm provides nightLook,
                LocalAccent provides accent,
                LocalHomePlate provides AlisioTokens.homePlate(prefs.plateOpacity, prefs.plateDensity)
            ) {
                val nowGlow = glowing == PreviewGlow.NOW
                // Las placas de Ahora: con el halo de acento mientras dura la pista de su opción.
                val nowModifier =
                    Modifier
                        .padding(horizontal = AlisioTokens.Outset)
                        .selectedTile(nowGlow, AlisioTokens.CardShape)
                val figure = remember { ClockFigure() }
                // El contenido se mide entero aunque no quepa (`unbounded`) y, si sobra sitio,
                // llega hasta
                // abajo: el hilo une siempre la hora con la búsqueda.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val windowHeight = maxHeight
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .wrapContentHeight(Alignment.Top, unbounded = true)
                            .graphicsLayer { translationY = -contentOffset() }
                    ) {
                        var threadHeight by remember { mutableIntStateOf(0) }
                        val footerTop = {
                            threadHeight - bottomPx.toFloat() - with(density) { PreviewBottomGap.toPx() }
                        }
                        FooterVeil(
                            top = footerTop,
                            color = AlisioTokens.footerVeil(prefs.plateOpacity),
                            modifier = Modifier.matchParentSize()
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = windowHeight)
                                .padding(top = PreviewTopGap, bottom = PreviewBottomGap),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { topPx = it.height }
                                    .padding(start = AlisioTokens.Edge, end = AlisioTokens.Edge + RailClearance)
                            ) {
                                // Con muestras para las piezas encendidas que hoy no tienen nada que decir: se ve
                                // dónde y cómo queda cada una al elegirla.
                                val pieces =
                                    if (prefs.glance.isEmpty()) {
                                        emptyList()
                                    } else {
                                        glancePieces(
                                            prefs,
                                            glance,
                                            now.toInstant().toEpochMilli(),
                                            sample = true,
                                            music = musicLabel?.let { MusicGlance(it) {} }
                                        )
                                    }
                                ClockBlock(
                                    prefs = prefs,
                                    now = now,
                                    ink = ink,
                                    // La pieza de la opción recién tocada pasa delante: si no caben todas, podría
                                    // quedarse fuera y no verse.
                                    pieces =
                                        pieces.sortedByDescending { hints.glance != null && it.item == hints.glance },
                                    figure = figure,
                                    highlight = hints.glance.takeIf { glowing == PreviewGlow.GLANCE },
                                    scene = scene
                                ) {
                                    if (prefs.homeNotes) SampleNotes(prefs, notes)
                                }
                            }
                            Spacer(Modifier.height(PreviewMiddleGap))
                            Column(Modifier.onSizeChanged { bottomPx = it.height }) {
                                val sceneDock =
                                    when {
                                        scene == SceneKind.CAR -> carDock
                                        scene == SceneKind.NIGHT && prefs.nightDock -> nightDock
                                        else -> emptyList()
                                    }.takeIf { it.isNotEmpty() }
                                val hasDock = sceneDock != null || dock.isNotEmpty()
                                val playerShown = prefs.playerEnabled && notificationsGranted
                                val showPill = prefs.showSearchPill
                                val nowGap =
                                    if ((!scene.playerFirst() && playerShown) || hasDock || showPill) {
                                        AlisioTokens.PlateGap
                                    } else {
                                        0.dp
                                    }
                                val playerGap = if (hasDock || showPill) AlisioTokens.PlateGap else 0.dp
                                AnimatedVisibility(
                                    visible = scene.playerFirst() && playerShown,
                                    enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                                    exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
                                ) {
                                    SamplePlayer(musicIcon, musicLabel, gap = AlisioTokens.PlateGap)
                                }
                                // Ahora o En curso se miden aparte: no cuentan en el pie que queda a la vista
                                // al plegar.
                                // Sin tarjeta, la columna mide 0.
                                Column(Modifier.onSizeChanged { nowPx = it.height }) {
                                    val nowMillis = now.toInstant().toEpochMilli()
                                    // Una sola placa, con el mismo orden que el Inicio (focusSlot): en curso >
                                    // responder > ruta > lo copiado > Tu día > la sugerencia. La opción recién
                                    // tocada ([hints]) manda: si no, una de más prioridad la taparía y no se vería.
                                    val samples =
                                        buildSet {
                                            if (prefs.nowEnabled && prefs.liveNow && notificationsGranted) {
                                                add(NowSlot.LIVE)
                                            }
                                            if (prefs.quickRepliesOn() && notificationsGranted) add(NowSlot.REPLY)
                                            if (prefs.nowEnabled && prefs.nowRoute) add(NowSlot.ROUTE)
                                            if (scene == SceneKind.NIGHT && (prefs.nightAlarm || prefs.nightCharge)) {
                                                add(NowSlot.NIGHT)
                                            }
                                            if (prefs.nowEnabled && prefs.nowClip) add(NowSlot.CLIP)
                                            if (prefs.dayBrief) add(NowSlot.DAY)
                                            if (prefs.nowEnabled && sampleApp != null) add(NowSlot.HABIT)
                                        }
                                    val sampleSlot = hints.now?.takeIf { it in samples } ?: focusSlot(samples, scene)
                                    AnimatedContent(
                                        targetState = sampleSlot,
                                        transitionSpec = { AlisioMotion.contentChange() },
                                        label = "preview-now-slot"
                                    ) { shownSlot ->
                                        Column(Modifier.fillMaxWidth()) {
                                            // Con «En curso» encendido, el Inicio pone en el sitio de Ahora lo
                                            // que está pasando
                                            // (HomeScreen hace la misma cuenta): aquí, un temporizador de muestra.
                                            if (shownSlot == NowSlot.LIVE) {
                                                LiveCard(
                                                    live = sampleLive(now.toInstant().toEpochMilli()),
                                                    appLabel = stringResource(R.string.settings_preview_live_app),
                                                    icon = null,
                                                    onOpen = {},
                                                    modifier = nowModifier,
                                                    onDismiss = {}
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.REPLY) {
                                                val sender =
                                                    stringResource(
                                                        if (prefs.quickRepliesGroups) {
                                                            R.string.settings_preview_reply_group
                                                        } else {
                                                            R.string.settings_preview_reply_sender
                                                        }
                                                    )
                                                MessageCard(
                                                    title = sender,
                                                    appLabel = stringResource(R.string.settings_preview_reply_app),
                                                    text = stringResource(R.string.settings_preview_reply_text),
                                                    avatar = null,
                                                    appIcon = null,
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.ROUTE) {
                                                // La ruta de muestra: un evento con lugar dentro de 40 minutos.
                                                RouteCard(
                                                    event =
                                                        CalendarEvent(
                                                            id = -1,
                                                            title = routeTitle,
                                                            begin = nowMillis + SAMPLE_ROUTE_MILLIS,
                                                            end = nowMillis + SAMPLE_ROUTE_MILLIS * 2,
                                                            allDay = false,
                                                            declined = false,
                                                            location =
                                                                stringResource(R.string.settings_preview_route_place)
                                                        ),
                                                    clockFormat = prefs.clockFormat,
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    onExplain = {},
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.NIGHT) {
                                                // La placa de la noche de muestra, con las partes encendidas: la alarma
                                                // de dentro de unas horas y poca batería sin cargar.
                                                NightCard(
                                                    night =
                                                        NightNow(
                                                            alarmAt = (nowMillis + SAMPLE_NIGHT_ALARM_MILLIS).takeIf {
                                                                prefs.nightAlarm
                                                            },
                                                            chargePercent =
                                                                SAMPLE_NIGHT_BATTERY.takeIf { prefs.nightCharge }
                                                        ),
                                                    clockFormat = prefs.clockFormat,
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    onExplain = {},
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.CLIP) {
                                                ClipCard(
                                                    offer =
                                                        ClipOffer.Place(
                                                            clipAddress,
                                                            key = ""
                                                        ),
                                                    clockFormat = prefs.clockFormat,
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    onExplain = {},
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.DAY && prefs.dayPhasesOn()) {
                                                // Tu día de la tarde: lo que queda, con «en 20 min».
                                                DayLaterCard(
                                                    later =
                                                        DayLater(
                                                            phase = DayPhase.AFTERNOON,
                                                            date = now.toLocalDate(),
                                                            first =
                                                                DayEvent(
                                                                    laterTitle,
                                                                    nowMillis + SAMPLE_DAY_LATER_MILLIS,
                                                                    allDay = false
                                                                ),
                                                            count = 2,
                                                            alarmAt = null
                                                        ),
                                                    clockFormat = prefs.clockFormat,
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    onExplain = {},
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.DAY) {
                                                // Tu día, con datos fijos de muestra y no los reales: se ve dónde
                                                // sale y cómo se lee.
                                                val sample = sampleDayBrief(prefs, nowMillis)
                                                DayBriefCard(
                                                    parts = sample,
                                                    clockFormat = prefs.clockFormat,
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    line = if (prefs.dayBriefNano()) {
                                                        sampleDayLine(
                                                            sample,
                                                            prefs.clockFormat
                                                        )
                                                    } else {
                                                        null
                                                    },
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            } else if (shownSlot == NowSlot.HABIT && sampleApp != null) {
                                                val sample =
                                                    sampleSuggestion(
                                                        prefs,
                                                        sampleApp,
                                                        now.toInstant().toEpochMilli(),
                                                        stringResource(R.string.settings_preview_device),
                                                        hints.nowRule
                                                    )
                                                NowCard(
                                                    suggestion = sample,
                                                    // Lo que no es una app lleva su dibujo, no el icono de la
                                                    // app de muestra.
                                                    app = sampleApp.takeIf { sample.rule.opensApp },
                                                    personName = stringResource(R.string.settings_preview_caller),
                                                    onOpen = {},
                                                    onDismiss = {},
                                                    modifier = nowModifier
                                                )
                                                if (nowGap > 0.dp) Spacer(Modifier.height(nowGap))
                                            }
                                        }
                                    }
                                }
                                AnimatedVisibility(
                                    visible = !scene.playerFirst() && playerShown,
                                    enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                                    exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
                                ) {
                                    SamplePlayer(musicIcon, musicLabel, gap = playerGap)
                                }
                                val iconSize = rememberDockIconSize(sceneDock?.size ?: dock.size)
                                if (sceneDock != null) {
                                    DockRow(plate = prefs.dockPlate) {
                                        sceneDock.forEach { app ->
                                            DockIcon(
                                                label = app.label,
                                                showLabel = prefs.dockLabels,
                                                size = iconSize,
                                                onWallpaper = !prefs.dockPlate,
                                                modifier =
                                                    Modifier.width(dockCellWidth(iconSize)).padding(vertical = 4.dp)
                                            ) { dockIcon(app, iconSize) }
                                        }
                                    }
                                    if (showPill) Spacer(Modifier.height(AlisioTokens.PlateGap))
                                } else if (dock.isNotEmpty()) {
                                    DockRow(plate = prefs.dockPlate) {
                                        dock.forEachIndexed { position, slot ->
                                            DockIcon(
                                                label = slot.label(),
                                                showLabel = prefs.dockLabels && slot != DockSlot.Empty,
                                                size = iconSize,
                                                unread = position in dotted,
                                                unreadCount = unreadCount,
                                                swipeMark = prefs.dockGestures && slot.hasTarget(position, swipeOwners),
                                                onWallpaper = !prefs.dockPlate,
                                                modifier =
                                                    Modifier.width(dockCellWidth(iconSize)).padding(vertical = 4.dp)
                                            ) {
                                                if (slot is DockSlot.App) {
                                                    dockIcon(
                                                        slot.app,
                                                        iconSize
                                                    )
                                                } else {
                                                    DockSlotIcon(slot, iconSize)
                                                }
                                            }
                                        }
                                    }
                                    if (showPill) Spacer(Modifier.height(AlisioTokens.PlateGap))
                                }
                                if (showPill) {
                                    SearchPill(
                                        searchHint(assistant),
                                        onClick = {},
                                        Modifier.padding(horizontal = AlisioTokens.Outset),
                                        onVoiceClick = {}
                                    )
                                }
                            }
                        }
                        val lift by animateDpAsState(
                            if (prefs.showSearchPill) PreviewBottomGap else -ThreadBeyond,
                            AlisioMotion.line(),
                            label = "preview-thread"
                        )
                        Box(Modifier.matchParentSize().onSizeChanged { threadHeight = it.height }) {
                            HomeThread(
                                HomeThreadScene(
                                    figure = figure,
                                    ink = ink,
                                    clockOrigin = {
                                        with(density) { Offset(AlisioTokens.Edge.toPx(), PreviewTopGap.toPx()) }
                                    },
                                    searchY = { threadHeight - with(density) { lift.toPx() } },
                                    footerTop = footerTop
                                )
                            )
                        }
                    }
                }
            }
        }
        // Encima de todo y sin hacer nada: los toques no llegan a las piezas, que aquí son un dibujo.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {})
    }
}

/**
 * Las notas, o una de muestra si aún no hay ninguna: se ve dónde salen al encenderlas. Con «Evento o
 * alarma» lleva fecha, y se ve su icono detrás; con «Entender con Gemini», una segunda que el lector no
 * saca lleva la estrella.
 */
@Composable
private fun SampleNotes(prefs: Prefs, notes: List<HomeNote>) {
    val sample =
        stringResource(
            if (prefs.noteActions) R.string.settings_preview_note_agenda else R.string.settings_preview_note
        )
    val geminiSample = stringResource(R.string.settings_preview_note_gemini)
    val written = remember { System.currentTimeMillis() }
    val shown =
        notes.ifEmpty {
            listOfNotNull(
                HomeNote(id = -1, text = sample, createdAt = written),
                HomeNote(id = -2, text = geminiSample, createdAt = written).takeIf { prefs.noteGemini() }
            )
        }
    NotesLine(
        shown,
        onStrike = {},
        onOpenLink = {},
        modifier = Modifier.clockSide(prefs.clockAlign),
        interactive = false,
        agenda = prefs.noteActions,
        gemini = prefs.noteGemini(),
        centered = prefs.clockAlign == ClockAlign.CENTER
    )
}

/**
 * Tu día de ejemplo: dos eventos, el primero dentro de un par de horas, y la alarma de mañana. El
 * tiempo solo si su pieza está encendida, como en el Inicio.
 */
@Composable
internal fun sampleDayBrief(prefs: Prefs, nowMillis: Long): DayBriefParts {
    val title = stringResource(R.string.settings_preview_day_brief_event)
    val zone = ZoneId.systemDefault()
    val firstAt = nowMillis + SAMPLE_DAY_EVENT_MILLIS
    val alarmAt =
        Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate().plusDays(1)
            .atTime(SAMPLE_ALARM_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
    return DayBriefParts(
        timedCount = 2,
        first = DayEvent(title, firstAt - firstAt % SAMPLE_ROUND_MILLIS, allDay = false),
        allDay = null,
        weather =
            DayWeather(WeatherKind.PARTLY_CLOUDY, SAMPLE_MAX, SAMPLE_MIN).takeIf { GlanceItem.WEATHER in prefs.glance },
        alarmAt = alarmAt,
        emptyCalendar = false
    )
}

/**
 * La frase de Gemini de ejemplo, con las horas de [sample]: con «Frase de Gemini» encendida se ve
 * cómo se lee la placa sin la plantilla. Es un texto fijo, no se pide a Nano.
 */
@Composable
internal fun sampleDayLine(sample: DayBriefParts, clockFormat: ClockFormat): String? {
    val first = sample.first ?: return null
    val alarm = sample.alarmAt ?: return null
    return stringResource(
        R.string.settings_preview_day_brief_line,
        formatShortTime(first.begin, clockFormat),
        formatShortTime(alarm, clockFormat)
    )
}

/** Algo en curso de ejemplo: un temporizador al que le quedan unos minutos. */
@Composable
private fun sampleLive(nowMillis: Long) = LiveNow(
    key = "",
    packageName = "",
    title = stringResource(R.string.settings_preview_live_title),
    text = null,
    countdownTo = nowMillis + SAMPLE_LIVE_MILLIS,
    open = null
)

/**
 * El reproductor de muestra con su separación, en el sitio que le toque. Con la app de música por
 * defecto elegida, lleva su icono y su nombre: así se ve qué cambia al elegirla.
 */
@Composable
private fun SamplePlayer(icon: Bitmap?, label: String?, gap: Dp) {
    PlayerBar(
        player = samplePlayer(label),
        appIcon = icon,
        onOpen = {},
        onToggle = {},
        onNext = {},
        onHide = {},
        modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
    )
    if (gap > 0.dp) Spacer(Modifier.height(gap))
}

/**
 * La sugerencia de muestra: la de la última regla encendida en los ajustes de Ahora, para que se vea
 * qué dirá la placa al encenderla. Sin ninguna, la costumbre horaria.
 *
 * @param device el dispositivo de muestra de la regla de Bluetooth: sin él, la placa diría « conectado».
 * @param rule la regla de la opción recién tocada (`PreviewHint.NowRule`): manda sobre las encendidas.
 */
private fun sampleSuggestion(
    prefs: Prefs,
    app: AppEntry,
    nowMillis: Long,
    device: String,
    rule: NowRule? = null
): NowSuggestion {
    val shown =
        rule ?: when {
            prefs.nowCallBack -> NowRule.CALL_BACK
            prefs.nowNearby -> NowRule.NEARBY
            prefs.nowPlace -> NowRule.PLACE
            else -> NowRule.HABIT
        }
    return when (shown) {
        NowRule.CALL_BACK ->
            NowSuggestion(NowRule.CALL_BACK, "", since = nowMillis - SAMPLE_CALL_AGO_MILLIS, evidence = 1)

        NowRule.NEARBY -> NowSuggestion(NowRule.NEARBY, NearbyKind.FOOD.id, spot = SAMPLE_SPOT)

        NowRule.BLUETOOTH -> NowSuggestion(NowRule.BLUETOOTH, app.key.toString(), device = device)

        else -> NowSuggestion(shown, app.key.toString())
    }
}

// El sitio de muestra de «Sitios cercanos»: un nombre corriente a una distancia corriente.
private val SAMPLE_SPOT = NowSpot("La Tasca", 0.0, 0.0, 250)

// La llamada de muestra de «Devolver llamadas»: perdida hace veinte minutos.
private const val SAMPLE_CALL_AGO_MILLIS = 20 * 60_000L

/** Un tema de ejemplo: el reproductor real solo existe mientras suena algo. */
@Composable
private fun samplePlayer(appLabel: String?) = NowPlaying(
    packageName = "",
    appLabel = appLabel ?: stringResource(R.string.settings_preview_artist),
    title = stringResource(R.string.settings_preview_track),
    artist = null,
    art = null,
    playing = true,
    canSkip = true
)

private fun DockSlot.label(): String = when (this) {
    DockSlot.Empty -> ""
    is DockSlot.App -> app.label
    is DockSlot.Stack -> name
}

/** Una app suelta comprueba su `AppKey`; una pila, su clave `stackSwipeOwner(position)`. */
private fun DockSlot.hasTarget(position: Int, owners: Set<String>): Boolean = when (this) {
    DockSlot.Empty -> false
    is DockSlot.App -> app.key.toString() in owners
    is DockSlot.Stack -> stackSwipeOwner(position) in owners
}

private fun DockSlot.packages(): List<String> = when (this) {
    DockSlot.Empty -> emptyList()
    is DockSlot.App -> listOf(app.component.packageName)
    is DockSlot.Stack -> apps.map { it.component.packageName }
}
