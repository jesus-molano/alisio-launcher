package dev.jesusmolano.alisio.feature.settings

import android.graphics.Bitmap
import android.os.Process
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.calc.convertUnits
import dev.jesusmolano.alisio.core.command.PhoneCommand
import dev.jesusmolano.alisio.core.command.Switch
import dev.jesusmolano.alisio.core.draw.LETTER_TEMPLATES
import dev.jesusmolano.alisio.core.draw.initialOf
import dev.jesusmolano.alisio.core.media.musicAppFor
import dev.jesusmolano.alisio.core.people.MAX_FAVORITES
import dev.jesusmolano.alisio.core.people.personKey
import dev.jesusmolano.alisio.core.theme.AccentPhase
import dev.jesusmolano.alisio.core.theme.CUSTOM_ACCENT
import dev.jesusmolano.alisio.core.theme.DAY_MINUTES
import dev.jesusmolano.alisio.core.theme.accentPhase
import dev.jesusmolano.alisio.core.theme.accentsDiffer
import dev.jesusmolano.alisio.core.theme.dayStrip
import dev.jesusmolano.alisio.core.theme.nightAccentIndex
import dev.jesusmolano.alisio.core.theme.sunMinutes
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.data.settings.Prefs
import dev.jesusmolano.alisio.data.wallpaper.FolderImage
import dev.jesusmolano.alisio.data.wallpaper.WallpaperRotation
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.home.dockApps
import dev.jesusmolano.alisio.feature.home.favoritePeople
import dev.jesusmolano.alisio.feature.home.rememberLiveApps
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.feature.search.AgendaRow
import dev.jesusmolano.alisio.feature.search.AnswerRow
import dev.jesusmolano.alisio.feature.search.InlineAnswer
import dev.jesusmolano.alisio.feature.search.MusicSearchRow
import dev.jesusmolano.alisio.feature.search.Quick
import dev.jesusmolano.alisio.feature.search.agendaSubtitle
import dev.jesusmolano.alisio.feature.search.agendaTitle
import dev.jesusmolano.alisio.feature.search.musicDestinations
import dev.jesusmolano.alisio.feature.search.phoneHint
import dev.jesusmolano.alisio.feature.search.phoneIcon
import dev.jesusmolano.alisio.feature.search.phoneTitle
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.CalendarLiveIcon
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ClockLiveIcon
import dev.jesusmolano.alisio.ui.components.DrawTrail
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.ProgressOutline
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.formatHourMark
import dev.jesusmolano.alisio.ui.components.formatShortTime
import dev.jesusmolano.alisio.ui.components.liveLookFor
import dev.jesusmolano.alisio.ui.components.rememberAccentColor
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioHaptics
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalAccent
import dev.jesusmolano.alisio.ui.theme.nightAccentColor
import dev.jesusmolano.alisio.ui.theme.onWallpaper
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle as DateTextStyle

private val SampleIconSize = 40.dp
private val SampleGap = 12.dp
private val DrawSampleSize = 72.dp
private val StripHeight = 28.dp
private val StripMarkWidth = 2.dp
private val WallpaperThumbWidth = 72.dp
private val WallpaperThumbHeight = 128.dp
private val FavoriteTileSize = 44.dp

// Un tramo de la franja del color del día cada diez minutos: el paso se ve suave, no a saltos.
private const val STRIP_STEP_MINUTES = 10

// Las horas que se marcan bajo la franja: cada cuarto del día.
private val STRIP_MARK_HOURS = listOf(0, 6, 12, 18, 24)
private const val HOURS_PER_DAY = 24

// Fondos que se enseñan por delante: el de hoy y los dos siguientes.
private const val WALLPAPER_PREVIEW = 3

// Muestra de lo que suena para la tesela de iconos vivos: tres cuartos, con un anillo más grueso que
// el del dock para que se vea a primera vista.
private const val SAMPLE_PROGRESS = 0.75f
private val SampleRingWidth = 3.dp

/**
 * Lo que la página Aspecto necesita para los fondos que rotan: elegir la carpeta (lo lanza la
 * actividad, que tiene el selector), pasar al siguiente y leer la carpeta para la vista previa.
 */
class WallpaperActions(val rotation: WallpaperRotation, val pickFolder: () -> Unit, val next: () -> Unit)

/**
 * Notas en el Inicio: dos teselas, sin nota y con ella, sobre el fondo de muestra del Inicio. La nota
 * de debajo dice cómo se crean, que no se ve en ningún sitio. Al tocar, la miniatura de arriba se
 * despliega (`HomePage` lo hace con cualquier toque en estas filas).
 */
