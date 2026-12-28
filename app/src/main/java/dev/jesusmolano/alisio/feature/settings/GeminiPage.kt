package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.search.AppCategory
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.feature.home.DayBriefCard
import dev.jesusmolano.alisio.feature.home.NotesLine
import dev.jesusmolano.alisio.feature.home.sampleDayBrief
import dev.jesusmolano.alisio.feature.home.sampleDayLine
import dev.jesusmolano.alisio.feature.zones.IslandDecision
import dev.jesusmolano.alisio.feature.zones.NewIslandCard
import dev.jesusmolano.alisio.feature.zones.NewIslandMember
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.WordChoices
import dev.jesusmolano.alisio.ui.components.rememberNow

/**
 * El panel de Gemini Nano (docs/PLAN.md §8): todo lo que usa Gemini, en secciones según la parte de
 * Alisio con la que tiene relación (la barra, Tu día, las notas y Zonas). Arriba, el interruptor
 * general y el estado del modelo con «Bajar». Cada función es un bloque: su interruptor con una
 * frase de para qué, su ejemplo siempre a la vista y, si hace falta, una nota con lo que no cabe en
 * la frase. Lo que falta en otra página (Tu día, Notas…) lo dice una fila «Necesita…» que abre esa
 * página con la opción resaltada. Los enlaces de las otras páginas llegan a su sección por el id de
 * grupo de [GeminiSection].
 */
@Composable
internal fun GeminiPage(context: SettingsContext, gemini: GeminiNano) {
    val openFocus = LocalOpenSettingFocus.current
    val prefs = context.prefs
    val settings = context.settings

    GeminiGroup(GeminiSection.TOP, null, first = true) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gemini)),
            leadingIcon = R.drawable.ic_auto_awesome,
            subtitle = stringResource(R.string.settings_gemini_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.geminiAnswers,
            onClick = { settings.toggleGeminiAnswers() },
            modifier = Modifier.settingAnchor("gemini.nano")
        )
        SettingAnchor("gemini.model") { GeminiModelRow(gemini) }
        Note(stringResource(R.string.settings_gemini_note))
    }

    GeminiGroup(GeminiSection.BAR, R.string.settings_gemini_section_bar) {
        DependentSwitch(
            title = R.string.settings_gemini_commands,
            icon = R.drawable.ic_bolt,
            on = prefs.geminiCommands,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleGeminiCommands() },
            subtitle = stringResource(R.string.settings_gemini_commands_hint),
            modifier = Modifier.settingAnchor("gemini.commands")
        )
        GeminiCommandsPreview()
    }

    GeminiGroup(GeminiSection.NOW, R.string.settings_gemini_section_now) {
        NowGeminiBlocks(context, openFocus)
    }

    GeminiGroup(GeminiSection.NOTES, R.string.settings_gemini_section_notes) {
        SettingReveal(visible = !(prefs.homeNotes && prefs.noteActions)) {
            RequirementRow(
                R.string.settings_gemini_needs_note_actions,
                { openFocus("home.note_actions") },
                action = R.string.settings_open
            )
        }
        DependentSwitch(
            title = R.string.settings_note_actions_gemini,
            icon = R.drawable.ic_note,
            on = prefs.noteActionsGemini,
            met = prefs.homeNotes && prefs.noteActions && prefs.geminiAnswers,
            onToggle = { settings.toggleNoteActionsGemini() },
            subtitle = stringResource(R.string.settings_note_actions_gemini_hint),
            modifier = Modifier.settingAnchor("gemini.note_actions")
        )
        NoteGeminiExample()
    }

    GeminiGroup(GeminiSection.ZONES, R.string.settings_gemini_section_zones) {
        DependentSwitch(
            title = R.string.settings_zones_gemini,
            icon = R.drawable.ic_zones,
            on = prefs.zonesGemini,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleZonesGemini() },
            subtitle = stringResource(R.string.settings_zones_gemini_hint),
            modifier = Modifier.settingAnchor("gemini.zones_sort")
        )
        ZonesSortPreview(context.apps, prefs.zoneNames[ZoneId.Rest])
        SettingAnchor("gemini.zones_manual") { ZonesScopeChoices(context) }
        SettingAnchor("gemini.zones_new") { ZonesNewChoices(context) }
        // Ordenar y deshacer siguen en Zonas, donde se ve el resultado: aquí solo se elige cómo.
        Note(stringResource(R.string.settings_zones_gemini_note))
    }
}

