package dev.jesusmolano.alisio.feature.zones

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.zones.SortIsland
import dev.jesusmolano.alisio.core.zones.ZoneId
import dev.jesusmolano.alisio.core.zones.ZonePlan
import dev.jesusmolano.alisio.core.zones.ZoneTarget
import dev.jesusmolano.alisio.core.zones.reviewedPlan
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.feature.appmenu.ZoneChoice
import dev.jesusmolano.alisio.feature.appmenu.ZoneMove
import dev.jesusmolano.alisio.feature.appmenu.ZoneStep
import dev.jesusmolano.alisio.feature.search.GeminiFailure
import dev.jesusmolano.alisio.ui.components.AlisioSheet
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

private val ProgressSize = 20.dp

/**
 * La hoja de «Ordenar con Gemini» (docs/PLAN.md §8, G4i): mientras Nano lee, el lote y «Cancelar»; con
 * propuesta, la revisión; si falla, el motivo y «Reintentar»; sin nada que mover, lo dice. TalkBack
 * anuncia los cambios porque llegan sin tocar nada.
 *
 * @param state las islas de ahora, para los iconos y para no aplicar nada sobre una app o una isla que
 *   ya no está.
 * @param onCancel para a Nano y conserva lo propuesto hasta ahí.
 * @param onClose cierra sin decidir; una propuesta completa queda en memoria.
 */
@Composable
internal fun ZoneSortSheet(
    sort: ZoneSort,
    state: ZonesState?,
    onCancel: () -> Unit,
    onClose: () -> Unit,
    onDiscard: () -> Unit,
    onRetry: () -> Unit,
    onApply: (ZonePlan) -> Unit
) {
    when (sort) {
        ZoneSort.Idle -> Unit

        is ZoneSort.Working -> StatusSheet(onDismiss = onCancel) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(ProgressSize),
                    color = AlisioTokens.Accent,
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    stringResource(R.string.zones_gemini_progress, sort.batch, sort.total),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AlisioTokens.Text
                )
            }
            TextAction(
                text = stringResource(R.string.zones_gemini_cancel),
                onClick = onCancel,
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
            )
        }

        is ZoneSort.Failed -> StatusSheet(onDismiss = onClose) { GeminiFailure(sort.reason, onRetry) }

        ZoneSort.NoChange, ZoneSort.Empty -> StatusSheet(onDismiss = onClose) {
            Text(
                stringResource(
                    if (sort == ZoneSort.Empty) R.string.zones_gemini_none else R.string.zones_gemini_nothing
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = AlisioTokens.Text
            )
            TextAction(
                text = stringResource(R.string.zones_gemini_close),
                onClick = onClose,
                modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
            )
        }

        is ZoneSort.Review ->
            if (state != null) ReviewSheet(sort, state, onClose, onDiscard, onApply)
    }
}

/** Hoja corta con el título de la función y un aviso que TalkBack lee al cambiar. */
@Composable
private fun StatusSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    AlisioSheet(onDismiss = onDismiss, expanded = false) {
        SheetTitle(stringResource(R.string.zones_gemini_sort))
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = AlisioTokens.Edge)
                .semantics { liveRegion = LiveRegionMode.Polite },
            content = content
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** Una app de la revisión: a dónde va ahora (lo propuesto o lo que eligió el dueño). */
private class ReviewRow(val key: String, val app: AppEntry, val from: ZoneId, val target: ZoneTarget)

/**
 * La revisión: las apps agrupadas por isla de destino, cada una con su casilla (marcadas de serie,
 * salvo las colocadas a mano) y un botón que abre el paso «Isla» del Interior para cambiar el destino.
 * Las islas nuevas llevan su nombre en un campo, para cambiarlo antes de crearlas. Nada se guarda hasta
 * «Aplicar»; «Descartar» olvida la propuesta.
 */
