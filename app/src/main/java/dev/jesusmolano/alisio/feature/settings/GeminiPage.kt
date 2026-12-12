package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.pause.pausedFirst
import dev.jesusmolano.alisio.core.search.AppCategory
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.settings.HomeAnchor
import dev.jesusmolano.alisio.core.settings.SettingsDestination
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.db.HomeNote
import dev.jesusmolano.alisio.feature.home.ClipCard
import dev.jesusmolano.alisio.feature.home.DayBriefCard
import dev.jesusmolano.alisio.feature.home.DigestLine
import dev.jesusmolano.alisio.feature.home.GeminiWhy
import dev.jesusmolano.alisio.feature.home.MessageCard
import dev.jesusmolano.alisio.feature.home.NotesLine
import dev.jesusmolano.alisio.feature.home.NowPlate
import dev.jesusmolano.alisio.feature.home.sampleClipText
import dev.jesusmolano.alisio.feature.home.sampleDayBrief
import dev.jesusmolano.alisio.feature.home.sampleDayLine
import dev.jesusmolano.alisio.feature.search.textClipTools
import dev.jesusmolano.alisio.feature.zones.IslandDecision
import dev.jesusmolano.alisio.feature.zones.NewIslandCard
import dev.jesusmolano.alisio.feature.zones.NewIslandMember
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

// Un rectángulo más alto que cualquier pantalla: al pedir que se vea, la página deja arriba el
// principio de la sección en vez de desplazarse lo justo para que asome su final.
private const val SECTION_REVEAL_HEIGHT = 100_000f

/**
 * El panel de Gemini Nano (docs/PLAN.md §8): todo lo que usa Gemini, en secciones según la parte de
 * Alisio con la que tiene relación (la barra, lo copiado, Ahora y Tu día, los mensajes, las notas,
 * Zonas y la privacidad). Arriba, el interruptor general y el estado del modelo con «Bajar». Cada
 * función es un bloque: su interruptor con una frase de para qué, su ejemplo siempre a la vista y,
 * si hace falta, una nota con lo que no cabe en la frase. Lo que falta en otra página (Ahora, Tu
 * día…) lo dice una fila «Necesita…» que abre esa página.
 *
 * @param section la sección que se deja arriba al entrar por un enlace; `null` o [GeminiSection.TOP]
 *   empieza arriba del todo.
 * @param onNavigate abre otra página de los ajustes (la de un requisito).
 * @param onOpenHome abre Inicio con el grupo del requisito a la vista; `null`, arriba (Ahora).
 */