@Composable
internal fun NotesOption(context: SettingsContext) {
    NoteSwitch(
        context = context,
        title = R.string.settings_notes,
        checked = context.prefs.homeNotes,
        met = true,
        onToggle = { context.settings.toggleHomeNotes() },
        offLabel = R.string.settings_notes_off,
        onLabel = R.string.settings_notes_on,
        hint = R.string.settings_notes_hint
    ) { on -> if (on) NoteSample() }
}

/**
 * El icono de evento o alarma tras una nota con fecha: la misma nota sin icono y con él. Depende de
 * las notas: sin ellas no hay dónde ponerlo y las teselas se atenúan.
 */
@Composable
internal fun NoteActionsOption(context: SettingsContext) {
    NoteSwitch(
        context = context,
        title = R.string.settings_note_actions,
        checked = context.prefs.noteActions,
        met = context.prefs.homeNotes,
        onToggle = { context.settings.toggleNoteActions() },
        offLabel = R.string.settings_note_actions_off,
        onLabel = R.string.settings_note_actions_on,
        hint = R.string.settings_note_actions_hint
    ) { on -> NoteSample(icon = on) }
}

/**
 * Tachar la nota al convertirla en evento o alarma: la nota convertida normal o tachada. Cuelga de las
 * notas y de su icono. Convertirla con Gemini cuando el lector no la entiende está en el panel de Gemini.
 */
@Composable
internal fun NoteStrikeOption(context: SettingsContext) {
    val prefs = context.prefs
    NoteSwitch(
        context = context,
        title = R.string.settings_note_strike_on_convert,
        checked = prefs.noteStrikeOnConvert,
        met = prefs.homeNotes && prefs.noteActions,
        onToggle = { context.settings.toggleNoteStrikeOnConvert() },
        offLabel = R.string.settings_note_strike_off,
        onLabel = R.string.settings_note_strike_on,
        hint = R.string.settings_note_strike_on_convert_hint
    ) { on -> NoteSample(icon = true, struck = on) }
}

/**
 * Una opción de las notas como dos teselas sobre el fondo de muestra del Inicio, con su nombre encima
 * y [hint] debajo. Sin su requisito ([met]) las teselas se atenúan y no responden.
 */
@Composable
private fun NoteSwitch(
    context: SettingsContext,
    @StringRes title: Int,
    checked: Boolean,
    met: Boolean,
    onToggle: () -> Unit,
    @StringRes offLabel: Int,
    @StringRes onLabel: Int,
    @StringRes hint: Int,
    sample: @Composable (on: Boolean) -> Unit
) {
    SubLabel(stringResource(title))
    SwitchChoices(
        checked = checked,
        onCheckedChange = { onToggle() },
        offLabel = stringResource(offLabel),
        onLabel = stringResource(onLabel),
        enabled = met,
        previewHeight = NoteSampleHeight,
        backdrop = Modifier.exampleHomeBackdrop(context.prefs.wallpaperDim)
    ) { on -> sample(on) }
    Note(stringResource(hint))
}

private val NoteSampleHeight = 48.dp
private val NoteIconSize = 18.dp
private const val STRUCK_ALPHA = 0.5f

/**
 * La nota de muestra «Dentista mañana 10» como sale bajo la hora: en claro sobre el fondo, con el
 * icono de evento en acento ([icon]) y tachada a media luz ([struck]) cuando ya se ha convertido.
 */
@Composable
private fun NoteSample(icon: Boolean = false, struck: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.settings_note_sample),
            style =
                MaterialTheme.typography.bodyLarge
                    .copy(fontSize = 16.sp)
                    .onWallpaper()
                    .copy(textDecoration = if (struck) TextDecoration.LineThrough else null),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).alpha(if (struck) STRUCK_ALPHA else 1f)
        )
        if (icon) {
            Icon(
                painter = painterResource(R.drawable.ic_event),
                contentDescription = null,
                tint = AlisioTokens.Accent,
                modifier = Modifier.size(NoteIconSize)
            )
        }
    }
}

/**
 * Personas en la barra: las caras elegidas tal como salen (un toque quita una, con deshacer) y la
 * fila que abre el selector de personas. Va en Búsqueda → Personas, porque las caras solo salen en
 * la barra; sin acceso a la agenda, la fila «Contactos» de ese grupo lo pide.
 */