@Composable
private fun ReviewSheet(
    review: ZoneSort.Review,
    state: ZonesState,
    onClose: () -> Unit,
    onDiscard: () -> Unit,
    onApply: (ZonePlan) -> Unit
) {
    val apps = remember(state) { state.zones.flatMap { it.apps }.associateBy { it.key.toString() } }
    val names = state.zones.associate { it.id to zoneName(it.id, it.name) }
    // Una isla borrada mientras la hoja estaba abierta ya no es destino: sus filas desaparecen.
    val islands =
        remember(review, state.custom) {
            review.islands.filter { island ->
                island.id == ZoneId.Dev || state.custom.any { ZoneId.Custom(it.id) == island.id }
            }
        }
    val newZones = review.plan.newZones
    var chosen by remember(review) {
        mutableStateOf<Set<String>>(
            review.plan.moves.keys.filterTo(HashSet()) {
                review.candidates[it]?.manual == false
            }
        )
    }
    var targets by remember(review) { mutableStateOf(emptyMap<String, ZoneTarget>()) }
    var renames by remember(review) { mutableStateOf(emptyMap<String, String>()) }
    var changing by remember(review) { mutableStateOf<String?>(null) }

    // Una app que ya no está (quitada u ocultada) se queda fuera de la revisión y de lo aplicado.
    val rows =
        review.plan.moves.mapNotNull { (key, proposed) ->
            val target = targets[key] ?: proposed
            val app = apps[key] ?: return@mapNotNull null
            val alive = target is ZoneTarget.New || islands.any { it.id == (target as ZoneTarget.Existing).id }
            if (!alive) return@mapNotNull null
            ReviewRow(key, app, review.candidates[key]?.current ?: ZoneId.Rest, target)
        }
    val applicable = rows.mapNotNullTo(HashSet()) { row -> row.key.takeIf { it in chosen } }

    fun nameOf(target: ZoneTarget): String = when (target) {
        is ZoneTarget.Existing -> names[target.id] ?: islands.firstOrNull { it.id == target.id }?.name.orEmpty()
        is ZoneTarget.New -> renames[target.name]?.takeIf { it.isNotBlank() } ?: target.name
    }

    val step = changing
    AlisioSheet(onDismiss = onClose, onBack = step?.let { { changing = null } }) {
        val row = rows.firstOrNull { it.key == step }
        if (row != null) {
            ChangeIsland(
                row = row,
                islands = islands,
                newZones = newZones,
                names = names,
                nameOf = { nameOf(it) },
                onPick = { target ->
                    val proposed = review.plan.moves[row.key]
                    targets = if (target == proposed) targets - row.key else targets + (row.key to target)
                    // Cambiar el destino es querer moverla: la fila queda marcada.
                    chosen = chosen + row.key
                    changing = null
                },
                onBack = { changing = null }
            )
        } else {
            ReviewList(
                review = review,
                rows = rows,
                islands = islands,
                chosen = chosen,
                renames = renames,
                nameOf = { nameOf(it) },
                names = names,
                onToggle = { key -> chosen = if (key in chosen) chosen - key else chosen + key },
                onRename = { original, typed -> renames = renames + (original to typed) },
                onChange = { changing = it }
            )
            PrimaryButton(
                text = pluralStringResource(R.plurals.zones_gemini_apply, applicable.size, applicable.size),
                onClick = {
                    val alive = review.plan.copy(moves = review.plan.moves.filterKeys { it in applicable })
                    onApply(reviewedPlan(alive, applicable, targets, renames, islands))
                },
                enabled = applicable.isNotEmpty(),
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlisioTokens.Outset)
                        .padding(top = 12.dp)
            )
            TextAction(
                text = stringResource(R.string.zones_gemini_discard),
                onClick = onDiscard,
                secondary = true,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, bottom = 12.dp)
            )
        }
    }
}