@Composable
internal fun GeminiPage(
    context: SettingsContext,
    gemini: GeminiNano,
    section: GeminiSection?,
    onNavigate: (SettingsDestination) -> Unit,
    onOpenHome: (HomeAnchor?) -> Unit
) {
    val prefs = context.prefs
    val settings = context.settings
    val requesters = remember { GeminiSection.entries.associateWith { BringIntoViewRequester() } }
    // Una sola vez al entrar: después manda el dedo.
    LaunchedEffect(Unit) {
        val target = section?.takeIf { it != GeminiSection.TOP } ?: return@LaunchedEffect
        // Tras el primer fotograma, cuando la página ya está medida.
        withFrameNanos {}
        requesters.getValue(target).bringIntoView(Rect(Offset.Zero, Size(1f, SECTION_REVEAL_HEIGHT)))
    }

    GeminiGroup(GeminiSection.TOP, null, requesters, first = true) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_gemini)),
            leadingIcon = R.drawable.ic_auto_awesome,
            subtitle = stringResource(R.string.settings_gemini_hint),
            subtitleLines = Int.MAX_VALUE,
            checked = prefs.geminiAnswers,
            onClick = { settings.toggleGeminiAnswers() }
        )
        GeminiModelRow(gemini)
        Note(stringResource(R.string.settings_gemini_note))
    }

    GeminiGroup(GeminiSection.BAR, R.string.settings_gemini_section_bar, requesters) {
        // Responder aquí no tiene interruptor propio: es el general, justo encima.
        SubLabel(stringResource(R.string.settings_gemini_answer_here), first = true)
        Note(stringResource(R.string.settings_gemini_answer_here_note))
        GeminiPreview(web = false)
        BlockGap()
        DependentSwitch(
            title = R.string.settings_gemini_web,
            icon = R.drawable.ic_wifi,
            on = prefs.geminiWeb,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleGeminiWeb() },
            subtitle = stringResource(R.string.settings_gemini_web_hint)
        )
        GeminiPreview(web = true)
        // Es el aviso de privacidad de lo único que usa la red.
        Note(stringResource(R.string.settings_gemini_web_note))
        BlockGap()
        DependentSwitch(
            title = R.string.settings_gemini_commands,
            icon = R.drawable.ic_bolt,
            on = prefs.geminiCommands,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleGeminiCommands() },
            subtitle = stringResource(R.string.settings_gemini_commands_hint)
        )
        GeminiCommandsPreview()
        BlockGap()
        DependentSwitch(
            title = R.string.settings_gemini_find_apps,
            icon = R.drawable.ic_apps,
            on = prefs.geminiFindApps,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleGeminiFindApps() },
            subtitle = stringResource(R.string.settings_gemini_find_apps_hint)
        )
        FindAppsPreview(context.apps)
        Note(stringResource(R.string.settings_gemini_find_apps_note))
    }

    GeminiGroup(GeminiSection.CLIP, R.string.settings_gemini_section_clip, requesters) {
        DependentSwitch(
            title = R.string.settings_gemini_clip_tools,
            icon = R.drawable.ic_text_fields,
            on = prefs.geminiClipTools,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleGeminiClipTools() },
            subtitle = stringResource(R.string.settings_gemini_clip_tools_hint)
        )
        ClipToolsPreview()
        TranslateToChoice(prefs.geminiTranslateTo) { settings.setGeminiTranslateTo(it) }
        BlockGap()
        // Lee imágenes del dueño: además del general, pide que la barra mire el portapapeles.
        if (!prefs.clipboardActions) {
            RequirementRow(
                R.string.settings_gemini_needs_clipboard,
                { onNavigate(SettingsDestination.SEARCH) },
                action = R.string.settings_open
            )
        }
        DependentSwitch(
            title = R.string.settings_gemini_clip_images,
            icon = R.drawable.ic_image,
            on = prefs.geminiClipImages,
            met = prefs.geminiAnswers && prefs.clipboardActions,
            onToggle = { settings.toggleGeminiClipImages() },
            subtitle = stringResource(R.string.settings_gemini_clip_images_hint)
        )
        ClipImagesPreview()
        Note(stringResource(R.string.settings_gemini_clip_images_note))
        BlockGap()
        // Ofrece en Ahora las mismas acciones: cuelga de ellas (encima) y de Ahora, en Inicio.
        if (!prefs.nowEnabled) {
            RequirementRow(
                R.string.settings_gemini_needs_now,
                { onOpenHome(null) },
                action = R.string.settings_open
            )
        }
        DependentSwitch(
            title = R.string.settings_now_clip_tools,
            icon = R.drawable.ic_content_copy,
            on = prefs.nowClipTools,
            met = prefs.nowEnabled && prefs.clipTools(),
            onToggle = { settings.toggleNowClipTools() },
            subtitle = stringResource(R.string.settings_now_clip_tools_hint)
        )
        ClipHomeExample(context)
        Note(stringResource(R.string.settings_now_clip_tools_note))
        // Una imagen copiada solo llega a Ahora con «Imágenes copiadas», de encima (`Prefs.clipImages`).
        if (!prefs.clipImages()) Note(stringResource(R.string.settings_now_clip_tools_text_only))
    }

    GeminiGroup(GeminiSection.NOW, R.string.settings_gemini_section_now, requesters) {
        NowGeminiBlocks(context, onOpenHome)
    }

    GeminiGroup(GeminiSection.MESSAGES, R.string.settings_gemini_section_messages, requesters) {
        MessagesGeminiBlocks(context, onOpenHome)
    }

    GeminiGroup(GeminiSection.NOTES, R.string.settings_gemini_section_notes, requesters) {
        if (!(prefs.homeNotes && prefs.noteActions)) {
            RequirementRow(
                R.string.settings_gemini_needs_note_actions,
                { onOpenHome(HomeAnchor.NOTES) },
                action = R.string.settings_open
            )
        }
        DependentSwitch(
            title = R.string.settings_note_actions_gemini,
            icon = R.drawable.ic_note,
            on = prefs.noteActionsGemini,
            met = prefs.homeNotes && prefs.noteActions && prefs.geminiAnswers,
            onToggle = { settings.toggleNoteActionsGemini() },
            subtitle = stringResource(R.string.settings_note_actions_gemini_hint)
        )
        NoteGeminiExample(context)
    }

    GeminiGroup(GeminiSection.ZONES, R.string.settings_gemini_section_zones, requesters) {
        DependentSwitch(
            title = R.string.settings_zones_gemini,
            icon = R.drawable.ic_zones,
            on = prefs.zonesGemini,
            met = prefs.geminiAnswers,
            onToggle = { settings.toggleZonesGemini() },
            subtitle = stringResource(R.string.settings_zones_gemini_hint)
        )
        ZonesSortPreview(context.apps)
        SubLabel(stringResource(R.string.settings_zones_gemini_scope))
        ChoiceRow(2) { tile ->
            PreviewChoice(
                stringResource(R.string.settings_zones_gemini_scope_rest),
                !prefs.zonesGeminiManual,
                { settings.setZonesGeminiManual(false) },
                tile
            ) { ScopeSample(manual = false) }
            PreviewChoice(
                stringResource(R.string.settings_zones_gemini_scope_manual),
                prefs.zonesGeminiManual,
                { settings.setZonesGeminiManual(true) },
                tile
            ) { ScopeSample(manual = true) }
        }
        SubLabel(stringResource(R.string.settings_zones_gemini_new))
        ChoiceRow(2) { tile ->
            PreviewChoice(
                stringResource(R.string.settings_zones_gemini_new_off),
                !prefs.zonesGeminiNew,
                { settings.setZonesGeminiNew(false) },
                tile
            ) { NewIslandsSample(create = false) }
            PreviewChoice(
                stringResource(R.string.settings_zones_gemini_new_on),
                prefs.zonesGeminiNew,
                { settings.setZonesGeminiNew(true) },
                tile
            ) { NewIslandsSample(create = true) }
        }
        // Ordenar y deshacer siguen en Zonas, donde se ve el resultado: aquí solo se elige cómo.
        Note(stringResource(R.string.settings_zones_gemini_note))
    }

    GeminiGroup(GeminiSection.PRIVACY, R.string.settings_gemini_section_privacy, requesters) {
        ExcludedApps(context)
    }
}

