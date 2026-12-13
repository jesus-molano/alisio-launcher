package dev.jesusmolano.alisio.feature.home

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.now.NearbyKind
import dev.jesusmolano.alisio.core.now.NowRule
import dev.jesusmolano.alisio.core.now.NowSuggestion
import dev.jesusmolano.alisio.data.ai.ReplySuggestion
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.media.LiveNow
import dev.jesusmolano.alisio.feature.search.LocalNanoQuotaUntil
import dev.jesusmolano.alisio.ui.components.AppIcon
import dev.jesusmolano.alisio.ui.components.Avatar
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ChipLine
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.components.VectorTileIcon
import dev.jesusmolano.alisio.ui.components.rememberNow
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import dev.jesusmolano.alisio.ui.theme.LocalHomePlate
import java.util.Date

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
    personPhoto: Bitmap? = null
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

            NowRule.NEARBY -> nearbyReason(suggestion)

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
private fun nearbyReason(suggestion: NowSuggestion): String {
    val spot = suggestion.spot ?: return stringResource(R.string.now_nearby_search)
    return stringResource(R.string.now_nearby_spot, spot.name, spot.meters)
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
 * Respuesta rápida en el sitio de Ahora: quién escribe, la app y el mensaje en una línea, y debajo
 * las respuestas en chips que se envían con plazo para deshacer. Los chips van en una sola fila que
 * no se desplaza ni salta de línea (DISENO §5): cada uno encoge con puntos suspensivos y TalkBack
 * lee la respuesta entera. Esa fila mide siempre 48 dp, así la placa no cambia de alto mientras dura.
 *
 * Sin [replies], la fila es la de Gemini ([SuggestChip]): «Sugerir respuestas», mientras piensa, o
 * por qué no ha dado ninguna; al llegar, sus respuestas ocupan la misma fila sin mover el pie.
 *
 * @param avatar la foto del remitente; sin ella, [appIcon] o, sin nada, sus iniciales.
 * @param suggestion con [replies] vacía, en qué está la petición a Gemini; `null` sin pedir.
 * @param onSuggest pide respuestas a Gemini (también «Reintentar»).
 * @param fromGemini [replies] las ha escrito Gemini, no la app ni Android.
 * @param onExplain mantenerla abre la hoja del porqué, como en las demás placas de Ahora.
 */
@Composable
internal fun MessageCard(
    title: String,
    appLabel: String,
    text: String?,
    replies: List<String>,
    avatar: Bitmap?,
    appIcon: Bitmap?,
    onOpen: () -> Unit,
    onReply: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    suggestion: ReplySuggestion? = null,
    onSuggest: () -> Unit = {},
    fromGemini: Boolean = false,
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
        onLongPress = onExplain,
        below = {
            // Mínimo y no fijo: con la letra grande un chip pasa de 48 dp y no se recorta. El alto sigue
            // estable entre estados porque todos usan el mismo Chip.
            val chipRow =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = AlisioTokens.MinTouch)
                    .padding(horizontal = AlisioTokens.ChipRowInset)
            if (replies.isEmpty()) {
                Row(chipRow, verticalAlignment = Alignment.CenterVertically) { SuggestChip(suggestion, onSuggest) }
            } else {
                val replyDescription =
                    if (fromGemini) R.string.reply_chip_gemini_description else R.string.reply_chip_description
                // Una respuesta a medias no dice qué se enviará: la que no cabe entera se queda fuera.
                ChipLine(chipRow) {
                    replies.forEachIndexed { index, reply ->
                        // Las de Gemini se distinguen de las de la app: ✦ en la primera y TalkBack lo dice
                        // en todas, porque las ha escrito una IA y conviene leerlas antes de enviarlas.
                        Chip(
                            label = reply,
                            icon = R.drawable.ic_auto_awesome.takeIf { fromGemini && index == 0 },
                            contentDescription = stringResource(replyDescription, title, reply),
                            onClick = { onReply(reply) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(AlisioTokens.ChipRowInset))
        }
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
 * La fila de Gemini en [MessageCard]: «Sugerir respuestas» sin pedir; mientras piensa, el mismo chip
 * con la rueda y sin toque; «Reintentar» tras un fallo que se arregla esperando un poco. Si Gemini no
 * ha dado nada que valga o Android lo ha parado por batería, no hay chip (repetir no serviría): un
 * renglón dice por qué, con la hora de la cuota si se sabe ([LocalNanoQuotaUntil]). Ningún estado se
 * atenúa, porque ninguno está desactivado. TalkBack lee los cambios sin mover el foco.
 */
@Composable
private fun RowScope.SuggestChip(suggestion: ReplySuggestion?, onSuggest: () -> Unit) {
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    val quotaUntil = LocalNanoQuotaUntil.current
    val context = LocalContext.current
    // Sin chip: el motivo en un renglón de la misma fila de 48 dp, así la placa no cambia de alto.
    val notice =
        when {
            suggestion is ReplySuggestion.Done -> stringResource(R.string.reply_suggest_none)

            (suggestion as? ReplySuggestion.Failed)?.reason == NanoFailure.QUOTA ->
                if (quotaUntil > System.currentTimeMillis()) {
                    stringResource(
                        R.string.reply_suggest_paused_until,
                        DateFormat.getTimeFormat(context).format(Date(quotaUntil))
                    )
                } else {
                    stringResource(R.string.reply_suggest_paused)
                }

            else -> null
        }
    if (notice != null) {
        Text(
            text = notice,
            style = MaterialTheme.typography.bodyMedium,
            color = LocalHomePlate.current.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = live.weight(1f, fill = false).padding(horizontal = 8.dp)
        )
        return
    }
    val failed = stringResource(R.string.search_gemini_failed)
    val retry = stringResource(R.string.search_gemini_retry)
    when (suggestion) {
        null -> Chip(
            label = stringResource(R.string.reply_suggest),
            icon = R.drawable.ic_auto_awesome,
            onClick = onSuggest,
            modifier = live.weight(1f, fill = false)
        )

        ReplySuggestion.Loading -> Chip(
            label = stringResource(R.string.search_gemini_thinking),
            busy = true,
            onClick = {},
            modifier = live.weight(1f, fill = false)
        )

        else -> Chip(
            label = retry,
            icon = R.drawable.ic_auto_awesome,
            contentDescription = stringResource(R.string.two_sentences, failed, retry),
            onClick = onSuggest,
            modifier = live.weight(1f, fill = false)
        )
    }
}

/**
 * La placa de Ahora: icono, título y motivo, y al final lo que haga falta (descartar). Mantenerla
 * explica por qué sale, si se puede ([onLongPress]); para TalkBack es una acción con nombre.
 *
 * @param below una fila bajo el título, dentro de la placa y fuera de su toque (los chips de
 *   respuesta de [MessageCard]). Sin ella la placa es la de siempre.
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
    below: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    val shape = AlisioTokens.CardShape
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(LocalHomePlate.current.fill, shape)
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
        below?.invoke()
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
            .clip(shape)
            .background(LocalHomePlate.current.fill, shape)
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
