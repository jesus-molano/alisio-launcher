package dev.jesusmolano.alisio.core.calc

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.util.Locale

private const val MAX_DECIMALS = 8
private const val GROUP = 3

/** El separador decimal y el de miles con que se escribe el resultado. */
class NumberSymbols(val decimal: Char, val grouping: Char) {
    companion object {
        fun of(locale: Locale): NumberSymbols {
            val symbols = DecimalFormatSymbols.getInstance(locale)
            return NumberSymbols(symbols.decimalSeparator, symbols.groupingSeparator)
        }
    }
}

/**
 * Resultado de una operación. [shown] lleva el decimal y los miles del idioma; [copied], solo el
 * decimal, porque los miles pegados en otra app (una calculadora, una hoja) se leen como decimales.
 */
class Calculation(val shown: String, val copied: String)

/**
 * Calcula lo escrito en la barra si es una operación: `+ - * / × ÷ x`, paréntesis y decimales.
 * Al leer, la coma y el punto son siempre decimales y nunca miles: «2.5*2» da 5 en cualquier
 * idioma. Devuelve `null` si no es una operación completa (un número suelto no lo es) o no tiene
 * resultado (división entre cero).
 */
fun calculate(input: String, symbols: NumberSymbols): Calculation? {
    val text = input.trim()
    if (text.none { it in OPERATORS } || text.none(Char::isDigit)) return null
    val parser = Parser(text)
    val value = parser.parse() ?: return null
    if (!parser.usedOperator || value.isNaN() || value.isInfinite()) return null
    val plain =
        BigDecimal(value)
            .setScale(MAX_DECIMALS, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString()
    val sign = if (plain.startsWith('-')) "-" else ""
    val integer = plain.removePrefix("-").substringBefore('.')
    val fraction = plain.substringAfter('.', "")
    val tail = if (fraction.isEmpty()) "" else "${symbols.decimal}$fraction"
    return Calculation(
        shown = sign + grouped(integer, symbols.grouping) + tail,
        copied = sign + integer + tail
    )
}

/** «1234567» → «1.234.567» con el separador dado. */
private fun grouped(integer: String, separator: Char): String = buildString {
    integer.forEachIndexed { index, digit ->
        if (index > 0 && (integer.length - index) % GROUP == 0) append(separator)
        append(digit)
    }
}

private const val OPERATORS = "+-*/×÷x"

/** Descenso recursivo: suma → producto → signo → número o paréntesis. */
private class Parser(private val text: String) {
    private var position = 0
    var usedOperator = false
        private set

    fun parse(): Double? {
        val value = sum() ?: return null
        skipSpaces()
        return if (position == text.length) value else null
    }

    private fun sum(): Double? {
        var left = product() ?: return null
        while (true) {
            left =
                when (operator("+-")) {
                    '+' -> left + (product() ?: return null)
                    '-' -> left - (product() ?: return null)
                    else -> return left
                }
        }
    }

    private fun product(): Double? {
        var left = signed() ?: return null
        while (true) {
            left =
                when (operator("*/×÷x")) {
                    '*', '×', 'x' -> left * (signed() ?: return null)
                    '/', '÷' -> left / (signed() ?: return null)
                    else -> return left
                }
        }
    }

    private fun signed(): Double? {
        skipSpaces()
        if (peek() == '-') {
            position++
            return signed()?.let { -it }
        }
        return atom()
    }

    private fun atom(): Double? {
        skipSpaces()
        if (peek() == '(') {
            position++
            val value = sum() ?: return null
            skipSpaces()
            if (peek() != ')') return null
            position++
            return value
        }
        val start = position
        while (peek()?.let { it.isDigit() || it == ',' || it == '.' } == true) position++
        return text.substring(start, position).replace(',', '.').toDoubleOrNull()
    }

    private fun operator(allowed: String): Char? {
        skipSpaces()
        val char = peek() ?: return null
        if (char !in allowed) return null
        position++
        usedOperator = true
        return char
    }

    private fun peek(): Char? = text.getOrNull(position)

    private fun skipSpaces() {
        while (peek() == ' ') position++
    }
}
