package dev.jesusmolano.alisio.feature.search

import android.content.Context
import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import dev.jesusmolano.alisio.R
import dev.jesusmolano.alisio.core.calc.CurrencyConversion
import dev.jesusmolano.alisio.core.calc.NumberSymbols
import dev.jesusmolano.alisio.core.calc.PercentAnswer
import dev.jesusmolano.alisio.core.calc.UnitConversion
import dev.jesusmolano.alisio.core.calc.answerDecimals
import dev.jesusmolano.alisio.core.calc.currencyDecimals
import dev.jesusmolano.alisio.core.calc.formatNumber
import dev.jesusmolano.alisio.core.time.DaysUntil
import dev.jesusmolano.alisio.core.time.TimeIn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Respuesta al momento de la barra (E7): se calcula sin salir de ella y Enter la copia. Lleva datos,
 * no texto; [answerText] los escribe con el idioma y el formato de hora del sistema.
 */
sealed interface InlineAnswer {
    /** «10 km en millas». */
    class Units(val conversion: UnitConversion) : InlineAnswer

    /** «15% de 80», «80 + 15%». */
    class Percent(val answer: PercentAnswer) : InlineAnswer

    /** «días hasta 25 dic». */
    class Days(val until: DaysUntil) : InlineAnswer

    /** «hora en tokio». */
    class Time(val time: TimeIn) : InlineAnswer

    /** «50 usd en euros», con el día en que el BCE publicó el tipo usado. */
    class Money(val conversion: CurrencyConversion, val date: LocalDate) : InlineAnswer
}

/** Lo que pinta la fila de una respuesta y lo que copia Enter. */
internal class AnswerText(val title: String, val subtitle: String, val copied: String, @param:DrawableRes val icon: Int)

/**
 * Escribe [answer] para su fila. Las cifras llevan el decimal y los miles del idioma, como el cálculo;
 * lo copiado, solo el decimal ([formatNumber]). [query] es lo escrito, que sale en secundario cuando
 * el resultado no dice ya de qué es.
 */
internal fun Context.answerText(answer: InlineAnswer, query: String): AnswerText {
    // Un solo idioma para cifras y fechas: el de la configuración, que es el que usan los textos.
    val locale = resources.configuration.locales[0]
    val symbols = NumberSymbols.of(locale)
    val written = query.trim()
    return when (answer) {
        is InlineAnswer.Units -> {
            val result = answer.conversion.result
            val number = formatNumber(result, symbols, answerDecimals(result))
            AnswerText(
                "${number.shown} ${answer.conversion.to.symbol}",
                written,
                number.copied,
                R.drawable.ic_swap_horiz
            )
        }

        is InlineAnswer.Percent -> {
            val result = answer.answer.result
            val number = formatNumber(result, symbols, answerDecimals(result))
            AnswerText(number.shown, written, number.copied, R.drawable.ic_calculate)
        }

        is InlineAnswer.Money -> {
            val conversion = answer.conversion
            val to = conversion.query.to
            val decimals = currencyDecimals(to)
            val number = formatNumber(conversion.result, symbols, decimals, decimals)
            // El tipo con la misma precisión en los dos sentidos: «1,0846» y «0,9220», no «1,08» y «0,9220».
            val rate = formatNumber(conversion.rate, symbols, RATE_DECIMALS).shown
            // La fecha del tipo va siempre: sin red se usa el último guardado y así se sabe de cuándo es.
            val date = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale)
            val subtitle =
                getString(R.string.search_answer_rate, conversion.query.from, rate, to, date.format(answer.date))
            AnswerText(
                getString(R.string.search_answer_amount, number.shown, to),
                subtitle,
                number.copied,
                R.drawable.ic_swap_horiz
            )
        }

        is InlineAnswer.Days -> {
            val days = answer.until.days.toInt()
            val title =
                when {
                    days == 0 -> getString(R.string.search_answer_today)
                    days > 0 -> resources.getQuantityString(R.plurals.search_answer_days, days, days)
                    else -> resources.getQuantityString(R.plurals.search_answer_days_ago, -days, -days)
                }
            val pattern = DateFormat.getBestDateTimePattern(locale, "EEEEdMMMMy")
            val date = DateTimeFormatter.ofPattern(pattern, locale).format(answer.until.date)
            // Se copia el número que dice la fila: «hace 3 días» copia «3», no «-3».
            AnswerText(title, date.replaceFirstChar { it.titlecase(locale) }, abs(days).toString(), R.drawable.ic_event)
        }

        is InlineAnswer.Time -> {
            val time = answer.time.time
            val clock = timeText(time.hour, time.minute)
            // Sin coma tras el día de la semana, como en la agenda: «mié 9 dic».
            val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM").replace(",", "")
            val day = DateTimeFormatter.ofPattern(pattern, locale).format(time)
            AnswerText(
                clock,
                getString(R.string.search_answer_time_in, answer.time.city, day),
                clock,
                R.drawable.ic_schedule
            )
        }
    }
}

// Decimales del tipo de cambio en el secundario de la fila de divisas.
private const val RATE_DECIMALS = 4
