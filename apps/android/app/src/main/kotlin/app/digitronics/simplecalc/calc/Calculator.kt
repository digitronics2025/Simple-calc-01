package app.digitronics.simplecalc.calc

/** Upper bound on digits in one typed number. */
private const val MAX_ENTRY_DIGITS = 40

/** Keys that are not a character of the expression. */
const val CLEAR = 'C'
const val BACKSPACE = 'B'
const val NEGATE = 'N'

/** What the two display lines show. The app supplies the words for an error. */
data class Display(val expression: String, val result: String, val isError: Boolean = false)

/** A finished calculation, for the history. */
data class Calculation(val expression: String, val value: Rational) {
    val result: String get() = shown(value.toString())
}

/** A completed number and the operator that follows it. */
private data class Step(val value: Rational, val text: String, val operator: Char)

/**
 * The calculator's rules, with no user interface. Immutable: [press] returns a
 * new state, or the same one when the key does nothing. It behaves exactly like
 * src/calc/engine.ts; the shared cases in test/shared prove it.
 * Keys are 0-9 . + - * / = and [CLEAR], [BACKSPACE], [NEGATE].
 */
class Calculator private constructor(
    private val steps: List<Step> = emptyList(),
    /** The number being typed. Unused while [carried] is set. */
    private val typed: String = "",
    /** A result carried into the next calculation at full precision. */
    private val carried: Rational? = null,
    /** Expression just evaluated by "=", or null while editing. */
    private val evaluated: String? = null,
    private val failed: Boolean = false,
) {
    /** True after "=" or an error, when a digit starts a new calculation. */
    val isFinished: Boolean get() = evaluated != null

    /** The calculation just finished by "=", or null. */
    val finished: Calculation?
        get() = if (evaluated != null && carried != null) Calculation(evaluated, carried) else null

    val display: Display by lazy(LazyThreadSafetyMode.NONE, ::createDisplay)

    fun press(key: Char): Calculator = when {
        key == CLEAR -> START
        key in '0'..'9' || key == '.' -> forInput().pressEntry(key)
        // After an error only fresh input or clearing does anything.
        failed -> if (key == BACKSPACE) START else this
        key in "+-*/" -> pressOperator(key)
        key == '=' -> pressEquals()
        key == BACKSPACE -> pressBackspace()
        key == NEGATE -> pressNegate()
        else -> this
    }

    /**
     * Puts a copied number in place of the number being entered. Returns the
     * same state when the text is not one number or has too many digits.
     */
    fun paste(text: String): Calculator {
        val number = numberFromText(text) ?: return this
        if (number.count(Char::isDigit) > MAX_ENTRY_DIGITS) return this
        return forInput().typing(number)
    }

    /** Puts an earlier result, at full precision, in place of the number being entered. */
    fun recall(value: Rational) = Calculator(forInput().steps, carried = value)

    /** The state new input goes into: a finished calculation starts over. */
    private fun forInput(): Calculator = if (isFinished) START else this

    private fun createDisplay(): Display {
        if (failed) return Display("$evaluated =", "", isError = true)
        if (evaluated != null) return Display("$evaluated =", shown(entryText))

        val expression = expressionText(entryText)
        // Preview the complete part of the expression, ignoring a trailing operator.
        val entry = entryValue
        val last = entry ?: steps.lastOrNull()?.value ?: return Display(expression, "0")
        val complete = if (entry == null) steps.dropLast(1) else steps
        // The error is only reported on "="; the preview just stays blank.
        return Display(expression, evaluate(complete, last)?.let { shown(it.toString()) } ?: "")
    }

    private fun typing(text: String) = Calculator(steps, text)

    private fun pressEntry(key: Char): Calculator = when {
        key == '.' -> if ('.' in typed) this else typing(typed.ifEmpty { "0" } + ".")
        typed == "0" -> typing(key.toString())
        typed.count(Char::isDigit) >= MAX_ENTRY_DIGITS -> this
        else -> typing(typed + key)
    }

    private fun pressOperator(op: Char): Calculator {
        val value = entryValue
        return Calculator(
            when {
                value != null -> steps + Step(value, completeText, op)
                // Consecutive operators: the newest replaces the pending one.
                steps.isNotEmpty() -> steps.dropLast(1) + steps.last().copy(operator = op)
                // An operator before any number continues from zero.
                else -> listOf(Step(Rational.ZERO, "0", op))
            },
        )
    }

    private fun pressEquals(): Calculator {
        if (evaluated != null) return this
        val last = entryValue ?: return this // Nothing entered, or a trailing operator.
        val value = evaluate(steps, last)
        return Calculator(carried = value, evaluated = expressionText(completeText), failed = value == null)
    }

    private fun pressBackspace(): Calculator {
        // A result is not editable text: backspace removes all of it.
        if (carried != null) return Calculator(steps)
        if (typed.isEmpty()) return this
        return typing(
            when (val text = typed.dropLast(1)) {
                "-" -> ""
                "-0" -> "0"
                else -> text
            },
        )
    }

    private fun pressNegate(): Calculator {
        val value = entryValue
        if (value == null || value.isZero) return this // Zero stays unsigned.
        if (carried != null) return Calculator(steps, carried = -carried)
        return typing(if (typed.startsWith('-')) typed.drop(1) else "-$typed")
    }

    companion object {
        /** A cleared calculator. */
        val START = Calculator()
    }

    private val entryValue: Rational?
        get() = carried ?: typed.takeIf(String::isNotEmpty)?.let(Rational::parse)

    private val entryText: String get() = carried?.toString() ?: typed

    /** "5." is shown as "5" once the number is complete. */
    private val completeText: String get() = entryText.trimEnd('.')

    private fun expressionText(entry: String): String =
        (steps.flatMap { listOf(shown(it.text), symbol(it.operator)) } + shown(entry))
            .filter(String::isNotEmpty)
            .joinToString(" ")
}

/**
 * × and ÷ bind tighter than + and −; both levels go left to right. Null when
 * the expression divides by zero.
 */
private fun evaluate(steps: List<Step>, last: Rational): Rational? = try {
    val values = steps.map(Step::value) + last
    var total = Rational.ZERO
    var term = values.first()
    var subtract = false
    steps.forEachIndexed { i, step ->
        val next = values[i + 1]
        when (step.operator) {
            '*' -> term *= next
            '/' -> term /= next
            else -> {
                total = if (subtract) total - term else total + term
                subtract = step.operator == '-'
                term = next
            }
        }
    }
    if (subtract) total - term else total + term
} catch (_: ArithmeticException) {
    null
}

/** A typographic minus in front of negative numbers. */
private fun shown(number: String): String =
    if (number.startsWith('-')) "−${number.drop(1)}" else number

private fun symbol(op: Char): String = when (op) {
    '-' -> "−"
    '*' -> "×"
    '/' -> "÷"
    else -> op.toString()
}
