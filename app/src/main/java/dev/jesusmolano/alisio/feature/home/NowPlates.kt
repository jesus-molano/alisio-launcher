package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import dev.jesusmolano.alisio.ui.theme.cristalPlate

/**
 * Placa de Ahora: una sola sugerencia con su motivo. Tocarla abre la app; el aspa la oculta seis
 * horas (la app, con cualquier regla), y al tercer descarte no vuelve a salir. No lleva la palabra
 * «Ahora» a la vista: va en lo que lee TalkBack. Con [enabled] apagado no atiende toques.
 */
@Composable
internal fun NowCard(
    suggestion: NowSuggestion,
    app: AppEntry?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onExplain: (() -> Unit)? = null,
    art: Bitmap? = null,
    enabled: Boolean = true,
    personName: String? = null,
    personPhoto: Bitmap? = null,
    foodAppLabel: String? = null,
    secondaryAction: (@Composable () -> Unit)? = null
) {
    // La hora compartida avanza cada minuto: el «hace cuánto» no se queda parado.
    val nowMillis = rememberNow().toInstant().toEpochMilli()
    val reason =
        when (suggestion.rule) {
            NowRule.NEW_VERSION -> {
                val minutes = ((nowMillis - suggestion.since) / 60_000L).coerceAtLeast(0)
                if (minutes < 60) {
                    stringResource(R.string.now_reason_new_version_minutes, minutes.toInt())
                } else {
                    stringResource(R.string.now_reason_new_version_hours, (minutes / 60).toInt())
                }
            }

            NowRule.BLUETOOTH -> stringResource(R.string.now_reason_bluetooth, suggestion.device.orEmpty())

            // Con los auriculares recién puestos el motivo es la conexión, no la costumbre.
            NowRule.MUSIC ->
                suggestion.device?.let { stringResource(R.string.now_reason_bluetooth, it) }
                    ?: stringResource(R.string.now_reason_music)

            NowRule.HABIT -> stringResource(R.string.now_reason_habit)

            NowRule.PLACE -> stringResource(R.string.now_reason_place)

            NowRule.NEARBY -> nearbyReason(suggestion, foodAppLabel)

            NowRule.CALL_BACK -> callBackReason(suggestion, nowMillis)
        }
    NowPlate(
        // La carátula de lo último que sonó, como en el reproductor: se reconoce qué se va a reanudar.
        // Una persona lleva su foto o sus iniciales; lo que no es una app, el icono de la que lo abre
        // (el mapa) o, sin ella, un dibujo.
        icon = {
            val bitmap = art ?: app?.icon
            when {
                suggestion.rule == NowRule.CALL_BACK ->
                    Avatar(personName.orEmpty(), AlisioTokens.IconSlot, photo = personPhoto)

                bitmap != null -> AppIcon(bitmap, AlisioTokens.IconSlot)

                else -> VectorTileIcon(R.drawable.ic_place, size = AlisioTokens.IconSlot)
            }
        },
        title = nowTitle(suggestion, app, personName),
        reason = reason,
        onOpen = onOpen,
        onLongPress = onExplain,
        modifier = modifier,
        enabled = enabled
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            secondaryAction?.invoke()
            RoundIconButton(
                R.drawable.ic_close,
                stringResource(R.string.now_dismiss),
                LocalHomePlate.current.secondary,
                onDismiss,
                iconSize = AlisioTokens.PlateIconSize,
                enabled = enabled
            )
        }
    }
}

/** El título de la placa de Ahora: el nombre de la app, «Reanudar …» o lo que propone si no es una app. */
@Composable
internal fun nowTitle(suggestion: NowSuggestion, app: AppEntry?, personName: String?): String = when (suggestion.rule) {
    NowRule.MUSIC -> stringResource(R.string.now_music_title, app?.label.orEmpty())

    NowRule.CALL_BACK -> stringResource(R.string.now_call_back_title, personName ?: suggestion.number.orEmpty())

    NowRule.NEARBY ->
        stringResource(
            if (suggestion.appKey == NearbyKind.FUEL.id) R.string.now_nearby_fuel else R.string.now_nearby_food
        )

    else -> app?.label.orEmpty()
}

