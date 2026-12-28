package dev.jesusmolano.alisio.feature.today

import android.os.Process
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.media.KNOWN_MUSIC_APPS
import dev.jesusmolano.alisio.core.media.MusicSearchTarget
import dev.jesusmolano.alisio.core.media.musicAppFor
import dev.jesusmolano.alisio.core.media.searchTargets
import dev.jesusmolano.alisio.core.notes.needsGemini
import dev.jesusmolano.alisio.core.notes.noteAgenda
import dev.jesusmolano.alisio.core.notes.noteDisplay
import dev.jesusmolano.alisio.core.now.routeEvent
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.today.MoodPlaylist
import dev.jesusmolano.alisio.core.today.TodayAudioMode
import dev.jesusmolano.alisio.core.today.moodPlaylistsFor
import dev.jesusmolano.alisio.core.today.resolveAudioMode
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.feature.home.FavoriteChannelsSheet
import dev.jesusmolano.alisio.feature.home.HomeAppOpener
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.NoteAgendaSheet
import dev.jesusmolano.alisio.feature.home.SystemCancel
import dev.jesusmolano.alisio.feature.home.ThreadStage
import dev.jesusmolano.alisio.feature.home.ThreadStop
import dev.jesusmolano.alisio.feature.home.favoritePeople
import dev.jesusmolano.alisio.feature.home.formatHomeDate
import dev.jesusmolano.alisio.feature.home.openCalendarApp
import dev.jesusmolano.alisio.feature.home.openClockApp
import dev.jesusmolano.alisio.feature.home.openEvent
import dev.jesusmolano.alisio.feature.home.openNoteLink
import dev.jesusmolano.alisio.feature.home.runNoteAgendaCommand
import dev.jesusmolano.alisio.feature.home.stageKnot
import dev.jesusmolano.alisio.feature.home.underlinedAt
import dev.jesusmolano.alisio.feature.people.channelGlyph
import dev.jesusmolano.alisio.feature.people.contact
import dev.jesusmolano.alisio.feature.people.openContact
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.search.agendaIcon
import dev.jesusmolano.alisio.feature.search.copyToClipboard
import dev.jesusmolano.alisio.feature.search.openNewEvent
import dev.jesusmolano.alisio.feature.search.openRoute
import dev.jesusmolano.alisio.feature.search.playPlaylistFromSearch
import dev.jesusmolano.alisio.feature.search.searchMusicIn
import dev.jesusmolano.alisio.feature.search.supportsPlayFromSearch
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.FooterBottom
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.RowGlyph
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.ThreadEdge
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.fadingFoot
import dev.jesusmolano.alisio.ui.components.fadingTop
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.components.pressScale
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.rememberVoiceDictation
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.floatingPlate
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.abs
import kotlinx.coroutines.launch

private val CloseSwipeDrag = 80.dp
private const val CLOSE_SWIPE_RATIO = 1.5f
private const val MAX_TIMELINE_EVENTS = 5

// De la cabecera a la línea que la subraya, y lo que el contenido tarda en fundirse bajo ella.
private val HeaderLift = 8.dp
private val TopFade = 20.dp

// El contenido empieza a la derecha de la línea del tiempo, que va a [ThreadEdge] del borde.
private val TimelineStart = AlisioTokens.Outset + ThreadEdge
private val EventKnot = 2.5.dp
private val NextKnot = 5.dp
private val StopIcon = 18.dp

// Más aire que GroupGap: las secciones no llevan título, las separan el hueco y su icono en la línea.
private val SectionGap = 40.dp

// Cuánto antes de llegar a los bordes se cierra la línea sobre el icono de una sección.

// La primera fila de una sección, con botones: su centro es el del icono.
private val HeadRow = 48.dp
private val ChannelBadgeSize = 18.dp
private val ChannelBadgeIcon = 11.dp

