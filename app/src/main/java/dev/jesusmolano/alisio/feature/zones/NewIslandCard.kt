package dev.jesusmolano.alisio.feature.zones

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.selectedTile
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/** Lo decidido sobre una isla nueva en la revisión: vienen marcadas de serie y un único «Aplicar» crea las activas. */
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

// El margen interior de la tarjeta, igual al de las filas: el nombre y los iconos caen en el mismo filo.
private val CardInset = 12.dp

/**
 * Tarjeta simplificada de una isla nueva propuesta por Gemini: un único interruptor/casilla «Crear
 * esta isla» (marcada de serie) y el nombre alineado a 12 dp con sus apps. Ya no pide doble
 * confirmación antes de «Aplicar».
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
    val checkedCount = members.count { it.checked }
    val creating = decision != IslandDecision.SKIP
    val description = pluralStringResource(R.plurals.zones_gemini_island_description, checkedCount, shown, checkedCount)
    val fill = if (sample) Color.Transparent else AlisioTokens.Fill
    Column(
        modifier
            .fillMaxWidth()
            .islandPlate(AlisioTokens.CardShape, fill)
            .selectedTile(creating && !sample && checkedCount > 0 && name.isNotBlank(), AlisioTokens.CardShape)
            .then(
                if (sample) {
                    Modifier.clearAndSetSemantics {}
                } else {
                    Modifier.semantics {
                        contentDescription = description
                        heading()
                    }
                }
            )
            .padding(vertical = 8.dp)
    ) {
        // Campo alineado al mismo filo de 12 dp que las filas de dentro.
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = AlisioTokens.MinTouch)
                .padding(horizontal = CardInset),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val nameHint = stringResource(R.string.zones_gemini_new_name)
            BasicTextField(
                value = name,
                onValueChange = onRename,
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = AlisioTokens.Text),
                cursorBrush = SolidColor(AlisioTokens.Accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f).semantics { contentDescription = nameHint },
                decorationBox = { inner ->
                    if (name.isEmpty()) {
                        Text(
                            text = nameHint,
                            style = MaterialTheme.typography.headlineSmall,
                            color = AlisioTokens.TextTertiary,
                            maxLines = 1
                        )
                    }
                    inner()
                }
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                painter = painterResource(R.drawable.ic_edit),
                contentDescription = null,
                tint = AlisioTokens.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        ItemRow(
            title = AnnotatedString(stringResource(R.string.zones_gemini_create_toggle)),
            subtitle =
                joins?.let { stringResource(R.string.zones_gemini_joins, it) }
                    ?: pluralStringResource(R.plurals.zones_gemini_apps, checkedCount, checkedCount),
            selected = creating,
            multiple = true,
            enabled = !sample,
            onClick = { onDecide(if (creating) IslandDecision.SKIP else IslandDecision.CREATE) }
        )
        AnimatedVisibility(
            visible = creating,
            enter = fadeIn(AlisioMotion.standard()) + expandVertically(AlisioMotion.standard()),
            exit = fadeOut(AlisioMotion.exit()) + shrinkVertically(AlisioMotion.exit())
        ) {
            Column {
                members.forEach { member ->
                    ItemRow(
                        title = AnnotatedString(member.label),
                        icon = member.icon,
                        leadingIcon = if (member.icon == null) R.drawable.ic_apps else null,
                        subtitle = stringResource(R.string.zones_gemini_from, member.from),
                        selected = member.checked,
                        multiple = true,
                        enabled = !sample,
                        onClick = { onToggle(member.key) }
                    )
                }
            }
        }
    }
}
