package dev.jesusmolano.alisio.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.dock.DOCK_ITEM_SPARE_DP
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSpot
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.scene.SceneKind
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.glance.GlanceData
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.search.appLabel
import dev.jesusmolano.alisio.feature.search.searchHint
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.ClockText
import dev.jesusmolano.alisio.ui.components.DockIcon
import dev.jesusmolano.alisio.ui.components.formatClock
import dev.jesusmolano.alisio.ui.components.rememberLightWallpaper
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.stableStatusBars
import dev.jesusmolano.alisio.ui.components.wallpaperVeil
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalCalm
import dev.jesusmolano.alisio.ui.theme.onWallpaper

// Cuánto se reduce el Inicio: con esto caben a la vez la hora, Ahora, el reproductor, el dock y la
// píldora en el alto de la ventana de los ajustes.
private const val PREVIEW_SCALE = 0.66f

// La hora de la miniatura, como fracción de AlisioTokens.Clock en sus unidades ya reducidas: con
// 112 sp sale a 64, unos 42 sp reales (la guía pedía 48, que ya pisaba la sugerencia). A su tamaño
// del Inicio se comería media ventana.
private const val PREVIEW_CLOCK_RATIO = 64f / 112f

// El aire de la miniatura bajo la barra de estado, sobre su borde de abajo y entre sus dos columnas.
private val PreviewTopGap = 8.dp
private val PreviewBottomGap = 20.dp
private val PreviewMiddleGap = 16.dp

// Lo que le queda al temporizador de muestra de «En curso».
private const val SAMPLE_LIVE_MILLIS = 12 * 60_000L