/**
 * Hoy, a la izquierda del Inicio. Se llega y se vuelve andando por la línea con el dedo: viene del pie del
 * Inicio, subraya el campo de notas, sube por el borde izquierdo como línea del tiempo, con un nudo por
 * evento, y acaba bajo la cabecera. Cada sección es un icono sobre la línea y, a su derecha, su contenido
 * sin título: caras, carátulas, horas y notas ya se distinguen por la forma.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TodayScreen(
    stage: ThreadStage,
    viewModel: HomeViewModel,
    prefs: Prefs,
    onClose: () -> Unit,
    onAskMicrophone: (onGranted: () -> Unit) -> Unit,
    onAskContacts: () -> Unit,
    modifier: Modifier = Modifier,
    onAskCalendar: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val view = LocalView.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val undo = LocalUndo.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val config = LocalViewConfiguration.current

    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val contactsGranted by viewModel.contactsGranted.collectAsStateWithLifecycle()
    val calendarGranted by viewModel.calendarGranted.collectAsStateWithLifecycle()
    val glance by viewModel.glance.collectAsStateWithLifecycle()
    val dayBrief by viewModel.dayBrief.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val noteGemini by viewModel.noteGemini.collectAsStateWithLifecycle()
    val nanoStatus by viewModel.nanoStatus.collectAsStateWithLifecycle()
    val nanoPlaylists by viewModel.nanoPlaylists.collectAsStateWithLifecycle()
    val nanoPlaylistsBusy by viewModel.nanoPlaylistsBusy.collectAsStateWithLifecycle()
    val musicApp by viewModel.musicApp.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val scene by viewModel.scene.collectAsStateWithLifecycle()
    val headphonesConnected by viewModel.headphonesConnected.collectAsStateWithLifecycle()

    val now = rememberNow()
    val nowMillis = now.toInstant().toEpochMilli()
    val audioMode = resolveAudioMode(scene?.kind, headphonesConnected, now.hour)
    val favorites = remember(prefs.favoritePeople, people) { favoritePeople(prefs.favoritePeople, people) }
    val photos = viewModel.photos.takeIf { prefs.contactPhotos }
    val opener = remember(apps) { HomeAppOpener(apps.orEmpty()) { viewModel.launch(it) } }

    val mainApps = remember(apps) { apps.orEmpty().filter { !it.hidden && it.user == Process.myUserHandle() } }
    val installedPackages = remember(mainApps) { mainApps.mapTo(HashSet()) { it.component.packageName } }
    val youtubeApp =
        remember(mainApps) {
            MusicSearchTarget.YOUTUBE.packages.firstNotNullOfOrNull { pkg ->
                mainApps.firstOrNull { it.component.packageName == pkg }
            }
        }
    val detectedMusicPkg = remember(prefs.musicApp, player, installedPackages) {
        musicAppFor(prefs.musicApp, player?.packageName, installedPackages)
    }
    val fallbackMusicApp = remember(mainApps, detectedMusicPkg) {
        detectedMusicPkg?.let { pkg -> mainApps.firstOrNull { it.component.packageName == pkg } }
    }
    val effectiveMusicApp = musicApp ?: fallbackMusicApp
    val recentArtist =
        player?.artist?.takeIf {
            player?.packageName == effectiveMusicApp?.component?.packageName ||
                player?.packageName in KNOWN_MUSIC_APPS
        }
    val closeCircleChannels =
        remember(favorites, contactsGranted) {
            val frecency = viewModel.usageNow()
            favorites.associate { it.lookupKey to viewModel.closeCircleChannel(it, frecency) }
        }

    LaunchedEffect(audioMode, now.hour, prefs.todayMusicNano(), recentArtist, nanoStatus.availability) {
        viewModel.refreshNanoPlaylists(audioMode, now.hour, recentArtist)
    }

    var channelsOf by remember { mutableStateOf<Person?>(null) }
    var editingNote by remember { mutableStateOf<HomeNote?>(null) }
    var noteDraft by rememberSaveable { mutableStateOf("") }

    fun launchFailed(label: String) {
        undo.inform(resources.getString(R.string.app_launch_failed, label))
    }

    fun launchApp(app: AppEntry) {
        if (!viewModel.launch(app)) launchFailed(app.label)
    }

    fun launchCloseCircle(person: Person, direct: Boolean) {
        val chosen = closeCircleChannels[person.lookupKey] ?: viewModel.closeCircleChannel(person) ?: return
        val opened =
            viewModel.openChannel(chosen) {
                context.contact(person, chosen, direct = direct).also {
                    if (it) viewModel.recordContact(person, chosen)
                }
            }
        if (!opened) launchFailed(person.name)
    }

    fun launchMoodPlaylist(query: String) {
        val app = effectiveMusicApp
        if (app != null) {
            val pkg = app.component.packageName
            if (context.supportsPlayFromSearch(pkg)) {
                val handled =
                    viewModel.openLocked(pkg, app.label) {
                        context.playPlaylistFromSearch(pkg, query)
                    }
                if (handled) {
                    AlisioHaptics.done(view)
                    return
                }
            }
            val target = searchTargets(installedPackages, pkg).firstOrNull { it.packageName == pkg }
            if (target != null) {
                val handled =
                    viewModel.openLocked(pkg, app.label) {
                        context.searchMusicIn(target.target, pkg, query)
                    }
                if (handled) {
                    AlisioHaptics.done(view)
                    return
                }
            }
            launchApp(app)
        } else {
            val fallback =
                searchTargets(installedPackages, null)
                    .firstOrNull { audioMode != TodayAudioMode.CAR || it.target != MusicSearchTarget.YOUTUBE }
            if (fallback != null) {
                val fallbackLabel =
                    mainApps.firstOrNull { it.component.packageName == fallback.packageName }?.label
                        ?: resources.getString(R.string.today_music_fallback)
                val handled =
                    viewModel.openLocked(fallback.packageName, fallbackLabel) {
                        context.searchMusicIn(fallback.target, fallback.packageName, query)
                    }
                if (handled) {
                    AlisioHaptics.done(view)
                    return
                }
            }
            launchFailed(resources.getString(R.string.today_music_fallback))
        }
    }

    val voice =
        rememberVoiceDictation(
            onResult = { text, isFinal ->
                noteDraft = text
                if (isFinal) AlisioHaptics.done(view)
            },
            onAskPermission = onAskMicrophone,
            onUnavailable = { undo.inform(resources.getString(R.string.voice_unavailable)) }
        )

    DisposableEffect(prefs.todayNotes) { onDispose { stage.noteLine = null } }
    val bars = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
    val scroll = rememberScrollState()

    Column(
        modifier
            .fillMaxSize()
            // union evita sumar barra de navegación + teclado cuando el IME está abierto.
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .pointerInput(config, density) {
                val closeAt = -CloseSwipeDrag.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed || change.isConsumed) return@awaitEachGesture
                        val moved = change.position - down.position
                        if (moved.getDistance() <= viewConfiguration.touchSlop) continue
                        if (moved.x >= 0f || abs(moved.x) < CLOSE_SWIPE_RATIO * abs(moved.y)) {
                            return@awaitEachGesture
                        }
                        change.consume()
                        break
                    }
                    // Deslizar a la izquierda vuelve al Inicio por donde se vino, uno a uno con el dedo.
                    val width = size.width.toFloat()
                    var offset = (stage.today.value - 1f) * width
                    var crossed = offset <= closeAt
                    var finished = false
                    var closed = false
                    try {
                        finished =
                            horizontalDrag(down.id) { change ->
                                val next = (offset + change.positionChange().x).coerceAtMost(0f)
                                offset = next
                                stage.today.follow(1f + next / width, change.uptimeMillis)
                                val nowCrossed = next <= closeAt
                                if (nowCrossed != crossed) {
                                    crossed = nowCrossed
                                    AlisioHaptics.threshold(view, nowCrossed)
                                }
                                change.consume()
                            }
                        if (finished && offset <= closeAt && SystemCancel.at < down.uptimeMillis) {
                            closed = true
                            onClose()
                        }
                    } finally {
                        if (!closed) stage.today.settle(1f, AlisioMotion.pan())
                    }
                }
            }
    ) {
        TodayHeader(
            date = formatHomeDate(now) ?: "",
            onOpenCalendar = {
                if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                    launchFailed(resources.getString(R.string.search_calendar_app))
                }
            },
            onOpenSettings = onOpenSettings,
            onClose = onClose,
            modifier =
                Modifier
                    .underlinedAt { stage.todayHeader = it }
                    .padding(
                        top = bars.calculateTopPadding() + 16.dp,
                        start = AlisioTokens.Outset,
                        end = AlisioTokens.Outset,
                        bottom = HeaderLift
                    )
        )
        Column(
            Modifier
                .weight(1f)
                .underlinedAt { stage.todayFoot = it }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .fadingTop(TopFade)
                .fadingFoot(TopFade, 0.dp)
                .verticalScroll(scroll)
                .padding(
                    top = TopFade,
                    bottom = if (prefs.todayNotes) 16.dp else 28.dp,
                    start = TimelineStart,
                    end = AlisioTokens.Outset
                ),
            verticalArrangement = Arrangement.spacedBy(SectionGap)
        ) {
            val anySection = prefs.todayCloseCircle || prefs.todayMusic || prefs.todayAgenda || prefs.todayNotes
            AnimatedVisibility(
                visible = !anySection,
                enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlisioTokens.Outset, vertical = AlisioTokens.TitleGap),
                    verticalArrangement = Arrangement.spacedBy(AlisioTokens.InlineGap)
                ) {
                    Text(
                        text = stringResource(R.string.today_all_off),
                        style = MaterialTheme.typography.bodyLarge.onWallpaper()
                    )
                    TonalButton(
                        text = stringResource(R.string.today_open_settings),
                        icon = R.drawable.ic_settings,
                        onClick = onOpenSettings
                    )
                }
            }

            if (prefs.todayCloseCircle) {
                CloseCircleSection(
                    stage = stage,
                    favorites = favorites,
                    photos = photos,
                    contactsGranted = contactsGranted,
                    carMode = audioMode == TodayAudioMode.CAR,
                    channelOf = { person -> closeCircleChannels[person.lookupKey] },
                    onTap = { person -> launchCloseCircle(person, direct = audioMode != TodayAudioMode.CAR) },
                    onLongPress = { person -> channelsOf = person },
                    onAskContacts = onAskContacts,
                    onOpenSettings = onOpenSettings
                )
            }

            if (prefs.todayMusic) {
                val nanoReady = prefs.todayMusicNano() && nanoStatus.availability == NanoAvailability.AVAILABLE
                val playlists = nanoPlaylists?.takeIf { prefs.todayMusicNano() }
                TodayContextSection(
                    stage = stage,
                    mode = audioMode,
                    hour = now.hour,
                    recentArtist = recentArtist,
                    customMoods = playlists,
                    showNanoRefresh = nanoReady,
                    nanoBusy = nanoPlaylistsBusy,
                    onRefreshMoods = {
                        viewModel.refreshNanoPlaylists(audioMode, now.hour, recentArtist, force = true)
                    },
                    routeEvent =
                        routeEvent(glance.events, nowMillis, emptySet())
                            ?: glance.events.firstOrNull {
                                !it.declined &&
                                    !it.allDay &&
                                    it.location.isNotBlank() &&
                                    it.begin >= nowMillis
                            },
                    musicApp = effectiveMusicApp,
                    youtubeApp = youtubeApp,
                    // Solo controla pausa aquí cuando la sesión activa pertenece a la app de música mostrada.
                    playing =
                        player?.playing == true &&
                            effectiveMusicApp != null &&
                            player?.packageName == effectiveMusicApp.component.packageName,
                    onOpenRoute = { loc -> if (!context.openRoute(loc)) launchFailed(loc) },
                    onOpenYoutube = {
                        youtubeApp?.let(::launchApp) ?: launchFailed(resources.getString(R.string.today_youtube))
                    },
                    onTogglePlayback = viewModel::togglePlayback,
                    onPlayMusic = {
                        val app = effectiveMusicApp
                        if (app != null) {
                            viewModel.playMusic(app, stillShown = {
                                lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                            }) {
                                launchFailed(app.label)
                            }
                        } else {
                            launchFailed(resources.getString(R.string.today_music_fallback))
                        }
                    },
                    onPickMood = { mood -> launchMoodPlaylist(mood.query) }
                )
            }

            if (prefs.todayAgenda) {
                // Si Tu día ya sale en el Inicio con Ahora, Hoy evita repetir la frase y va directo al recuento.
                val shownOnHome = prefs.nowEnabled && prefs.dayBrief && dayBrief != null
                TodayAgendaSection(
                    stage = stage,
                    calendarGranted = calendarGranted,
                    dayLine = dayBrief?.line?.takeIf { prefs.dayBriefNano() && !shownOnHome },
                    events = glance.events,
                    alarmAt = glance.alarm?.at,
                    clockFormat = prefs.clockFormat,
                    nowMillis = nowMillis,
                    onAskCalendar = onAskCalendar,
                    onOpenAlarm = {
                        if (!context.openClockApp(opener, prefs.clockApp)) {
                            launchFailed(resources.getString(R.string.search_clock_app))
                        }
                    },
                    onOpenCalendar = {
                        if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                            launchFailed(resources.getString(R.string.search_calendar_app))
                        }
                    },
                    onAddEvent = {
                        if (!context.openNewEvent(prefs.calendarApp)) {
                            launchFailed(resources.getString(R.string.search_calendar_app))
                        }
                    },
                    onOpenEvent = { event ->
                        if (!context.openEvent(event, opener, prefs.calendarApp, edit = false)) {
                            launchFailed(resources.getString(R.string.search_calendar_app))
                        }
                    },
                    onEditEvent = { event ->
                        if (!context.openEvent(event, opener, prefs.calendarApp, edit = true)) {
                            launchFailed(resources.getString(R.string.search_calendar_app))
                        }
                    },
                    onOpenRoute = { loc -> if (!context.openRoute(loc)) launchFailed(loc) }
                )
            }

            if (prefs.todayNotes) {
                TodayNotesSection(
                    stage = stage,
                    notes = notes,
                    nanoAvailable = prefs.noteGemini() && nanoStatus.availability == NanoAvailability.AVAILABLE,
                    onEditNote = { note -> editingNote = note },
                    onStrikeNote = { note ->
                        undo.show(resources.getString(R.string.undo_note_struck), viewModel.removeNote(note))
                    },
                    onOpenLink = { url -> if (!context.openNoteLink(url)) launchFailed(url) },
                    onAgenda = { note, cmd ->
                        context.runNoteAgendaCommand(
                            note = note,
                            command = cmd,
                            strikeOnConvert = prefs.noteStrikeOnConvert,
                            strikeOnReturn = viewModel::strikeOnReturn,
                            onFailed = ::launchFailed
                        )
                    },
                    onGemini = viewModel::understandNote
                )
            }
        }
        if (prefs.todayNotes) {
            val onAddNote = {
                voice.stop()
                val restore = viewModel.addNote(noteDraft)
                if (restore != null) {
                    AlisioHaptics.done(view)
                    noteDraft = ""
                    undo.show(resources.getString(R.string.undo_note_added), restore)
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = FooterBottom)
                    .underlinedAt { stage.noteLine = it }
                    .padding(start = TimelineStart, end = AlisioTokens.Outset, top = 8.dp)
            ) {
                PillTextField(
                    onLine = true,
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder =
                        stringResource(if (voice.listening) R.string.voice_listening else R.string.today_note_hint),
                    capitalization = KeyboardCapitalization.Sentences,
                    onEnter = onAddNote,
                    enterLabel = stringResource(R.string.today_note_add),
                    trailingAction = {
                        Crossfade(
                            targetState = voice.listening,
                            animationSpec = AlisioMotion.fast(),
                            label = "today-note-mic"
                        ) { listening ->
                            RoundIconButton(
                                icon = if (listening) R.drawable.ic_stop else R.drawable.ic_mic,
                                description =
                                    stringResource(if (listening) R.string.voice_stop else R.string.voice_dictate),
                                tint = if (listening) AlisioTokens.Accent else AlisioTokens.TextSecondary,
                                onClick = voice::toggle,
                                iconSize = 20.dp
                            )
                        }
                        AnimatedVisibility(
                            visible = noteDraft.isNotBlank(),
                            enter = fadeIn(AlisioMotion.fast()) + expandHorizontally(AlisioMotion.fast()),
                            exit = fadeOut(AlisioMotion.fast()) + shrinkHorizontally(AlisioMotion.fast())
                        ) {
                            RoundIconButton(
                                icon = R.drawable.ic_check,
                                description = stringResource(R.string.today_note_add),
                                tint = AlisioTokens.Accent,
                                onClick = onAddNote,
                                iconSize = 20.dp
                            )
                        }
                    }
                )
            }
        }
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
            onRemoveFavorite = {
                val key = personKey(person.lookupKey)
                channelsOf = null
                viewModel.toggleFavorite(key)
                undo.show(resources.getString(R.string.undo_person_favorite_removed, person.name)) {
                    viewModel.toggleFavorite(key)
                }
            },
            onDismiss = { channelsOf = null },
            visible = visible,
            onHidden = onHidden
        )
    }

    RetainedSheet(value = editingNote) { target, visible, onHidden ->
        EditNoteSheet(
            note = target,
            onSave = { newText ->
                editingNote = null
                viewModel.updateNote(target, newText)?.let { restore ->
                    undo.show(resources.getString(R.string.undo_note_updated), restore)
                }
            },
            onDismiss = { editingNote = null },
            visible = visible,
            onHidden = onHidden
        )
    }

    RetainedSheet(value = noteGemini) { state, visible, onHidden ->
        NoteAgendaSheet(
            state = state,
            onRun = { note, command ->
                viewModel.closeNoteGemini()
                context.runNoteAgendaCommand(
                    note = note,
                    command = command,
                    strikeOnConvert = prefs.noteStrikeOnConvert,
                    strikeOnReturn = viewModel::strikeOnReturn,
                    onFailed = ::launchFailed
                )
            },
            onRetry = viewModel::understandNote,
            onDismiss = viewModel::closeNoteGemini,
            visible = visible,
            onHidden = onHidden
        )
    }
}

@Composable
private fun TodayHeader(
    date: String,
    onOpenCalendar: () -> Unit,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().padding(start = AlisioTokens.Outset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.today_title),
                style = MaterialTheme.typography.headlineLarge.onWallpaper(),
                modifier = Modifier.semantics { heading() }
            )
            if (date.isNotBlank()) {
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodyMedium.onWallpaper()
                )
            }
        }
        RoundIconButton(
            R.drawable.ic_event,
            stringResource(R.string.home_open_calendar),
            AlisioTokens.Text,
            onOpenCalendar
        )
        RoundIconButton(
            R.drawable.ic_settings,
            stringResource(R.string.settings_title),
            AlisioTokens.Text,
            onOpenSettings
        )
        RoundIconButton(R.drawable.ic_close, stringResource(R.string.today_close), AlisioTokens.Text, onClose)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CloseCircleSection(
    stage: ThreadStage,
    favorites: List<Person>,
    photos: ContactPhotos?,
    contactsGranted: Boolean,
    carMode: Boolean,
    channelOf: (Person) -> Channel?,
    onTap: (Person) -> Unit,
    onLongPress: (Person) -> Unit,
    onAskContacts: () -> Unit,
    onOpenSettings: () -> Unit
) {
    if (!contactsGranted) {
        Box(Modifier.floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.today_close_circle)),
                leadingIcon = R.drawable.ic_contacts,
                subtitle = stringResource(R.string.people_allow_hint),
                subtitleLines = 3,
                trailing = stringResource(R.string.settings_allow),
                onClick = onAskContacts
            )
        }
        return
    }
    if (favorites.isEmpty()) {
        Box(Modifier.floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)) {
            ItemRow(
                title = AnnotatedString(stringResource(R.string.today_close_circle_empty)),
                leadingIcon = R.drawable.ic_person,
                subtitle = stringResource(R.string.today_close_circle_empty_hint),
                subtitleLines = 3,
                onClickLabel = stringResource(R.string.settings_open),
                onClick = onOpenSettings
            )
        }
        return
    }

    val faces = closeCircleFaces(favorites.size)
    SectionHead(
        stage = stage,
        icon = R.drawable.ic_person,
        label = stringResource(R.string.today_close_circle),
        // A la altura de las caras, sin contar los nombres.
        at = if (carMode) CarPerson / 2 else faces / 2
    ) {
        AnimatedContent(
            targetState = carMode,
            transitionSpec = { AlisioMotion.contentChange() },
            label = "today-close-circle-mode"
        ) { isCar ->
            if (isCar) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    favorites.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { person ->
                                val photo = rememberContactPhoto(person, photos)
                                val channel = channelOf(person)
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = CarPerson)
                                        .clip(AlisioTokens.RowShape)
                                        .combinedClickable(
                                            role = Role.Button,
                                            onClickLabel = person.name,
                                            onLongClickLabel = stringResource(
                                                R.string.today_person_actions,
                                                person.name
                                            ),
                                            onClick = { onTap(person) },
                                            onLongClick = { onLongPress(person) }
                                        )
                                        .padding(end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Avatar(person.name, 52.dp, photo = photo, onWallpaper = true)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = person.name.substringBefore(' '),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AlisioTokens.Text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (channel != null) {
                                        Icon(
                                            painter = painterResource(channelGlyph(channel)),
                                            contentDescription = null,
                                            tint = AlisioTokens.Accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (favorites.size > 4) 12.dp else 16.dp)
                ) {
                    favorites.forEach { person ->
                        val photo = rememberContactPhoto(person, photos)
                        val channel = channelOf(person)
                        val interactions = remember { MutableInteractionSource() }
                        Column(
                            modifier =
                                Modifier
                                    .width(faces)
                                    .combinedClickable(
                                        interactionSource = interactions,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = person.name,
                                        onLongClickLabel = stringResource(R.string.today_person_actions, person.name),
                                        onClick = { onTap(person) },
                                        onLongClick = { onLongPress(person) }
                                    ),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.pressScale(interactions), contentAlignment = Alignment.BottomEnd) {
                                Avatar(person.name, faces, photo = photo, onWallpaper = true)
                                if (channel != null) {
                                    Box(
                                        Modifier
                                            .size(ChannelBadgeSize)
                                            .background(AlisioTokens.Surface, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(channelGlyph(channel)),
                                            contentDescription = null,
                                            tint = AlisioTokens.Accent,
                                            modifier = Modifier.size(ChannelBadgeIcon)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = person.name.substringBefore(' '),
                                style = MaterialTheme.typography.labelMedium.onWallpaper(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

// En el coche, cada persona es una fila ancha.
private val CarPerson = 64.dp

/** El lado de cada cara: cuantas menos hay, más grandes. Las cinco que caben ([MAX_FAVORITES]) llenan el ancho. */
private fun closeCircleFaces(count: Int): Dp = when {
    count <= 3 -> 72.dp
    count == 4 -> 62.dp
    else -> 50.dp
}