@Composable
internal fun FavoritesOptions(context: SettingsContext, home: HomeViewModel) {
    val people by home.people.collectAsStateWithLifecycle()
    val granted = context.access.contacts
    val chosen = remember(context.prefs.favoritePeople, people) { favoritePeople(context.prefs.favoritePeople, people) }
    val photos = home.photos.takeIf { context.prefs.contactPhotos }
    val undo = LocalUndo.current
    val view = LocalView.current
    var picking by remember { mutableStateOf(false) }
    val removed = stringResource(R.string.undo_favorite_removed)
    if (!granted) {
        // Sin requisito cumplido, atenuada: la fila «Contactos» de su grupo, justo encima, pide la agenda.
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_favorites_pick)),
            leadingIcon = R.drawable.ic_person,
            enabled = false,
            onClick = {}
        )
        return
    }
    if (chosen.isNotEmpty()) {
        AppGrid {
            chosen.forEach { person ->
                val photo = rememberContactPhoto(person, photos)
                AppTile(
                    label = person.name.substringBefore(' '),
                    description = stringResource(R.string.settings_favorite_remove, person.name),
                    interaction =
                        Modifier.clickable(role = Role.Button) {
                            val key = personKey(person.lookupKey)
                            context.settings.toggleFavorite(key)
                            undo.show(removed) { context.settings.toggleFavorite(key) }
                        }
                ) { Avatar(person.name, FavoriteTileSize, photo = photo) }
            }
        }
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_favorites_pick)),
        leadingIcon = R.drawable.ic_person,
        subtitle = stringResource(R.string.settings_favorites_count, chosen.size, MAX_FAVORITES),
        trailing = stringResource(R.string.settings_choose),
        onClick = { picking = true }
    )
    if (picking) {
        val keys = context.prefs.favoritePeople
        AppPickerSheet(
            title = stringResource(R.string.settings_favorites_pick),
            items = people,
            key = { personKey(it.lookupKey) },
            label = Person::name,
            // Solo las fotos ya leídas: la lista no espera a la agenda para pintarse.
            icon = { photos?.cached(it) },
            avatar = true,
            searchHint = stringResource(R.string.picker_search_people),
            chosen = { personKey(it.lookupKey) in keys },
            onPick = { person ->
                // Ya hay cinco: no cabe otra hasta quitar una. Se dice al dedo, sin cerrar la hoja.
                if (!context.settings.toggleFavorite(personKey(person.lookupKey))) AlisioHaptics.limit(view)
            },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}

/**
 * Dibujar la inicial: un interruptor (es un gesto) con su ejemplo debajo, hecho con lo real: la
 * letra de la app más usada del dock dibujada como se dibuja, y esa app.
 */
@Composable
internal fun DrawInitialOption(context: SettingsContext) {
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_draw_initial)),
        leadingIcon = R.drawable.ic_gesture,
        subtitle = stringResource(R.string.settings_draw_initial_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = context.prefs.drawInitial,
        onClick = { context.settings.toggleDrawInitial() }
    )
    // Las apps del dock primero: son las que más se usan y la muestra se reconoce de un vistazo.
    val sample =
        remember(context.apps, context.dock) {
            (context.dock.dockApps() + context.apps).filterNot { it.hidden }.firstOrNull { app ->
                val letter = initialOf(app.label)
                LETTER_TEMPLATES.any { it.first == letter }
            }
        } ?: return
    val letter = initialOf(sample.label) ?: return
    val template = remember(letter) { LETTER_TEMPLATES.first { it.first == letter }.second }
    val density = LocalDensity.current
    val side = with(density) { DrawSampleSize.toPx() }
    // La plantilla a escala de la muestra, con un margen para que el trazo no toque el borde.
    val points = remember(template, side) {
        template.map {
            Offset(
                side * (0.15f + it.x * 0.7f),
                side * (0.1f + it.y * 0.8f)
            )
        }
    }
    SettingsExample(
        description = stringResource(R.string.settings_draw_initial_example, letter.toString(), sample.label)
    ) {
        Row(Modifier.padding(horizontal = ExampleInset), verticalAlignment = Alignment.CenterVertically) {
            DrawTrail(points, Modifier.size(DrawSampleSize))
            Spacer(Modifier.width(SampleGap))
            AppIcon(sample.icon, SampleIconSize)
            Spacer(Modifier.width(SampleGap))
            Text(
                sample.label,
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.Text,
                maxLines = 1
            )
        }
    }
}

/**
 * Iconos vivos: dos teselas con el calendario y el reloj del dock como quedarían (con el día de hoy
 * y la hora de ahora, en el estilo de iconos elegido) y como son.
 */
