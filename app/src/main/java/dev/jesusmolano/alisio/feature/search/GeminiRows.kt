package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.GeminiAnswer
import dev.jesusmolano.alisio.core.ai.GeminiTask
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.ai.RewriteResult
import dev.jesusmolano.alisio.core.ai.cleanRewrite
import dev.jesusmolano.alisio.core.ai.cleanTranscript
import dev.jesusmolano.alisio.core.ai.rewriteFits
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.data.ai.GeminiReply
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.feature.people.carriesText
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.components.SectionLabel
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.util.Date
import java.util.Locale

/** El paquete de la app de Gemini: «Seguir en Gemini» lleva la pregunta allí. */
internal const val GEMINI_PACKAGE = "com.google.android.apps.bard"

/**
 * La oferta de la barra: «Responder aquí con Gemini». Nunca es la fila de Enter: Nano gasta batería
 * y, con la búsqueda en internet, lo escrito sale del teléfono, así que solo con un toque.
 */
@Composable
internal fun GeminiOfferRow(geminiIcon: Bitmap?, onAsk: () -> Unit) {
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_gemini_ask)),
        icon = geminiIcon,
        leadingIcon = R.drawable.ic_auto_awesome,
        subtitle = stringResource(R.string.search_gemini_ask_sub),
        onClickLabel = stringResource(R.string.search_do_ask),
        onClick = onAsk
    )
}

/**
 * Todas las ofertas de Gemini para lo escrito en una sola pieza, sin Enter. Con una, su fila de
 * siempre ([GeminiUnderstandRow], [GeminiFindAppsRow] o [GeminiOfferRow]); con varias, el icono de
 * Gemini y un chip por oferta: tres filas seguidas casi iguales tapaban el resto de la barra
 * (criterio 1 del dueño). Una oferta es `null` si no aplica; sin ninguna no pinta nada.
 */
@Composable
internal fun GeminiOffers(
    geminiIcon: Bitmap?,
    onUnderstand: (() -> Unit)?,
    onFindApps: (() -> Unit)?,
    onAsk: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val count = listOfNotNull(onUnderstand, onFindApps, onAsk).size
    if (count == 0) return
    if (count == 1) {
        Box(modifier) {
            when {
                onUnderstand != null -> GeminiUnderstandRow(geminiIcon, onUnderstand)
                onFindApps != null -> GeminiFindAppsRow(geminiIcon, onFindApps)
                onAsk != null -> GeminiOfferRow(geminiIcon, onAsk)
            }
        }
        return
    }
    Column(modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_auto_awesome),
                contentDescription = null,
                tint = AlisioTokens.Accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.search_gemini_offers),
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onUnderstand != null) {
                Chip(
                    stringResource(R.string.search_gemini_chip_understand),
                    contentDescription = stringResource(R.string.search_gemini_understand),
                    onClick = onUnderstand
                )
            }
            if (onFindApps != null) {
                Chip(
                    stringResource(R.string.search_gemini_chip_find_apps),
                    contentDescription = stringResource(R.string.search_gemini_find_apps),
                    onClick = onFindApps
                )
            }
            if (onAsk != null) {
                Chip(
                    stringResource(R.string.search_gemini_chip_ask),
                    contentDescription = stringResource(R.string.search_gemini_ask),
                    onClick = onAsk
                )
            }
        }
    }
}

private val ProgressSize = 20.dp

/**
 * La respuesta de Gemini dentro de la barra: mientras piensa, una línea con su rueda; respondida, el
 * texto entero y de dónde ha leído (si ha buscado en internet), con «Copiar» y «Seguir en Gemini»;
 * si falla, el motivo y «Reintentar».
 * TalkBack la anuncia al cambiar (región viva), porque llega sin que se toque nada.
 *
 * @param title encima de la respuesta: lo preguntado, o «Resumen de lo copiado».
 * @param continueLabel el nombre de la app de Gemini; `null` si no está instalada, y no hay botón.
 */
