package dev.jesusmolano.alisio.feature.today

import android.os.Process
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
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
import dev.jesusmolano.alisio.feature.home.favoritePeople
import dev.jesusmolano.alisio.feature.home.formatHomeDate
import dev.jesusmolano.alisio.feature.home.openCalendarApp
import dev.jesusmolano.alisio.feature.home.openClockApp
import dev.jesusmolano.alisio.feature.home.openEvent
import dev.jesusmolano.alisio.feature.home.openNoteLink
import dev.jesusmolano.alisio.feature.home.runNoteAgendaCommand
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
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.ReadingTick
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val CloseSwipeDrag = 80.dp
private const val CLOSE_SWIPE_RATIO = 1.5f
private const val MAX_TIMELINE_EVENTS = 5
private val CloseCircleAvatar = 48.dp
private val ChannelBadgeSize = 18.dp
private val ChannelBadgeIcon = 11.dp

/**
 * Lámina editorial «Hoy» en Alisio Instrumento (accesible deslizando a la derecha desde Inicio).
 * Secciones abiertas sobre el velo con aire tipográfico, y una sola placa mate para la música y el
 * contexto activo (Coche / Auriculares).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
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

    // Deslizar a la izquierda cierra el panel «Hoy» suavemente siguiendo el dedo.
    var slidePx by remember { mutableFloatStateOf(0f) }
    var slideJob by remember { mutableStateOf<Job?>(null) }
    val bars = WindowInsets.systemBarsIgnoringVisibility.asPaddingValues()
    val scroll = rememberScrollState()

    Column(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = slidePx
                alpha = (1f + slidePx / (2.5f * with(density) { CloseSwipeDrag.toPx() })).coerceIn(0.6f, 1f)
            }
            .background(AlisioTokens.ZonesVeil)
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
                        slideJob?.cancel()
                        change.consume()
                        break
                    }
                    var offset = slidePx
                    var crossed = offset <= closeAt
                    var finished = false
                    var closed = false
                    try {
                        finished =
                            horizontalDrag(down.id) { change ->
                                val next = (offset + change.positionChange().x).coerceAtMost(0f)
                                offset = next
                                slidePx = next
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
                        if (!closed) {
                            slideJob?.cancel()
                            slideJob =
                                scope.launch {
                                    animate(slidePx, 0f, animationSpec = AlisioMotion.follow()) { v, _ -> slidePx = v }
                                }
                        }
                    }
                }
            }
    ) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(scroll)
                .padding(
                    top = bars.calculateTopPadding() + 16.dp,
                    bottom = if (prefs.todayNotes) 16.dp else 28.dp,
                    start = AlisioTokens.Outset,
                    end = AlisioTokens.Outset
                ),
            verticalArrangement = Arrangement.spacedBy(AlisioTokens.GroupGap)
        ) {
            TodayHeader(
                date = formatHomeDate(now) ?: "",
                onOpenCalendar = {
                    if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                        launchFailed(resources.getString(R.string.search_calendar_app))
                    }
                },
                onOpenSettings = onOpenSettings,
                onClose = onClose
            )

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
                    notes = notes,
                    clockFormat = prefs.clockFormat,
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
                    .padding(
                        start = AlisioTokens.Outset,
                        end = AlisioTokens.Outset,
                        top = 8.dp,
                        bottom = 12.dp
                    )
            ) {
                PillTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    placeholder =
                        stringResource(if (voice.listening) R.string.voice_listening else R.string.today_note_hint),
                    leadingIcon = R.drawable.ic_note,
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
private fun TodayHeader(date: String, onOpenCalendar: () -> Unit, onOpenSettings: () -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = AlisioTokens.Outset),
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
                trailing = stringResource(R.string.settings_open),
                onClick = onOpenSettings
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(AlisioTokens.LabelGap)) {
        Text(
            text = stringResource(R.string.today_close_circle),
            style = AlisioTokens.SectionLabel.onWallpaper(),
            modifier = Modifier.padding(horizontal = AlisioTokens.Outset).semantics { heading() }
        )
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
                                        .heightIn(min = 64.dp)
                                        .floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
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
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Avatar(person.name, 40.dp, photo = photo)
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
                    Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    favorites.forEach { person ->
                        val photo = rememberContactPhoto(person, photos)
                        val channel = channelOf(person)
                        val interactions = remember { MutableInteractionSource() }
                        Column(
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .heightIn(min = AlisioTokens.MinTouch)
                                    .combinedClickable(
                                        interactionSource = interactions,
                                        indication = null,
                                        role = Role.Button,
                                        onClickLabel = person.name,
                                        onLongClickLabel = stringResource(R.string.today_person_actions, person.name),
                                        onClick = { onTap(person) },
                                        onLongClick = { onLongPress(person) }
                                    )
                                    .padding(horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.pressScale(interactions), contentAlignment = Alignment.BottomEnd) {
                                Avatar(person.name, CloseCircleAvatar, photo = photo, onWallpaper = true)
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

@Composable
private fun TodayContextSection(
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
    Column(verticalArrangement = Arrangement.spacedBy(AlisioTokens.LabelGap)) {
        Row(
            Modifier.fillMaxWidth().padding(start = AlisioTokens.Outset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text =
                    stringResource(
                        when (mode) {
                            TodayAudioMode.CAR -> R.string.today_context_car
                            TodayAudioMode.HEADPHONES_NIGHT -> R.string.today_context_headphones_night
                            TodayAudioMode.HEADPHONES_DAY -> R.string.today_context_headphones_day
                            TodayAudioMode.DEFAULT -> R.string.today_context_music
                        }
                    ),
                style = AlisioTokens.SectionLabel.onWallpaper(),
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            AnimatedVisibility(
                visible = showNanoRefresh,
                enter = fadeIn(AlisioMotion.fast()) + scaleIn(AlisioMotion.fast(), initialScale = 0.85f),
                exit = fadeOut(AlisioMotion.exit())
            ) {
                RoundIconButton(
                    icon = R.drawable.ic_auto_awesome,
                    description = stringResource(R.string.today_playlists_refresh),
                    tint = if (nanoBusy) AlisioTokens.TextSecondary else AlisioTokens.Text,
                    enabled = !nanoBusy,
                    onClick = onRefreshMoods,
                    iconSize = 18.dp
                )
            }
        }

        AnimatedVisibility(
            visible = mode == TodayAudioMode.HEADPHONES_NIGHT,
            enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
            exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AlisioTokens.PlateGap)) {
                ContextActionTile(
                    title = youtubeApp?.label ?: stringResource(R.string.today_youtube),
                    subtitle = stringResource(R.string.today_youtube_night_hint),
                    appIcon = youtubeApp?.icon,
                    fallbackIcon = R.drawable.ic_play,
                    onClick = onOpenYoutube,
                    modifier = Modifier.weight(1f)
                )
                ContextActionTile(
                    title = musicApp?.label ?: stringResource(R.string.today_music_fallback),
                    subtitle = stringResource(R.string.today_music_night_hint),
                    appIcon = musicApp?.icon,
                    fallbackIcon = R.drawable.ic_music_note,
                    onClick = onPlayMusic,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Column(
            Modifier
                .fillMaxWidth()
                .floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                .padding(AlisioTokens.Outset),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        ReadingTick(Modifier.padding(end = 10.dp))
                        VectorTileIcon(R.drawable.ic_car, size = 36.dp)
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
                        // Píldora visual sin toque propio: la fila entera ya abre la ruta en TalkBack y pulsado.
                        Row(
                            Modifier
                                .clearAndSetSemantics {}
                                .heightIn(min = 34.dp)
                                .clip(AlisioTokens.PillShape)
                                .background(AlisioTokens.Fill, AlisioTokens.PillShape)
                                .padding(start = AlisioTokens.Outset, end = AlisioTokens.PillPadding),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_place),
                                contentDescription = null,
                                tint = AlisioTokens.Text,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.today_route_action),
                                style = MaterialTheme.typography.labelLarge,
                                color = AlisioTokens.Text,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = mode != TodayAudioMode.HEADPHONES_NIGHT,
                enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
            ) {
                val tickAlpha by animateFloatAsState(
                    targetValue = if (playing || mode != TodayAudioMode.DEFAULT) 1f else 0f,
                    animationSpec = AlisioMotion.fast(),
                    label = "today-music-tick"
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = AlisioTokens.MinTouch)
                        .clickable(
                            role = Role.Button,
                            onClickLabel =
                                stringResource(if (playing) R.string.player_pause else R.string.player_play),
                            onClick = if (playing) onTogglePlayback else onPlayMusic
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Reserva el hueco de ReadingTick para evitar saltos horizontales al iniciar reproducción.
                    ReadingTick(Modifier.padding(end = 10.dp).graphicsLayer { alpha = tickAlpha })
                    if (musicApp != null) {
                        AppIcon(musicApp.icon, 36.dp)
                    } else {
                        VectorTileIcon(R.drawable.ic_music_note, size = 36.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = musicApp?.label ?: stringResource(R.string.today_music_fallback),
                            style = MaterialTheme.typography.titleMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Crossfade(
                            targetState = playing,
                            animationSpec = AlisioMotion.fast(),
                            label = "today-music-state"
                        ) { isPlaying ->
                            Text(
                                text =
                                    stringResource(
                                        if (isPlaying) R.string.today_music_playing else R.string.today_music_resume
                                    ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlisioTokens.TextSecondary
                            )
                        }
                    }
                    Crossfade(
                        targetState = playing,
                        animationSpec = AlisioMotion.fast(),
                        label = "today-music-toggle"
                    ) { isPlaying ->
                        RoundIconButton(
                            icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                            description =
                                stringResource(if (isPlaying) R.string.player_pause else R.string.player_play),
                            tint = AlisioTokens.Accent,
                            onClick = if (isPlaying) onTogglePlayback else onPlayMusic
                        )
                    }
                }
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moods.forEach { mood ->
                    val label =
                        when {
                            mood.directLabel && mood.customLabel != null -> mood.customLabel

                            mood.customLabel != null -> stringResource(
                                R.string.mood_artist_mix,
                                mood.customLabel
                            )

                            else -> stringResource(moodLabelRes(mood.id))
                        }
                    Chip(label = label) { onPickMood(mood) }
                }
            }
        }
    }
}

@Composable
private fun ContextActionTile(
    title: String,
    subtitle: String,
    appIcon: android.graphics.Bitmap?,
    fallbackIcon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(AlisioTokens.Outset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (appIcon != null) AppIcon(appIcon, 36.dp) else VectorTileIcon(fallbackIcon, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AlisioTokens.Text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TodayAgendaSection(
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
    val editLabel = stringResource(R.string.today_event_edit)
    Column(verticalArrangement = Arrangement.spacedBy(AlisioTokens.LabelGap)) {
        Row(
            Modifier.fillMaxWidth().padding(start = AlisioTokens.Outset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.today_agenda),
                style = AlisioTokens.SectionLabel.onWallpaper(),
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            RoundIconButton(
                icon = R.drawable.ic_event,
                description = stringResource(R.string.home_open_calendar),
                tint = AlisioTokens.Text,
                onClick = onOpenCalendar,
                iconSize = 20.dp
            )
            RoundIconButton(
                icon = R.drawable.ic_add,
                description = stringResource(R.string.today_agenda_add),
                tint = AlisioTokens.Text,
                onClick = onAddEvent,
                iconSize = 20.dp
            )
        }
        if (!calendarGranted) {
            Box(Modifier.floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)) {
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.today_agenda)),
                    leadingIcon = R.drawable.ic_event,
                    subtitle = stringResource(R.string.today_agenda_allow_hint),
                    subtitleLines = 3,
                    trailing = stringResource(R.string.settings_allow),
                    onClick = onAskCalendar
                )
            }
            return
        }
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = AlisioTokens.Outset),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text =
                        dayLine
                            ?: if (allUpcoming.isEmpty()) {
                                stringResource(R.string.today_agenda_clear)
                            } else {
                                stringResource(R.string.today_agenda_count, allUpcoming.size)
                            },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium).onWallpaper(),
                    modifier = Modifier.weight(1f).heightIn(min = 32.dp).wrapContentHeight()
                )
                if (alarmAt != null) {
                    Spacer(Modifier.width(8.dp))
                    Chip(
                        label = formatShortTime(alarmAt, clockFormat),
                        icon = R.drawable.ic_alarm,
                        onClick = onOpenAlarm
                    )
                }
            }
            var tomorrowShown = false
            upcoming.forEachIndexed { index, event ->
                val eventDate = Instant.ofEpochMilli(event.begin).atZone(zone).toLocalDate()
                if (eventDate.isAfter(today) && !tomorrowShown) {
                    tomorrowShown = true
                    SubLabel(stringResource(R.string.today_tomorrow))
                }
                val title = event.title.ifBlank { stringResource(R.string.glance_event_untitled) }
                val isNext = index == nextIndex
                val timeText =
                    if (event.allDay) {
                        stringResource(R.string.today_all_day)
                    } else {
                        formatShortTime(event.begin, clockFormat)
                    }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (isNext) {
                                Modifier
                                    .floatingPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                                    .padding(horizontal = AlisioTokens.Outset, vertical = 10.dp)
                            } else {
                                Modifier
                                    .clip(AlisioTokens.RowShape)
                                    .padding(start = AlisioTokens.Outset, top = 2.dp, bottom = 2.dp)
                            }
                        )
                        .heightIn(min = AlisioTokens.MinTouch)
                        .combinedClickable(
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.today_event_open),
                            onLongClickLabel = editLabel,
                            onClick = { onOpenEvent(event) },
                            onLongClick = { onEditEvent(event) }
                        )
                        .semantics {
                            customActions =
                                listOf(
                                    CustomAccessibilityAction(editLabel) {
                                        onEditEvent(event)
                                        true
                                    }
                                )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isNext) {
                        ReadingTick(Modifier.padding(end = 10.dp), height = 28.dp)
                    }
                    Text(
                        text = timeText,
                        style =
                            (if (isNext) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge)
                                .copy(fontFeatureSettings = "tnum")
                                .let { if (isNext) it else it.onWallpaper() },
                        color = AlisioTokens.Text,
                        modifier = Modifier.widthIn(min = if (isNext) 68.dp else 60.dp).padding(end = 10.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style =
                                if (isNext) {
                                    MaterialTheme.typography.titleMedium
                                } else {
                                    MaterialTheme.typography.titleMedium.onWallpaper()
                                },
                            color = AlisioTokens.Text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (event.location.isNotBlank()) {
                            Text(
                                text = event.location,
                                style =
                                    if (isNext) {
                                        MaterialTheme.typography.bodyMedium
                                    } else {
                                        MaterialTheme.typography.bodyMedium.onWallpaper()
                                    },
                                color =
                                    if (isNext) {
                                        LocalHomePlate.current.secondary
                                    } else {
                                        AlisioTokens.TextSecondary
                                    },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
    }
}

@Composable
private fun TodayNotesSection(
    notes: List<HomeNote>,
    clockFormat: ClockFormat,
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
    Column(verticalArrangement = Arrangement.spacedBy(AlisioTokens.LabelGap)) {
        Text(
            text = stringResource(R.string.settings_section_notes),
            style = AlisioTokens.SectionLabel.onWallpaper(),
            modifier = Modifier.padding(horizontal = AlisioTokens.Outset).semantics { heading() }
        )
        AnimatedVisibility(
            visible = notes.isNotEmpty(),
            enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
            exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .animateContentSize(AlisioMotion.standard())
                    .padding(horizontal = AlisioTokens.Outset),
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
                                Text(
                                    text = formatShortTime(note.createdAt, clockFormat),
                                    style = MaterialTheme.typography.bodySmall.onWallpaper()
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
