using System;
using System.Globalization;
using System.Numerics;

namespace SimpleCalc.Calc
{
    /// <summary>
    /// Exact fraction n/d with d &gt; 0 and no common factor, so 0.1 + 0.2 is
    /// exactly 3/10. Nothing here converts to double. Division by zero throws
    /// <see cref="DivideByZeroException"/>.
    /// </summary>
    public sealed class Rational
    {
        /// <summary>Significant digits shown for a result.</summary>
        private const int DisplayDigits = 12;

        /// <summary>Results of 10^12 and above use exponent form.</summary>
        private const int MaxFixedExponent = 11;

        /// <summary>Results below 10^-9 use exponent form.</summary>
        private const int MinFixedExponent = -9;

        public static readonly Rational Zero = new Rational(BigInteger.Zero, BigInteger.One);

        private readonly BigInteger n;
        private readonly BigInteger d;

        private Rational(BigInteger n, BigInteger d)
        {
            this.n = n;
            this.d = d;
        }

        public bool IsZero => n.IsZero;

        private static Rational Fraction(BigInteger n, BigInteger d)
        {
            if (d.IsZero) throw new DivideByZeroException();
            if (n.IsZero) return Zero;
            BigInteger g = BigInteger.GreatestCommonDivisor(n, d) * d.Sign;
            return new Rational(n / g, d / g);
        }

        /// <summary>Parses text typed by the user, such as "12", "-0.5" or "3.".</summary>
        public static Rational Parse(string text)
        {
            int point = text.IndexOf('.');
            int decimals = point < 0 ? 0 : text.Length - point - 1;
            BigInteger digits = BigInteger.Parse(
                text.Replace(".", ""), NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture);
            return Fraction(digits, BigInteger.Pow(10, decimals));
        }

        /// <summary>Exact text form "n/d", read back by <see cref="TryDeserialize"/>.</summary>
        public string Serialize() => Digits(n) + "/" + Digits(d);

        public static bool TryDeserialize(string text, out Rational? value)
        {
            string[] parts = text.Split('/');
            bool valid = parts.Length == 2
                & BigInteger.TryParse(parts[0], NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture, out BigInteger n)
                & BigInteger.TryParse(parts[parts.Length - 1], NumberStyles.None, CultureInfo.InvariantCulture, out BigInteger d);
            value = valid && !d.IsZero ? Fraction(n, d) : null;
            return value != null;
        }

        public static Rational operator -(Rational x) => new Rational(-x.n, x.d);
        public static Rational operator +(Rational a, Rational b) => Fraction(a.n * b.d + b.n * a.d, a.d * b.d);
        public static Rational operator -(Rational a, Rational b) => Fraction(a.n * b.d - b.n * a.d, a.d * b.d);
        public static Rational operator *(Rational a, Rational b) => Fraction(a.n * b.n, a.d * b.d);
        public static Rational operator /(Rational a, Rational b) => Fraction(a.n * b.d, a.d * b.n);

        /// <summary>
        /// At most 12 significant digits, rounded half away from zero, without
        /// trailing zeros. Very large and very small values use exponent form
        /// such as "1.23456789012e+15". Never "-0".
        /// </summary>
        public override string ToString()
        {
            if (n.IsZero) return "0";
            string sign = n.Sign < 0 ? "-" : "";
            BigInteger abs = BigInteger.Abs(n);

            int exponent = Digits(abs).Length - Digits(d).Length;
            bool reached = exponent >= 0
                ? abs >= d * BigInteger.Pow(10, exponent)
                : abs * BigInteger.Pow(10, -exponent) >= d;
            if (!reached) exponent--;

            // Scale so the whole part holds exactly DisplayDigits digits, then round.
            int shift = DisplayDigits - 1 - exponent;
            BigInteger num = shift >= 0 ? abs * BigInteger.Pow(10, shift) : abs;
            BigInteger den = shift >= 0 ? d : d * BigInteger.Pow(10, -shift);
            BigInteger mantissa = BigInteger.DivRem(num, den, out BigInteger remainder);
            if (2 * remainder >= den) mantissa++;
            if (mantissa == BigInteger.Pow(10, DisplayDigits))
            {
                mantissa /= 10;
                exponent++;
            }

            string digits = Digits(mantissa);
            if (exponent > MaxFixedExponent || exponent < MinFixedExponent)
            {
                string power = Math.Abs(exponent).ToString(CultureInfo.InvariantCulture);
                return sign + Join(digits.Substring(0, 1), digits.Substring(1)) + (exponent < 0 ? "e-" : "e+") + power;
            }
            return exponent >= 0
                ? sign + Join(digits.Substring(0, exponent + 1), digits.Substring(exponent + 1))
                : sign + Join("0", new string('0', -exponent - 1) + digits);
        }

        private static string Digits(BigInteger x) => x.ToString(CultureInfo.InvariantCulture);

        private static string Join(string whole, string fraction)
        {
            string kept = fraction.TrimEnd('0');
            return kept.Length == 0 ? whole : whole + "." + kept;
        }
    }
}