/**
 * El Inicio en miniatura, para los ajustes: las mismas piezas del Inicio ([NowCard], [PlayerBar],
 * [DockRow], [SearchPill]) dibujadas a escala sobre el fondo de pantalla real, con las opciones de
 * [prefs]. Cambia en cuanto cambia una opción. No se puede tocar y TalkBack solo lee su nombre.
 *
 * Va sin fondo propio en lo alto de la pantalla: debajo se ve el Inicio real, que con los ajustes
 * abiertos solo conserva el fondo y su velo.
 *
 * @param swipeOwners claves de las apps del dock con destino al deslizar: llevan su marca.
 * @param sampleApp la app que hace de sugerencia de Ahora; sin ninguna no hay sugerencia que enseñar.
 * @param notificationsGranted sin el acceso a notificaciones el Inicio real no tiene reproductor ni
 *   puntos, y la miniatura tampoco los enseña aunque estén encendidos.
 * @param onContentHeight recibe el alto que necesita la miniatura para que nada se pise, medido;
 *   quien la pone le da ese alto (más la barra de estado). Recibe también el del pie (el
 *   reproductor, el dock y la píldora, con su aire; sin Ahora ni En curso), para saber cuánto dejar a
 *   la vista al plegarla.
 * @param musicLabel el nombre de la app de música por defecto, para la pieza «Música».
 * @param contentOffset cuánto sube el contenido dentro de la ventana, en píxeles (`previewOffset`):
 *   así el pie sigue a la vista cuando los ajustes tapan la parte de abajo. Se lee al dibujar.
 * @param scene la escena que se enseña (la tesela elegida en Ajustes → Escenas), o ninguna: su
 *   pieza del motivo, el orden del pie y, en el coche, [carDock] en lugar del dock.
 * @param bleed lo que la miniatura sigue por debajo de su alto útil, tapado por quien la pone (la
 *   hoja de los ajustes): solo fondo y velo, con el contenido colocado como sin él. Así, en la curva
 *   de las esquinas de la hoja se ve la miniatura y no lo que hay detrás. [modifier] le da el alto con
 *   este tramo incluido.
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
    bleed: Dp = 0.dp
) {
    val context = LocalContext.current
    val description = stringResource(R.string.settings_preview)
    val density = LocalDensity.current
    // Todo lo de dentro mide con esta densidad: cada pieza sale reducida sin tocar su código.
    val miniature = remember(density) { Density(density.density * PREVIEW_SCALE, density.fontScale) }
    // El mismo ancho que la pantalla, reducido: las piezas guardan entre sí las proporciones del Inicio.
    val width = with(density) { (LocalWindowInfo.current.containerSize.width * PREVIEW_SCALE).toDp() }
    val assistant = remember(prefs.assistantPackage) { context.appLabel(prefs.assistantPackage) }
    // Un solo punto de muestra, en la primera app que lo tenga encendido: enseña cómo es, no cuántos hay.
    val dotted =
        remember(dock, prefs.unreadDots, prefs.unreadMuted, notificationsGranted) {
            if (!prefs.unreadDots || !notificationsGranted) {
                -1
            } else {
                dock.indexOfFirst { slot -> slot.packages().any { it !in prefs.unreadMuted } }
            }
        }
    // Lo que miden de verdad la columna de arriba y la de abajo, en píxeles de pantalla.
    var topPx by remember { mutableIntStateOf(0) }
    var bottomPx by remember { mutableIntStateOf(0) }
    var nowPx by remember { mutableIntStateOf(0) }
    if (onContentHeight != null && topPx > 0 && bottomPx > 0) {
        val content = with(density) { (topPx + bottomPx).toDp() } + PreviewTopGap + PreviewBottomGap + PreviewMiddleGap
        // El pie que queda a la vista al plegar: reproductor, dock y píldora. Ahora o En curso no
        // cuentan: con ellos y la letra grande el cuerpo apenas subiría.
        val footer =
            with(density) { (bottomPx - nowPx).coerceAtLeast(0).toDp() } + PreviewMiddleGap + PreviewBottomGap
        LaunchedEffect(content, footer) { onContentHeight(content, footer) }
    }
    Box(
        modifier
            .wallpaperVeil(prefs.wallpaperDim.factor, rememberLightWallpaper(), overHome = true, bleed = bleed)
            .clearAndSetSemantics { contentDescription = description }
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                // Como el Inicio: con la barra de estado oculta la miniatura no sube hasta la cámara.
                .windowInsetsPadding(stableStatusBars())
                // Lo que sube con contentOffset se corta bajo la barra de estado, no junto a la cámara.
                // Solo en vertical: las sombras o el punto de no leído pueden salirse del ancho.
                .drawWithContent {
                    clipRect(left = -size.width, right = size.width * 2) { this@drawWithContent.drawContent() }
                }
                .graphicsLayer { translationY = -contentOffset() }
                .padding(top = PreviewTopGap, bottom = PreviewBottomGap + bleed)
                .width(width)
                .fillMaxHeight()
        ) {
            // De noche, la calma: los iconos en grises, como en el Inicio (los ajustes la apagan).
            CompositionLocalProvider(LocalDensity provides miniature, LocalCalm provides (scene == SceneKind.NIGHT)) {
                val clock = AlisioTokens.Clock.copy(fontWeight = AlisioTokens.clockWeight(prefs.clockWeight))
                val clockSize = clock.fontSize * PREVIEW_CLOCK_RATIO * AlisioTokens.clockScale(prefs.clockSize)
                val now = rememberNow()
                // Cada columna se mide entera aunque no quepa (`unbounded`): la ventana crece con ella y
                // nunca se pisan, sea cual sea el tamaño de la hora, de la letra o de cada pieza.
                Column(
                    Modifier
                        .align(Alignment.TopStart)
                        .wrapContentHeight(Alignment.Top, unbounded = true)
                        .onSizeChanged { topPx = it.height }
                        .padding(horizontal = AlisioTokens.Edge)
                ) {
                    ClockText(
                        text = formatClock(now, prefs.clockFormat),
                        style = clock.copy(fontSize = clockSize, lineHeight = clockSize).onWallpaper()
                    )
                    // La línea bajo la hora, con muestras para lo encendido que hoy no tiene nada que
                    // decir: se ve dónde y cómo queda cada pieza al elegirla. La escena va en su propio
                    // renglón, como en el Inicio (ClockAndDate).
                    val scenePieceShown = scene?.let { scenePiece(it) {} }
                    if (prefs.glance.isNotEmpty() || scenePieceShown != null) {
                        val pieces =
                            glancePieces(
                                prefs,
                                glance,
                                now.toInstant().toEpochMilli(),
                                sample = true,
                                music = musicLabel?.let { MusicGlance(it) {} }
                            )
                        val date = formatHomeDate(now)
                        val style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium
                        ).onWallpaper()
                        Text(
                            text = date,
                            style = style,
                            // Los mismos márgenes que en el Inicio (ClockAndDate).
                            modifier =
                                Modifier
                                    .padding(top = 4.dp, end = 12.dp)
                                    .heightIn(min = AlisioTokens.InfoRow)
                                    .wrapContentHeight()
                        )
                        if (scenePieceShown != null) {
                            GlanceLine(
                                listOf(scenePieceShown),
                                Modifier.padding(bottom = if (pieces.isEmpty()) 4.dp else 0.dp),
                                interactive = false
                            )
                        }
                        if (pieces.isNotEmpty()) {
                            GlanceLine(
                                pieces,
                                Modifier.padding(bottom = 4.dp),
                                interactive = false
                            )
                        }
                    }
                    // Las notas, o una de muestra si aún no hay ninguna: se ve dónde salen al encenderlas.
                    if (prefs.homeNotes) {
                        val sample = stringResource(R.string.settings_preview_note)
                        val shown = notes.ifEmpty { listOf(HomeNote(id = -1, text = sample, createdAt = 0)) }
                        NotesLine(shown, onStrike = {}, onOpenLink = {}, interactive = false)
                    }
                }
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .wrapContentHeight(Alignment.Bottom, unbounded = true)
                        .onSizeChanged { bottomPx = it.height }
                ) {
                    // El mismo orden que el Inicio: con el coche o los auriculares, el reproductor primero.
                    val playerShown = prefs.playerEnabled && notificationsGranted
                    if (scene.playerFirst() && playerShown) SamplePlayer()
                    // Ahora o En curso se miden aparte: no cuentan en el pie que queda a la vista al plegar.
                    // Sin tarjeta, la columna mide 0.
                    Column(Modifier.onSizeChanged { nowPx = it.height }) {
                        // Con «En curso» encendido, el Inicio pone en el sitio de Ahora lo que está pasando
                        // (HomeScreen hace la misma cuenta): aquí, un temporizador de muestra.
                        if (prefs.nowEnabled && prefs.liveNow && notificationsGranted) {
                            LiveCard(
                                live = sampleLive(now.toInstant().toEpochMilli()),
                                appLabel = stringResource(R.string.settings_preview_live_app),
                                icon = null,
                                onOpen = {},
                                modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                            )
                            Spacer(Modifier.height(AlisioTokens.PlateGap))
                        } else if (prefs.nowEnabled && sampleApp != null) {
                            val sample = sampleSuggestion(prefs, sampleApp, now.toInstant().toEpochMilli())
                            NowCard(
                                suggestion = sample,
                                // Lo que no es una app lleva su dibujo, no el icono de la app de muestra.
                                app = sampleApp.takeIf { sample.rule.opensApp },
                                personName = stringResource(R.string.settings_preview_caller),
                                onOpen = {},
                                onDismiss = {},
                                modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
                            )
                            Spacer(Modifier.height(AlisioTokens.PlateGap))
                        }
                    }
                    if (!scene.playerFirst() && playerShown) SamplePlayer()
                    // En el coche, su dock (de solo lectura en el Inicio) en lugar del de siempre.
                    val sceneDock = carDock.takeIf { scene == SceneKind.CAR && it.isNotEmpty() }
                    val iconSize = rememberDockIconSize(sceneDock?.size ?: dock.size)
                    if (sceneDock != null) {
                        DockRow {
                            sceneDock.forEach { app ->
                                DockIcon(
                                    label = app.label,
                                    showLabel = prefs.dockLabels,
                                    size = iconSize,
                                    onWallpaper = true,
                                    modifier = Modifier.width(iconSize + DOCK_ITEM_SPARE_DP.dp).padding(vertical = 4.dp)
                                ) { AppIcon(app.icon, iconSize) }
                            }
                        }
                        Spacer(Modifier.height(AlisioTokens.PlateGap))
                    } else if (dock.isNotEmpty()) {
                        DockRow {
                            dock.forEachIndexed { position, slot ->
                                DockIcon(
                                    label = slot.label(),
                                    showLabel = prefs.dockLabels && slot != DockSlot.Empty,
                                    size = iconSize,
                                    unread = position == dotted,
                                    swipeMark = prefs.dockGestures && slot.hasTarget(swipeOwners),
                                    onWallpaper = true,
                                    modifier = Modifier.width(iconSize + DOCK_ITEM_SPARE_DP.dp).padding(vertical = 4.dp)
                                ) { DockSlotIcon(slot, iconSize) }
                            }
                        }
                        Spacer(Modifier.height(AlisioTokens.PlateGap))
                    }
                    SearchPill(searchHint(assistant), onClick = {}, Modifier.padding(horizontal = AlisioTokens.Outset))
                }
            }
        }
        // Encima de todo y sin hacer nada: los toques no llegan a las piezas, que aquí son un dibujo.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {})
    }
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

/** El reproductor de muestra con su separación, en el sitio que le toque. */
@Composable
private fun SamplePlayer() {
    PlayerBar(
        player = samplePlayer(),
        appIcon = null,
        onOpen = {},
        onToggle = {},
        onNext = {},
        onHide = {},
        modifier = Modifier.padding(horizontal = AlisioTokens.Outset)
    )
    Spacer(Modifier.height(AlisioTokens.PlateGap))
}