/**
 * Una sección del panel: su cabecera con el aire de los ajustes y lo que lleva, con un
 * [BringIntoViewRequester] para que un enlace la deje arriba.
 */
@Composable
private fun GeminiGroup(
    section: GeminiSection,
    title: Int?,
    requesters: Map<GeminiSection, BringIntoViewRequester>,
    first: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(Modifier.bringIntoViewRequester(requesters.getValue(section))) {
        SettingsGroup(title?.let { stringResource(it) }, first = first, content = content)
    }
}

/** El aire entre dos funciones de una misma sección: ningún bloque toca al siguiente. */
@Composable
private fun BlockGap() {
    Spacer(Modifier.height(AlisioTokens.GroupGap))
}

/**
 * Ahora y Tu día con Gemini: el porqué al mantener una placa, Tu día en una frase y el resumen de
 * avisos. Cada una cuelga de su opción del Inicio; sin ella, la fila «Necesita…» abre Inicio.
 */
@Composable
private fun NowGeminiBlocks(context: SettingsContext, onOpenHome: (HomeAnchor?) -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    if (!prefs.nowEnabled) {
        RequirementRow(R.string.settings_gemini_needs_now, { onOpenHome(null) }, R.string.settings_open)
    }
    DependentSwitch(
        title = R.string.settings_now_why_gemini,
        icon = R.drawable.ic_help,
        on = prefs.nowWhyGemini,
        met = prefs.nowEnabled && prefs.geminiAnswers,
        onToggle = { settings.toggleNowWhyGemini() },
        subtitle = stringResource(R.string.settings_now_why_gemini_hint)
    )
    NowWhyExample(context)
    Note(stringResource(R.string.settings_now_why_gemini_note))
    BlockGap()
    if (!prefs.dayBrief) {
        RequirementRow(R.string.settings_gemini_needs_day_brief, {
            onOpenHome(HomeAnchor.DAY_BRIEF)
        }, R.string.settings_open)
    }
    DependentSwitch(
        title = R.string.settings_day_brief_gemini,
        icon = R.drawable.ic_event,
        on = prefs.dayBriefGemini,
        met = prefs.dayBrief && prefs.geminiAnswers,
        onToggle = { settings.toggleDayBriefGemini() },
        subtitle = stringResource(R.string.settings_day_brief_gemini_hint)
    )
    DayBriefExample(context)
    Note(stringResource(R.string.settings_day_brief_gemini_note))
    BlockGap()
    // El resumen lee las notificaciones: sin el acceso se pide aquí mismo, como en Inicio.
    when {
        !access.notifications -> RequirementRow(R.string.settings_needs_notifications, access.onNotifications)

        !prefs.notificationDigest -> RequirementRow(
            R.string.settings_gemini_needs_digest,
            { onOpenHome(HomeAnchor.DIGEST) },
            R.string.settings_open
        )
    }
    DependentSwitch(
        title = R.string.settings_digest_gemini,
        icon = R.drawable.ic_notifications,
        on = prefs.notificationDigestGemini,
        met = access.notifications && prefs.notificationDigest && prefs.geminiAnswers,
        onToggle = { settings.toggleNotificationDigestGemini() },
        subtitle = stringResource(R.string.settings_digest_gemini_hint)
    )
    DigestExample(context)
    Note(stringResource(R.string.settings_digest_gemini_note))
}

