package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** [prefix] symbols sit before the number ("$20"); the rest follow it ("23,500 IQD"). */
data class Currency(
    val code: String,
    val name: String,
    val symbol: String,
    val arabicSymbol: String,
    val decimals: Int = 2,
    val prefix: Boolean = false
)

object Money {
    val currencies = listOf(
        Currency("IQD", "Iraqi dinar", "IQD", "د.ع", decimals = 0),
        Currency("USD", "US dollar", "$", "$", prefix = true),
        Currency("EUR", "Euro", "€", "€", prefix = true),
        Currency("GBP", "British pound", "£", "£", prefix = true),
        Currency("SAR", "Saudi riyal", "SAR", "ر.س"),
        Currency("AED", "UAE dirham", "AED", "د.إ"),
        Currency("KWD", "Kuwaiti dinar", "KWD", "د.ك", decimals = 3),
        Currency("QAR", "Qatari riyal", "QAR", "ر.ق"),
        Currency("BHD", "Bahraini dinar", "BHD", "د.ب", decimals = 3),
        Currency("OMR", "Omani rial", "OMR", "ر.ع", decimals = 3),
        Currency("JOD", "Jordanian dinar", "JOD", "د.أ", decimals = 3),
        Currency("EGP", "Egyptian pound", "EGP", "ج.م"),
        Currency("LBP", "Lebanese pound", "LBP", "ل.ل", decimals = 0),
        Currency("SYP", "Syrian pound", "SYP", "ل.س", decimals = 0),
        Currency("MAD", "Moroccan dirham", "MAD", "د.م"),
        Currency("TRY", "Turkish lira", "TRY", "TRY"),
        Currency("INR", "Indian rupee", "INR", "INR"),
        Currency("CAD", "Canadian dollar", "CAD", "CAD"),
        Currency("AUD", "Australian dollar", "AUD", "AUD"),
        Currency("JPY", "Japanese yen", "¥", "¥", decimals = 0, prefix = true)
    )

    fun currency(code: String): Currency =
        currencies.firstOrNull { it.code == code } ?: Currency(code, code, code, code)

    fun symbol(code: String, arabic: Boolean): String =
        currency(code).let { if (arabic) it.arabicSymbol else it.symbol }

    /** Digits only, always Western numerals: "23,500" or "12.50" (whole amounts drop the decimals). */
    fun number(amount: Double, code: String): String {
        val decimals = currency(code).decimals
        val rounded = round(amount, code)
        val pattern = if (decimals == 0 || rounded % 1.0 == 0.0) "#,##0" else "#,##0." + "0".repeat(decimals)
        val format = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        format.roundingMode = RoundingMode.HALF_UP
        return format.format(abs(rounded))
    }

    /**
     * Full amount with symbol, wrapped in a direction isolate so that nothing around it can reorder it.
     * Arabic reads the figure first and then the currency, so there the whole amount runs right to left
     * with the signed figure isolated inside it.
     */
    fun format(amount: Double, code: String, arabic: Boolean = false, signed: Boolean = false): String {
        val currency = currency(code)
        val symbol = if (arabic) currency.arabicSymbol else currency.symbol
        val rounded = round(amount, code)
        val sign = when {
            rounded < 0 -> "\u2212"
            signed && rounded > 0 -> "+"
            else -> ""
        }
        val figure = "$sign${number(amount, code)}"
        return when {
            currency.prefix -> "\u2066$sign$symbol${number(amount, code)}\u2069"
            arabic -> "\u2067\u2066$figure\u2069\u00A0$symbol\u2069"
            else -> "\u2066$figure\u00A0$symbol\u2069"
        }
    }

    fun round(amount: Double, code: String): Double =
        BigDecimal.valueOf(amount).setScale(currency(code).decimals, RoundingMode.HALF_UP).toDouble()
}

/**
 * What the keypad holds: digits, one decimal point per term, and "+" / "-" between terms.
 * Kept as text so that backspace always removes exactly the last key pressed.
 */
object Keypad {
    private const val MAX_TERM = 12

    fun press(current: String, key: String, decimals: Int): String {
        val term = current.takeLastWhile { it != '+' && it != '-' }
        return when (key) {
            "+", "-" -> when {
                current.isEmpty() -> current
                current.last() == '+' || current.last() == '-' -> current.dropLast(1) + key
                else -> current.trimEnd('.') + key
            }
            "." -> when {
                decimals == 0 || term.contains('.') -> current
                term.isEmpty() -> current + "0."
                else -> "$current."
            }
            else -> {
                val fraction = term.substringAfter('.', "")
                when {
                    term.contains('.') && fraction.length + key.length > decimals -> current
                    term.isEmpty() && key.all { it == '0' } -> current
                    term.length + key.length > MAX_TERM -> current
                    else -> current + key
                }
            }
        }
    }

    fun backspace(current: String): String = current.dropLast(1)

    /** Sum of the terms. A trailing operator is ignored, an empty pad is zero. */
    fun evaluate(expression: String): Double {
        var total = BigDecimal.ZERO
        var sign = BigDecimal.ONE
        val term = StringBuilder()
        fun flush() {
            total += (term.toString().trimEnd('.').toBigDecimalOrNull() ?: BigDecimal.ZERO) * sign
            term.clear()
        }
        for (c in expression) {
            if (c == '+' || c == '-') {
                flush()
                sign = if (c == '+') BigDecimal.ONE else BigDecimal.ONE.negate()
            } else term.append(c)
        }
        flush()
        return total.toDouble()
    }

    /** Groups thousands in every term for display: "12000+500" becomes "12,000 + 500". */
    fun display(expression: String): String {
        if (expression.isEmpty()) return "0"
        val out = StringBuilder()
        var term = StringBuilder()
        fun flush() {
            if (term.isEmpty()) return
            val whole = term.toString().substringBefore('.')
            out.append(whole.reversed().chunked(3).joinToString(",").reversed())
            if (term.contains('.')) out.append('.').append(term.toString().substringAfter('.'))
            term = StringBuilder()
        }
        for (c in expression) {
            if (c == '+' || c == '-') {
                flush()
                out.append(if (c == '+') " + " else " \u2212 ")
            } else term.append(c)
        }
        flush()
        return out.toString()
    }

    fun fromAmount(amount: Double): String =
        if (amount == 0.0) "" else BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()
}
