package dev.jesusmolano.alisio.feature.home

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.media.timerRemaining
import dev.jesusmolano.alisio.core.media.trackProgress
import dev.jesusmolano.alisio.core.notes.VISIBLE_NOTES
import dev.jesusmolano.alisio.core.notes.needsGemini
import dev.jesusmolano.alisio.core.notes.noteAgenda
import dev.jesusmolano.alisio.core.notes.noteDisplay
import dev.jesusmolano.alisio.core.notes.noteLink
import dev.jesusmolano.alisio.core.notes.notesCanGrow
import dev.jesusmolano.alisio.core.notes.notesThatFit
import dev.jesusmolano.alisio.core.notes.visibleNotes
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.data.media.NowPlaying
import dev.jesusmolano.alisio.feature.people.channelGlyph
import dev.jesusmolano.alisio.feature.people.channelLabel
import dev.jesusmolano.alisio.feature.search.agendaIcon
import dev.jesusmolano.alisio.feature.search.agendaSubtitle
import dev.jesusmolano.alisio.feature.search.timeText
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.CalendarLiveIcon
import dev.jesusmolano.alisio.ui.components.ClockLiveIcon
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LiveLook
import dev.jesusmolano.alisio.ui.components.ProgressOutline
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.components.rememberTicker
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalWallpaperInk
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.TextStyle as DateTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "Signature"

// Tachar una nota: lo que se ve la raya antes de plegar su renglón, y lo que este tarda en plegarse.
private const val STRIKE_MILLIS = 260L
private const val FOLD_MILLIS = 300L

// Con todas las notas abiertas, cuántas caben antes de que la lista compita con la hora.
private const val EXPANDED_NOTES = 6

// El anillo de lo que suena avanza cada segundo; el del temporizador, cada diez.
private const val PROGRESS_TICK_MILLIS = 1_000L
private const val TIMER_TICK_MILLIS = 10_000L

private val NoteIconGap = 6.dp

/**
 * Las notas del Inicio bajo la hora (bloque «Seña propia»): las dos más recientes y, si hay más,
 * «+N», que las abre todas. Un toque tacha una nota (con deshacer); si lleva un enlace, el toque lo
 * abre y mantenerla la tacha. Con [agenda], una nota que lleva fecha ([noteAgenda]) lleva detrás un
 * icono que crea su evento o pone su alarma ([onAgenda]); el toque del texto sigue tachándola.
 *
 * @param interactive en la miniatura de los ajustes solo se dibuja.
 * @param gemini si una nota que el lector no entiende pero parece llevar fecha ([needsGemini]) lleva
 *   la estrella de «Entender con Gemini» ([onGemini]). Quien llama ya ha mirado el interruptor y el modelo.
 * @param centered con la seña centrada (`Prefs.clockAlign`) quien llama centra el bloque entero, no cada
 *   renglón; aquí solo decide dónde va el «+» cuando no hay notas.
 */