/**
 * Una sección de Hoy: su icono sobre la línea, que se abre alrededor, y su primera fila al lado. El icono
 * es también el encabezado que lee TalkBack, porque la sección no lleva título.
 *
 * @param at a qué altura de [content] va el icono; `null`, en medio.
 * @param visible al dejar de verse, la línea se cierra.
 */
@Composable
private fun SectionHead(
    stage: ThreadStage,
    @DrawableRes icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    at: Dp? = null,
    visible: Boolean = true,
    content: @Composable () -> Unit
) {
    val grown = remember { Animatable(0f) }
    LaunchedEffect(visible) { grown.animateTo(if (visible) 1f else 0f, AlisioMotion.standard()) }
    val stop = remember { ThreadStop { grown.value } }
    DisposableEffect(stage, stop) {
        stage.todayStops += stop
        onDispose { stage.todayStops -= stop }
    }
    Box(modifier.fillMaxWidth()) {
        Crossfade(
            targetState = icon,
            animationSpec = AlisioMotion.standard(),
            modifier =
                Modifier
                    .align(if (at == null) Alignment.CenterStart else Alignment.TopStart)
                    .offset(
                        x = ThreadEdge - TimelineStart - StopIcon / 2,
                        y = if (at ==
                            null
                        ) {
                            0.dp
                        } else {
                            at - StopIcon / 2
                        }
                    )
                    .size(StopIcon)
                    .onGloballyPositioned {
                        stop.y = it.positionInRoot().y + it.size.height / 2f
                        stop.placed = true
                    }
                    .graphicsLayer { alpha = stage.shown(stop, this) }
                    .semantics {
                        heading()
                        contentDescription = label
                    },
            label = "today-stop"
        ) { shown -> Icon(painterResource(shown), contentDescription = null, tint = AlisioTokens.Text) }
        Box(Modifier.fillMaxWidth().padding(start = AlisioTokens.Outset)) { content() }
    }
}