/** Qué apps ordena Gemini en Zonas: solo las de Resto o también las colocadas a mano. */
@Composable
private fun ZonesScopeChoices(context: SettingsContext) {
    SubLabel(stringResource(R.string.settings_zones_gemini_scope))
    WordChoices(listOf(false, true), context.prefs.zonesGeminiManual, context.settings::setZonesGeminiManual) {
        stringResource(
            if (it) R.string.settings_zones_gemini_scope_manual else R.string.settings_zones_gemini_scope_rest
        )
    }
}

/** Si Gemini solo mueve apps entre islas o también crea islas nuevas. */
@Composable
private fun ZonesNewChoices(context: SettingsContext) {
    SubLabel(stringResource(R.string.settings_zones_gemini_new))
    WordChoices(listOf(false, true), context.prefs.zonesGeminiNew, context.settings::setZonesGeminiNew) {
        stringResource(if (it) R.string.settings_zones_gemini_new_on else R.string.settings_zones_gemini_new_off)
    }
}

/**
 * Una sección del panel: su cabecera con el aire de los ajustes y lo que lleva. Su id de grupo
 * ([GeminiSection.group]) es a donde llevan los enlaces «Gemini en…» de las otras páginas.
 */
@Composable
private fun GeminiGroup(section: GeminiSection, title: Int?, first: Boolean = false, content: @Composable () -> Unit) {
    SettingsGroup(title?.let { stringResource(it) }, first = first, id = section.group, content = content)
}

/** Tu día en una frase con Gemini: cuelga de Tu día en la página Ahora. */
@Composable
private fun NowGeminiBlocks(context: SettingsContext, openFocus: (String) -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    SettingReveal(visible = !prefs.dayBrief) {
        RequirementRow(R.string.settings_gemini_needs_day_brief, { openFocus("now.your_day") }, R.string.settings_open)
    }
    DependentSwitch(
        title = R.string.settings_day_brief_gemini,
        icon = R.drawable.ic_event,
        on = prefs.dayBriefGemini,
        met = prefs.dayBrief && prefs.geminiAnswers,
        onToggle = { settings.toggleDayBriefGemini() },
        subtitle = stringResource(R.string.settings_day_brief_gemini_hint),
        modifier = Modifier.settingAnchor("gemini.day_brief")
    )
    DayBriefExample(context)
    Note(stringResource(R.string.settings_day_brief_gemini_note))
    SettingReveal(visible = !prefs.todayMusic) {
        RequirementRow(R.string.settings_gemini_needs_today_music, { openFocus("today.music") }, R.string.settings_open)
    }
    DependentSwitch(
        title = R.string.settings_today_music_gemini,
        icon = R.drawable.ic_music_note,
        on = prefs.todayMusicGemini,
        met = prefs.todayMusic && prefs.geminiAnswers,
        onToggle = { settings.toggleTodayMusicGemini() },
        subtitle = stringResource(R.string.settings_today_music_gemini_hint),
        modifier = Modifier.settingAnchor("gemini.today_playlists")
    )
}

// Las placas de los ejemplos del Inicio llevan dentro el mismo margen que las filas de la barra.
private val HomeExampleModifier = Modifier.padding(horizontal = ExampleInset)

/** La placa de Tu día con la frase de muestra, la misma que enseña la miniatura con la opción. */
@Composable
private fun DayBriefExample(context: SettingsContext) {
    val prefs = context.prefs
    val now = rememberNow().toInstant().toEpochMilli()
    val sample = sampleDayBrief(prefs, now)
    val line = sampleDayLine(sample, prefs.clockFormat).orEmpty()
    SettingsExample(line) {
        DayBriefCard(
            parts = sample,
            clockFormat = prefs.clockFormat,
            onOpen = {},
            onDismiss = {},
            line = line.ifEmpty { null },
            modifier = HomeExampleModifier
        )
    }
}

