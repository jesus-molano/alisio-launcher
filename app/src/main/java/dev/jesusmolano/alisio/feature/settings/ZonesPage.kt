package dev.jesusmolano.alisio.feature.settings

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.animateBounds
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoAvailability
import dev.jesusmolano.alisio.core.lock.encodeLockTarget
import dev.jesusmolano.alisio.core.settings.GeminiFeature
import dev.jesusmolano.alisio.core.settings.GeminiSection
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.data.ai.GeminiNano
import dev.jesusmolano.alisio.feature.home.HomeViewModel
import dev.jesusmolano.alisio.feature.zones.ZoneEdit
import dev.jesusmolano.alisio.feature.zones.ZoneEditSheet
import dev.jesusmolano.alisio.feature.zones.zoneKindNames
import dev.jesusmolano.alisio.feature.zones.zoneName
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.AppPicker
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.LocalUndo
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.RetainedSheet
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Zonas: verlas, llevar las islas propias, cómo se ven y en qué orden, y las apps ocultas con su
 * candado. Tocar una isla abre su hoja, la misma que en Zonas, donde se renombra, se llena y se borra.
 *
 * @param home oculta y vuelve a enseñar apps.
 * @param gemini si Gemini Nano está, para «Ordenar ahora».
 * @param onOpenGemini abre el panel de Gemini en una sección: cómo ordena Gemini se elige allí.
 */
@Composable
internal fun ZonesPage(
    context: SettingsContext,
    zones: ZoneSettings,
    home: HomeViewModel,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit
) {
    // Isla propia que se está creando o cambiando en su hoja.
    var editing by remember { mutableStateOf<ZoneEdit?>(null) }

    // Sin miniatura: cada opción lleva sus teselas con una isla real, y «Ver Zonas» enseña el resultado.
    // Sin título: es la página.
    SettingsGroup(null, first = true, id = "zones.top") {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_zones_open)),
            leadingIcon = R.drawable.ic_zones,
            onClick = zones.onOpen,
            modifier = Modifier.settingAnchor("zones.open")
        )
    }

    SettingsGroup(stringResource(R.string.settings_islands), id = "zones.islands") {
        Islands(zones) { editing = it }
        ZonesGeminiOptions(context, zones, gemini, onOpenGemini)
    }

    SettingsGroup(stringResource(R.string.settings_zones_group_look), id = "zones.look") {
        SettingAnchor("zones.labels") {
            SubLabel(stringResource(R.string.settings_zones_labels), first = true)
            ZonesLabelChoices(context)
        }
        SettingAnchor("zones.plate") {
            SubLabel(stringResource(R.string.settings_zones_plate))
            ZonesPlateChoices(context, zones)
        }
        SettingAnchor("zones.icon_size") {
            SubLabel(stringResource(R.string.settings_zones_icon_size))
            ZonesIconSizeChoices(context, zones)
        }
    }

    SettingsGroup(stringResource(R.string.settings_zones_group_order), id = "zones.order") {
        SettingAnchor("zones.island_order") {
            SubLabel(stringResource(R.string.settings_zones_order), first = true)
            ZonesOrderChoices(context, zones)
        }
        SettingAnchor("zones.empty_dev") {
            SubLabel(stringResource(R.string.settings_zones_empty_dev))
            ZonesEmptyDevChoices(context, zones)
        }
    }

    // El candado protege las apps ocultas; el bloqueo y la pausa tienen su propio bloque.
    SettingsGroup(stringResource(R.string.settings_hidden_apps), id = "zones.hidden") {
        SettingAnchor("zones.hide_apps") { HiddenApps(context, home) }
        SettingAnchor("zones.hidden_lock") { HiddenLockOption(context, home) }
    }

    SettingsGroup(stringResource(R.string.settings_zones_group_protection), id = "zones.protection") {
        SettingAnchor("zones.locked_apps") { LockedAppsOption(context, home) }
        SettingAnchor("zones.paused_apps") { PausedAppsOption(context, home) }
    }

    RetainedSheet(value = editing) { edit, visible, onHidden ->
        ZoneEditSheet(edit = edit, viewModel = zones.editor, onDismiss = {
            editing = null
        }, visible = visible, onHidden = onHidden)
    }
}

