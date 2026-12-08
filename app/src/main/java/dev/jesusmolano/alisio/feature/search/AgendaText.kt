package dev.jesusmolano.alisio.feature.search

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.agenda.AgendaCommand
import dev.jesusmolano.alisio.core.agenda.RelativeDay
import dev.jesusmolano.alisio.core.agenda.isPast
import dev.jesusmolano.alisio.core.agenda.relativeDay
import dev.jesusmolano.alisio.core.agenda.ringsOn
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Calendar

@DrawableRes
internal fun agendaIcon(command: AgendaCommand): Int = when (command) {
    is AgendaCommand.Event -> R.drawable.ic_event
    is AgendaCommand.Alarm -> R.drawable.ic_alarm
}

/** Lo que hará la fila: «Crear evento: Dentista» o «Alarma 7:30 · Gimnasio». */
internal fun Context.agendaTitle(command: AgendaCommand): String = when (command) {
    is AgendaCommand.Event -> getString(R.string.search_event_title, command.title)

    is AgendaCommand.Alarm ->
        if (command.label.isEmpty()) {
            getString(R.string.search_alarm_title, timeText(command.hour, command.minute))
        } else {
            getString(R.string.search_alarm_label_title, timeText(command.hour, command.minute), command.label)
        }
}

/**
 * Cuándo, para comprobarlo de un vistazo antes de Enter: «Mañana, mié 9 dic · 9:00» o «Suena mañana a
 * las 7:30». Un evento que ya ha empezado lo dice, porque se crea igual y no se mueve de día.
 */
internal fun Context.agendaSubtitle(command: AgendaCommand, now: ZonedDateTime): String = when (command) {
    is AgendaCommand.Event -> {
        val day = dayText(command.date, now.toLocalDate())
        val time = command.time
        val whenText =
            if (time == null) {
                getString(R.string.search_event_all_day, day)
            } else {
                "$day · ${timeText(time.hour, time.minute)}"
            }
        if (command.isPast(now)) "$whenText · ${getString(R.string.search_event_past)}" else whenText
    }

    is AgendaCommand.Alarm -> {
        val today = now.toLocalDate()
        // El reloj solo pone la alarma en la próxima vez que llega esa hora: hoy o mañana.
        val day =
            getString(
                if (command.ringsOn(now) == today) R.string.day_today else R.string.day_tomorrow
            )
        getString(R.string.search_alarm_rings, day, timeText(command.hour, command.minute))
    }
}

/** «Mañana, mié 9 dic» cerca de hoy; si no, solo la fecha («Lun 14 dic»). */
private fun Context.dayText(date: LocalDate, today: LocalDate): String {
    val locale = resources.configuration.locales[0]
    // El patrón del sistema trae una coma tras el día de la semana («E, d MMM»); se quita para que el
    // día relativo sea la única coma: «Mañana, mié 9 dic» y no «Mañana, mié, 9 dic».
    val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM").replace(",", "")
    val dateText = DateTimeFormatter.ofPattern(pattern, locale).format(date)
    val relative =
        when (relativeDay(date, today)) {
            RelativeDay.Today -> getString(R.string.day_today)
            RelativeDay.Tomorrow -> getString(R.string.day_tomorrow)
            RelativeDay.DayAfterTomorrow -> getString(R.string.day_after_tomorrow)
            null -> null
        }
    val text = if (relative != null) "$relative, $dateText" else dateText
    return text.replaceFirstChar { it.titlecase(locale) }
}

/**
 * La hora como en el reloj del sistema, en 12 o 24 h: «19:00» o «7:00 p. m.». En 12 h lleva la marca
 * de mañana o tarde, porque de ella depende cuándo suena.
 */
internal fun Context.timeText(hour: Int, minute: Int): String {
    val time =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
    return DateFormat.getTimeFormat(this).format(time.time)
}