@Composable
internal fun GeminiAnswerCard(
    reply: GeminiReply,
    title: String,
    continueLabel: String?,
    onRetry: () -> Unit,
    onCopy: (GeminiAnswer) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    GeminiCard(title, modifier) {
        when (reply) {
            is GeminiReply.Loading -> GeminiThinking()

            is GeminiReply.Done -> {
                Text(reply.answer.text, style = MaterialTheme.typography.bodyLarge, color = AlisioTokens.Text)
                if (reply.answer.sources.isNotEmpty()) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.search_gemini_sources, reply.answer.sources.joinToString(" · ")),
                        style = MaterialTheme.typography.bodySmall,
                        color = AlisioTokens.TextTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.search_gemini_copy), icon = R.drawable.ic_content_copy) {
                        onCopy(reply.answer)
                    }
                    if (continueLabel != null) {
                        Chip(
                            stringResource(R.string.search_gemini_continue, continueLabel),
                            icon = R.drawable.ic_open_in_new,
                            onClick = onContinue
                        )
                    }
                }
            }

            is GeminiReply.Failed -> GeminiFailure(reply.reason, onRetry)
        }
    }
}

/**
 * La oferta de entender lo escrito como una orden: «Entender con Gemini». Como [GeminiOfferRow],
 * nunca es la fila de Enter: Nano solo trabaja con un toque.
 */
@Composable
internal fun GeminiUnderstandRow(geminiIcon: Bitmap?, onUnderstand: () -> Unit) {
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_gemini_understand)),
        icon = geminiIcon,
        leadingIcon = R.drawable.ic_auto_awesome,
        subtitle = stringResource(R.string.search_gemini_understand_sub),
        onClickLabel = stringResource(R.string.search_gemini_chip_understand),
        onClick = onUnderstand
    )
}

/**
 * Lo que la fila de una orden entendida necesita de la barra para ejecutarla.
 *
 * @param callChannel por dónde llamar a la persona (el pedido si lo tiene); `null` si no hay cómo.
 * @param messageChannel por dónde escribirle (el pedido si lo tiene, si no su canal de mensaje principal).
 * @param onContact llama o escribe; el texto, si lo hay, va ya en la app de mensajes, sin enviarse.
 */
internal class IntentHandlers(
    val contactsGranted: Boolean,
    val photos: ContactPhotos?,
    val callChannel: (Person, Channel?) -> Channel?,
    val messageChannel: (Person, Channel?) -> Channel?,
    val onAgenda: (Quick.Agenda) -> Unit,
    val onContact: (Person, Channel, String?) -> Unit,
    val onOpenApp: (AppEntry) -> Unit,
    val onAskContacts: () -> Unit
)

/**
 * Lo que Gemini ha entendido de una orden. Entendida, son las filas de siempre sin Enter, con
 * «Entendido por Gemini · revísalo» debajo: la de la agenda ([AgendaRow]), una por persona para
 * llamar o escribir, o una por app. El dueño ve qué, a quién y por dónde antes de tocar; con un
 * nombre ambiguo salen todas las que encajan y elige. Sin Contactos, la fila los pide. Sin acción,
 * o sin nadie o nada con ese nombre, lo dice y ofrece responder ([onAnswer]); si falla, el motivo y
 * «Reintentar». Mientras piensa, la misma tarjeta que una respuesta.
 * TalkBack anuncia el cambio (región viva), porque llega sin que se toque nada.
 *
 * @param onAnswer `null` si «Responder aquí» no se ofrece para lo escrito.
 */
