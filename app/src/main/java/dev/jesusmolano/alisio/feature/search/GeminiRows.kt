package dev.jesusmolano.alisio.feature.search

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.ai.NanoFailure
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.data.apps.AppEntry
import dev.jesusmolano.alisio.data.contacts.ContactPhotos
import dev.jesusmolano.alisio.data.contacts.Person
import dev.jesusmolano.alisio.feature.people.carriesText
import dev.jesusmolano.alisio.feature.people.rememberContactPhoto
import dev.jesusmolano.alisio.ui.components.Chip
import dev.jesusmolano.alisio.ui.components.GeminiMark
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.Note
import dev.jesusmolano.alisio.ui.theme.AlisioMotion
import dev.jesusmolano.alisio.ui.theme.AlisioTokens
import java.util.Date

private val ProgressSize = 20.dp

/**
 * La oferta de entender lo escrito como una orden: «Entender con Gemini». Nunca es la fila de
 * Enter: Nano solo trabaja con un toque.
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
 * o sin nadie o nada con ese nombre, lo dice; si falla, el motivo y «Reintentar».
 * TalkBack anuncia el cambio (región viva), porque llega sin que se toque nada.
 */
@Composable
internal fun GeminiIntentRow(
    reply: IntentReply,
    handlers: IntentHandlers,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = reply,
        contentKey = { it::class },
        transitionSpec = {
            AlisioMotion.contentChange() using SizeTransform(clip = false) { _, _ -> AlisioMotion.standard() }
        },
        modifier = modifier,
        label = "gemini-intent"
    ) { shown ->
        val action = (shown as? IntentReply.Done)?.action
        val needsContacts =
            !handlers.contactsGranted && (action is IntentAction.Call || action is IntentAction.Message)
        when {
            action is IntentAction.Agenda ->
                Understood(Modifier) {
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
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    onClick = handlers.onAskContacts
                )

            action is IntentAction.Call && action.people.isNotEmpty() ->
                Understood(Modifier) {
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
                Understood(Modifier) {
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
                Understood(Modifier) {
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
                GeminiCard(shown.query, Modifier) {
                    when (shown) {
                        is IntentReply.Loading -> GeminiThinking()

                        is IntentReply.Done -> {
                            Text(
                                when (action) {
                                    is IntentAction.Call -> stringResource(
                                        R.string.search_gemini_no_person,
                                        action.name
                                    )

                                    is IntentAction.Message -> stringResource(
                                        R.string.search_gemini_no_person,
                                        action.name
                                    )

                                    is IntentAction.OpenApp -> stringResource(
                                        R.string.search_gemini_no_app,
                                        action.name
                                    )

                                    else -> stringResource(R.string.search_gemini_not_understood)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = AlisioTokens.Text
                            )
                            Spacer(Modifier.size(AlisioTokens.TightGap))
                        }

                        is IntentReply.Failed -> GeminiFailure(shown.reason, onRetry)
                    }
                }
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

/**
 * El marco de una tarjeta de Gemini: el icono, [title] en secundario y debajo [content].
 *
 * @param framed sin marco no pinta su relleno ni su forma: va dentro de otra tesela (el ejemplo de
 *   Ajustes), que ya lleva el suyo, y sus márgenes se alinean con las filas.
 */
@Composable
private fun GeminiCard(
    title: String,
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .then(
                if (framed) {
                    // Con el margen de la lista, el contenido cae en el filo, como el de las filas. Abajo
                    // basta [InlineGap]: el final es una fila de chips, cuyo toque de 48 dp añade 4 dp, o
                    // un texto con [TightGap] detrás; así los dos casos acaban a 12 dp, como arriba.
                    Modifier
                        .padding(vertical = AlisioTokens.TightGap)
                        .background(AlisioTokens.Fill, AlisioTokens.CardShape)
                        .padding(
                            start = AlisioTokens.Outset,
                            end = AlisioTokens.Outset,
                            top = AlisioTokens.Outset,
                            bottom = AlisioTokens.InlineGap
                        )
                } else {
                    Modifier.padding(horizontal = AlisioTokens.Outset, vertical = AlisioTokens.TightGap)
                }
            )
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GeminiMark()
            Spacer(Modifier.width(AlisioTokens.InlineGap))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = AlisioTokens.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.size(AlisioTokens.LabelGap))
        content()
    }
}

/** La rueda de «Gemini está pensando…». También la usa la hoja de una nota del Inicio. */
@Composable
internal fun GeminiThinking() {
    Row(Modifier.padding(bottom = AlisioTokens.TightGap), verticalAlignment = Alignment.CenterVertically) {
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

/**
 * Abre Ajustes → Gemini desde la barra, el Inicio o Zonas. La pone MainActivity, que es quien sabe
 * cerrar la barra y abrir los ajustes; `null` donde no hay a dónde ir (las miniaturas de Ajustes).
 */
val LocalOpenGeminiSettings = compositionLocalOf<(() -> Unit)?> { null }

/**
 * «Gemini no ha respondido», el motivo y «Reintentar». También la usan las hojas de Gemini de una nota
 * del Inicio y de Zonas.
 *
 * @param onOpenSettings con el modelo sin preparar, el chip «Ajustes de Gemini» lleva a donde se baja;
 *   una hoja lo envuelve para cerrarse antes, porque quedaría encima de los ajustes.
 */
@Composable
internal fun GeminiFailure(
    reason: NanoFailure,
    onRetry: () -> Unit,
    onOpenSettings: (() -> Unit)? = LocalOpenGeminiSettings.current
) {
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
                    NanoFailure.BACKGROUND -> R.string.settings_gemini_reason_background
                    NanoFailure.OTHER -> R.string.search_gemini_other
                }
            )
        },
        style = MaterialTheme.typography.bodySmall,
        color = AlisioTokens.TextSecondary
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(AlisioTokens.InlineGap)) {
        Chip(stringResource(R.string.search_gemini_retry), icon = R.drawable.ic_refresh, onClick = onRetry)
        // Sin el modelo, «Míralo en Ajustes» no decía dónde: el chip lleva a la página de Gemini.
        if (reason == NanoFailure.NOT_READY && onOpenSettings != null) {
            Chip(
                stringResource(R.string.search_gemini_settings),
                icon = R.drawable.ic_settings,
                onClick = onOpenSettings
            )
        }
    }
}
