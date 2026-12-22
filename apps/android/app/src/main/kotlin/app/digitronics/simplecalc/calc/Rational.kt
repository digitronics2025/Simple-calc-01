package app.digitronics.simplecalc.calc

import java.math.BigInteger

/** Significant digits shown for a result. */
private const val DISPLAY_DIGITS = 12

/** Results from 10^-9 up to 10^12 are written out; others use exponent form. */
private val FIXED_EXPONENTS = -9..11

/**
 * Exact fraction n/d with d > 0 and no common factor, so 0.1 + 0.2 is exactly
 * 3/10. Nothing here converts to Double. Division by zero throws
 * [ArithmeticException].
 */
class Rational private constructor(private val n: BigInteger, private val d: BigInteger) {
    val isZero: Boolean get() = n.signum() == 0

    operator fun unaryMinus() = Rational(-n, d)
    operator fun plus(b: Rational) = fraction(n * b.d + b.n * d, d * b.d)
    operator fun minus(b: Rational) = fraction(n * b.d - b.n * d, d * b.d)
    operator fun times(b: Rational) = fraction(n * b.n, d * b.d)
    operator fun div(b: Rational) = fraction(n * b.d, d * b.n)

    /**
     * At most 12 significant digits, rounded half away from zero, without
     * trailing zeros. Very large and very small values use exponent form such
     * as "1.23456789012e+15". Never "-0".
     */
    override fun toString(): String {
        if (isZero) return "0"
        val sign = if (n.signum() < 0) "-" else ""
        val abs = n.abs()

        var exponent = abs.toString().length - d.toString().length
        val reached = if (exponent >= 0) abs >= d * pow10(exponent) else abs * pow10(-exponent) >= d
        if (!reached) exponent--

        // Scale so the whole part holds exactly DISPLAY_DIGITS digits, then round.
        val shift = DISPLAY_DIGITS - 1 - exponent
        val num = if (shift >= 0) abs * pow10(shift) else abs
        val den = if (shift >= 0) d else d * pow10(-shift)
        val (whole, remainder) = num.divideAndRemainder(den)
        var mantissa = whole
        if (remainder.shiftLeft(1) >= den) mantissa += BigInteger.ONE
        if (mantissa == pow10(DISPLAY_DIGITS)) {
            mantissa /= BigInteger.TEN
            exponent++
        }

        val digits = mantissa.toString()
        return sign + when {
            exponent !in FIXED_EXPONENTS ->
                join(digits.take(1), digits.drop(1)) + (if (exponent < 0) "e" else "e+") + exponent
            exponent >= 0 -> join(digits.take(exponent + 1), digits.drop(exponent + 1))
            else -> join("0", "0".repeat(-exponent - 1) + digits)
        }
    }

    /** Exact text form "n/d", read back by [deserialize]. */
    fun serialize(): String = "$n/$d"

    companion object {
        val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)

        /** Parses text typed by the user, such as "12", "-0.5" or "3.". */
        fun parse(text: String): Rational {
            val decimals = text.substringAfter('.', "").length
            return fraction(BigInteger(text.replace(".", "")), pow10(decimals))
        }

        fun deserialize(text: String): Rational =
            fraction(BigInteger(text.substringBefore('/')), BigInteger(text.substringAfter('/')))

        private fun fraction(n: BigInteger, d: BigInteger): Rational {
            if (d.signum() == 0) throw ArithmeticException("Division by zero")
            if (n.signum() == 0) return ZERO
            val g = n.gcd(d) * d.signum().toBigInteger()
            return Rational(n / g, d / g)
        }

        private fun pow10(exponent: Int): BigInteger = BigInteger.TEN.pow(exponent)

        private fun join(whole: String, fraction: String): String {
            val kept = fraction.trimEnd('0')
            return if (kept.isEmpty()) whole else "$whole.$kept"
        }
    }
}
