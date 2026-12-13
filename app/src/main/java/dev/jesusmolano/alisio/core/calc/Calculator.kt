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
    return formatNumber(value, symbols)
}

/**
 * Escribe [value] como el resultado del cálculo: redondeado a [maxDecimals], con al menos
 * [minDecimals] (los céntimos de una divisa) y sin ceros sobrantes. Lo comparten el cálculo y las
 * respuestas en línea para que todas las cifras de la barra se lean igual.
 */
fun formatNumber(
    value: Double,
    symbols: NumberSymbols,
    maxDecimals: Int = MAX_DECIMALS,
    minDecimals: Int = 0
): Calculation {
    // valueOf parte del decimal más corto del double («1.005») y no de su binario exacto
    // (1.00499…), que con HALF_UP redondearía «1,005» a «1,00».
    val rounded = BigDecimal.valueOf(value).setScale(maxDecimals, RoundingMode.HALF_UP).stripTrailingZeros()
    // Un «-0» sale de redondear un negativo muy pequeño (−0,001 °C a dos decimales): es un cero.
    val signed = if (rounded.signum() == 0) BigDecimal.ZERO else rounded
    val plain = (if (signed.scale() < minDecimals) signed.setScale(minDecimals) else signed).toPlainString()
    val sign = if (plain.startsWith('-')) "-" else ""
    val integer = plain.removePrefix("-").substringBefore('.')
    val fraction = plain.substringAfter('.', "")
    val tail = if (fraction.isEmpty()) "" else "${symbols.decimal}$fraction"
    return Calculation(
        shown = sign + grouped(integer, symbols.grouping) + tail,
        copied = sign + integer + tail
    )
}

/**
 * Decimales de una respuesta en línea: dos bastan para «6,21 mi», pero un valor menor que 1 los
 * perdería todos («1 mm en millas»), así que ahí se dejan cuatro.
 */
fun answerDecimals(value: Double): Int = if (kotlin.math.abs(value) >= 1) 2 else 4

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