/** Una nota de muestra que el lector no entiende, con su estrella, como en las notas del Inicio. */
@Composable
private fun NoteGeminiExample() {
    val text = stringResource(R.string.settings_preview_note_gemini)
    val written = remember { System.currentTimeMillis() }
    SettingsExample(text) {
        NotesLine(
            notes = listOf(HomeNote(id = -1, text = text, createdAt = written)),
            onStrike = {},
            onOpenLink = {},
            modifier = HomeExampleModifier,
            interactive = false,
            agenda = true,
            gemini = true
        )
    }
}

// Las apps de la isla nueva de muestra: el mínimo con el que Gemini propone una.
private const val ZONES_PREVIEW_GROUP = 3

/** El nombre de isla de muestra de cada categoría de Play que dice algo; las demás no se usan. */
private val PreviewIslands =
    mapOf(
        AppCategory.MAPS to R.string.zones_kind_travel,
        AppCategory.IMAGE to R.string.zones_kind_photos,
        AppCategory.AUDIO to R.string.zones_kind_music,
        AppCategory.VIDEO to R.string.zones_kind_video,
        AppCategory.SOCIAL to R.string.zones_kind_social,
        AppCategory.NEWS to R.string.zones_kind_news,
        AppCategory.GAME to R.string.zones_kind_games,
        AppCategory.PRODUCTIVITY to R.string.zones_kind_work
    )

/** Lo que enseña la revisión de muestra: la categoría con más apps hace la isla nueva y la segunda, el movimiento. */
private class PreviewSort(
    val groupCategory: AppCategory,
    val group: List<AppEntry>,
    val movedCategory: AppCategory?,
    val moved: AppEntry?
)

/**
 * Una revisión de muestra, como la de Zonas: una isla nueva en su tarjeta, sin decidir, con tres apps
 * del teléfono de la misma categoría ([PreviewIslands]), y debajo una app de otra categoría que va a una
 * isla que ya existe. Nunca enseña una oculta, en pausa o que no se sugiere. No pregunta a Nano.
 *
 * @param restName el nombre que el dueño ha dado a Resto (`Prefs.zoneNames`), si lo ha renombrado.
 */
@Composable
private fun ZonesSortPreview(apps: List<AppEntry>, restName: String?) {
    val rest = zoneName(ZoneId.Rest, restName)
    // Las apps salen agrupadas por su categoría de Play y la isla lleva el nombre de esa categoría:
    // con apps cualquiera («Viajes» con un gestor de contraseñas) el ejemplo parece un fallo de Gemini.
    val picked =
        remember(apps) {
            val byCategory =
                apps.filter { !it.hidden && !it.suspended && !it.hideFromSuggestions && it.category in PreviewIslands }
                    .groupBy { it.category }
                    .entries.sortedByDescending { it.value.size }
            val first = byCategory.getOrNull(0)
            val second = byCategory.getOrNull(1)
            PreviewSort(
                groupCategory = first?.key ?: AppCategory.MAPS,
                group = first?.value.orEmpty().take(ZONES_PREVIEW_GROUP),
                movedCategory = second?.key,
                moved = second?.value?.firstOrNull()
            )
        }
    val travel = stringResource(PreviewIslands.getValue(picked.groupCategory))
    val money =
        stringResource(
            picked.movedCategory?.let(PreviewIslands::getValue) ?: R.string.zones_kind_money
        )
    val group = picked.group
    val moved = picked.moved
    val movedLabel = moved?.label ?: "Revolut"
    val description =
        stringResource(
            R.string.two_sentences,
            pluralStringResource(R.plurals.zones_gemini_island_description, group.size, travel, group.size),
            stringResource(R.string.zones_gemini_move, movedLabel, money)
        )
    SettingsExample(description) {
        NewIslandCard(
            name = travel,
            members =
                group.map {
                    NewIslandMember(it.key.toString(), it.label, it.icon, from = rest, checked = true)
                },
            decision = IslandDecision.PENDING,
            joins = null,
            onRename = {},
            onToggle = {},
            onDecide = {},
            sample = true
        )
        SubLabel(stringResource(R.string.zones_gemini_move_section))
        ItemRow(
            title = AnnotatedString(movedLabel),
            icon = moved?.icon,
            leadingIcon = if (moved == null) R.drawable.ic_apps else null,
            subtitle = stringResource(R.string.zones_gemini_move, rest, money),
            // Marcada, como llega a la hoja de revisión de Zonas.
            selected = true,
            multiple = true,
            onClick = {}
        )
    }
}