/**
 * El motivo de un sitio cercano: su nombre y a cuánto está («La Tasca, a 250 m») o, sin uno conocido,
 * que se busca en el mapa.
 */
@Composable
private fun nearbyReason(suggestion: NowSuggestion, foodAppLabel: String?): String {
    val spot = suggestion.spot
    if (spot != null) return stringResource(R.string.now_nearby_spot, spot.name, spot.meters)
    if (suggestion.appKey == NearbyKind.FOOD.id && !foodAppLabel.isNullOrBlank()) {
        return stringResource(R.string.now_nearby_food_or_delivery, foodAppLabel)
    }
    return stringResource(R.string.now_nearby_search)
}

/** El motivo de devolver una llamada: cuántas perdidas y hace cuánto la última («Llamada perdida · hace 20 min»). */
@Composable
private fun callBackReason(suggestion: NowSuggestion, nowMillis: Long): String {
    val count = suggestion.evidence.coerceAtLeast(1)
    val minutes = ((nowMillis - suggestion.since) / 60_000L).coerceAtLeast(0).toInt()
    val ago =
        if (minutes < 60) {
            stringResource(R.string.now_call_back_minutes, minutes)
        } else {
            stringResource(R.string.now_call_back_hours, minutes / 60)
        }
    return pluralStringResource(R.plurals.now_call_back_missed, count, count) +
        stringResource(R.string.list_separator) + ago
}

/**
 * Ahora en vivo (docs/IDEAS.md §2.7): lo que está en curso en otra app, con su título y su motivo
 * («En curso · Maps»). La cuenta atrás avanza con el minuto compartido, sin un bucle propio. Como
 * toda placa de Ahora, la X la oculta ([onDismiss]) y mantenerla abre el porqué ([onExplain]).
 */
@Composable
internal fun LiveCard(
    live: LiveNow,
    appLabel: String,
    icon: Bitmap?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
    onExplain: (() -> Unit)? = null
) {
    val nowMillis = rememberNow().toInstant().toEpochMilli()
    val detail =
        live.countdownTo?.let { until ->
            val minutes = ((until - nowMillis + 59_999L) / 60_000L).coerceAtLeast(0).toInt()
            pluralStringResource(R.plurals.now_live_left, minutes, minutes)
        } ?: live.text
    val reason = listOfNotNull(stringResource(R.string.now_live_reason, appLabel), detail)
        .joinToString(stringResource(R.string.list_separator))
    NowPlate(
        icon = {
            if (icon !=
                null
            ) {
                AppIcon(icon, AlisioTokens.IconSlot)
            } else {
                VectorTileIcon(R.drawable.ic_schedule, size = AlisioTokens.IconSlot)
            }
        },
        title = live.title,
        reason = reason,
        onOpen = onOpen,
        modifier = modifier,
        onLongPress = onExplain
    ) { onDismiss?.let { DismissButton(R.string.now_live_dismiss, it) } }
}

/**
 * Mensaje pendiente en el sitio de Ahora: quién escribe, la app y el mensaje en una línea.
 * Tocarla abre la conversación; × la descarta hasta que llegue otro mensaje; mantenerla explica por
 * qué sale.
 *
 * @param avatar la foto del remitente; sin ella, [appIcon] o, sin nada, sus iniciales.
 * @param onExplain mantenerla abre la hoja del porqué, como en las demás placas de Ahora.
 */
