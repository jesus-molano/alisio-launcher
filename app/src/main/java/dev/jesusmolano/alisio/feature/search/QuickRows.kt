package dev.jesusmolano.alisio.feature.search

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.apps.Removal
import dev.jesusmolano.alisio.core.clip.ClipContent
import dev.jesusmolano.alisio.core.extras.ClockCommand
import dev.jesusmolano.alisio.core.people.Channel
import dev.jesusmolano.alisio.core.search.AppVerb
import dev.jesusmolano.alisio.feature.people.ChannelButton
import dev.jesusmolano.alisio.ui.components.ItemRow
import dev.jesusmolano.alisio.ui.components.RoundIconButton
import dev.jesusmolano.alisio.ui.theme.AlisioTokens

/**
 * Lo que dice TalkBack de la fila de Enter (su marca ↵ es solo un dibujo); `null` en las demás. No
 * dice el verbo: lo dice la propia fila (su onClickLabel o su subtítulo).
 */
@Composable
internal fun enterState(enter: Boolean = true): String? =
    if (enter) stringResource(R.string.search_enter_target) else null

/**
 * La fila de lo que lo escrito pide hacer (alarma, nota, orden, evento). Es un resultado único: no
 * lleva etiqueta de grupo. Solo un evento débil o una búsqueda de música que se llama como el mejor
 * resultado («play store») llegan aquí sin [enter] (ver [SearchState.quickFirst]).
 */
internal fun LazyListScope.quickRow(
    quick: Quick,
    onQuick: (Quick) -> Unit,
    onMusicIn: (Quick.MusicSearch, MusicDestination) -> Unit,
    enter: Boolean = true,
    dial: DialHandlers? = null
) {
    item(key = "quick") {
        val context = LocalContext.current
        when (quick) {
            is Quick.Clock -> {
                val alarm = quick.command is ClockCommand.Alarm
                ItemRow(
                    title =
                        AnnotatedString(
                            stringResource(
                                if (alarm) R.string.search_alarm_title else R.string.search_timer_title,
                                context.clockValue(quick.command)
                            )
                        ),
                    leadingIcon = if (alarm) R.drawable.ic_alarm else R.drawable.ic_timer,
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )
            }

            is Quick.Note ->
                ItemRow(
                    title = AnnotatedString(quick.text),
                    leadingIcon = R.drawable.ic_note,
                    // Lo que hará, porque el título es la nota misma.
                    subtitle = stringResource(R.string.note_add),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )

            is Quick.Music ->
                ItemRow(
                    title = AnnotatedString(stringResource(R.string.search_music_title, quick.app.label)),
                    icon = quick.app.icon,
                    subtitle = stringResource(R.string.search_music_hint),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )

            is Quick.Phone -> {
                val resources = LocalResources.current
                ItemRow(
                    title = AnnotatedString(resources.phoneTitle(quick.command)),
                    leadingIcon = phoneIcon(quick.command),
                    subtitle = resources.phoneHint(quick.command),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )
            }

            is Quick.Agenda -> AgendaRow(quick, enter = enter, onClick = { onQuick(quick) })

            is Quick.Answer -> AnswerRow(quick, onClick = { onQuick(quick) })

            is Quick.MusicSearch ->
                MusicSearchRow(quick, enter = enter, onPlay = { onQuick(quick) }, onSearchIn = { onMusicIn(quick, it) })

            is Quick.AppAction -> {
                val app = quick.app
                val uninstall = quick.verb == AppVerb.UNINSTALL
                ItemRow(
                    title =
                        AnnotatedString(
                            stringResource(
                                when {
                                    !uninstall -> R.string.search_app_info

                                    // De una app del sistema solo se quitan las actualizaciones, como en el Interior.
                                    app.removal == Removal.UPDATES -> R.string.search_app_uninstall_updates

                                    else -> R.string.search_app_uninstall
                                },
                                app.label
                            )
                        ),
                    icon = app.icon,
                    subtitle =
                        stringResource(
                            if (uninstall) R.string.appmenu_uninstall_hint else R.string.search_app_info_hint
                        ),
                    enterTarget = true,
                    stateDescription = enterState(),
                    onClick = { onQuick(quick) }
                )
            }

            is Quick.Dial -> DialRow(quick, dial, onCall = { onQuick(quick) })
        }
    }
}

/**
 * Lo que hace falta para las acciones de un teléfono escrito, además de llamar (que es Enter).
 *
 * @param whatsappDigits las cifras para `wa.me`, o `null` sin WhatsApp o sin prefijo de país seguro
 *   (`internationalDigits`): entonces no sale su botón, como con un teléfono copiado.
 */