@Composable
internal fun GeminiIntentRow(
    reply: IntentReply,
    handlers: IntentHandlers,
    onRetry: () -> Unit,
    onAnswer: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val action = (reply as? IntentReply.Done)?.action
    val needsContacts =
        !handlers.contactsGranted && (action is IntentAction.Call || action is IntentAction.Message)
    when {
        action is IntentAction.Agenda ->
            Understood(modifier) {
                AgendaRow(action.quick, enter = false, onClick = { handlers.onAgenda(action.quick) })
            }

        needsContacts ->
            // Sin permiso la agenda está vacía: no es que no haya nadie con ese nombre.
            ItemRow(
                title = AnnotatedString(stringResource(R.string.search_gemini_contacts)),
                leadingIcon = R.drawable.ic_contacts,
                subtitle = stringResource(R.string.people_allow_hint),
                subtitleLines = 2,
                onClickLabel = stringResource(R.string.settings_allow),
                modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
                onClick = handlers.onAskContacts
            )

        action is IntentAction.Call && action.people.isNotEmpty() ->
            Understood(modifier) {
                action.people.forEach { person ->
                    val channel = handlers.callChannel(person, action.channel) ?: return@forEach
                    // Sin teléfono, callChannel da su chat de WhatsApp: la fila dice que escribe, no que llama.
                    val title =
                        when (channel) {
                            Channel.CALL -> R.string.search_gemini_call
                            Channel.WHATSAPP_CHAT -> R.string.search_gemini_whatsapp
                            else -> R.string.search_gemini_call_whatsapp
                        }
                    PersonIntentRow(
                        person = person,
                        photos = handlers.photos,
                        title = stringResource(title, person.name),
                        subtitle = person.phone.takeIf { channel == Channel.CALL },
                        clickLabel =
                            stringResource(
                                if (channel ==
                                    Channel.WHATSAPP_CHAT
                                ) {
                                    R.string.search_do_write
                                } else {
                                    R.string.search_do_call
                                }
                            ),
                        onClick = { handlers.onContact(person, channel, null) }
                    )
                }
            }

        action is IntentAction.Message && action.people.isNotEmpty() ->
            Understood(modifier) {
                action.people.forEach { person ->
                    val channel = handlers.messageChannel(person, action.channel) ?: return@forEach
                    val text = action.text.ifBlank { null }
                    val title = if (channel ==
                        Channel.SMS
                    ) {
                        R.string.search_gemini_sms
                    } else {
                        R.string.search_gemini_whatsapp
                    }
                    PersonIntentRow(
                        person = person,
                        photos = handlers.photos,
                        title = stringResource(title, person.name),
                        // El texto entre comillas; si WhatsApp no lo va a llevar, se dice antes del toque.
                        subtitle =
                            text?.let {
                                if (person.carriesText(channel)) {
                                    stringResource(R.string.search_gemini_message_text, it)
                                } else {
                                    stringResource(R.string.search_gemini_message_text_dropped, it)
                                }
                            },
                        clickLabel = stringResource(R.string.search_do_write),
                        onClick = { handlers.onContact(person, channel, text) }
                    )
                }
            }

        action is IntentAction.OpenApp && action.apps.isNotEmpty() ->
            Understood(modifier) {
                action.apps.forEach { app ->
                    ItemRow(
                        title = AnnotatedString(stringResource(R.string.search_gemini_open_app, app.label)),
                        icon = app.icon,
                        onClickLabel = stringResource(R.string.search_do_open),
                        onClick = { handlers.onOpenApp(app) }
                    )
                }
            }

        else ->
            GeminiCard(reply.query, modifier) {
                when (reply) {
                    is IntentReply.Loading -> GeminiThinking()

                    is IntentReply.Done -> {
                        Text(
                            when (action) {
                                is IntentAction.Call -> stringResource(R.string.search_gemini_no_person, action.name)
                                is IntentAction.Message -> stringResource(R.string.search_gemini_no_person, action.name)
                                is IntentAction.OpenApp -> stringResource(R.string.search_gemini_no_app, action.name)
                                else -> stringResource(R.string.search_gemini_not_understood)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = AlisioTokens.Text
                        )
                        if (onAnswer != null) {
                            Chip(
                                stringResource(R.string.search_gemini_ask),
                                icon = R.drawable.ic_auto_awesome,
                                onClick = onAnswer
                            )
                        } else {
                            Spacer(Modifier.size(10.dp))
                        }
                    }

                    is IntentReply.Failed -> GeminiFailure(reply.reason, onRetry)
                }
            }
    }
}

/**
 * La oferta de buscar entre las apps instaladas por lo que hacen: «Buscar apps que sirvan». Como
 * [GeminiOfferRow], nunca es la fila de Enter ni se pide sola: Nano solo trabaja con un toque.
 */
@Composable
internal fun GeminiFindAppsRow(geminiIcon: Bitmap?, onFind: () -> Unit) {
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_gemini_find_apps)),
        icon = geminiIcon,
        leadingIcon = R.drawable.ic_auto_awesome,
        subtitle = stringResource(R.string.search_gemini_find_apps_sub),
        onClickLabel = stringResource(R.string.search_gemini_chip_find_apps),
        onClick = onFind
    )
}

/**
 * Las apps que Gemini propone para lo escrito: el grupo «Apps que sirven» con las filas de app de
 * siempre (abrir y su menú), sin Enter, y debajo «Según Gemini». Sin ninguna, lo dice; si falla, el
 * motivo y «Reintentar»; mientras piensa, la misma tarjeta que una respuesta. TalkBack anuncia el
 * cambio (región viva), porque llega sin que se toque nada.
 *
 * @param query lo escrito: título de la tarjeta mientras piensa o si no sirve ninguna.
 */