/**
 * Las respuestas de Gemini en la placa del mensaje: a un toque y, además, al volver al Inicio.
 * Cuelgan de las respuestas rápidas (Inicio → Mensajes).
 */
@Composable
private fun MessagesGeminiBlocks(context: SettingsContext, onOpenHome: (HomeAnchor?) -> Unit) {
    val prefs = context.prefs
    val settings = context.settings
    val access = context.access
    val met = access.notifications && prefs.quickRepliesOn()
    when {
        !access.notifications -> RequirementRow(R.string.settings_needs_notifications, access.onNotifications)

        !prefs.quickRepliesOn() -> RequirementRow(
            R.string.settings_gemini_needs_quick_replies,
            { onOpenHome(HomeAnchor.MESSAGES) },
            R.string.settings_open
        )
    }
    DependentSwitch(
        title = R.string.settings_quick_replies_gemini,
        icon = R.drawable.ic_channel_chat,
        on = prefs.quickRepliesGemini,
        met = met && prefs.geminiAnswers,
        onToggle = { settings.toggleQuickRepliesGemini() },
        subtitle = stringResource(R.string.settings_quick_replies_gemini_hint)
    )
    MessageExample(context, auto = false)
    Note(stringResource(R.string.settings_quick_replies_gemini_note))
    BlockGap()
    DependentSwitch(
        title = R.string.settings_quick_replies_gemini_auto,
        icon = R.drawable.ic_home,
        on = prefs.quickRepliesGeminiAuto,
        met = met && prefs.quickRepliesNano(),
        onToggle = { settings.toggleQuickRepliesGeminiAuto() },
        subtitle = stringResource(R.string.settings_quick_replies_gemini_auto_hint)
    )
    MessageExample(context, auto = true)
    Note(stringResource(R.string.settings_quick_replies_gemini_auto_note))
}

// Las placas de los ejemplos del Inicio llevan dentro el mismo margen que las filas de la barra.
private val HomeExampleModifier = Modifier.padding(horizontal = ExampleInset)

/**
 * El mensaje de muestra de la miniatura del Inicio. Sin [auto], primero con el chip «Sugerir
 * respuestas» y debajo la misma placa con las tres de Gemini; con [auto], solo con ellas ya puestas.
 */