internal class DialHandlers(
    val whatsappDigits: (ClipContent.Phone) -> String?,
    val whatsappIcon: Bitmap?,
    val onSms: (ClipContent.Phone) -> Unit,
    val onWhatsapp: (String) -> Unit,
    val onAddContact: (ClipContent.Phone) -> Unit
)

/**
 * La fila de un teléfono escrito: «Llamar al …» con Enter (abre el marcador) y, a la derecha, SMS,
 * WhatsApp si se puede y, si no es de nadie de la agenda, añadirlo a contactos. Si es de una sola
 * persona, el subtítulo dice de quién; su fila sale además en Personas.
 */
@Composable
private fun DialRow(quick: Quick.Dial, dial: DialHandlers?, onCall: () -> Unit) {
    val phone = quick.phone
    val digits = dial?.whatsappDigits?.invoke(phone)
    ItemRow(
        title = AnnotatedString(stringResource(R.string.search_clip_phone, phone.text.trim())),
        leadingIcon = R.drawable.ic_channel_call,
        subtitle = quick.owner?.let { stringResource(R.string.search_dial_owner, it.name) },
        enterTarget = true,
        stateDescription = enterState(),
        onClickLabel = stringResource(R.string.search_do_call),
        onClick = onCall,
        actions =
            dial?.let { handlers ->
                {
                    if (digits != null) {
                        ChannelButton(
                            channel = Channel.WHATSAPP_CHAT,
                            personName = phone.text.trim(),
                            onClick = { handlers.onWhatsapp(digits) },
                            whatsappIcon = handlers.whatsappIcon
                        )
                        RoundIconButton(
                            R.drawable.ic_channel_sms,
                            stringResource(R.string.channel_sms_to, phone.text.trim()),
                            AlisioTokens.TextSecondary,
                            { handlers.onSms(phone) }
                        )
                    } else {
                        RoundIconButton(
                            R.drawable.ic_channel_sms,
                            stringResource(R.string.channel_sms_to, phone.text.trim()),
                            AlisioTokens.TextSecondary,
                            { handlers.onSms(phone) }
                        )
                        if (quick.owners.isEmpty()) {
                            RoundIconButton(
                                R.drawable.ic_add,
                                stringResource(R.string.search_dial_add_contact, phone.text.trim()),
                                AlisioTokens.TextSecondary,
                                { handlers.onAddContact(phone) }
                            )
                        }
                    }
                }
            }
    )
}

/**
 * La fila de una respuesta al momento, como la del cálculo: la cifra en `Numeral`, lo escrito (o de
 * dónde sale) en secundario y Enter copia. La usa también el ejemplo de los ajustes.
 *
 * @param enter lleva la marca de Enter; sin ella, en el ejemplo de los ajustes, donde no hay teclado.
 */
@Composable
internal fun AnswerRow(quick: Quick.Answer, onClick: () -> Unit, enter: Boolean = true) {
    val context = LocalContext.current
    val text = context.answerText(quick.answer, quick.query)
    ItemRow(
        title = AnnotatedString(text.title),
        leadingIcon = text.icon,
        subtitle = text.subtitle,
        enterTarget = enter,
        stateDescription = enterState(enter),
        numeral = true,
        onClickLabel = stringResource(R.string.search_do_copy),
        onClick = onClick
    )
}

/**
 * La fila de un evento o una alarma con nombre. Sin [enter] es un evento débil que ha cedido Enter a
 * otro resultado: sale igual, pero sin la marca. La usa también la vista previa de los ajustes.
 */
@Composable
internal fun AgendaRow(quick: Quick.Agenda, enter: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    ItemRow(
        title = AnnotatedString(context.agendaTitle(quick.command)),
        leadingIcon = agendaIcon(quick.command),
        subtitle = context.agendaSubtitle(quick.command, quick.now),
        enterTarget = enter,
        stateDescription = enterState(enter),
        onClick = onClick
    )
}

/** La hora de una alarma ([timeText]) o la duración de un temporizador («1 h 30 min»), para enseñarla. */
internal fun Context.clockValue(command: ClockCommand): String = when (command) {
    is ClockCommand.Alarm -> timeText(command.hour, command.minute)

    is ClockCommand.Timer -> {
        val hours = command.seconds / 3600
        val minutes = command.seconds % 3600 / 60
        val seconds = command.seconds % 60
        listOfNotNull(
            hours.takeIf { it > 0 }?.let { getString(R.string.duration_hours, it) },
            minutes.takeIf { it > 0 }?.let { getString(R.string.duration_minutes, it) },
            seconds.takeIf { it > 0 }?.let { getString(R.string.duration_seconds, it) }
        ).joinToString(" ")
    }
}