@Composable
private fun TodayContextSection(
    stage: ThreadStage,
    mode: TodayAudioMode,
    hour: Int,
    recentArtist: String?,
    customMoods: List<MoodPlaylist>?,
    showNanoRefresh: Boolean,
    nanoBusy: Boolean,
    onRefreshMoods: () -> Unit,
    routeEvent: CalendarEvent?,
    musicApp: AppEntry?,
    youtubeApp: AppEntry?,
    playing: Boolean,
    onOpenRoute: (String) -> Unit,
    onOpenYoutube: () -> Unit,
    onTogglePlayback: () -> Unit,
    onPlayMusic: () -> Unit,
    onPickMood: (MoodPlaylist) -> Unit
) {
    val moods =
        customMoods ?: remember(mode, hour, recentArtist) { moodPlaylistsFor(mode, hour, recentArtist) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        var heldRouteEvent by remember { mutableStateOf(routeEvent) }
        if (routeEvent != null) heldRouteEvent = routeEvent
        AnimatedVisibility(
            visible = mode == TodayAudioMode.CAR && routeEvent != null,
            enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
            exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
        ) {
            heldRouteEvent?.let { shownRoute ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = AlisioTokens.MinTouch)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.today_route_action)
                        ) { onOpenRoute(shownRoute.location) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RowGlyph(R.drawable.ic_car)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = shownRoute.title.ifBlank { stringResource(R.string.glance_event_untitled) },
                            style = MaterialTheme.typography.titleMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.now_route_reason, shownRoute.location),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlisioTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // La fila entera ya abre la ruta: el icono solo lo dice.
                    Icon(
                        painter = painterResource(R.drawable.ic_place),
                        contentDescription = null,
                        tint = AlisioTokens.Text,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                }
            }
        }
        SectionHead(
            stage = stage,
            icon =
                when (mode) {
                    TodayAudioMode.CAR -> R.drawable.ic_car
                    TodayAudioMode.HEADPHONES_NIGHT, TodayAudioMode.HEADPHONES_DAY -> R.drawable.ic_headphones
                    TodayAudioMode.DEFAULT -> R.drawable.ic_music_note
                },
            label =
                stringResource(
                    when (mode) {
                        TodayAudioMode.CAR -> R.string.today_context_car
                        TodayAudioMode.HEADPHONES_NIGHT -> R.string.today_context_headphones_night
                        TodayAudioMode.HEADPHONES_DAY -> R.string.today_context_headphones_day
                        TodayAudioMode.DEFAULT -> R.string.today_context_music
                    }
                )
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = mode == TodayAudioMode.HEADPHONES_NIGHT,
                    transitionSpec = { AlisioMotion.contentChange() },
                    modifier = Modifier.weight(1f),
                    label = "today-music-mode"
                ) { night ->
                    if (night) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AudioApp(
                                label = youtubeApp?.label ?: stringResource(R.string.today_youtube),
                                app = youtubeApp,
                                fallbackIcon = R.drawable.ic_play,
                                onClick = onOpenYoutube,
                                modifier = Modifier.weight(1f)
                            )
                            AudioApp(
                                label = musicApp?.label ?: stringResource(R.string.today_music_fallback),
                                app = musicApp,
                                fallbackIcon = R.drawable.ic_music_note,
                                onClick = onPlayMusic,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        val toggle = if (playing) onTogglePlayback else onPlayMusic
                        val action = stringResource(if (playing) R.string.player_pause else R.string.player_play)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AudioApp(
                                label = musicApp?.label ?: stringResource(R.string.today_music_fallback),
                                app = musicApp,
                                fallbackIcon = R.drawable.ic_music_note,
                                onClick = toggle,
                                modifier = Modifier.weight(1f),
                                onClickLabel = action,
                                note = stringResource(R.string.today_music_playing).takeIf { playing }
                            )
                            Crossfade(playing, animationSpec = AlisioMotion.fast(), label = "today-music-toggle") {
                                RoundIconButton(
                                    icon = if (it) R.drawable.ic_pause else R.drawable.ic_play,
                                    description = action,
                                    tint = AlisioTokens.Text,
                                    onClick = toggle
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = showNanoRefresh,
                    enter = fadeIn(AlisioMotion.standard()) + expandHorizontally(AlisioMotion.standard()),
                    exit = fadeOut(AlisioMotion.exit()) + shrinkHorizontally(AlisioMotion.exit())
                ) {
                    RoundIconButton(
                        icon = R.drawable.ic_auto_awesome,
                        description = stringResource(R.string.today_playlists_refresh),
                        tint = if (nanoBusy) AlisioTokens.TextSecondary else AlisioTokens.Text,
                        enabled = !nanoBusy,
                        onClick = onRefreshMoods,
                        iconSize = 20.dp
                    )
                }
            }
        }
        // Al renovarlas, o al cambiar la hora, unas carátulas se funden con las otras.
        Crossfade(moods, animationSpec = AlisioMotion.standard(), label = "today-moods") { shown ->
            MoodCovers(
                moods = shown,
                label = { mood ->
                    when {
                        mood.directLabel && mood.customLabel != null -> mood.customLabel
                        mood.customLabel != null -> stringResource(R.string.mood_artist_mix, mood.customLabel)
                        else -> stringResource(moodLabelRes(mood.id))
                    }
                },
                onPick = onPickMood,
                modifier = Modifier.padding(start = AlisioTokens.Outset, end = AlisioTokens.Outset)
            )
        }
    }
}