@Composable
private fun MessageExample(context: SettingsContext, auto: Boolean) {
    val sender = stringResource(R.string.settings_preview_reply_sender)
    val app = stringResource(R.string.settings_preview_reply_app)
    val text = stringResource(R.string.settings_preview_reply_text)
    val replies =
        listOf(
            stringResource(R.string.settings_preview_reply_1),
            stringResource(R.string.settings_preview_reply_2),
            stringResource(R.string.settings_preview_reply_3)
        )
    val description =
        if (auto) {
            "$sender: $text · ${replies.joinToString(stringResource(R.string.list_separator))}"
        } else {
            "$sender: $text · ${stringResource(R.string.reply_suggest)}"
        }
    SettingsExample(description, backdrop = ExampleBackdrop.HOME, dim = context.prefs.wallpaperDim) {
        val card: @Composable (List<String>) -> Unit = { shown ->
            MessageCard(
                title = sender,
                appLabel = app,
                text = text,
                replies = shown,
                avatar = null,
                appIcon = null,
                onOpen = {},
                onReply = {},
                onDismiss = {},
                modifier = HomeExampleModifier,
                fromGemini = shown.isNotEmpty()
            )
        }
        if (!auto) {
            card(emptyList())
            Spacer(Modifier.height(AlisioTokens.PlateGap))
        }
        card(replies)
    }
}

/** La placa de lo copiado de muestra, con su fila de chips de Nano, como sale en Ahora al copiar. */
@Composable
private fun ClipHomeExample(context: SettingsContext) {
    val offer = sampleClipText()
    val resources = LocalResources.current
    val separator = stringResource(R.string.list_separator)
    val tools = textClipTools(long = false, fits = true, plate = true)
    val description =
        stringResource(R.string.now_clip_text_title, offer.preview) + separator +
            tools.joinToString(separator) { resources.getString(it.label) }
    SettingsExample(description, backdrop = ExampleBackdrop.HOME, dim = context.prefs.wallpaperDim) {
        ClipCard(
            offer = offer,
            clockFormat = context.prefs.clockFormat,
            onOpen = {},
            onDismiss = {},
            onExplain = {},
            modifier = HomeExampleModifier
        )
    }
}

/** Una placa de Ahora de muestra con la frase de Gemini dentro, como al mantenerla. */
@Composable
private fun NowWhyExample(context: SettingsContext) {
    val title = stringResource(R.string.settings_gemini_why_sample_title)
    val reason = stringResource(R.string.settings_gemini_why_sample_reason)
    val why = stringResource(R.string.settings_gemini_why_sample)
    SettingsExample("$title: $why", backdrop = ExampleBackdrop.HOME, dim = context.prefs.wallpaperDim) {
        NowPlate(
            icon = { VectorTileIcon(R.drawable.ic_music_note, size = AlisioTokens.IconSlot) },
            title = title,
            reason = reason,
            onOpen = {},
            modifier = HomeExampleModifier,
            below = {
                GeminiWhy(why, secondary = false)
                Spacer(Modifier.height(8.dp))
            }
        )
    }
}