@Composable
internal fun GeminiAppsResult(
    reply: AppsReply,
    onOpen: (AppEntry) -> Unit,
    onAppMenu: (AppEntry) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (reply is AppsReply.Done && reply.apps.isNotEmpty()) {
        Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            SectionLabel(stringResource(R.string.search_section_gemini_apps))
            reply.apps.forEach { app ->
                ItemRow(
                    title = AnnotatedString(app.label),
                    icon = app.icon,
                    onClickLabel = stringResource(R.string.search_do_open),
                    onLongClick = { onAppMenu(app) },
                    onLongClickLabel = stringResource(R.string.dock_app_menu),
                    onClick = { onOpen(app) }
                )
            }
            Note(stringResource(R.string.search_gemini_by_gemini))
        }
        return
    }
    GeminiCard(reply.query, modifier) {
        when (reply) {
            is AppsReply.Loading -> GeminiThinking()

            is AppsReply.Done -> {
                Text(
                    stringResource(R.string.search_gemini_no_apps),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AlisioTokens.Text
                )
                Spacer(Modifier.size(10.dp))
            }

            is AppsReply.Failed -> GeminiFailure(reply.reason, onRetry)
        }
    }
}

/** Las filas de lo entendido y, debajo, «Entendido por Gemini · revísalo». */
@Composable
private fun Understood(modifier: Modifier, rows: @Composable ColumnScope.() -> Unit) {
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        rows()
        Note(stringResource(R.string.search_gemini_understood))
    }
}

/** Una persona de una orden: su foto o sus iniciales, como en la búsqueda, y qué hará el toque. */
@Composable
private fun PersonIntentRow(
    person: Person,
    photos: ContactPhotos?,
    title: String,
    subtitle: String?,
    clickLabel: String,
    onClick: () -> Unit
) {
    ItemRow(
        title = AnnotatedString(title),
        icon = rememberContactPhoto(person, photos),
        avatarName = person.name,
        subtitle = subtitle,
        subtitleLines = 2,
        onClickLabel = clickLabel,
        onClick = onClick
    )
}

/** El marco de una tarjeta de Gemini: el icono, [title] en secundario y debajo [content]. */
@Composable
private fun GeminiCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .background(AlisioTokens.Fill, AlisioTokens.CardShape)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_auto_awesome),
                contentDescription = null,
                tint = AlisioTokens.Accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.size(8.dp))
        content()
    }
}

/** La rueda de «Gemini está pensando…». También la usa la hoja de una nota del Inicio. */
@Composable
internal fun GeminiThinking() {
    Row(Modifier.padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(
            modifier = Modifier.size(ProgressSize),
            color = AlisioTokens.Accent,
            strokeWidth = 2.dp
        )
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.search_gemini_thinking),
            style = MaterialTheme.typography.bodyLarge,
            color = AlisioTokens.Text
        )
    }
}

/**
 * Hasta cuándo dura la cuota de Nano (`GeminiNano.quotaUntil`), o 0. La pone MainActivity para que
 * cada fallo QUOTA diga la hora sin pasarla por cada pantalla.
 */
val LocalNanoQuotaUntil = compositionLocalOf { 0L }

/** «Gemini no ha respondido», el motivo y «Reintentar». También la usa la hoja de una nota del Inicio. */
@Composable
internal fun GeminiFailure(reason: NanoFailure, onRetry: () -> Unit) {
    Text(
        stringResource(R.string.search_gemini_failed),
        style = MaterialTheme.typography.bodyLarge,
        color = AlisioTokens.Text
    )
    val quotaUntil = LocalNanoQuotaUntil.current
    // Con la cuota y su plazo conocido, la hora exacta sirve más que «más tarde».
    val quotaTime =
        if (reason == NanoFailure.QUOTA && quotaUntil > System.currentTimeMillis()) {
            DateFormat.getTimeFormat(LocalContext.current).format(Date(quotaUntil))
        } else {
            null
        }
    // Por qué, en lo que le sirve al dueño: esperar, probar luego o recortar lo copiado.
    Text(
        if (quotaTime != null) {
            stringResource(R.string.search_gemini_quota_until, quotaTime)
        } else {
            stringResource(
                when (reason) {
                    NanoFailure.BUSY -> R.string.search_gemini_busy
                    NanoFailure.QUOTA -> R.string.search_gemini_quota
                    NanoFailure.NOT_READY -> R.string.search_gemini_not_ready
                    NanoFailure.TOO_LARGE -> R.string.search_gemini_too_large
                    NanoFailure.NO_ANSWER -> R.string.search_gemini_no_answer
                    NanoFailure.NO_IMAGE -> R.string.search_gemini_no_image
                    NanoFailure.BACKGROUND -> R.string.settings_gemini_reason_background
                    NanoFailure.OTHER -> R.string.search_gemini_other
                }
            )
        },
        style = MaterialTheme.typography.bodySmall,
        color = AlisioTokens.TextTertiary
    )
    // Sin imágenes en este Nano, reintentar daría lo mismo.
    if (reason == NanoFailure.NO_IMAGE) {
        Spacer(Modifier.size(10.dp))
    } else {
        Chip(stringResource(R.string.search_gemini_retry), icon = R.drawable.ic_refresh, onClick = onRetry)
    }
}