/**
 * La sugerencia de muestra: la de la última regla encendida en los ajustes de Ahora, para que se vea
 * qué dirá la placa al encenderla. Sin ninguna, la costumbre horaria.
 */
private fun sampleSuggestion(prefs: Prefs, app: AppEntry, nowMillis: Long): NowSuggestion = when {
    prefs.nowCallBack ->
        NowSuggestion(NowRule.CALL_BACK, "", since = nowMillis - SAMPLE_CALL_AGO_MILLIS, evidence = 1)

    prefs.nowNearby -> NowSuggestion(NowRule.NEARBY, NearbyKind.FOOD.id, spot = SAMPLE_SPOT)

    prefs.nowPlace -> NowSuggestion(NowRule.PLACE, app.key.toString())

    else -> NowSuggestion(NowRule.HABIT, app.key.toString())
}

// El sitio de muestra de «Sitios cercanos»: un nombre corriente a una distancia corriente.
private val SAMPLE_SPOT = NowSpot("La Tasca", 0.0, 0.0, 250)

// La llamada de muestra de «Devolver llamadas»: perdida hace veinte minutos.
private const val SAMPLE_CALL_AGO_MILLIS = 20 * 60_000L

/** Un tema de ejemplo: el reproductor real solo existe mientras suena algo. */
@Composable
private fun samplePlayer() = NowPlaying(
    packageName = "",
    appLabel = stringResource(R.string.settings_preview_artist),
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

/** Solo un icono suelto tiene destino al deslizar; una pila y un hueco vacío, nunca. */
private fun DockSlot.hasTarget(owners: Set<String>): Boolean = this is DockSlot.App && app.key.toString() in owners

private fun DockSlot.packages(): List<String> = when (this) {
    DockSlot.Empty -> emptyList()
    is DockSlot.App -> listOf(app.component.packageName)
    is DockSlot.Stack -> apps.map { it.component.packageName }
}