/** La app con la que suena algo. [note], lo que está haciendo ahora. */
@Composable
private fun AudioApp(
    label: String,
    app: AppEntry?,
    @DrawableRes fallbackIcon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    note: String? = null
) {
    Row(
        modifier
            .heightIn(min = HeadRow)
            .clip(AlisioTokens.RowShape)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (app != null) AppIcon(app.icon, 40.dp) else RowGlyph(fallbackIcon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.onWallpaper(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            var heldNote by remember { mutableStateOf(note) }
            if (note != null) heldNote = note
            AnimatedVisibility(
                visible = note != null,
                enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
            ) {
                Text(
                    text = heldNote.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium.onWallpaper(),
                    color = LocalHomePlate.current.secondary
                )
            }
        }
    }
}

/** Una acción corta escrita como texto, con su raya: lo que en una ficha sería el borde. */
@Composable
private fun RuledAction(label: String, icon: Int? = null, onClick: () -> Unit) {
    val rule = AlisioTokens.Line.color.copy(alpha = 0.4f)
    Row(
        Modifier.heightIn(min = AlisioTokens.MinTouch).clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier
                .drawBehind { drawLine(rule, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                .padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(painterResource(icon), null, Modifier.size(16.dp), tint = AlisioTokens.Text)
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge.onWallpaper(), maxLines = 1)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodayAgendaSection(
    stage: ThreadStage,
    calendarGranted: Boolean,
    dayLine: String?,
    events: List<CalendarEvent>,
    alarmAt: Long?,
    clockFormat: ClockFormat,
    nowMillis: Long,
    onAskCalendar: () -> Unit,
    onOpenAlarm: () -> Unit,
    onOpenCalendar: () -> Unit,
    onAddEvent: () -> Unit,
    onOpenEvent: (CalendarEvent) -> Unit,
    onEditEvent: (CalendarEvent) -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val zone = ZoneId.systemDefault()
    val today = remember(nowMillis) { Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate() }
    val allUpcoming =
        remember(events, nowMillis) {
            events
                .filter { !it.declined && (it.allDay || it.end >= nowMillis) }
                .sortedWith(
                    compareBy<CalendarEvent>(
                        { Instant.ofEpochMilli(it.begin).atZone(zone).toLocalDate() },
                        { it.allDay },
                        { it.begin }
                    )
                )
        }
    val upcoming = remember(allUpcoming) { allUpcoming.take(MAX_TIMELINE_EVENTS) }
    val nextIndex = remember(upcoming, nowMillis) { upcoming.indexOfFirst { !it.allDay && it.end >= nowMillis } }
    val extraCount = (allUpcoming.size - upcoming.size).coerceAtLeast(0)
    if (!calendarGranted) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.today_agenda)),
            leadingIcon = R.drawable.ic_event,
            subtitle = stringResource(R.string.today_agenda_allow_hint),
            subtitleLines = 3,
            trailing = stringResource(R.string.settings_allow),
            onClick = onAskCalendar
        )
        return
    }
    val dates = remember(upcoming) { upcoming.map { Instant.ofEpochMilli(it.begin).atZone(zone).toLocalDate() } }
    val tomorrowFirst = dates.firstOrNull()?.isAfter(today) == true
    val opening =
        dayLine
            ?: stringResource(R.string.today_agenda_clear).takeIf { upcoming.isEmpty() }
            ?: stringResource(R.string.today_tomorrow).takeIf { tomorrowFirst }
    // Sin nada que decir antes, el icono de la sección va en el primer evento y hace de nudo.
    val headless = opening == null && alarmAt == null
    // El centro de la hora del siguiente evento, que es lo que va a la altura de su nudo.
    val timeCenter =
        with(LocalDensity.current) { MaterialTheme.typography.headlineSmall.lineHeight.toDp() } / 2 + EventRowPad
    Row {
        Column(Modifier.weight(1f)) {
            if (!headless) {
                SectionHead(stage, R.drawable.ic_event, stringResource(R.string.today_agenda)) {
                    Row(Modifier.heightIn(min = HeadRow), verticalAlignment = Alignment.CenterVertically) {
                        if (opening != null) {
                            Text(
                                text = opening,
                                style = MaterialTheme.typography.titleMedium.onWallpaper(),
                                modifier = Modifier.weight(1f, fill = false).padding(end = 16.dp)
                            )
                        }
                        if (alarmAt != null) {
                            RuledAction(
                                formatShortTime(alarmAt, clockFormat),
                                icon = R.drawable.ic_alarm,
                                onClick = onOpenAlarm
                            )
                        }
                    }
                }
            }
            upcoming.forEachIndexed { index, event ->
                if (dates[index].isAfter(today) && (index == 0 || !dates[index - 1].isAfter(today))) {
                    // Con la agenda de hoy vacía, «Mañana» ya abre la sección.
                    if (opening == null || dayLine != null || index > 0) {
                        SubLabel(stringResource(R.string.today_tomorrow))
                    }
                }
                val title = event.title.ifBlank { stringResource(R.string.glance_event_untitled) }
                val isNext = index == nextIndex
                val timeText =
                    if (event.allDay) {
                        stringResource(R.string.today_all_day)
                    } else {
                        formatShortTime(event.begin, clockFormat)
                    }
                val asHead = headless && index == 0
                val row: @Composable () -> Unit = {
                    AgendaEvent(
                        event = event,
                        title = title,
                        time = timeText,
                        next = isNext,
                        onOpen = { onOpenEvent(event) },
                        onEdit = { onEditEvent(event) },
                        onOpenRoute = onOpenRoute
                    )
                }
                if (asHead) {
                    // Baja el evento lo justo para que su hora quede a la altura del botón de añadir.
                    val lift = if (isNext) (HeadRow / 2 - timeCenter).coerceAtLeast(0.dp) else 0.dp
                    SectionHead(
                        stage = stage,
                        icon = R.drawable.ic_event,
                        label = stringResource(R.string.today_agenda),
                        modifier = Modifier.padding(top = lift),
                        at = if (isNext) timeCenter else null,
                        content = row
                    )
                } else {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .stageKnot(
                                stage = stage,
                                x = ThreadEdge - TimelineStart,
                                radius = if (isNext) NextKnot else EventKnot,
                                y = timeCenter.takeIf { isNext }
                            )
                            .padding(start = AlisioTokens.Outset)
                    ) { row() }
                }
            }
            if (extraCount > 0) {
                Text(
                    text = stringResource(R.string.today_agenda_more, extraCount),
                    style = MaterialTheme.typography.labelLarge.onWallpaper(),
                    modifier =
                        Modifier
                            .padding(horizontal = AlisioTokens.Outset)
                            .heightIn(min = AlisioTokens.MinTouch)
                            .wrapContentHeight()
                            .clickable(
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.home_open_calendar),
                                onClick = onOpenCalendar
                            )
                )
            }
        }
        RoundIconButton(
            icon = R.drawable.ic_add,
            description = stringResource(R.string.today_agenda_add),
            tint = AlisioTokens.Text,
            onClick = onAddEvent,
            iconSize = 22.dp
        )
    }
}