/** La placa de Tu día con la frase de muestra, la misma que enseña la miniatura con la opción. */
@Composable
private fun DayBriefExample(context: SettingsContext) {
    val prefs = context.prefs
    val now = rememberNow().toInstant().toEpochMilli()
    val sample = sampleDayBrief(prefs, now)
    val line = sampleDayLine(sample, prefs.clockFormat).orEmpty()
    SettingsExample(line, backdrop = ExampleBackdrop.HOME, dim = prefs.wallpaperDim) {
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

/** El renglón del resumen de avisos bajo la hora, con la frase de muestra de Gemini. */
@Composable
private fun DigestExample(context: SettingsContext) {
    val text = stringResource(R.string.settings_preview_digest_gemini)
    SettingsExample(text, backdrop = ExampleBackdrop.HOME, dim = context.prefs.wallpaperDim) {
        DigestLine(text = text, onOpen = null, onHide = {}, modifier = HomeExampleModifier, interactive = false)
    }
}

/** Una nota de muestra que el lector no entiende, con su estrella, como en las notas del Inicio. */
@Composable
private fun NoteGeminiExample(context: SettingsContext) {
    val text = stringResource(R.string.settings_preview_note_gemini)
    val written = remember { System.currentTimeMillis() }
    SettingsExample(text, backdrop = ExampleBackdrop.HOME, dim = context.prefs.wallpaperDim) {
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
        AppCategory.MAPS to R.string.settings_zones_gemini_preview_travel,
        AppCategory.IMAGE to R.string.settings_zones_gemini_preview_photos,
        AppCategory.AUDIO to R.string.settings_zones_gemini_preview_music,
        AppCategory.VIDEO to R.string.settings_zones_gemini_preview_video,
        AppCategory.SOCIAL to R.string.settings_zones_gemini_preview_social,
        AppCategory.NEWS to R.string.settings_zones_gemini_preview_news,
        AppCategory.GAME to R.string.settings_zones_gemini_preview_games,
        AppCategory.PRODUCTIVITY to R.string.settings_zones_gemini_preview_work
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
 * isla que ya existe. Nunca
 * enseña una oculta, en pausa o que no se sugiere, como `FindAppsPreview`. No pregunta a Nano.
 */
@Composable
private fun ZonesSortPreview(apps: List<AppEntry>) {
    val rest = zoneName(ZoneId.Rest, null)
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
            picked.movedCategory?.let(PreviewIslands::getValue) ?: R.string.settings_zones_gemini_preview_money
        )
    val group = picked.group
    val moved = picked.moved
    val movedLabel = moved?.label ?: "Revolut"
    val description =
        pluralStringResource(R.plurals.zones_gemini_island_description, group.size, travel, group.size) +
            ". " + stringResource(R.string.zones_gemini_move, movedLabel, money)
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

/**
 * Lo que trae cada opción de «Islas nuevas»: con «Solo mover», una app con la flecha a una isla que ya
 * existe; con «También crear», además una isla nueva con sus apps, como su tarjeta en la revisión.
 */
@Composable
private fun NewIslandsSample(create: Boolean) {
    val money = stringResource(R.string.settings_zones_gemini_preview_money)
    val travel = stringResource(R.string.settings_zones_gemini_preview_travel)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.zones_gemini_move, "Revolut", money),
            style = MaterialTheme.typography.bodySmall,
            color = AlisioTokens.Text
        )
        if (create) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    tint = AlisioTokens.Accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "$travel · ${pluralStringResource(R.plurals.zones_gemini_apps, 3, 3)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AlisioTokens.Text
                )
            }
        }
    }
}

/**
 * Lo que manda cada alcance: una app de Resto, marcada; con «También las que coloqué», además una app
 * colocada a mano, que entra sin marcar.
 */
@Composable
private fun ScopeSample(manual: Boolean) {
    Column {
        SampleLine("Revolut", checked = true)
        if (manual) SampleLine("Termux", checked = false)
    }
}

@Composable
private fun SampleLine(name: String, checked: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = AlisioTokens.Accent,
            modifier = Modifier.size(16.dp).alpha(if (checked) 1f else 0f)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            name,
            style = MaterialTheme.typography.bodySmall,
            color = if (checked) AlisioTokens.Text else AlisioTokens.TextSecondary
        )
    }
}

/**
 * «Apps que Gemini no lee»: sus avisos no llegan nunca a Gemini, ni para responder ni para el resumen
 * ni para Ahora. La hoja deja marcar varias; las ocultas no salen en ella para no delatarlas.
 */
@Composable
private fun ExcludedApps(context: SettingsContext) {
    val prefs = context.prefs
    var picking by remember { mutableStateOf(false) }
    // Una app por paquete: la exclusión va por paquete, y la del perfil de trabajo repetiría fila.
    val apps = remember(context.apps) { context.apps.filter { !it.hidden }.distinctBy { it.component.packageName } }
    val excluded = apps.filter { it.component.packageName in prefs.notificationAiExcluded }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_ai_excluded)),
        leadingIcon = R.drawable.ic_visibility_off,
        subtitle =
            if (excluded.isEmpty()) {
                stringResource(R.string.settings_ai_excluded_hint)
            } else {
                excluded.joinToString(stringResource(R.string.list_separator)) { it.label }
            },
        subtitleLines = Int.MAX_VALUE,
        trailing = stringResource(R.string.settings_change),
        onClick = { picking = true }
    )
    Note(stringResource(R.string.settings_ai_excluded_note))
    if (picking) {
        // El orden se fija al abrir la hoja: si cambiara con cada toque, la fila saltaría bajo el dedo.
        val candidates =
            remember(apps) { pausedFirst(apps, prefs.notificationAiExcluded) { it.component.packageName } }
        AppPickerSheet(
            title = stringResource(R.string.settings_ai_excluded),
            items = candidates,
            key = { it.component.packageName },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.component.packageName in prefs.notificationAiExcluded },
            onPick = { context.settings.toggleNotificationAiExcluded(it.component.packageName) },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}
