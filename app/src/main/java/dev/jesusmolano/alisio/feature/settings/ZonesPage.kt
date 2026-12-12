package dev.jesusmolano.alisio.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.zones.ZoneEdit
import dev.jesusmolano.alisio.feature.zones.ZoneEditSheet
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.ui.components.AppPickerSheet
import dev.jesusmolano.alisio.ui.components.ChoiceRow
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PreviewChoice
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Zonas: verlas y sus nombres, llevar las islas propias, las apps ocultas y su candado. Tocar una
 * isla abre su hoja, la misma que en Zonas, donde se renombra, se llena y se borra.
 *
 * @param home oculta y vuelve a enseñar apps.
 * @param gemini si Gemini Nano está, para «Ordenar con Gemini».
 * @param onOpenGemini lleva a Búsqueda, donde están el general de Gemini Nano y «Bajar».
 */
@Composable
internal fun ZonesPage(
    context: SettingsContext,
    zones: ZoneSettings,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenGemini: () -> Unit
) {
    // Isla propia que se está creando o cambiando en su hoja.
    var editing by remember { mutableStateOf<ZoneEdit?>(null) }

    // Sin miniatura: las teselas de nombres hacen de vista previa, y «Ver Zonas» enseña el resultado.
    SettingsGroup(stringResource(R.string.settings_zones), first = true) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_zones_open)),
            leadingIcon = R.drawable.ic_zones,
            onClick = zones.onOpen
        )
        SubLabel(stringResource(R.string.settings_zones_labels))
        ZonesLabelChoices(context)
    }

    SettingsGroup(stringResource(R.string.settings_islands)) {
        Islands(zones) { editing = it }
        ZonesGeminiOptions(context, zones, gemini, onOpenGemini)
    }

    SettingsGroup(stringResource(R.string.settings_hidden_apps)) {
        HiddenApps(context, home)
    }

    // Al final, como opción avanzada: el candado de las apps ocultas.
    SettingsGroup(stringResource(R.string.settings_section_lock)) {
        HiddenLockOption(context, home)
    }

    editing?.let { edit ->
        ZoneEditSheet(edit = edit, viewModel = zones.editor, onDismiss = { editing = null })
    }
}

/** Una fila por isla propia, que abre su hoja, y la fila que crea otra. */
@Composable
private fun Islands(zones: ZoneSettings, onEdit: (ZoneEdit) -> Unit) {
    val editLabel = stringResource(R.string.settings_island_edit)
    zones.islands.forEach { island ->
        val name = island.name.orEmpty()
        ItemRow(
            title = AnnotatedString(name),
            // Su primera app la hace reconocible; vacía, el dibujo de Zonas.
            icon = island.apps.firstOrNull()?.icon,
            leadingIcon = R.drawable.ic_zones,
            subtitle = pluralStringResource(R.plurals.zone_apps, island.apps.size, island.apps.size),
            onClickLabel = editLabel,
            onClick = { (island.id as? ZoneId.Custom)?.let { onEdit(ZoneEdit.Existing(it.id, name)) } },
            actions = {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = null,
                    tint = AlisioTokens.TextSecondary,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp).size(20.dp)
                )
            }
        )
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.zone_new)),
        leadingIcon = R.drawable.ic_add,
        onClick = { onEdit(ZoneEdit.New) }
    )
}

/**
 * Las apps ocultas, cada una con «Mostrar» (se puede deshacer), y la fila que abre el selector para
 * marcar las que se ocultan. Sin ninguna oculta, solo esa fila, que dice qué hace ocultar.
 *
 * Con el candado ([HiddenLockOption], en su grupo al final de la página) encendido y sin desbloquear,
 * la lista y el selector se sustituyen por «Ver la lista», porque enseñarlos ya diría qué se esconde.
 */
@Composable
private fun HiddenApps(context: SettingsContext, home: HomeViewModel) {
    val undo = LocalUndo.current
    val resources = LocalResources.current
    var picking by remember { mutableStateOf(false) }
    val lock by home.lock.collectAsStateWithLifecycle()
    if (!lock.listShown) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_hidden_reveal)),
            leadingIcon = R.drawable.ic_lock,
            onClick = home::revealHiddenList
        )
        // Si se vuelve a bloquear con el selector abierto (al salir del Inicio), no reaparece solo.
        LaunchedEffect(Unit) { picking = false }
        return
    }
    val hidden = context.apps.filter { it.hidden }
    hidden.forEach { app ->
        ItemRow(
            title = AnnotatedString(app.label),
            icon = app.icon,
            trailing = stringResource(R.string.settings_hidden_show),
            onClick = {
                home.unhideApp(app) { restore ->
                    undo.show(resources.getString(R.string.undo_shown, app.label), restore)
                }
            }
        )
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_hidden_pick)),
        leadingIcon = R.drawable.ic_visibility_off,
        subtitle = stringResource(R.string.hide_hint).takeIf { hidden.isEmpty() },
        subtitleLines = 2,
        onClick = { picking = true }
    )
    if (picking) {
        // Cada toque oculta o vuelve a enseñar, sin cerrar: la marca dice cómo queda cada una.
        AppPickerSheet(
            title = stringResource(R.string.settings_hidden_apps),
            items = context.apps,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.hidden },
            onPick = { if (it.hidden) home.unhideApp(it) {} else home.setAppHidden(it, true) },
            onDismiss = { picking = false },
            multiple = true
        )
    }
}