@Composable
internal fun LiveIconChoices(context: SettingsContext) {
    val prefs = context.prefs
    val live = rememberLiveApps(context.apps, enabled = true)
    val look = liveLookFor(prefs.iconStyle)
    val calendarApp = remember(context.apps, live) {
        context.apps.firstOrNull {
            it.component.packageName in
                live.calendar
        }
    }
    val clockApp = remember(context.apps, live) { context.apps.firstOrNull { it.component.packageName in live.clock } }
    val now = rememberNow()
    val locale = LocalConfiguration.current.locales[0]
    val weekday =
        remember(now.dayOfWeek, locale) {
            now.dayOfWeek.getDisplayName(DateTextStyle.SHORT, locale).trimEnd('.').replaceFirstChar {
                it.titlecase(locale)
            }
        }
    ChoiceRow(2) { tile ->
        listOf(true, false).forEach { on ->
            PreviewChoice(
                label = stringResource(if (on) R.string.settings_live_icons_on else R.string.settings_live_icons_off),
                selected = prefs.liveIcons == on,
                onClick = { context.settings.setLiveIcons(on) },
                modifier = tile
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(SampleGap)) {
                    // «Como son» sin la app instalada: un icono fijo genérico, nunca el vivo, para que
                    // las dos teselas no salgan iguales.
                    when {
                        on -> CalendarLiveIcon(now.dayOfMonth, weekday, SampleIconSize, look)
                        calendarApp != null -> AppIcon(calendarApp.icon, SampleIconSize)
                        else -> VectorTileIcon(R.drawable.ic_event, size = SampleIconSize)
                    }
                    when {
                        on -> ClockLiveIcon(now.hour, now.minute, SampleIconSize, look)
                        clockApp != null -> AppIcon(clockApp.icon, SampleIconSize)
                        else -> VectorTileIcon(R.drawable.ic_schedule, size = SampleIconSize)
                    }
                    // Lo que suena, con su anillo: la primera app del dock hace de muestra.
                    (context.dock.dockApps().firstOrNull() ?: context.apps.firstOrNull())?.let { app ->
                        Box(Modifier.size(SampleIconSize)) {
                            AppIcon(app.icon, SampleIconSize)
                            if (on) ProgressOutline(SAMPLE_PROGRESS, SampleIconSize, ringWidth = SampleRingWidth)
                        }
                    }
                }
            }
        }
    }
}

/**
 * El tono de la noche: los cuatro de la paleta y uno propio con [CustomAccentEditor]. Lo usan
 * «Cambiar con el sol» y la escena Noche, que apaga este tono para la calma (`calmAccent`). El tono en
 * elección (`nightDraft`) se ve en toda la app a cualquier hora (`rememberActivityAccent`).
 *
 * @param day el acento de día: un tono igual no cambiaría nada y se ve apagado.
 * @param night el tono de noche que se ve ahora, para abrir el editor desde él.
 */
@Composable
internal fun NightToneChooser(context: SettingsContext, day: Color, night: Color) {
    val prefs = context.prefs
    val customNight = prefs.customNightAccent
    // Cerrado al entrar aunque el propio sea el elegido: con el editor del acento de día abierto encima,
    // dos editores seguidos alargarían la página. Tocar el círculo propio lo abre.
    var editingNight by remember { mutableStateOf(false) }
    // Se marca el tono que de verdad se usa: sin color propio guardado manda el de serie.
    val chosenNight = nightAccentIndex(prefs.nightAccent, customNight, AlisioTokens.Accents.size)
    // El propio se pinta ya legible, como lo aplica nightAccent: un marino oscuro se ve aclarado.
    val customShown = customNight?.let { nightAccentColor(CUSTOM_ACCENT, it).toArgb() }
    // Un tono de la paleta recién tocado se ve en toda la app mientras la página está abierta, como el
    // propio en el editor; al salir manda otra vez el acento de la hora.
    DisposableEffect(Unit) { onDispose { context.settings.nightDraft.value = null } }
    // El tono de la paleta puesto en elección: al cerrarse el editor propio no se borra.
    var paletteDraft by remember { mutableStateOf<Int?>(null) }
    Row(Modifier.padding(horizontal = AlisioTokens.Outset - (AlisioTokens.MinTouch - AccentSwatchSize) / 2)) {
        AlisioTokens.Accents.forEachIndexed { index, color ->
            // El mismo tono que el de día no tendría nada que cambiar: se ve apagado y lo dice.
            val distinct = accentsDiffer(color.toArgb(), day.toArgb())
            val name = stringResource(accentName(index))
            AccentSwatch(
                name = if (distinct) name else stringResource(R.string.settings_day_accent_same, name),
                chosen = index == chosenNight,
                onClick = {
                    editingNight = false
                    context.settings.setNightAccent(index)
                    // Después de guardar: setNightAccent borra el tono en elección.
                    paletteDraft = color.toArgb()
                    context.settings.nightDraft.value = paletteDraft
                },
                enabled = distinct
            ) { Box(Modifier.size(AccentSwatchSize).background(color, CircleShape)) }
        }
        // El propio siempre responde, aunque hoy se parezca al de día: tocarlo abre el editor para cambiarlo.
        // Solo el nombre avisa del parecido.
        val customName = stringResource(R.string.accent_custom)
        AccentSwatch(
            name =
                if (customShown == null || accentsDiffer(customShown, day.toArgb())) {
                    customName
                } else {
                    stringResource(R.string.settings_day_accent_same, customName)
                },
            chosen = chosenNight == CUSTOM_ACCENT,
            onClick = {
                editingNight = true
                paletteDraft = null
                context.settings.nightDraft.value = null
                if (customNight != null) context.settings.setCustomNightAccent(customNight)
            }
        ) { CustomSwatch(customShown) }
    }
    NightPair(day, night)
    if (editingNight) {
        CustomAccentEditor(
            start = customNight ?: night.toArgb(),
            onPreview = { context.settings.nightDraft.value = it },
            onCommit = context.settings::setCustomNightAccent,
            onClose = { if (paletteDraft == null) context.settings.nightDraft.value = null },
            recents = prefs.recentAccents,
            onRemember = context.settings::rememberAccent,
            autoLegible = true
        )
    }
}

