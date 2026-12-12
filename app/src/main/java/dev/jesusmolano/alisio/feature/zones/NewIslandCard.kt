package dev.jesusmolano.alisio.feature.zones

import android.graphics.Bitmap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.PillTextField
import dev.jesusmolano.alisio.ui.components.TextAction
import dev.jesusmolano.alisio.ui.components.TonalButton
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/** Lo decidido sobre una isla nueva en la revisión: todas empiezan sin decidir y solo se crean las aceptadas. */
enum class IslandDecision { PENDING, CREATE, SKIP }

/**
 * Una app de una isla nueva en la revisión.
 *
 * @param from el nombre de la isla en la que está ahora.
 * @param checked va a la isla nueva al crearla.
 */
internal class NewIslandMember(
    val key: String,
    val label: String,
    val icon: Bitmap?,
    val from: String,
    val checked: Boolean
)

// El margen interior de la tarjeta, el mismo que llevan dentro las filas: todo queda alineado.
private val CardInset = 12.dp

/**
 * Una isla nueva que propone Gemini en la revisión de «Ordenar con Gemini», sobre la placa de una isla
 * ([islandPlate]) para que se reconozca como tal. Sin decidir: el nombre en un campo, sus apps con
 * casilla y «Crear isla» o «No». Aceptada: con la marca de elegida y cuántas apps llevará; tocarla la
 * vuelve a abrir. Rechazada: plegada a una línea con «Deshacer».
 *
 * @param name el nombre que se ve, el propuesto o el escrito.
 * @param joins el nombre de la isla existente que se llama igual que [name]: crearla junta sus apps
 *   con esa isla (`reviewedPlan`).
 * @param sample para el ejemplo de Ajustes: sin semántica propia; quien la contiene ya no deja tocarla.
 */
@Composable
internal fun NewIslandCard(
    name: String,
    members: List<NewIslandMember>,
    decision: IslandDecision,
    joins: String?,
    onRename: (String) -> Unit,
    onToggle: (String) -> Unit,
    onDecide: (IslandDecision) -> Unit,
    modifier: Modifier = Modifier,
    sample: Boolean = false
) {
    val shown = name.ifBlank { stringResource(R.string.zones_gemini_new) }
    val checked = members.count { it.checked }
    val description = pluralStringResource(R.plurals.zones_gemini_island_description, checked, shown, checked)
    // En una hoja opaca la placa va en el relleno de siempre; en el ejemplo, que ya lo lleva, sin otro.
    val fill = if (sample) Color.Transparent else AlisioTokens.Fill
    val base =
        modifier
            .fillMaxWidth()
            .clip(AlisioTokens.CardShape)
            .islandPlate(AlisioTokens.CardShape, fill)
            .then(if (sample) Modifier.clearAndSetSemantics {} else Modifier)
    when (decision) {
        IslandDecision.SKIP -> Row(
            base.heightIn(min = AlisioTokens.MinTouch).padding(start = CardInset, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.zones_gemini_skipped, shown),
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            // «Deshacer» a secas no dice de qué isla: TalkBack lee «Deshacer: Viajes».
            val undo = stringResource(R.string.zones_gemini_undo_description, shown)
            TextAction(
                stringResource(R.string.undo),
                onClick = { onDecide(IslandDecision.PENDING) },
                modifier =
                    Modifier.clearAndSetSemantics {
                        contentDescription = undo
                        role = Role.Button
                        onClick {
                            onDecide(IslandDecision.PENDING)
                            true
                        }
                    }
            )
        }

        IslandDecision.CREATE -> {
            val line = pluralStringResource(R.plurals.zones_gemini_will_create, checked, checked)
            Column(
                base
                    .selectedTile(true, AlisioTokens.CardShape)
                    .clickable(
                        enabled = !sample,
                        onClickLabel = stringResource(R.string.zones_gemini_reopen),
                        role = Role.Button
                    ) { onDecide(IslandDecision.PENDING) }
                    .then(if (sample) Modifier else Modifier.semantics { contentDescription = "$description. $line" })
                    .padding(horizontal = CardInset, vertical = 12.dp)
            ) {
                Text(
                    shown,
                    style = MaterialTheme.typography.titleMedium,
                    color = AlisioTokens.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlisioTokens.TextSecondary,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }

        IslandDecision.PENDING -> Column(
            base
                // Como encabezado, TalkBack salta de una isla a otra sin pasar por cada app.
                .then(
                    if (sample) {
                        Modifier
                    } else {
                        Modifier.semantics {
                            contentDescription = description
                            heading()
                        }
                    }
                )
                .padding(vertical = 8.dp)
        ) {
            PillTextField(
                value = name,
                onValueChange = onRename,
                placeholder = stringResource(R.string.zones_gemini_new_name),
                leadingIcon = R.drawable.ic_edit,
                modifier = Modifier.padding(horizontal = CardInset)
            )
            if (joins != null) Note(stringResource(R.string.zones_gemini_joins, joins))
            members.forEach { member ->
                ItemRow(
                    title = AnnotatedString(member.label),
                    icon = member.icon,
                    leadingIcon = if (member.icon == null) R.drawable.ic_apps else null,
                    subtitle = stringResource(R.string.zones_gemini_from, member.from),
                    selected = member.checked,
                    multiple = true,
                    onClick = { onToggle(member.key) }
                )
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = CardInset).padding(top = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // «No» a secas no dice a qué: TalkBack lee «No crear Viajes».
                val skip = stringResource(R.string.zones_gemini_skip_description, shown)
                TextAction(
                    stringResource(R.string.zones_gemini_skip),
                    onClick = { onDecide(IslandDecision.SKIP) },
                    secondary = true,
                    modifier =
                        Modifier.clearAndSetSemantics {
                            contentDescription = skip
                            role = Role.Button
                            onClick {
                                onDecide(IslandDecision.SKIP)
                                true
                            }
                        }
                )
                Spacer(Modifier.width(8.dp))
                TonalButton(
                    text = stringResource(R.string.zones_gemini_create),
                    onClick = { onDecide(IslandDecision.CREATE) },
                    icon = R.drawable.ic_check,
                    enabled = name.isNotBlank() && checked > 0
                )
            }
        }
    }
}