@Composable
internal fun MessageCard(
    title: String,
    appLabel: String,
    text: String?,
    avatar: Bitmap?,
    appIcon: Bitmap?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onExplain: (() -> Unit)? = null
) {
    val reason = listOfNotNull(appLabel, text).joinToString(stringResource(R.string.list_separator))
    NowPlate(
        icon = {
            when {
                avatar == null && appIcon != null -> AppIcon(appIcon, AlisioTokens.IconSlot)

                // La foto o, sin foto ni icono de la app, las iniciales de quien escribe.
                else -> Avatar(title, AlisioTokens.IconSlot, photo = avatar)
            }
        },
        title = title,
        reason = reason,
        onOpen = onOpen,
        modifier = modifier,
        onLongPress = onExplain
    ) {
        RoundIconButton(
            R.drawable.ic_close,
            stringResource(R.string.reply_dismiss),
            LocalHomePlate.current.secondary,
            onDismiss,
            iconSize = AlisioTokens.PlateIconSize
        )
    }
}

/**
 * La placa de Ahora: icono, título y motivo, y al final lo que haga falta (descartar). Mantenerla
 * explica por qué sale, si se puede ([onLongPress]); para TalkBack es una acción con nombre.
 */
@Composable
internal fun NowPlate(
    icon: @Composable () -> Unit,
    title: String,
    reason: String,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onLongPress: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    val shape = AlisioTokens.CardShape
    Column(
        modifier
            .fillMaxWidth()
            .cristalPlate(shape, LocalHomePlate.current.fill)
    ) {
        val spoken = stringResource(R.string.now_description, title, reason)
        NowPlateRow(icon, onOpen, onLongPress, enabled, onClickLabel = null, trailing) {
            val titleText = @Composable { textModifier: Modifier ->
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AlisioTokens.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = textModifier
                )
            }
            val reasonText = @Composable { textModifier: Modifier ->
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalHomePlate.current.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = textModifier
                )
            }
            val semantics = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }
            // Compacta: el motivo sigue al título en la misma línea, y la placa cabe en 48 dp.
            if (LocalHomePlate.current.compact) {
                Row(semantics, horizontalArrangement = Arrangement.spacedBy(AlisioTokens.ControlPadding)) {
                    titleText(Modifier.weight(1f, fill = false).alignByBaseline())
                    reasonText(Modifier.weight(1f, fill = false).alignByBaseline())
                }
            } else {
                Column(semantics) {
                    titleText(Modifier)
                    reasonText(Modifier)
                }
            }
        }
    }
}

/**
 * La misma placa con un solo texto de hasta [maxLines] renglones en lugar de título y motivo, como
 * Tu día, que ocupa el sitio de Ahora: comparten material, alto y espaciado con [NowPlate].
 *
 * @param spoken lo que lee TalkBack en lugar de [text].
 * @param onClickLabel lo que hace el toque, para TalkBack.
 */
@Composable
internal fun NowTextPlate(
    icon: @Composable () -> Unit,
    text: String,
    spoken: String,
    maxLines: Int,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onClickLabel: String? = null,
    onLongPress: (() -> Unit)? = null,
    enabled: Boolean = true,
    trailing: @Composable () -> Unit = {}
) {
    val shape = AlisioTokens.CardShape
    Column(
        modifier
            .fillMaxWidth()
            .cristalPlate(shape, LocalHomePlate.current.fill)
    ) {
        NowPlateRow(icon, onOpen, onLongPress, enabled, onClickLabel, trailing) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = AlisioTokens.Text,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = spoken }
            )
        }
    }
}

/** La fila tocable de [NowPlate] y [NowTextPlate]: icono, [body] y lo de detrás. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NowPlateRow(
    icon: @Composable () -> Unit,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    enabled: Boolean,
    onClickLabel: String?,
    trailing: @Composable () -> Unit,
    body: @Composable RowScope.() -> Unit
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = LocalHomePlate.current.rowMinHeight)
                .combinedClickable(
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = onClickLabel,
                    onLongClickLabel = stringResource(R.string.now_why),
                    onLongClick = onLongPress,
                    onClick = onOpen
                )
                .padding(LocalHomePlate.current.rowPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(AlisioTokens.IconGap))
        body()
        trailing()
    }
}