/**
 * El acento de día y el de noche uno al lado del otro, como botón principal en cada uno: así se ve
 * de un vistazo cuánto cambia la app al caer la noche. Es muestra: no se toca y TalkBack lo salta,
 * porque los nombres de los círculos ya dicen el tono.
 */
@Composable
private fun NightPair(day: Color, night: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AlisioTokens.Edge - AlisioTokens.Outset, vertical = 8.dp)
            .clearAndSetSemantics {}
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(SampleGap)) {
            listOf(
                day to R.string.settings_night_pair_day,
                night to R.string.settings_night_pair_night
            ).forEach { (accent, label) ->
                CompositionLocalProvider(LocalAccent provides accent) {
                    PrimaryButton(text = stringResource(label), onClick = {}, modifier = Modifier.weight(1f))
                }
            }
        }
        // Encima de los botones, para que no respondan.
        Spacer(Modifier.matchParentSize().exampleShield())
    }
}

/**
 * El acento de noche: el interruptor «Cambiar con el sol» y el tono de la noche (los cuatro de la
 * paleta o uno propio, con el mismo editor que el acento: [CustomAccentEditor]). El tono se ve siempre,
 * porque también lo usa la escena Noche y este es su único sitio (docs/AJUSTES.md §6). Debajo, la
 * franja de las 24 horas con el acento de cada tramo, la hora de ahora marcada y la escala de horas,
 * atenuada con el interruptor apagado. Encendido, además, qué tono manda ahora y hasta cuándo, y la
 * salida y la puesta del sol de este sitio.
 */
@Composable
internal fun DayAccentOptions(context: SettingsContext, home: HomeViewModel) {
    val prefs = context.prefs
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_day_accent)),
        leadingIcon = R.drawable.ic_twilight,
        subtitle = stringResource(R.string.settings_day_accent_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.dayAccent,
        onClick = { context.settings.toggleDayAccent() },
        modifier = Modifier.settingAnchor("look.day_accent")
    )
    // El acento de día es el elegido arriba, sin el paso del día encima.
    val day = accentColorOf(prefs)
    val customNight = prefs.customNightAccent
    // Mientras se mueve un deslizador del tono propio, la franja pinta el del dedo, aún sin guardar.
    val nightDraft by context.settings.nightDraft.collectAsStateWithLifecycle()
    val night = nightDraft?.let { nightAccentColor(CUSTOM_ACCENT, it) }
        ?: nightAccentColor(prefs.nightAccent, customNight)
    // Escenas › Tono de la noche lleva aquí (ScenesPage, NightToneLink).
    SettingAnchor("look.night_tone") {
        SubLabel(stringResource(R.string.settings_day_accent_night))
        NightToneChooser(context, day, night)
        Note(stringResource(R.string.settings_night_tone_note))
    }
    val glance by home.glance.collectAsStateWithLifecycle()
    val now = rememberNow()
    val zone = ZoneId.systemDefault()
    val latitude = prefs.weatherPlace?.latitude ?: glance.location?.latitude
    val longitude = prefs.weatherPlace?.longitude ?: glance.location?.longitude
    val sun =
        remember(now.toLocalDate(), latitude, longitude) { sunMinutes(now.toLocalDate(), zone, latitude, longitude) }
    val strip =
        remember(day, night, sun) {
            dayStrip(day.toArgb(), night.toArgb(), sun, AlisioTokens.OnAccent.toArgb(), step = STRIP_STEP_MINUTES)
        }
    val minute = now.hour * 60 + now.minute
    Canvas(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = AlisioTokens.Edge - AlisioTokens.Outset, vertical = 8.dp)
            .height(StripHeight)
            .clip(AlisioTokens.RowShape)
            // Apagado se ve igual, atenuada: es lo que cambiaría al encenderlo.
            .alpha(if (prefs.dayAccent) 1f else AlisioTokens.DISABLED_ALPHA)
            .clearAndSetSemantics {}
    ) {
        val step = size.width / strip.size
        strip.forEachIndexed { index, color ->
            drawRect(Color(color), topLeft = Offset(index * step, 0f), size = Size(step + 1f, size.height))
        }
        val x = size.width * minute / DAY_MINUTES
        drawRect(
            AlisioTokens.OnAccent,
            topLeft = Offset(x - StripMarkWidth.toPx() / 2, 0f),
            size = Size(StripMarkWidth.toPx(), size.height)
        )
    }
    StripHourMarks(prefs)
    if (!prefs.dayAccent) return
    val today = now.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    // La marca del acento elegido arriba no es lo que se ve de noche: la nota dice qué tono manda ahora.
    val phase = remember(minute, sun) { accentPhase(minute, sun) }
    val until = formatShortTime(today + phase.until * 60_000L, prefs.clockFormat)
    Note(
        stringResource(
            when (phase.phase) {
                AccentPhase.DAY -> R.string.settings_day_accent_now_day
                AccentPhase.NIGHT -> R.string.settings_day_accent_now_night
                AccentPhase.DUSK -> R.string.settings_day_accent_now_dusk
            },
            until
        )
    )
    val sunrise = formatShortTime(today + sun.sunrise * 60_000L, prefs.clockFormat)
    val sunset = formatShortTime(today + sun.sunset * 60_000L, prefs.clockFormat)
    Note(stringResource(R.string.settings_day_accent_sun, sunrise, sunset))
}

