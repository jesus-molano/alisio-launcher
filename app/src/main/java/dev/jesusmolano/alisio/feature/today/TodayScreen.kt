package dev.jesusmolano.alisio.feature.today

import android.os.Process
import androidx.annotation.StringRes
import androidx.compose.animation.core.animate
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.AiCandidate
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.glance.CalendarEvent
import dev.jesusmolano.alisio.core.media.KNOWN_MUSIC_APPS
import dev.jesusmolano.alisio.core.media.MusicSearchTarget
import dev.jesusmolano.alisio.core.media.musicAppFor
import dev.jesusmolano.alisio.core.media.searchTargets
import dev.jesusmolano.alisio.core.notes.needsGemini
import dev.jesusmolano.alisio.core.notes.noteAgenda
import dev.jesusmolano.alisio.core.notes.noteDisplay
import dev.jesusmolano.alisio.core.now.MealTime
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.core.now.mealTimeAt
import dev.jesusmolano.alisio.core.now.routeEvent
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.time.ClockFormat
import dev.jesusmolano.alisio.core.today.MoodPlaylist
import dev.jesusmolano.alisio.core.today.RoutineHint
import dev.jesusmolano.alisio.core.today.RoutineKind
import dev.jesusmolano.alisio.core.today.TodayAudioMode
import dev.jesusmolano.alisio.core.today.detectLocalRoutines
import dev.jesusmolano.alisio.core.today.foodDeliveryAppFor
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
import dev.jesusmolano.alisio.feature.home.openNearby
import dev.jesusmolano.alisio.feature.home.openNoteLink
import dev.jesusmolano.alisio.feature.home.runNoteAgendaCommand
import dev.jesusmolano.alisio.feature.people.channelGlyph
import dev.jesusmolano.alisio.feature.people.contact
import dev.jesusmolano.alisio.feature.people.openContact
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.search.agendaIcon
import dev.jesusmolano.alisio.feature.search.openNewEvent
import dev.jesusmolano.alisio.feature.search.openRoute
import dev.jesusmolano.alisio.feature.search.playPlaylistFromSearch
import dev.jesusmolano.alisio.feature.search.searchMusicIn
import dev.jesusmolano.alisio.feature.search.supportsPlayFromSearch
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.rememberVoiceDictation
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.cristalPlate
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
 * Panel dinámico «Hoy» en Cristal Oscuro (accesible deslizando a la derecha o tocando la fecha).
 * Reúne arriba el Círculo cercano, la recomendación contextual Coche / Auriculares (Día y Noche con
 * YouTube + música), el resumen pasivo + alarma + agenda con rutas en Maps, y notas rápidas con
 * dictado por voz.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    viewModel: HomeViewModel,
    prefs: Prefs,
    onClose: () -> Unit,
    onAskMicrophone: (onGranted: () -> Unit) -> Unit,
    onAskContacts: () -> Unit,
    modifier: Modifier = Modifier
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
    val glance by viewModel.glance.collectAsStateWithLifecycle()
    val dayBrief by viewModel.dayBrief.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val noteGemini by viewModel.noteGemini.collectAsStateWithLifecycle()
    val nanoStatus by viewModel.nanoStatus.collectAsStateWithLifecycle()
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
    val mainCandidates =
        remember(mainApps) {
            mainApps.map { AiCandidate(it.component.packageName, it.label, it.key.toString()) }
        }
    val appsByKey = remember(mainApps) { mainApps.associateBy { it.key.toString() } }
    val routines =
        remember(mainCandidates, now.hour, headphonesConnected, scene) {
            detectLocalRoutines(mainCandidates, now.hour, headphonesConnected, scene?.kind)
        }
    val mealTime = mealTimeAt(nowMillis, ZoneId.systemDefault())
    val foodDeliveryApp =
        remember(prefs.foodDeliveryApp, installedPackages, mainApps) {
            foodDeliveryAppFor(prefs.foodDeliveryApp, installedPackages)?.let { pkg ->
                mainApps.firstOrNull { it.component.packageName == pkg }
            }
        }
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

    var channelsOf by remember { mutableStateOf<Person?>(null) }
    var editingNote by remember { mutableStateOf<HomeNote?>(null) }
    var noteDraft by remember { mutableStateOf("") }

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
            if (context.supportsPlayFromSearch(pkg) && context.playPlaylistFromSearch(pkg, query)) {
                AlisioHaptics.done(view)
                return
            }
            val target = searchTargets(installedPackages, pkg).firstOrNull { it.packageName == pkg }
            if (target != null && context.searchMusicIn(target.target, pkg, query)) {
                AlisioHaptics.done(view)
                return
            }
            launchApp(app)
        } else {
            val fallback =
                searchTargets(installedPackages, null)
                    .firstOrNull { audioMode != TodayAudioMode.CAR || it.target != MusicSearchTarget.YOUTUBE }
            if (fallback != null && context.searchMusicIn(fallback.target, fallback.packageName, query)) {
                AlisioHaptics.done(view)
            } else {
                launchFailed(resources.getString(R.string.today_music_fallback))
            }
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
            .background(AlisioTokens.ZonesVeil)
            .graphicsLayer { translationX = slidePx }
            .verticalScroll(scroll)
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
                    var finished = false
                    var closed = false
                    try {
                        finished =
                            horizontalDrag(down.id) { change ->
                                val next = (offset + change.positionChange().x).coerceAtMost(0f)
                                offset = next
                                slidePx = next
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
            .imePadding()
            .padding(
                top = bars.calculateTopPadding() + 16.dp,
                bottom = bars.calculateBottomPadding() + 28.dp,
                start = AlisioTokens.Outset,
                end = AlisioTokens.Outset
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TodayHeader(
            date = formatHomeDate(now) ?: "",
            onOpenCalendar = {
                if (!context.openCalendarApp(opener, prefs.calendarApp)) {
                    launchFailed(resources.getString(R.string.search_calendar_app))
                }
            },
            onClose = onClose
        )

        CloseCircleSection(
            favorites = favorites,
            photos = photos,
            contactsGranted = contactsGranted,
            carMode = audioMode == TodayAudioMode.CAR,
            channelOf = { person -> closeCircleChannels[person.lookupKey] },
            onTap = { person -> launchCloseCircle(person, direct = audioMode != TodayAudioMode.CAR) },
            onLongPress = { person -> channelsOf = person },
            onAskContacts = onAskContacts
        )

        TodayContextSection(
            mode = audioMode,
            hour = now.hour,
            recentArtist = recentArtist,
            routeEvent = routeEvent(glance.events, nowMillis, emptySet())
                ?: glance.events.firstOrNull {
                    !it.declined && !it.allDay && it.location.isNotBlank() && it.begin >= nowMillis
                },
            musicApp = effectiveMusicApp,
            youtubeApp = youtubeApp,
            playing = player?.playing == true,
            onOpenRoute = { loc -> if (!context.openRoute(loc)) launchFailed(loc) },
            onOpenYoutube = {
                youtubeApp?.let(::launchApp) ?: launchFailed(resources.getString(R.string.today_youtube))
            },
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

        if (mealTime != null && audioMode != TodayAudioMode.CAR) {
            val mapsQuery = stringResource(R.string.now_nearby_search_food)
            TodayMealSection(
                mealTime = mealTime,
                deliveryApp = foodDeliveryApp,
                onOpenMaps = {
                    val opened =
                        context.openNearby(
                            NowSuggestion(NowRule.NEARBY, NearbyKind.FOOD.id),
                            mapsQuery
                        )
                    if (!opened) launchFailed(mapsQuery)
                },
                onOpenDelivery = { foodDeliveryApp?.let(::launchApp) }
            )
        }

        TodayRoutinesSection(
            routines = routines,
            appsByKey = appsByKey,
            onOpenApp = ::launchApp
        )

        TodayAgendaSection(
            dayLine = dayBrief?.line?.takeIf { prefs.dayBriefNano() },
            events = glance.events,
            alarmAt = glance.alarm?.at,
            clockFormat = prefs.clockFormat,
            nowMillis = nowMillis,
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
                if (!context.openNewEvent()) {
                    launchFailed(resources.getString(R.string.search_calendar_app))
                }
            },
            onOpenRoute = { loc -> if (!context.openRoute(loc)) launchFailed(loc) }
        )

        TodayNotesSection(
            notes = notes,
            draft = noteDraft,
            listening = voice.listening,
            clockFormat = prefs.clockFormat,
            nanoAvailable = prefs.noteGemini() && nanoStatus.availability == NanoAvailability.AVAILABLE,
            onDraftChange = { noteDraft = it },
            onToggleMic = voice::toggle,
            onAddNote = {
                voice.stop()
                val restore = viewModel.addNote(noteDraft)
                if (restore != null) {
                    AlisioHaptics.done(view)
                    noteDraft = ""
                    undo.show(resources.getString(R.string.undo_note_added), restore)
                }
            },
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

    editingNote?.let { target ->
        EditNoteSheet(
            note = target,
            onSave = { newText ->
                editingNote = null
                viewModel.updateNote(target, newText)?.let { restore ->
                    undo.show(resources.getString(R.string.undo_note_updated), restore)
                }
            },
            onDismiss = { editingNote = null }
        )
    }

    noteGemini?.let { state ->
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
            onDismiss = viewModel::closeNoteGemini
        )
    }
}

@Composable
private fun TodayHeader(date: String, onOpenCalendar: () -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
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
                    style = MaterialTheme.typography.bodyMedium.onWallpaper(),
                    color = AlisioTokens.TextSecondary
                )
            }
        }
        RoundIconButton(
            R.drawable.ic_event,
            stringResource(R.string.home_open_calendar),
            AlisioTokens.Text,
            onOpenCalendar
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
    onAskContacts: () -> Unit
) {
    if (!contactsGranted) {
        Column(
            Modifier
                .fillMaxWidth()
                .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                .clickable(role = Role.Button, onClick = onAskContacts)
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.today_close_circle),
                style = MaterialTheme.typography.titleMedium,
                color = AlisioTokens.Text
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.people_allow_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary
            )
        }
        return
    }
    if (favorites.isEmpty()) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.today_close_circle),
            style = AlisioTokens.SectionLabel.onWallpaper(),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() }
        )
        if (carMode) {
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
                                    .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                                    .combinedClickable(
                                        role = Role.Button,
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
                                    maxLines = 1,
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
                Modifier
                    .fillMaxWidth()
                    .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                favorites.forEach { person ->
                    val photo = rememberContactPhoto(person, photos)
                    val channel = channelOf(person)
                    Column(
                        modifier =
                            Modifier
                                .weight(1f)
                                .combinedClickable(
                                    interactionSource = remember { MutableInteractionSource() },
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
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Avatar(person.name, CloseCircleAvatar, photo = photo)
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
                            style = MaterialTheme.typography.labelMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
    routeEvent: CalendarEvent?,
    musicApp: AppEntry?,
    youtubeApp: AppEntry?,
    playing: Boolean,
    onOpenRoute: (String) -> Unit,
    onOpenYoutube: () -> Unit,
    onPlayMusic: () -> Unit,
    onPickMood: (MoodPlaylist) -> Unit
) {
    val moods = remember(mode, hour, recentArtist) { moodPlaylistsFor(mode, hour, recentArtist) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() }
        )

        if (mode == TodayAudioMode.HEADPHONES_NIGHT) {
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
                .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (mode == TodayAudioMode.CAR && routeEvent != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { onOpenRoute(routeEvent.location) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VectorTileIcon(R.drawable.ic_car, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = routeEvent.title.ifBlank { stringResource(R.string.glance_event_untitled) },
                            style = MaterialTheme.typography.titleMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.now_route_reason, routeEvent.location),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlisioTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Chip(label = stringResource(R.string.today_route_action), icon = R.drawable.ic_place) {
                        onOpenRoute(routeEvent.location)
                    }
                }
            }

            if (mode != TodayAudioMode.HEADPHONES_NIGHT) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onPlayMusic),
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                        Text(
                            text =
                                stringResource(
                                    if (playing) R.string.today_music_playing else R.string.today_music_resume
                                ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AlisioTokens.TextSecondary
                        )
                    }
                    RoundIconButton(
                        icon = if (playing) R.drawable.ic_pause else R.drawable.ic_play,
                        description = stringResource(R.string.today_music_resume),
                        tint = AlisioTokens.Accent,
                        onClick = onPlayMusic
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                moods.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { mood ->
                            val label =
                                mood.customLabel?.let { stringResource(R.string.mood_artist_mix, it) }
                                    ?: stringResource(moodLabelRes(mood.id))
                            Chip(
                                label = label,
                                icon = R.drawable.ic_music_note,
                                fillWidth = true,
                                modifier = Modifier.weight(1f)
                            ) { onPickMood(mood) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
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
            .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (appIcon != null) AppIcon(appIcon, 36.dp) else VectorTileIcon(fallbackIcon, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AlisioTokens.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayAgendaSection(
    dayLine: String?,
    events: List<CalendarEvent>,
    alarmAt: Long?,
    clockFormat: ClockFormat,
    nowMillis: Long,
    onOpenAlarm: () -> Unit,
    onOpenCalendar: () -> Unit,
    onAddEvent: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val upcoming =
        remember(events, nowMillis) {
            events
                .filter { !it.declined && (it.allDay || it.end >= nowMillis) }
                .sortedWith(compareBy<CalendarEvent> { !it.allDay }.thenBy { it.begin })
                .take(MAX_TIMELINE_EVENTS)
        }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.today_agenda),
                style = AlisioTokens.SectionLabel.onWallpaper(),
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            RoundIconButton(
                icon = R.drawable.ic_add,
                description = stringResource(R.string.today_agenda_add),
                tint = AlisioTokens.Text,
                onClick = onAddEvent,
                iconSize = 20.dp
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        dayLine
                            ?: if (upcoming.isEmpty()) {
                                stringResource(R.string.today_agenda_clear)
                            } else {
                                stringResource(R.string.today_agenda_count, upcoming.size)
                            },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = AlisioTokens.Text,
                    modifier = Modifier.weight(1f).clickable(role = Role.Button, onClick = onOpenCalendar)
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
            upcoming.forEach { event ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text =
                            if (event.allDay) {
                                stringResource(R.string.today_all_day)
                            } else {
                                formatShortTime(event.begin, clockFormat)
                            },
                        style = MaterialTheme.typography.labelLarge,
                        color = AlisioTokens.Accent,
                        modifier = Modifier.width(66.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = event.title.ifBlank { stringResource(R.string.glance_event_untitled) },
                            style = MaterialTheme.typography.titleMedium,
                            color = AlisioTokens.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (event.location.isNotBlank()) {
                            Text(
                                text = event.location,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AlisioTokens.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (event.location.isNotBlank()) {
                        RoundIconButton(
                            icon = R.drawable.ic_place,
                            description = stringResource(R.string.today_route_action),
                            tint = AlisioTokens.Accent,
                            onClick = { onOpenRoute(event.location) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayNotesSection(
    notes: List<HomeNote>,
    draft: String,
    listening: Boolean,
    clockFormat: ClockFormat,
    nanoAvailable: Boolean,
    onDraftChange: (String) -> Unit,
    onToggleMic: () -> Unit,
    onAddNote: () -> Unit,
    onEditNote: (HomeNote) -> Unit,
    onStrikeNote: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    onAgenda: (HomeNote, dev.jesusmolano.alisio.core.agenda.AgendaCommand) -> Unit,
    onGemini: (HomeNote) -> Unit
) {
    val now = rememberNow()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_section_notes),
            style = AlisioTokens.SectionLabel.onWallpaper(),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() }
        )
        PillTextField(
            value = draft,
            onValueChange = onDraftChange,
            placeholder = stringResource(if (listening) R.string.voice_listening else R.string.today_note_hint),
            leadingIcon = R.drawable.ic_note,
            capitalization = KeyboardCapitalization.Sentences,
            onEnter = onAddNote,
            enterLabel = stringResource(R.string.today_note_add),
            trailingAction = {
                RoundIconButton(
                    icon = if (listening) R.drawable.ic_stop else R.drawable.ic_mic,
                    description = stringResource(if (listening) R.string.voice_stop else R.string.voice_dictate),
                    tint = if (listening) AlisioTokens.Accent else AlisioTokens.TextSecondary,
                    onClick = onToggleMic,
                    iconSize = 20.dp
                )
                if (draft.isNotBlank()) {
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
        if (notes.isNotEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                notes.forEach { note ->
                    val display = noteDisplay(note.text)
                    val created = remember(note.createdAt) {
                        ZonedDateTime.ofInstant(Instant.ofEpochMilli(note.createdAt), ZoneId.systemDefault())
                    }
                    val command = noteAgenda(note.text, created, now)
                    val asksGemini = command == null && nanoAvailable && needsGemini(note.text, created)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clickable(role = Role.Button) { onEditNote(note) }
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = display,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AlisioTokens.Text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatShortTime(note.createdAt, clockFormat),
                                style = MaterialTheme.typography.bodySmall,
                                color = AlisioTokens.TextSecondary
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
                            description = stringResource(R.string.note_strike),
                            tint = AlisioTokens.TextSecondary,
                            onClick = { onStrikeNote(note) },
                            iconSize = 18.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditNoteSheet(note: HomeNote, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember(note.id) { mutableStateOf(note.text) }
    AlisioSheet(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.today_note_edit))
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

/**
 * Tarjeta contextual para la hora de comer o cenar (se oculta en modo Coche) con acceso directo a
 * restaurantes en Maps o pedir en la app de comida elegida.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayMealSection(
    mealTime: MealTime,
    deliveryApp: AppEntry?,
    onOpenMaps: () -> Unit,
    onOpenDelivery: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text =
                stringResource(
                    if (mealTime == MealTime.LUNCH) R.string.today_meal_lunch else R.string.today_meal_dinner
                ),
            style = AlisioTokens.SectionLabel.onWallpaper(),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() }
        )
        FlowRow(
            Modifier
                .fillMaxWidth()
                .cristalPlate(AlisioTokens.CardShape, LocalHomePlate.current.fill)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Chip(
                label = stringResource(R.string.today_meal_maps),
                icon = R.drawable.ic_place,
                onClick = onOpenMaps
            )
            if (deliveryApp != null) {
                Chip(
                    label = stringResource(R.string.today_meal_order, deliveryApp.label),
                    icon = R.drawable.ic_open_in_new,
                    appIcon = deliveryApp.icon,
                    onClick = onOpenDelivery
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayRoutinesSection(
    routines: List<RoutineHint>,
    appsByKey: Map<String, AppEntry>,
    onOpenApp: (AppEntry) -> Unit
) {
    if (routines.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.today_routines),
            style = AlisioTokens.SectionLabel.onWallpaper(),
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            routines.forEach { hint ->
                val app = appsByKey[hint.appKey]
                val label =
                    when (hint.kind) {
                        RoutineKind.EXPENSES -> stringResource(R.string.today_routine_expenses)
                        RoutineKind.AI_NEWS -> stringResource(R.string.today_routine_ai_news)
                        RoutineKind.NIGHT_YOUTUBE -> stringResource(R.string.today_routine_youtube_night)
                    }
                val icon =
                    when (hint.kind) {
                        RoutineKind.EXPENSES -> R.drawable.ic_calculate
                        RoutineKind.AI_NEWS -> R.drawable.ic_article
                        RoutineKind.NIGHT_YOUTUBE -> R.drawable.ic_play
                    }
                Chip(
                    label = label,
                    icon = icon,
                    appIcon = app?.icon,
                    onClick = { if (app != null) onOpenApp(app) }
                )
            }
        }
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
