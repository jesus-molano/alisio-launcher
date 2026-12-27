package dev.jesusmolano.alisio.feature.zones

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import dev.jesusmolano.alisio.core.text.normalize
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
import dev.jesusmolano.alisio.feature.search.LocalOpenGeminiSettings
import dev.jesusmolano.alisio.ui.components.AlisioSheetHost
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PrimaryButton
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.components.SheetStepContent
import dev.jesusmolano.alisio.ui.components.SheetTitle
import dev.jesusmolano.alisio.ui.components.SubLabel
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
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
 * @param onWiden vuelve a ordenar con las apps colocadas a mano, cuando con el alcance «Solo Resto»
 *   no ha salido nada.
 */
@Composable
internal fun ZoneSortSheet(
    sort: ZoneSort,
    state: ZonesState?,
    onCancel: () -> Unit,
    onClose: () -> Unit,
    onDiscard: () -> Unit,
    onRetry: () -> Unit,
    onWiden: () -> Unit,
    onApply: (ZonePlan) -> Unit
) {
    var changing by remember { mutableStateOf<String?>(null) }
    val activeSort = sort.takeUnless { it is ZoneSort.Idle || (it is ZoneSort.Review && state == null) }
    // Una única hoja para todos los estados: evita parpadeos de velo al pasar de «Ordenando» a Revisión.
    AlisioSheetHost(
        value = activeSort,
        onDismiss = {
            if (activeSort is ZoneSort.Working) onCancel() else onClose()
        },
        onBack = { shown ->
            if (shown is ZoneSort.Review && changing != null) ({ changing = null }) else null
        }
    ) { shown ->
        AnimatedContent(
            targetState = shown,
            contentKey = { it::class },
            transitionSpec = {
                AlisioMotion.contentChange() using SizeTransform(clip = false) { _, _ -> AlisioMotion.standard() }
            },
            label = "zone-sort-state"
        ) { current ->
            Column(Modifier.fillMaxWidth()) {
                when (current) {
                    is ZoneSort.Working -> StatusContent {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(ProgressSize),
                                color = AlisioTokens.Accent,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                stringResource(
                                    if (current.checking) {
                                        R.string.zones_gemini_progress_check
                                    } else {
                                        R.string.zones_gemini_progress
                                    },
                                    current.batch,
                                    current.total
                                ),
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

                    is ZoneSort.Failed -> StatusContent {
                        // La hoja se cierra antes de abrir los ajustes: si no, quedaría encima de ellos.
                        val openSettings = LocalOpenGeminiSettings.current
                        GeminiFailure(
                            reason = current.reason,
                            onRetry = onRetry,
                            onOpenSettings = openSettings?.let { open ->
                                {
                                    onClose()
                                    open()
                                }
                            }
                        )
                        CloseAction(onClose)
                    }

                    is ZoneSort.NoChange -> StatusContent {
                        // El motivo: sin islas nuevas solo ha buscado sitio en las que hay.
                        Text(
                            stringResource(
                                if (current.newIslands) {
                                    R.string.zones_gemini_nothing
                                } else {
                                    R.string.zones_gemini_nothing_move
                                }
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AlisioTokens.Text
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Con «Solo Resto» puede haber sitio mejor para lo colocado a mano: se ofrece una vez.
                            if (!current.includeManual) {
                                TextAction(text = stringResource(R.string.zones_gemini_widen), onClick = onWiden)
                            }
                            TextAction(text = stringResource(R.string.zones_gemini_close), onClick = onClose)
                        }
                    }

                    ZoneSort.Empty -> StatusContent {
                        Text(
                            stringResource(R.string.zones_gemini_none),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AlisioTokens.Text
                        )
                        CloseAction(onClose)
                    }

                    is ZoneSort.Review ->
                        if (state != null) {
                            ReviewContent(
                                review = current,
                                state = state,
                                changing = changing,
                                onChanging = { changing = it },
                                onDiscard = onDiscard,
                                onApply = onApply
                            )
                        }

                    ZoneSort.Idle -> Unit
                }
            }
        }
    }
}

/** «Vale», abajo a la derecha: todo estado final sin acción principal se cierra con un toque. */
@Composable
private fun ColumnScope.CloseAction(onClose: () -> Unit) {
    TextAction(
        text = stringResource(R.string.zones_gemini_close),
        onClick = onClose,
        modifier = Modifier.align(Alignment.End).padding(top = 8.dp)
    )
}

/** Contenido corto con el título de la función y un aviso que TalkBack lee al cambiar. */
@Composable
private fun StatusContent(content: @Composable ColumnScope.() -> Unit) {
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

/**
 * Lo decidido en la revisión de [ZoneSort.Review]: las apps marcadas ([chosen], de serie las que no se
 * colocaron a mano), los destinos cambiados, los nombres puestos y qué islas nuevas se crean.
 */
class ReviewEdits(chosen: Set<String>) {
    var chosen by mutableStateOf(chosen)
    var targets by mutableStateOf(emptyMap<String, ZoneTarget>())
    var renames by mutableStateOf(emptyMap<String, String>())
    var decisions by mutableStateOf(emptyMap<String, IslandDecision>())
}

/** Una app de la revisión: a dónde va ahora (lo propuesto o lo que eligió el dueño). */
private class ReviewRow(val key: String, val app: AppEntry, val from: ZoneId, val target: ZoneTarget)

/**
 * La revisión: primero las islas nuevas, cada una en su tarjeta ([NewIslandCard]) para ponerle nombre
 * y crearla o decirle que no; después las apps que van a islas que ya existen, agrupadas por destino,
 * cada una con su casilla (marcadas de serie, salvo las colocadas a mano) y un botón que abre el paso
 * «Isla» del Interior para cambiar el destino. Solo se crean las islas aceptadas. Nada se guarda hasta
 * «Aplicar»; «Descartar» olvida la propuesta. Lo decidido vive en [ZoneSort.Review.edits]: cerrar la
 * hoja y volver a abrirla lo conserva.
 */
@Composable
private fun ReviewContent(
    review: ZoneSort.Review,
    state: ZonesState,
    changing: String?,
    onChanging: (String?) -> Unit,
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
    val edits = review.edits
    val chosen = edits.chosen
    val targets = edits.targets
    val renames = edits.renames
    val decisions = edits.decisions
    // Elevado fuera de SheetStepContent para conservar el desplazamiento al volver de elegir isla.
    val listState = rememberLazyListState()

    // Por defecto vienen marcadas para crear; el dueño desmarca las que no quiera antes de «Aplicar».
    fun decisionOf(name: String) = decisions[name] ?: IslandDecision.CREATE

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
    val created = newZones.filter { decisionOf(it) == IslandDecision.CREATE }.toSet()
    // Lo que se aplicaría ahora: da el texto del botón y si se puede pulsar.
    val result =
        remember(review, applicable, targets, renames, islands, created) {
            val alive = review.plan.copy(moves = review.plan.moves.filterKeys { it in applicable })
            reviewedPlan(alive, applicable, targets, renames, islands, created)
        }

    fun nameOf(target: ZoneTarget): String = when (target) {
        is ZoneTarget.Existing -> names[target.id] ?: islands.firstOrNull { it.id == target.id }?.name.orEmpty()
        is ZoneTarget.New -> renames[target.name]?.takeIf { it.isNotBlank() } ?: target.name
    }

    val row = rows.firstOrNull { it.key == changing }
    SheetStepContent(step = row != null, contentKey = { if (it) changing else "list" }) { pickingIsland ->
        Column(Modifier.fillMaxWidth()) {
            if (pickingIsland && row != null) {
                ChangeIsland(
                    row = row,
                    islands = islands,
                    // Una isla nueva a la que se ha dicho que no ya no es destino.
                    newZones = newZones.filter { decisionOf(it) != IslandDecision.SKIP },
                    names = names,
                    nameOf = { nameOf(it) },
                    onPick = { target ->
                        val proposed = review.plan.moves[row.key]
                        edits.targets = if (target == proposed) targets - row.key else targets + (row.key to target)
                        // Cambiar el destino es querer moverla: la fila queda marcada.
                        edits.chosen = chosen + row.key
                        onChanging(null)
                    },
                    onBack = { onChanging(null) }
                )
            } else {
                ReviewList(
                    review = review,
                    listState = listState,
                    rows = rows,
                    islands = islands,
                    chosen = chosen,
                    renames = renames,
                    decisionOf = ::decisionOf,
                    nameOf = { nameOf(it) },
                    names = names,
                    onToggle = { key -> edits.chosen = if (key in chosen) chosen - key else chosen + key },
                    onRename = { original, typed -> edits.renames = renames + (original to typed) },
                    onDecide = { name, decision -> edits.decisions = decisions + (name to decision) },
                    onChange = { onChanging(it) }
                )
                PrimaryButton(
                    text = applyLabel(result),
                    onClick = { onApply(result) },
                    enabled = !result.isEmpty,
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
}

/** «Aplicar · 2 islas, 9 apps»: lo que hará el botón, con las islas que se crean si hay alguna. */
@Composable
private fun applyLabel(result: ZonePlan): String {
    val apps = result.moves.size
    val islands = result.newZones.size
    val appsPart = pluralStringResource(R.plurals.zones_gemini_apps, apps, apps)
    return when {
        apps == 0 -> stringResource(R.string.zones_gemini_apply_none)

        islands == 0 -> stringResource(R.string.zones_gemini_apply_one, appsPart)

        else -> stringResource(
            R.string.zones_gemini_apply_parts,
            pluralStringResource(R.plurals.zones_gemini_islands, islands, islands),
            appsPart
        )
    }
}

/**
 * El título, el aviso si Nano se paró antes de acabar, las islas nuevas en sus tarjetas y las filas
 * que van a islas existentes, agrupadas por destino.
 *
 * @param rows las apps de la revisión con su destino de ahora: una llevada con ✎ a una isla nueva sale
 *   en la tarjeta de esa isla, y una sacada de ella, entre las de mover.
 */
@Composable
private fun ColumnScope.ReviewList(
    review: ZoneSort.Review,
    listState: LazyListState,
    rows: List<ReviewRow>,
    islands: List<SortIsland>,
    chosen: Set<String>,
    renames: Map<String, String>,
    decisionOf: (String) -> IslandDecision,
    nameOf: (ZoneTarget) -> String,
    names: Map<ZoneId, String>,
    onToggle: (String) -> Unit,
    onRename: (String, String) -> Unit,
    onDecide: (String, IslandDecision) -> Unit,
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
    val groups = rows.groupBy { it.target }
    // Las islas nuevas en el orden de Nano; las que ya existen, en el de Zonas.
    val fresh = review.plan.newZones.filter { groups.containsKey(ZoneTarget.New(it)) }
    val existing = islands.map { ZoneTarget.Existing(it.id) }.filter { groups.containsKey(it) }
    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f, fill = false),
        contentPadding = PaddingValues(horizontal = AlisioTokens.Outset)
    ) {
        if (fresh.isNotEmpty()) {
            item(key = "new-label") {
                SectionLabel(stringResource(R.string.zones_gemini_new_section), first = true)
                Note(stringResource(R.string.zones_gemini_new_note))
            }
            items(fresh, key = { "new:$it" }) { proposed ->
                NewIslandSlot(
                    proposed = proposed,
                    // El campo enseña lo escrito, también en blanco: borrar para reescribir no rellena solo.
                    typed = renames[proposed] ?: proposed,
                    members = groups[ZoneTarget.New(proposed)].orEmpty(),
                    islands = islands,
                    names = names,
                    chosen = chosen,
                    decision = decisionOf(proposed),
                    onRename = { onRename(proposed, it) },
                    onToggle = onToggle,
                    onDecide = { onDecide(proposed, it) },
                    modifier =
                        Modifier.animateItem(
                            fadeInSpec = AlisioMotion.fast(),
                            placementSpec = AlisioMotion.standard(),
                            fadeOutSpec = AlisioMotion.exit()
                        )
                )
            }
        }
        if (existing.isNotEmpty()) {
            item(key = "move-label") {
                SectionLabel(stringResource(R.string.zones_gemini_move_section), first = fresh.isEmpty())
            }
        }
        existing.forEachIndexed { index, target ->
            item(key = "label:$target") { SubLabel(nameOf(target), first = index == 0) }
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
                    modifier =
                        Modifier.animateItem(
                            fadeInSpec = AlisioMotion.fast(),
                            placementSpec = AlisioMotion.standard(),
                            fadeOutSpec = AlisioMotion.exit()
                        ),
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
 * La tarjeta de una isla nueva en la revisión, con sus apps y su isla de origen. Si el nombre escrito
 * es el de una isla que ya existe (sin mirar mayúsculas ni tildes, como `reviewedPlan`), lo dice:
 * crearla junta sus apps con esa isla.
 */
@Composable
private fun NewIslandSlot(
    proposed: String,
    typed: String,
    members: List<ReviewRow>,
    islands: List<SortIsland>,
    names: Map<ZoneId, String>,
    chosen: Set<String>,
    decision: IslandDecision,
    onRename: (String) -> Unit,
    onToggle: (String) -> Unit,
    onDecide: (IslandDecision) -> Unit,
    modifier: Modifier = Modifier
) {
    val name = typed.ifBlank { proposed }
    val joins =
        islands.firstOrNull { normalize(it.name) == normalize(name) }?.let { names[it.id] ?: it.name }
    NewIslandCard(
        name = typed,
        members =
            members.map { row ->
                NewIslandMember(
                    key = row.key,
                    label = row.app.label,
                    icon = row.app.icon,
                    from = names[row.from] ?: zoneName(row.from, null),
                    checked = row.key in chosen
                )
            },
        decision = decision,
        joins = joins,
        onRename = onRename,
        onToggle = onToggle,
        onDecide = onDecide,
        modifier = modifier.padding(bottom = 8.dp)
    )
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