/** Un chip de [ClipTools]: su tarea, su texto corto y lo que dice TalkBack, que nombra lo copiado. */
private class ClipTool(val task: GeminiTask, @StringRes val label: Int, @StringRes val description: Int)

private val FixTools =
    listOf(
        ClipTool(GeminiTask.FIX, R.string.search_gemini_fix, R.string.search_gemini_fix_description),
        ClipTool(GeminiTask.TRANSLATE, R.string.search_gemini_translate, R.string.search_gemini_translate_description)
    )
private val RewriteTools =
    listOf(
        ClipTool(GeminiTask.REWRITE_FORMAL, R.string.search_gemini_formal, R.string.search_gemini_formal_description),
        ClipTool(GeminiTask.REWRITE_SHORT, R.string.search_gemini_shorter, R.string.search_gemini_shorter_description)
    )

/**
 * Los chips de Gemini Nano bajo lo copiado (docs/PLAN.md §8, G4g): «Resumir» (solo un texto largo),
 * «Corregir», «Traducir», «Formal» y «Más corto», cada uno en un toque. Pasan a otra línea si no caben:
 * DISENO §5 no admite filas que se desplazan. Por encima del tope de [rewriteFits] solo queda Resumir:
 * la salida de los de arreglar ocupa lo mismo que la entrada, y un chip apagado no sirve de nada.
 *
 * @param fixOnRow la fila de encima ya corrige al tocarla (una frase): el chip «Corregir» repetiría su acción.
 */
@Composable
internal fun ClipTools(
    text: String,
    summarize: Boolean,
    onTask: (GeminiTask) -> Unit,
    modifier: Modifier = Modifier,
    fixOnRow: Boolean = false
) {
    val fits = rewriteFits(GeminiTask.FIX, text)
    val tools = if (fits) (FixTools + RewriteTools).filterNot { fixOnRow && it.task == GeminiTask.FIX } else emptyList()
    if (!summarize && tools.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (summarize) {
            Chip(
                stringResource(R.string.search_gemini_summary_chip),
                contentDescription = stringResource(R.string.search_gemini_summarize)
            ) { onTask(GeminiTask.SUMMARY) }
        }
        tools.forEach { tool ->
            Chip(stringResource(tool.label), contentDescription = stringResource(tool.description)) {
                onTask(tool.task)
            }
        }
    }
}

/**
 * La fila de una imagen copiada (docs/PLAN.md §8, G4o): tocarla describe, y su chip «Sacar el texto».
 * Solo icono, sin miniatura: enseñarla obligaría a leer la imagen al abrir la barra, y Android avisa
 * de cada lectura. La imagen se lee al tocar. Nunca es la fila de Enter: Nano solo trabaja con un toque.
 */
@Composable
internal fun ClipImageRow(onTask: (GeminiTask) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        ItemRow(
            title = AnnotatedString(stringResource(R.string.search_clip_image)),
            leadingIcon = R.drawable.ic_image,
            subtitle = stringResource(R.string.search_clip_image_sub),
            subtitleLines = 2,
            onClickLabel = stringResource(R.string.search_gemini_describe),
            onClick = { onTask(GeminiTask.IMAGE_DESCRIBE) }
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 4.dp)
        ) {
            // «Describir» es el toque en la fila: un chip con lo mismo sobraría.
            Chip(
                stringResource(R.string.search_gemini_read_text),
                contentDescription = stringResource(R.string.search_gemini_read_text_description)
            ) { onTask(GeminiTask.IMAGE_TEXT) }
        }
    }
}

/**
 * Lo que Nano ha visto en la imagen copiada: la descripción, o el texto tal cual (pasado por
 * [cleanTranscript]) con el aviso de que una cifra puede estar mal leída; si no hay texto, lo dice.
 * «Copiar» pone el resultado en el portapapeles. Mientras piensa o si falla, lo de [GeminiAnswerCard].
 */