private val EventRowPad = 4.dp

/** Un evento de la línea del tiempo. El siguiente enseña la hora en grande y lo suyo debajo. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AgendaEvent(
    event: CalendarEvent,
    title: String,
    time: String,
    next: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val editLabel = stringResource(R.string.today_event_edit)
    val details: @Composable () -> Unit = {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.onWallpaper(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (event.location.isNotBlank()) {
            Text(
                text = event.location,
                style = MaterialTheme.typography.bodyMedium.onWallpaper(),
                color = LocalHomePlate.current.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = AlisioTokens.MinTouch)
            .clip(AlisioTokens.RowShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.today_event_open),
                onLongClickLabel = editLabel,
                onClick = onOpen,
                onLongClick = onEdit
            )
            .semantics {
                customActions =
                    listOf(
                        CustomAccessibilityAction(editLabel) {
                            onEdit()
                            true
                        }
                    )
            }
            .padding(vertical = EventRowPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (next) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum").onWallpaper(),
                    maxLines = 1
                )
                details()
            }
        } else {
            Text(
                text = time,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum").onWallpaper(),
                modifier = Modifier.widthIn(min = 60.dp).padding(end = 10.dp)
            )
            Column(Modifier.weight(1f)) { details() }
        }
        if (event.location.isNotBlank()) {
            RoundIconButton(
                icon = R.drawable.ic_place,
                description = stringResource(R.string.today_route_action),
                tint = AlisioTokens.Text,
                onClick = { onOpenRoute(event.location) },
                iconSize = 18.dp
            )
        }
    }
}

@Composable
private fun TodayNotesSection(
    stage: ThreadStage,
    notes: List<HomeNote>,
    nanoAvailable: Boolean,
    onEditNote: (HomeNote) -> Unit,
    onStrikeNote: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    onAgenda: (HomeNote, dev.jesusmolano.alisio.core.agenda.AgendaCommand) -> Unit,
    onGemini: (HomeNote) -> Unit
) {
    val now = rememberNow()
    val scope = rememberCoroutineScope()
    val currentOnStrike by rememberUpdatedState(onStrikeNote)
    val strikingNotes = remember { mutableStateMapOf<Long, HomeNote>() }
    DisposableEffect(Unit) {
        onDispose {
            // Si Hoy se cierra antes de acabar la animación de tachado, el borrado no se pierde.
            strikingNotes.values.toList().forEach(currentOnStrike)
            strikingNotes.clear()
        }
    }
    val strikeDelayMs = AlisioMotion.screenMs().toLong()
    AnimatedVisibility(
        visible = notes.isNotEmpty(),
        enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
        exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
    ) {
        SectionHead(
            stage = stage,
            icon = R.drawable.ic_note,
            label = stringResource(R.string.settings_section_notes),
            at = HeadRow / 2,
            visible = notes.isNotEmpty()
        ) {
            Column(
                Modifier.fillMaxWidth().animateContentSize(AlisioMotion.standard()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                notes.forEach { note ->
                    key(note.id) {
                        val striking = note.id in strikingNotes
                        val noteAlpha by animateFloatAsState(
                            targetValue = if (striking) 0.4f else 1f,
                            animationSpec = AlisioMotion.fast(),
                            label = "today-note-strike"
                        )
                        val display = noteDisplay(note.text)
                        val created = remember(note.createdAt) {
                            ZonedDateTime.ofInstant(Instant.ofEpochMilli(note.createdAt), ZoneId.systemDefault())
                        }
                        val command = noteAgenda(note.text, created, now)
                        val asksGemini = command == null && nanoAvailable && needsGemini(note.text, created)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = AlisioTokens.MinTouch)
                                .graphicsLayer { alpha = noteAlpha },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = AlisioTokens.MinTouch)
                                    .clickable(
                                        enabled = !striking,
                                        role = Role.Button,
                                        onClickLabel = stringResource(R.string.today_note_edit)
                                    ) { onEditNote(note) }
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = display,
                                    style =
                                        MaterialTheme.typography.bodyLarge.onWallpaper().copy(
                                            textDecoration =
                                                if (striking) {
                                                    androidx.compose.ui.text.style.TextDecoration.LineThrough
                                                } else {
                                                    null
                                                }
                                        ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (note.text != display) {
                                RoundIconButton(
                                    icon = R.drawable.ic_open_in_new,
                                    description = stringResource(R.string.note_open_link),
                                    tint = AlisioTokens.TextSecondary,
                                    onClick = {
                                        dev.jesusmolano.alisio.core.notes.noteLink(note.text)?.let(onOpenLink)
                                    },
                                    iconSize = 18.dp
                                )
                            }
                            if (command != null) {
                                RoundIconButton(
                                    icon = agendaIcon(command),
                                    description = stringResource(R.string.today_note_agenda),
                                    tint = AlisioTokens.Accent,
                                    onClick = { onAgenda(note, command) },
                                    iconSize = 18.dp
                                )
                            } else if (asksGemini) {
                                RoundIconButton(
                                    icon = R.drawable.ic_auto_awesome,
                                    description = stringResource(R.string.note_understand, display),
                                    tint = AlisioTokens.Accent,
                                    onClick = { onGemini(note) },
                                    iconSize = 18.dp
                                )
                            }
                            RoundIconButton(
                                icon = R.drawable.ic_close,
                                description = stringResource(R.string.note_strike_named, display),
                                tint = AlisioTokens.TextSecondary,
                                enabled = !striking,
                                onClick = {
                                    // Corrutina por nota: tachar otra antes de acabar no cancela la primera.
                                    if (note.id !in strikingNotes) {
                                        strikingNotes[note.id] = note
                                        scope.launch {
                                            kotlinx.coroutines.delay(strikeDelayMs)
                                            val pending = strikingNotes.remove(note.id) ?: return@launch
                                            currentOnStrike(pending)
                                        }
                                    }
                                },
                                iconSize = 18.dp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditNoteSheet(
    note: HomeNote?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    var text by remember(note?.id) { mutableStateOf(note?.text.orEmpty()) }
    AlisioSheet(onDismiss = onDismiss, visible = visible, onHidden = onHidden) {
        SheetTitle(stringResource(if (note == null) R.string.home_note_add else R.string.today_note_edit))
        Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
            PillTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = stringResource(R.string.today_note_hint),
                maxLines = 4,
                capitalization = KeyboardCapitalization.Sentences,
                onEnter = { onSave(text) }
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = stringResource(R.string.settings_style_save),
                onClick = { onSave(text) },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(20.dp))
    }
}

@StringRes
private fun moodLabelRes(id: String): Int = when (id) {
    "car_drive" -> R.string.mood_car_drive
    "car_energy" -> R.string.mood_car_energy
    "car_news" -> R.string.mood_car_news
    "car_chill" -> R.string.mood_car_chill
    "night_chill" -> R.string.mood_night_chill
    "night_ambient" -> R.string.mood_night_ambient
    "night_discovery" -> R.string.mood_night_discovery
    "night_lofi" -> R.string.mood_night_lofi
    "morning_focus" -> R.string.mood_morning_focus
    "morning_energy" -> R.string.mood_morning_energy
    "morning_mix" -> R.string.mood_morning_mix
    "morning_chill" -> R.string.mood_morning_chill
    "afternoon_flow" -> R.string.mood_afternoon_flow
    "afternoon_fresh" -> R.string.mood_afternoon_fresh
    "afternoon_ambient" -> R.string.mood_afternoon_ambient
    else -> R.string.mood_afternoon_rhythm
}