@Composable
internal fun NotesLine(
    notes: List<HomeNote>,
    onStrike: (HomeNote) -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    agenda: Boolean = false,
    onAgenda: (HomeNote, AgendaCommand) -> Unit = { _, _ -> },
    gemini: Boolean = false,
    onGemini: (HomeNote) -> Unit = {},
    onEditNote: ((HomeNote) -> Unit)? = null,
    onAddNote: (() -> Unit)? = null,
    centered: Boolean = false
) {
    // Al minuto: una nota cuyo evento acaba de empezar pierde su icono sin esperar a otra vuelta.
    val now = rememberNow()
    var expanded by remember { mutableStateOf(false) }
    // Abiertas, vuelven a ser dos al salir del Inicio: si no, seguirían abiertas mientras viva la pantalla.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { expanded = false }
    val currentNotes by rememberUpdatedState(notes)
    val currentOnStrike by rememberUpdatedState(onStrike)
    val strikeScope = rememberCoroutineScope()
    // Mapa independiente: tachar una segunda nota antes de 260 ms ya no cancela la primera y
    // vaciar al salir evita perder borrados si el Inicio se desmonta antes del retardo.
    val strikingNotes = remember { mutableStateMapOf<Long, HomeNote>() }
    // Las ya tachadas que se están plegando: no cuentan al repartir el sitio, así la que estaba oculta
    // entra a la vez que ellas salen.
    val folding = remember { mutableStateMapOf<Long, Unit>() }
    DisposableEffect(Unit) {
        onDispose {
            strikingNotes.values.toList().forEach(currentOnStrike)
            strikingNotes.clear()
        }
    }
    fun strikeNote(note: HomeNote) {
        if (note.id in strikingNotes) return
        strikingNotes[note.id] = note
        strikeScope.launch {
            delay(STRIKE_MILLIS)
            folding[note.id] = Unit
            delay(FOLD_MILLIS)
            val pending = strikingNotes.remove(note.id) ?: return@launch
            currentNotes.firstOrNull { it.id == pending.id }?.let(currentOnStrike)
        }
    }
    // Una nota borrada y devuelta con «Deshacer» trae el mismo id: no puede seguir plegada.
    LaunchedEffect(notes) { folding.keys.filter { id -> id !in strikingNotes }.forEach(folding::remove) }
    val style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium).onWallpaper()
    val noRipple = remember { MutableInteractionSource() }
    val density = LocalDensity.current
    // El alto que queda bajo la hora lo pone quien llama (en el Inicio, hasta las placas del pie): las
    // notas que no caben pasan a «+N». Cada renglón mide InfoRow o, con la letra grande, su interlineado.
    BoxWithConstraints(modifier) {
        val wanted = if (expanded) EXPANDED_NOTES else VISIBLE_NOTES
        val line = if (style.lineHeight.isSp) with(density) { style.lineHeight.toDp() } else 0.dp
        val row = maxOf(AlisioTokens.InfoRow, line)
        val moreRow = maxOf(AlisioTokens.InfoRow, line + MoreTopGap)
        val bounded = constraints.hasBoundedHeight
        val staying = notes.filter { it.id !in folding }
        val fitting =
            if (bounded) notesThatFit(staying.size, wanted, maxHeight.value, row.value, moreRow.value) else wanted
        val visible = visibleNotes(staying, fitting)
        val shownIds = visible.shown.map { it.id }.toSet()
        val moreFits = !bounded || row * visible.shown.size + moreRow <= maxHeight
        // «+N» solo se toca si abrirlas sacaría más; con poco sitio bajo la hora queda como recuento.
        val canGrow =
            !expanded &&
                (
                    !bounded ||
                        notesCanGrow(staying.size, fitting, EXPANDED_NOTES, maxHeight.value, row.value, moreRow.value)
                    )
        // Lo que ya estaba al abrir el Inicio sale puesto; lo que llega después se despliega.
        var settled by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { settled = true }
        Column(Modifier.width(IntrinsicSize.Max)) {
            notes.take(maxOf(EXPANDED_NOTES, fitting) + folding.size).forEach { note ->
                androidx.compose.runtime.key(note.id) {
                    val present = remember { MutableTransitionState(!settled) }
                    present.targetState = note.id in shownIds
                    AnimatedVisibility(
                        visibleState = present,
                        enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
                        exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.standard())
                    ) {
                        NoteRow(
                            note = note,
                            struck = note.id in strikingNotes,
                            style = style,
                            now = now,
                            interactive = interactive,
                            agenda = agenda,
                            gemini = gemini,
                            onStrike = { strikeNote(note) },
                            onOpenLink = onOpenLink,
                            onAgenda = onAgenda,
                            onGemini = onGemini,
                            onEditNote = onEditNote
                        )
                    }
                }
            }
            if ((visible.more > 0 && moreFits) || (interactive && onAddNote != null)) {
                Row(
                    Modifier
                        .heightIn(min = AlisioTokens.InfoRow)
                        .padding(top = MoreTopGap),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (visible.more > 0 && moreFits) {
                        Text(
                            text = stringResource(R.string.note_more, visible.more),
                            style = style,
                            modifier =
                                Modifier
                                    .then(
                                        if (interactive && canGrow) {
                                            Modifier.clickable(
                                                noRipple,
                                                null,
                                                onClickLabel = stringResource(R.string.note_show_all),
                                                role = Role.Button
                                            ) { expanded = true }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .wrapContentHeight()
                        )
                    }
                    if (interactive && onAddNote != null) {
                        Row(
                            Modifier
                                .width(AlisioTokens.MinTouch)
                                .heightIn(min = AlisioTokens.InfoRow)
                                .clickable(
                                    noRipple,
                                    null,
                                    onClickLabel = stringResource(R.string.home_note_add),
                                    role = Role.Button,
                                    onClick = onAddNote
                                ),
                            // Sin notas, el «+» es todo el bloque: centrado, va en medio de su toque.
                            horizontalArrangement =
                                if (centered && notes.isEmpty()) Arrangement.Center else Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add),
                                contentDescription = stringResource(R.string.home_note_add),
                                tint = LocalWallpaperInk.current.text,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Un renglón de [NotesLine]: ocupa el ancho del bloque, así las cruces de todas quedan en columna. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteRow(
    note: HomeNote,
    struck: Boolean,
    style: TextStyle,
    now: ZonedDateTime,
    interactive: Boolean,
    agenda: Boolean,
    gemini: Boolean,
    onStrike: () -> Unit,
    onOpenLink: (String) -> Unit,
    onAgenda: (HomeNote, AgendaCommand) -> Unit,
    onGemini: (HomeNote) -> Unit,
    onEditNote: ((HomeNote) -> Unit)?
) {
    val strikeLabel = stringResource(R.string.note_strike)
    val openLabel = stringResource(R.string.note_open_link)
    val editLabel = stringResource(R.string.note_edit_action)
    val noRipple = remember { MutableInteractionSource() }
    val link = remember(note.text) { noteLink(note.text) }
    val text = remember(note.text) { noteDisplay(note.text) }
    val command =
        remember(note.text, note.createdAt, now, agenda) {
            if (!agenda) {
                null
            } else {
                val written = Instant.ofEpochMilli(note.createdAt).atZone(now.zone)
                noteAgenda(note.text, written, now)
            }
        }
    // Solo decide si sale la estrella: Nano no corre hasta que se toca.
    val asksGemini =
        remember(note.text, note.createdAt, gemini) {
            val written = Instant.ofEpochMilli(note.createdAt).atZone(now.zone)
            gemini && needsGemini(note.text, written)
        }
    Row(
        Modifier
            // Renglón junto, por debajo del toque mínimo a elección del dueño (AlisioTokens.InfoRow).
            .heightIn(min = AlisioTokens.InfoRow)
            .then(
                if (!interactive) {
                    Modifier
                } else if (link == null && onEditNote == null) {
                    Modifier.clickable(noRipple, null, onClickLabel = strikeLabel, role = Role.Button) {
                        onStrike()
                    }
                } else if (link == null) {
                    Modifier
                        .combinedClickable(
                            interactionSource = noRipple,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = editLabel,
                            onClick = { onEditNote?.invoke(note) },
                            onLongClickLabel = strikeLabel,
                            onLongClick = { onStrike() }
                        )
                        .semantics {
                            customActions = listOf(
                                CustomAccessibilityAction(strikeLabel) {
                                    onStrike()
                                    true
                                }
                            )
                        }
                } else {
                    Modifier
                        .combinedClickable(
                            interactionSource = noRipple,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = openLabel,
                            onClick = { onOpenLink(link) },
                            onLongClickLabel = editLabel,
                            onLongClick = { onEditNote?.invoke(note) ?: onStrike() }
                        )
                        .semantics {
                            customActions = listOfNotNull(
                                onEditNote?.let { edit ->
                                    CustomAccessibilityAction(editLabel) {
                                        edit(note)
                                        true
                                    }
                                },
                                CustomAccessibilityAction(strikeLabel) {
                                    onStrike()
                                    true
                                }
                            )
                        }
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(if (link == null) R.drawable.ic_note else R.drawable.ic_link),
            contentDescription = null,
            tint = LocalWallpaperInk.current.text,
            modifier = Modifier.size(AlisioTokens.GlanceIconSize)
        )
        Spacer(Modifier.width(NoteIconGap))
        Text(
            text = text,
            style = style.copy(textDecoration = if (struck) TextDecoration.LineThrough else null),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // Sin llenar: el icono de la agenda va pegado al texto y un texto largo se corta antes que él.
            modifier = Modifier.weight(1f, fill = true)
        )
        if (command != null) {
            NoteAgendaIcon(command, now, interactive, noRipple) { onAgenda(note, command) }
        } else if (asksGemini) {
            // Con el texto de la nota: TalkBack diría lo mismo en cada estrella.
            val understand = stringResource(R.string.note_understand, text)
            NoteTrailingIcon(R.drawable.ic_auto_awesome, understand, interactive, noRipple) {
                onGemini(note)
            }
        }
        if (interactive) {
            NoteTrailingIcon(
                R.drawable.ic_close,
                stringResource(R.string.note_strike_named, text),
                true,
                noRipple
            ) {
                onStrike()
            }
        }
    }
}

// El aire sobre «+N»: cuenta en el alto que gasta al decidir cuántas notas caben.
private val MoreTopGap = 4.dp

/**
 * El icono tras una nota con fecha: el del evento o el de la alarma, a la medida de las piezas de la
 * línea. Su toque mide 48 dp de ancho; de alto sigue el renglón ([AlisioTokens.InfoRow]). La
 * descripción dice qué se crea y cuándo, porque el icono solo no lo dice.
 */
@Composable
private fun NoteAgendaIcon(
    command: AgendaCommand,
    now: ZonedDateTime,
    interactive: Boolean,
    noRipple: MutableInteractionSource,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    // Los textos salen de LocalResources para que un cambio de idioma o de configuración rehaga la descripción.
    val resources = LocalResources.current
    val description =
        remember(command, now.toLocalDate(), resources) {
            val whenText = context.agendaSubtitle(command, now)
            when (command) {
                is AgendaCommand.Event -> resources.getString(R.string.note_make_event, command.title, whenText)

                is AgendaCommand.Alarm ->
                    resources.getString(
                        R.string.note_make_alarm,
                        command.label.ifEmpty { context.timeText(command.hour, command.minute) },
                        whenText
                    )
            }
        }
    NoteTrailingIcon(agendaIcon(command), description, interactive, noRipple, onClick)
}

/**
 * El hueco tras el texto de una nota: [icon] a la medida de las piezas de la línea, con un toque de
 * 48 dp de ancho y el alto del renglón ([AlisioTokens.InfoRow]). En la miniatura no se toca ni se lee.
 */
@Composable
private fun NoteTrailingIcon(
    icon: Int,
    description: String,
    interactive: Boolean,
    noRipple: MutableInteractionSource,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .width(AlisioTokens.MinTouch)
            .heightIn(min = AlisioTokens.InfoRow)
            .then(
                if (interactive) {
                    Modifier.clickable(noRipple, null, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description.takeIf { interactive },
            tint = LocalWallpaperInk.current.text,
            modifier = Modifier.size(AlisioTokens.GlanceIconSize)
        )
    }
}

/** Abre el enlace de una nota en la app que lo atienda (el navegador, casi siempre). */
internal fun Context.openNoteLink(link: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, link.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: RuntimeException) {
    Log.w(TAG, "No se ha podido abrir el enlace de una nota", e)
    false
}

/** Las personas favoritas tal como están guardadas, con las que ya no están en la agenda fuera. */
internal fun favoritePeople(keys: List<String>, people: List<Person>): List<Person> {
    if (keys.isEmpty()) return emptyList()
    val byKey = people.associateBy { personKey(it.lookupKey) }
    return keys.mapNotNull(byKey::get)
}

/** Los canales de una persona favorita, en una hoja: el principal primero. */
@Composable
internal fun FavoriteChannelsSheet(
    person: Person,
    channels: List<Channel>,
    onContact: (Channel) -> Unit,
    onOpenContact: () -> Unit,
    onDismiss: () -> Unit,
    onCopyNumber: (() -> Unit)? = null,
    onRemoveFavorite: (() -> Unit)? = null,
    visible: Boolean = true,
    onHidden: () -> Unit = {}
) {
    AlisioSheet(onDismiss = onDismiss, visible = visible, onHidden = onHidden) {
        SheetTitle(person.name)
        // Las filas llevan su margen, como en las demás hojas: el dibujo cae en el filo.
        Column(Modifier.padding(horizontal = AlisioTokens.Outset)) {
            channels.forEach { channel ->
                ItemRow(
                    title = AnnotatedString(stringResource(channelLabel(channel))),
                    leadingIcon = channelGlyph(channel),
                    onClick = { onContact(channel) }
                )
            }
            onCopyNumber?.let { copy ->
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.person_copy_number)),
                    leadingIcon = R.drawable.ic_content_copy,
                    subtitle = person.phone,
                    onClick = copy
                )
            }
            ItemRow(
                title = AnnotatedString(stringResource(R.string.person_open_contact)),
                leadingIcon = R.drawable.ic_contacts,
                onClick = onOpenContact
            )
            onRemoveFavorite?.let { remove ->
                Spacer(Modifier.heightIn(min = AlisioTokens.GroupGap))
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.person_favorite_remove)),
                    leadingIcon = R.drawable.ic_push_pin,
                    onClick = remove
                )
            }
        }
        Spacer(Modifier.heightIn(min = 16.dp))
    }
}

/** Qué apps del dock pueden enseñar un dato vivo: las de calendario y las de reloj. */
internal class LiveApps(val calendar: Set<String>, val clock: Set<String>) {
    companion object {
        val NONE = LiveApps(emptySet(), emptySet())
    }
}

/** Las apps de calendario y de reloj instaladas; se buscan fuera del hilo principal al cambiar las apps. */
@Composable
internal fun rememberLiveApps(apps: List<AppEntry>?, enabled: Boolean): LiveApps {
    val context = LocalContext.current
    val found by produceState(LiveApps.NONE, apps, enabled) {
        value = if (!enabled) LiveApps.NONE else withContext(Dispatchers.IO) { context.liveApps() }
    }
    return found
}

private fun Context.liveApps(): LiveApps = try {
    val packageManager = packageManager
    val calendar =
        packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR),
            0
        ).mapTo(HashSet()) { it.activityInfo.packageName }
    val clock =
        packageManager.queryIntentActivities(Intent(AlarmClock.ACTION_SHOW_ALARMS), 0)
            .mapTo(HashSet()) { it.activityInfo.packageName }
    // El selector del sistema no es una app que esté en el dock.
    LiveApps(calendar - "android", clock - "android")
} catch (e: RuntimeException) {
    Log.w(TAG, "No se han podido buscar las apps de calendario y reloj", e)
    LiveApps.NONE
}