/**
 * Las horas 0, 6, 12, 18 y 24 bajo la franja del color del día, cada una centrada bajo su sitio; la
 * primera y la última, pegadas a los bordes para no salirse. Es solo escala: TalkBack lee la nota.
 */
@Composable
private fun StripHourMarks(prefs: Prefs) {
    val labels = STRIP_MARK_HOURS.map { formatHourMark(it, prefs.clockFormat) }
    Layout(
        content = {
            labels.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AlisioTokens.TextSecondary, maxLines = 1)
            }
        },
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AlisioTokens.Edge - AlisioTokens.Outset)
                .clearAndSetSemantics {}
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
        val width = constraints.maxWidth
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                val center = width * STRIP_MARK_HOURS[index] / HOURS_PER_DAY
                val x = (center - placeable.width / 2).coerceIn(0, (width - placeable.width).coerceAtLeast(0))
                placeable.placeRelative(x, 0)
            }
        }
    }
}

/** El acento elegido (del fondo, de la paleta o el propio), sin el color del día: es el tono de día. */
@Composable
internal fun accentColorOf(prefs: Prefs): Color = rememberAccentColor(prefs.accent, prefs.customAccent)

/**
 * Fondos que rotan: la carpeta (elegirla enciende el cambio diario), el interruptor y la vista
 * previa con el fondo de hoy y los dos siguientes, tal como van a salir. «Pasar al siguiente» lo
 * cambia ya.
 */