/** Una fila por isla propia, que abre su hoja, y la fila que crea otra. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Islands(zones: ZoneSettings, onEdit: (ZoneEdit) -> Unit) {
    val editLabel = stringResource(R.string.settings_island_edit)
    LookaheadScope {
        Column {
            zones.islands.forEachIndexed { index, island ->
                val name = island.name.orEmpty()
                val custom = island.id as? ZoneId.Custom
                key(island.id.encode()) {
                    ItemRow(
                        title = AnnotatedString(name),
                        // Su primera app la hace reconocible; vacía, el dibujo de Zonas.
                        icon = island.apps.firstOrNull()?.icon,
                        leadingIcon = R.drawable.ic_zones,
                        subtitle = pluralStringResource(R.plurals.zone_apps, island.apps.size, island.apps.size),
                        onClickLabel = editLabel,
                        onClick = { custom?.let { onEdit(ZoneEdit.Existing(it.id, name)) } },
                        modifier = Modifier.animateBounds(this@LookaheadScope, boundsTransform = { _, _ ->
                            AlisioMotion.follow()
                        }),
                        actions = {
                            // Subir de puesto, como las piezas de Ahora: la lista misma es la vista previa del orden.
                            if (index > 0 && custom != null) {
                                RoundIconButton(
                                    R.drawable.ic_arrow_upward,
                                    stringResource(R.string.settings_glance_raise, name),
                                    AlisioTokens.TextSecondary,
                                    onClick = { zones.editor.raiseZone(custom.id) }
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_edit),
                                contentDescription = null,
                                tint = AlisioTokens.TextSecondary,
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp).size(20.dp)
                            )
                        }
                    )
                }
            }
        }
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
 * Con el candado ([HiddenLockOption], debajo en el mismo grupo) encendido y sin desbloquear,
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
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = { picking = false },
        header = { SheetTitle(stringResource(R.string.settings_hidden_apps)) }
    ) {
        // Cada toque oculta o vuelve a enseñar, sin cerrar: la marca dice cómo queda cada una.
        AppPicker(
            items = context.apps,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.hidden },
            onPick = { if (it.hidden) home.unhideApp(it) {} else home.setAppHidden(it, true) },
            modifier = Modifier.weight(1f),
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
    SettingReveal(visible = available) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.settings_hidden_lock_try)),
            leadingIcon = R.drawable.ic_play,
            onClick = home::previewHiddenLock
        )
    }
    Note(stringResource(R.string.settings_hidden_lock_note))
}

/** Lista centralizada de apps bloqueadas por huella/PIN para activar o desbloquear desde un único sitio. */
@Composable
private fun LockedAppsOption(context: SettingsContext, home: HomeViewModel) {
    val locked = context.prefs.lockedApps
    var picking by remember { mutableStateOf(false) }
    val count = locked.size
    val countText =
        if (count == 0) {
            stringResource(R.string.zones_locked_apps_none)
        } else {
            pluralStringResource(R.plurals.zones_apps_count, count, count)
        }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.zones_locked_apps)),
        leadingIcon = R.drawable.ic_lock,
        subtitle = "${stringResource(R.string.zones_locked_apps_hint)} · $countText",
        subtitleLines = Int.MAX_VALUE,
        onClick = { picking = true }
    )
    val visible = remember(context.apps) { context.apps.filterNot { it.hidden } }
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = { picking = false },
        header = { SheetTitle(stringResource(R.string.zones_locked_apps)) }
    ) {
        AppPicker(
            items = visible,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { encodeLockTarget(home.lockTarget(it)) in locked },
            onPick = { app ->
                val isLocked = encodeLockTarget(home.lockTarget(app)) in locked
                home.setAppLocked(app, !isLocked)
            },
            modifier = Modifier.weight(1f),
            multiple = true
        )
    }
}