/**
 * El icono de una app del dock con su dato vivo, si lo tiene: el calendario con el día de hoy, el
 * reloj con la hora (y lo que le queda al temporizador, si se sabe por su notificación) y la app
 * que suena con un anillo de progreso. Un icono elegido a mano se respeta: lo eligió el dueño.
 */
@Composable
internal fun LiveAppIcon(
    app: AppEntry,
    size: Dp,
    live: LiveApps,
    look: LiveLook,
    player: NowPlaying?,
    timers: Map<String, Long>
) {
    val packageName = app.component.packageName
    when {
        app.customIcon != null -> AppIcon(app.icon, size)

        packageName in live.calendar -> {
            val now = rememberNow()
            val locale = LocalConfiguration.current.locales[0]
            val weekday =
                remember(now.dayOfWeek, locale) {
                    now.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale).trimEnd('.').replaceFirstChar {
                        it.titlecase(locale)
                    }
                }
            CalendarLiveIcon(now.dayOfMonth, weekday, size, look)
        }

        packageName in live.clock -> {
            val now = rememberNow()
            val endsAt = timers[packageName]
            // El reloj de pared cuenta en milisegundos de la época; el pulso solo marca cuándo repintar.
            rememberTicker(TIMER_TICK_MILLIS, active = endsAt != null)
            val left = endsAt?.let { timerRemaining(it, System.currentTimeMillis()) }
            ClockLiveIcon(now.hour, now.minute, size, look, timer = left)
        }

        player != null && player.packageName == packageName && player.durationMillis != null -> {
            val tick = rememberTicker(PROGRESS_TICK_MILLIS, active = player.playing)
            val progress =
                trackProgress(
                    position = player.positionMillis,
                    positionAt = player.positionAt,
                    speed = player.speed,
                    duration = player.durationMillis,
                    playing = player.playing,
                    now = tick
                )
            Box(Modifier.size(size)) {
                AppIcon(app.icon, size)
                if (progress != null) ProgressOutline(progress, size)
            }
        }

        else -> AppIcon(app.icon, size)
    }
}