@Composable
internal fun WallpaperRotationOptions(context: SettingsContext, wallpaper: WallpaperActions) {
    val prefs = context.prefs
    val folder = prefs.wallpaperFolder?.takeIf { wallpaper.rotation.hasAccess(it) }
    val name by produceState<String?>(null, folder) { value = folder?.let { wallpaper.rotation.folderName(it) } }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_wallpaper_folder)),
        leadingIcon = R.drawable.ic_folder,
        subtitle = if (folder == null) stringResource(R.string.settings_wallpaper_folder_none) else name,
        trailing = stringResource(if (folder == null) R.string.settings_choose else R.string.settings_change),
        onClick = wallpaper.pickFolder
    )
    if (folder == null) return
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_wallpaper_rotate)),
        // El reloj, y no el mismo dibujo de «Fondo de pantalla» que va justo encima: esta fila es cuándo cambia.
        leadingIcon = R.drawable.ic_schedule,
        checked = prefs.wallpaperRotation,
        onClick = { context.settings.toggleWallpaperRotation() }
    )
    if (!prefs.wallpaperRotation) return
    // La miniatura cambia al pasar al siguiente: se vuelve a leer cuando cambia el fondo puesto.
    var shownAt by remember { mutableIntStateOf(0) }
    val images by produceState(emptyList<FolderImage>(), folder) { value = wallpaper.rotation.images(folder) }
    val current by produceState<Int?>(null, folder, shownAt) { value = wallpaper.rotation.currentIndex() }
    val density = LocalDensity.current
    val thumbPx = with(density) { WallpaperThumbHeight.roundToPx() }
    if (images.isEmpty()) {
        Note(stringResource(R.string.settings_wallpaper_empty))
        return
    }
    val start = current ?: 0
    val upcoming = (0 until minOf(WALLPAPER_PREVIEW, images.size)).map { images[(start + it) % images.size] }
    Row(
        Modifier.padding(horizontal = AlisioTokens.Edge - AlisioTokens.Outset, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(SampleGap)
    ) {
        upcoming.forEachIndexed { index, image ->
            val thumb by produceState<Bitmap?>(null, image.uri) {
                value =
                    wallpaper.rotation.thumbnail(image.uri, thumbPx)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(WallpaperThumbWidth, WallpaperThumbHeight)
                        .clip(AlisioTokens.CardShape)
                        .background(AlisioTokens.Fill)
                        .semantics { contentDescription = image.name }
                ) {
                    thumb?.let {
                        Image(
                            bitmap = remember(it) { it.asImageBitmap() },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(WallpaperThumbWidth, WallpaperThumbHeight)
                        )
                    }
                }
                Spacer(Modifier.height(AlisioTokens.IconLabelGap))
                Text(
                    text =
                        stringResource(
                            when (index) {
                                0 -> R.string.settings_wallpaper_today
                                1 -> R.string.settings_wallpaper_tomorrow
                                else -> R.string.settings_wallpaper_after
                            }
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (index == 0) AlisioTokens.Text else AlisioTokens.TextSecondary
                )
            }
        }
    }
    TextAction(
        text = stringResource(R.string.settings_wallpaper_next),
        onClick = {
            wallpaper.next()
            shownAt++
        },
        modifier = Modifier.padding(start = AlisioTokens.Edge - AlisioTokens.Outset)
    )
}

/**
 * Órdenes del teléfono en la barra: un interruptor y, debajo, lo que hace Enter al escribir «encender
 * linterna»: la fila de la orden, con su dibujo, o buscarlo en la web con la opción apagada.
 */
@Composable
internal fun PhoneCommandsOption(context: SettingsContext) {
    val on = context.prefs.phoneCommands
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_phone_commands)),
        leadingIcon = R.drawable.ic_flashlight,
        subtitle = stringResource(R.string.settings_phone_commands_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = on,
        onClick = { context.settings.togglePhoneCommands() }
    )
    val sample = PhoneCommand.Torch(Switch.ON)
    val resources = LocalResources.current
    val title = resources.phoneTitle(sample)
    val query = stringResource(R.string.settings_phone_commands_query)
    SettingsExample(description = if (on) title else stringResource(R.string.search_ask_web, query)) {
        EnterOutcomeExample(on = on, query = query) {
            ItemRow(
                title = AnnotatedString(title),
                leadingIcon = phoneIcon(sample),
                subtitle = resources.phoneHint(sample),
                enterTarget = true,
                onClick = {}
            )
        }
    }
}

/**
 * Eventos y alarmas con nombre en la barra: un interruptor y, debajo, lo que hace Enter al escribir
 * «mañana 9 dentista»: la fila real del evento, o buscarlo en la web con la opción apagada. La
 * muestra usa el día de hoy para que «mañana» sea verdad.
 */
@Composable
internal fun AgendaOption(context: SettingsContext) {
    val on = context.prefs.naturalAgenda
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_natural_agenda)),
        leadingIcon = R.drawable.ic_event,
        subtitle = stringResource(R.string.settings_natural_agenda_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = on,
        onClick = { context.settings.toggleNaturalAgenda() }
    )
    val title = stringResource(R.string.settings_natural_agenda_sample)
    val today = LocalDate.now()
    val now = remember(today) { ZonedDateTime.now() }
    val sample =
        remember(title, now) {
            Quick.Agenda(AgendaCommand.Event(now.toLocalDate().plusDays(1), LocalTime.of(9, 0), title, false), now)
        }
    val android = LocalContext.current
    val query = stringResource(R.string.settings_natural_agenda_query)
    val description =
        if (on) {
            "${android.agendaTitle(sample.command)}, ${android.agendaSubtitle(sample.command, sample.now)}"
        } else {
            stringResource(R.string.search_ask_web, query)
        }
    SettingsExample(description = description) {
        EnterOutcomeExample(on = on, query = query) { AgendaRow(sample, enter = true, onClick = {}) }
    }
}

/**
 * Respuestas al momento en la barra: un interruptor con, debajo, lo que hace Enter con «10 km en
 * millas»: la fila real de la respuesta, o buscarlo en la web con la opción apagada. Encendidas, el
 * interruptor de divisas, que es el único de la barra que usa la red y dice a quién pregunta, con su
 * ejemplo ([CurrencyExample]).
 */
