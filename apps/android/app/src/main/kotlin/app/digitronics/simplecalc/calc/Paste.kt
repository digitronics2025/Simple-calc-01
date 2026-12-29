package app.digitronics.simplecalc.calc

private const val CURRENCY = "(?:MAD|DHS?|EUR|USD|[€\$£])?"
private val NUMBER = Regex(
    "^([+-]?) *$CURRENCY *([+-]?) *([0-9., ']*[0-9][0-9.,]*)(?:e([+-]?[0-9]{1,3}))? *$CURRENCY\$",
    RegexOption.IGNORE_CASE,
)
private val DIGITS = Regex("[0-9]*")

/** Every separator must be the same one, with three digits after each. */
private val GROUPED = Regex("""[0-9]{1,3}([., '])[0-9]{3}(?:\1[0-9]{3})*""")

/** "2,500", but not "0,125", which nobody writes for 125. */
private val THOUSANDS_COMMA = Regex("[1-9][0-9]{0,2},[0-9]{3}")

/** Longer text is not a number, and is not worth examining. */
private const val MAX_LENGTH = 100

/**
 * The number in copied text such as "1 234,56" or "2 490 DH", as the calculator
 * would type it, or null when the text is not one number. A comma before
 * exactly three digits separates thousands; any other single mark is the
 * decimal mark. Same rules as src/calc/paste.ts.
 */
internal fun numberFromText(text: String): String? {
    val plain = text.trim()
        .replace(Regex("[\u200e\u200f\u061c]"), "") // invisible text-direction marks
        .replace(Regex("[ \u00a0\u2000-\u200a\u202f\u3000]+"), " ")
        .replace(Regex("[\u2212\u2013]"), "-")
        .replace('\u2019', '\'')
    if (plain.length > MAX_LENGTH) return null
    val (signBefore, signAfter, body, power) = NUMBER.matchEntire(plain)?.destructured ?: return null
    if (signBefore.isNotEmpty() && signAfter.isNotEmpty()) return null

    var mark = body.lastIndexOfAny(charArrayOf('.', ','))
    // The same mark twice separates thousands: "1.234.567".
    if (mark >= 0 && body.indexOf(body[mark]) != mark) mark = -1
    if (THOUSANDS_COMMA.matches(body)) mark = -1
    val whole = ungroup(if (mark < 0) body else body.take(mark)) ?: return null
    val fraction = if (mark < 0) "" else body.drop(mark + 1)
    if (!DIGITS.matches(fraction)) return null

    // Move the decimal mark by the power of ten.
    val point = whole.length + (power.toIntOrNull() ?: 0)
    val digits = "0".repeat(maxOf(-point, 0)) + whole + fraction
    val split = maxOf(point, 0)
    val wholeDigits = digits.take(split).padEnd(split, '0').trimStart('0').ifEmpty { "0" }
    val fractionDigits = digits.drop(split)
    val isZero = (wholeDigits + fractionDigits).all { it == '0' }
    val sign = if (!isZero && signBefore + signAfter == "-") "-" else ""
    return sign + wholeDigits + if (fractionDigits.isEmpty()) "" else ".$fractionDigits"
}

/** Digits of the whole part without separators, or null when badly grouped. */
private fun ungroup(whole: String): String? = when {
    DIGITS.matches(whole) -> whole
    GROUPED.matches(whole) -> whole.filter { it in '0'..'9' }
    else -> null
}