/**
 * «Abrir con huella»: el interruptor del candado, «Probar» y lo que no cubre. Encenderlo y apagarlo
 * piden la huella o el PIN. Sin huella fuerte ni bloqueo de pantalla la fila sale desactivada y dice
 * por qué. «Probar» es la vista previa: enseña el diálogo real sin abrir nada ni desbloquear.
 */
@Composable
private fun HiddenLockOption(context: SettingsContext, home: HomeViewModel) {
    // Se vuelve a mirar al volver de los ajustes del sistema, donde se pone el bloqueo de pantalla.
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val available = remember(resumed) { home.hiddenLockAvailable() }
    DependentSwitch(
        title = R.string.settings_hidden_lock,
        icon = R.drawable.ic_lock,
        on = context.prefs.hiddenLock,
        met = available,
        onToggle = { home.toggleHiddenLock(context.settings::toggleHiddenLock) },
        subtitle =
            stringResource(
                if (available) R.string.settings_hidden_lock_hint else R.string.settings_hidden_lock_unavailable
            )
    )
    if (available) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_hidden_lock_try)),
            leadingIcon = R.drawable.ic_play,
            onClick = home::previewHiddenLock
        )
    }
    Note(stringResource(R.string.settings_hidden_lock_note))
}

/**
 * «Ordenar con Gemini» (docs/PLAN.md §8, G4i): el interruptor, colgado del general de Gemini
 * (Búsqueda); con él, una revisión de muestra, qué apps manda (dos teselas) y la fila que abre Zonas y
 * lanza el orden. Si falta el modelo, el enlace a Búsqueda dice por qué ([GeminiModelRow]). «Deshacer
 * el último orden» sale mientras dura el deshacer del último orden aplicado, porque la barra caduca.
 */
@Composable
private fun ZonesGeminiOptions(
    context: SettingsContext,
    zones: ZoneSettings,
    gemini: GeminiNano,
    onOpenGemini: () -> Unit
) {
    val prefs = context.prefs
    val editor = zones.editor
    DependentSwitch(
        title = R.string.settings_zones_gemini,
        icon = R.drawable.ic_auto_awesome,
        on = prefs.zonesGemini,
        met = prefs.geminiAnswers,
        onToggle = { context.settings.toggleZonesGemini() },
        subtitle = stringResource(R.string.settings_zones_gemini_hint)
    )
    if (prefs.zonesSort()) {
        ZonesSortPreview()
        SubLabel(stringResource(R.string.settings_zones_gemini_scope))
        ChoiceRow(2) { tile ->
            PreviewChoice(
                stringResource(R.string.settings_zones_gemini_scope_rest),
                !prefs.zonesGeminiManual,
                { context.settings.setZonesGeminiManual(false) },
                tile
            ) { ScopeSample(manual = false) }
            PreviewChoice(
                stringResource(R.string.settings_zones_gemini_scope_manual),
                prefs.zonesGeminiManual,
                { context.settings.setZonesGeminiManual(true) },
                tile
            ) { ScopeSample(manual = true) }
        }
        GeminiModelRow(gemini, onOpen = onOpenGemini)
        val status by gemini.status.collectAsStateWithLifecycle()
        val devName = zoneName(ZoneId.Dev, null)
        val language = LocalResources.current.configuration.locales[0].language
        ItemRow(
            title = AnnotatedString(stringResource(R.string.zones_gemini_sort)),
            leadingIcon = R.drawable.ic_zones,
            // Sin modelo, atenuada: el enlace de encima dice por qué.
            enabled = status.availability == NanoAvailability.AVAILABLE,
            onClick = {
                editor.startSort(devName, prefs.zonesGeminiManual, language)
                zones.onOpen()
            }
        )
    }
    val undo by editor.lastSortUndo.collectAsStateWithLifecycle()
    // Con la hora compartida (cada minuto): la fila se va sola al vencer la media hora, sin esperar a
    // otro cambio que recomponga la página.
    val minute = rememberNow()
    if (undo?.let { it.until > minute.toInstant().toEpochMilli() } == true) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.undo_zones_sort_last)),
            leadingIcon = R.drawable.ic_refresh,
            onClick = editor::undoLastSort
        )
    }
}

/**
 * Una revisión de muestra, como la de Zonas: dos apps con su destino y una isla nueva. Solo se mira: ni
 * se toca ni la lee TalkBack.
 */
@Composable
private fun ZonesSortPreview() {
    val rest = zoneName(ZoneId.Rest, null)
    val money = stringResource(R.string.settings_zones_gemini_preview_money)
    val travel = stringResource(R.string.settings_zones_gemini_preview_travel)
    Column(Modifier.padding(horizontal = AlisioTokens.Outset).clearAndSetSemantics {}) {
        listOf("Revolut" to money, "Termux" to zoneName(ZoneId.Dev, null)).forEach { (app, island) ->
            ItemRow(
                title = AnnotatedString(app),
                leadingIcon = R.drawable.ic_apps,
                subtitle = stringResource(R.string.zones_gemini_move, rest, island),
                selected = true,
                multiple = true,
                onClick = {}
            )
        }
        Note("${stringResource(R.string.zones_gemini_new)}: $travel (3)")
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