/** Lista centralizada de apps con pausa consciente de 3 segundos antes de abrirse. */
@Composable
private fun PausedAppsOption(context: SettingsContext, home: HomeViewModel) {
    val paused = context.prefs.pausedApps
    var picking by remember { mutableStateOf(false) }
    val count = paused.size
    val countText =
        if (count == 0) {
            stringResource(R.string.zones_paused_apps_none)
        } else {
            pluralStringResource(R.plurals.zones_apps_count, count, count)
        }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.zones_paused_apps)),
        leadingIcon = R.drawable.ic_schedule,
        subtitle = "${stringResource(R.string.zones_paused_apps_hint)} · $countText",
        subtitleLines = Int.MAX_VALUE,
        onClick = { picking = true }
    )
    val visible = remember(context.apps) { context.apps.filterNot { it.hidden } }
    AlisioSheetHost(
        value = if (picking) Unit else null,
        onDismiss = { picking = false },
        header = { SheetTitle(stringResource(R.string.zones_paused_apps)) }
    ) {
        AppPicker(
            items = visible,
            key = { it.key.toString() },
            label = { it.label },
            icon = { it.icon },
            chosen = { it.key.toString() in paused },
            onPick = { app -> home.setAppPaused(app, app.key.toString() !in paused) },
            modifier = Modifier.weight(1f),
            multiple = true
        )
    }
}

/**
 * «Ordenar ahora» con Gemini (docs/PLAN.md §8, G4i): la fila que abre Zonas y lanza el orden, atenuada sin
 * la opción o sin el modelo, y «Deshacer el último orden» mientras dura el deshacer del último orden
 * aplicado, porque la barra caduca. Cómo ordena se elige en el panel de Gemini, al que lleva la última
 * fila, que también dice por qué está atenuada.
 */
@Composable
private fun ZonesGeminiOptions(
    context: SettingsContext,
    zones: ZoneSettings,
    gemini: GeminiNano,
    onOpenGemini: (GeminiSection) -> Unit
) {
    val prefs = context.prefs
    val editor = zones.editor
    val status by gemini.status.collectAsStateWithLifecycle()
    val zonesState by editor.state.collectAsStateWithLifecycle()
    val devName = zoneName(ZoneId.Dev, zonesState?.fixedName(ZoneId.Dev))
    val kindNames = zoneKindNames()
    // Atenuada, la fila dice por qué; lista, para qué sirve. Si falta su interruptor del panel, lo
    // dice la fila «Necesita… · Abrir» de encima, que lleva a él.
    val subtitle =
        when {
            !prefs.geminiAnswers -> stringResource(R.string.settings_gemini_link_off)
            prefs.zonesGemini && status.availability != NanoAvailability.AVAILABLE -> geminiShortStatus(status)
            else -> stringResource(R.string.zones_gemini_sort_hint)
        }
    if (prefs.geminiAnswers && !prefs.zonesGemini && status.availability != NanoAvailability.AVAILABLE) {
        val openFocus = LocalOpenSettingFocus.current
        RequirementRow(
            R.string.settings_zones_needs_gemini_sort,
            { openFocus("gemini.zones_sort") },
            action = R.string.settings_open
        )
    }
    ItemRow(
        title = AnnotatedString(stringResource(R.string.settings_zones_sort_now)),
        leadingIcon = R.drawable.ic_auto_awesome,
        subtitle = subtitle,
        subtitleLines = Int.MAX_VALUE,
        enabled = prefs.zonesSort() && status.availability == NanoAvailability.AVAILABLE,
        onClick = {
            editor.startSort(devName, prefs.zonesGeminiManual, prefs.zonesGeminiNew, kindNames)
            zones.onOpen()
        }
    )
    val undo by editor.lastSortUndo.collectAsStateWithLifecycle()
    // Con la hora compartida (cada minuto): la fila se va sola al vencer la media hora, sin esperar a
    // otro cambio que recomponga la página.
    val minute = rememberNow()
    if (undo?.let { it.until > minute.toInstant().toEpochMilli() } == true) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.undo_zones_sort_last)),
            leadingIcon = R.drawable.ic_undo,
            subtitle = stringResource(R.string.undo_zones_sort_last_hint),
            subtitleLines = Int.MAX_VALUE,
            onClick = editor::undoLastSort
        )
    }
    GeminiLink(
        title = R.string.settings_gemini_link_zones,
        section = GeminiSection.ZONES,
        features = listOf(GeminiFeature.ZONES),
        prefs = prefs,
        gemini = gemini,
        onOpen = onOpenGemini
    )
}