/** El título, el aviso si Nano se paró antes de acabar y las filas agrupadas por isla de destino. */
@Composable
private fun ColumnScope.ReviewList(
    review: ZoneSort.Review,
    rows: List<ReviewRow>,
    islands: List<SortIsland>,
    chosen: Set<String>,
    renames: Map<String, String>,
    nameOf: (ZoneTarget) -> String,
    names: Map<ZoneId, String>,
    onToggle: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onChange: (String) -> Unit
) {
    SheetTitle(stringResource(R.string.zones_gemini_review))
    review.stopped?.let { reason ->
        Note(
            stringResource(
                if (reason == NanoFailure.QUOTA) R.string.zones_gemini_partial else R.string.zones_gemini_stopped
            ),
            Modifier.padding(horizontal = AlisioTokens.Outset)
        )
    }
    // Primero las islas que ya existen, en el orden de Zonas; después las nuevas, en el de Nano.
    val groups = rows.groupBy { it.target }
    val order =
        (islands.map { ZoneTarget.Existing(it.id) } + review.plan.newZones.map { ZoneTarget.New(it) })
            .filter { groups.containsKey(it) }
    LazyColumn(
        Modifier.weight(1f, fill = false),
        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset)
    ) {
        order.forEachIndexed { index, target ->
            item(key = "label:$target") {
                if (target is ZoneTarget.New) {
                    SectionLabel(stringResource(R.string.zones_gemini_new), first = index == 0)
                    PillTextField(
                        value = renames[target.name] ?: target.name,
                        onValueChange = { onRename(target.name, it) },
                        placeholder = stringResource(R.string.zones_gemini_new_name),
                        leadingIcon = R.drawable.ic_edit
                    )
                } else {
                    SectionLabel(nameOf(target), first = index == 0)
                }
            }
            items(groups[target].orEmpty(), key = { it.key }) { member ->
                val label = member.app.label
                ItemRow(
                    title = AnnotatedString(label),
                    icon = member.app.icon,
                    // Solo el origen: el destino ya es la cabecera del grupo, y la flecha TalkBack la lee
                    // como símbolo.
                    subtitle =
                        stringResource(R.string.zones_gemini_from, names[member.from] ?: zoneName(member.from, null)),
                    selected = member.key in chosen,
                    multiple = true,
                    onClick = { onToggle(member.key) },
                    actions = {
                        RoundIconButton(
                            R.drawable.ic_edit,
                            stringResource(R.string.zones_gemini_change, label),
                            AlisioTokens.TextSecondary,
                            { onChange(member.key) }
                        )
                    }
                )
            }
        }
    }
}

/**
 * El paso «Isla» del Interior para una fila de la revisión: Dev, las propias y las nuevas propuestas.
 * `ZoneChoice` pide un `ZoneId` y una isla nueva aún no tiene: lleva uno negativo, que ninguna isla de
 * la base de datos puede tener, y se traduce de vuelta al elegirla.
 */
@Composable
private fun ColumnScope.ChangeIsland(
    row: ReviewRow,
    islands: List<SortIsland>,
    newZones: List<String>,
    names: Map<ZoneId, String>,
    nameOf: (ZoneTarget) -> String,
    onPick: (ZoneTarget) -> Unit,
    onBack: () -> Unit
) {
    fun placeholder(index: Int) = ZoneId.Custom(-(index + 1L))
    val choices =
        islands.map { ZoneChoice(it.id, names[it.id] ?: it.name) } +
            newZones.mapIndexed { index, name -> ZoneChoice(placeholder(index), nameOf(ZoneTarget.New(name))) }
    val current =
        when (val target = row.target) {
            is ZoneTarget.Existing -> target.id
            is ZoneTarget.New -> placeholder(newZones.indexOf(target.name))
        }
    ZoneStep(ZoneMove(current, choices, onMove = {}), onPick = { id ->
        val index = (id as? ZoneId.Custom)?.id?.takeIf { it < 0 }?.let { (-it - 1).toInt() }
        onPick(if (index != null) ZoneTarget.New(newZones[index]) else ZoneTarget.Existing(id))
    }, onBack = onBack)
}