@Composable
internal fun GeminiImageCard(
    reply: GeminiReply,
    onRetry: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val reading = reply.request.task == GeminiTask.IMAGE_TEXT
    val title =
        stringResource(if (reading) R.string.search_gemini_image_text_title else R.string.search_gemini_image_title)
    GeminiCard(title, modifier) {
        when (reply) {
            is GeminiReply.Loading -> GeminiThinking()

            is GeminiReply.Done -> {
                val text = remember(reply) { if (reading) cleanTranscript(reply.answer.text) else reply.answer.text }
                if (text == null) {
                    Text(
                        stringResource(R.string.search_gemini_no_text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = AlisioTokens.Text,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                } else {
                    Text(text, style = MaterialTheme.typography.bodyLarge, color = AlisioTokens.Text)
                    if (reading) {
                        Spacer(Modifier.size(6.dp))
                        Text(
                            stringResource(R.string.search_gemini_misread),
                            style = MaterialTheme.typography.bodySmall,
                            color = AlisioTokens.TextSecondary
                        )
                    }
                    Chip(stringResource(R.string.search_gemini_copy), icon = R.drawable.ic_content_copy) {
                        onCopy(text)
                    }
                }
            }

            is GeminiReply.Failed -> GeminiFailure(reply.reason, onRetry)
        }
    }
}

/**
 * El título de la tarjeta de lo arreglado: «Corregido», «Versión formal», «Versión más corta» o, al
 * traducir, los dos idiomas: la dirección la decide Nano según en qué idioma esté lo copiado
 * (`rewritePrompt`), así que no se puede decir solo uno.
 *
 * @param language el idioma del sistema; [target], el de `translateTarget`.
 */
@Composable
internal fun rewriteTitle(task: GeminiTask, language: String, target: String): String = when (task) {
    GeminiTask.TRANSLATE -> {
        val shown = LocalResources.current.configuration.locales[0]
        stringResource(
            R.string.search_gemini_translated_title,
            Locale.forLanguageTag(language).getDisplayLanguage(shown),
            Locale.forLanguageTag(target).getDisplayLanguage(shown)
        )
    }

    GeminiTask.REWRITE_FORMAL -> stringResource(R.string.search_gemini_formal_title)

    GeminiTask.REWRITE_SHORT -> stringResource(R.string.search_gemini_shorter_title)

    else -> stringResource(R.string.search_gemini_fixed_title)
}

/**
 * Lo copiado ya arreglado por Nano, con la salida pasada por [cleanRewrite]: el texto y «Copiar»
 * (con el aviso si falta una cifra, un enlace o un correo); «nada que cambiar» sin botón; o, si la
 * salida no vale, «Reintentar» sin la memoria de `GeminiNano.ask` (si no, daría lo mismo). Mientras
 * piensa o si falla, lo de [GeminiAnswerCard].
 *
 * @param onRetry tras un fallo de Nano; [onRetryFresh], tras una salida que no vale.
 */
@Composable
internal fun GeminiRewriteCard(
    reply: GeminiReply,
    title: String,
    onRetry: () -> Unit,
    onRetryFresh: () -> Unit,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    GeminiCard(title, modifier) {
        when (reply) {
            is GeminiReply.Loading -> GeminiThinking()

            is GeminiReply.Done -> {
                val request = reply.request
                val result = remember(reply) { cleanRewrite(request.task, request.input, reply.answer.text) }
                when (result) {
                    is RewriteResult.Ok -> {
                        Text(result.text, style = MaterialTheme.typography.bodyLarge, color = AlisioTokens.Text)
                        if (result.check) {
                            Spacer(Modifier.size(6.dp))
                            Text(
                                stringResource(R.string.search_gemini_check_numbers),
                                style = MaterialTheme.typography.bodySmall,
                                color = AlisioTokens.TextSecondary
                            )
                        }
                        Chip(stringResource(R.string.search_gemini_copy), icon = R.drawable.ic_content_copy) {
                            onCopy(result.text)
                        }
                    }

                    RewriteResult.Unchanged ->
                        Text(
                            stringResource(R.string.search_gemini_no_changes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AlisioTokens.Text,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )

                    RewriteResult.Rejected -> {
                        Text(
                            stringResource(R.string.search_gemini_rewrite_rejected),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AlisioTokens.Text
                        )
                        Chip(
                            stringResource(R.string.search_gemini_retry),
                            icon = R.drawable.ic_refresh,
                            onClick = onRetryFresh
                        )
                    }
                }
            }

            is GeminiReply.Failed -> GeminiFailure(reply.reason, onRetry)
        }
    }
}