@Composable
internal fun InlineAnswersOption(context: SettingsContext) {
    val prefs = context.prefs
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_inline_answers)),
        leadingIcon = R.drawable.ic_swap_horiz,
        subtitle = stringResource(R.string.settings_inline_answers_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.inlineAnswers,
        onClick = { context.settings.toggleInlineAnswers() }
    )
    val query = stringResource(R.string.settings_inline_answers_sample)
    val sample = remember(query) { convertUnits(query)?.let { Quick.Answer(InlineAnswer.Units(it), query) } }
    if (sample != null) {
        val description = if (prefs.inlineAnswers) query else stringResource(R.string.search_ask_web, query)
        SettingsExample(description = description) {
            EnterOutcomeExample(on = prefs.inlineAnswers, query = query) {
                AnswerRow(sample, onClick = {}, enter = true)
            }
        }
    }
    if (!prefs.inlineAnswers) return
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_currency_rates)),
        leadingIcon = R.drawable.ic_swap_horiz,
        subtitle = stringResource(R.string.settings_currency_rates_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.currencyRates,
        onClick = { context.settings.toggleCurrencyRates() }
    )
    CurrencyExample(prefs.currencyRates)
    // El aviso de privacidad (a quién pregunta y qué envía) va aparte, con la opción encendida.
    if (prefs.currencyRates) Note(stringResource(R.string.settings_currency_rates_note))
}

/**
 * Lo que hace Enter con «100 USD en EUR». Encendido, la fila de la respuesta con la cifra en gris
 * («…»): el tipo real llega de la red y uno inventado engañaría. Apagado, buscarlo en la web.
 */
@Composable
private fun CurrencyExample(on: Boolean) {
    val query = stringResource(R.string.settings_currency_sample_query)
    val pair = stringResource(R.string.settings_currency_sample_pair)
    val source = stringResource(R.string.settings_currency_sample_source)
    SettingsExample(description = if (on) "$pair, $source" else stringResource(R.string.search_ask_web, query)) {
        EnterOutcomeExample(on = on, query = query) {
            ItemRow(
                title =
                    buildAnnotatedString {
                        append(pair)
                        append(" ")
                        withStyle(SpanStyle(color = AlisioTokens.TextTertiary)) { append("…") }
                    },
                leadingIcon = R.drawable.ic_swap_horiz,
                subtitle = source,
                enterTarget = true,
                numeral = true,
                onClick = {}
            )
        }
    }
}

// Destinos que enseña el ejemplo de la música: con más, el título se queda sin sitio y se corta.
private const val MUSIC_SAMPLE_DESTINATIONS = 2

/**
 * «pon Muse» desde la barra. El ejemplo es lo que hace Enter: la fila tal como saldría, con la app de
 * música por defecto delante y el botón de otra, o buscarlo en la web con la opción apagada. Sin
 * ninguna app de música instalada no hay fila que enseñar.
 */
@Composable
internal fun MusicSearchOption(context: SettingsContext) {
    val prefs = context.prefs
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_music_search)),
        leadingIcon = R.drawable.ic_music_note,
        subtitle = stringResource(R.string.settings_music_search_hint),
        subtitleLines = Int.MAX_VALUE,
        checked = prefs.musicSearch,
        onClick = { context.settings.toggleMusicSearch() }
    )
    val query = stringResource(R.string.settings_music_search_sample)
    val sample =
        remember(context.apps, prefs.musicApp, prefs.lastMusicApp, query) {
            // Del perfil principal, como la barra (`SearchViewModel`): con un perfil de trabajo saldría
            // su icono con distintivo.
            val apps = context.apps.filter { it.user == Process.myUserHandle() }
            val installed = apps.map { it.component.packageName }.toSet()
            musicDestinations(apps, musicAppFor(prefs.musicApp, prefs.lastMusicApp, installed))
                .take(MUSIC_SAMPLE_DESTINATIONS)
                .takeIf { it.isNotEmpty() }
                ?.let { Quick.MusicSearch(query, it, wins = true) }
        }
    if (sample != null) {
        val first = sample.destinations.first().app.label
        val typed = stringResource(R.string.settings_music_search_query, query)
        val description =
            if (prefs.musicSearch) {
                stringResource(R.string.search_music_play, query, first)
            } else {
                stringResource(R.string.search_ask_web, typed)
            }
        SettingsExample(description = description) {
            EnterOutcomeExample(on = prefs.musicSearch, query = typed) {
                MusicSearchRow(sample, enter = true, onPlay = {}, onSearchIn = {})
            }
        }
    }
}
