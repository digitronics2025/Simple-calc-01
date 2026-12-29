using System;
using System.Globalization;
using System.Linq;
using System.Text.RegularExpressions;

namespace SimpleCalc.Calc
{
    /// <summary>
    /// Reads a number copied from somewhere else, such as "1 234,56" or
    /// "2 490 DH". Same rules as src/calc/paste.ts.
    /// </summary>
    internal static class PastedNumber
    {
        private const string Currency = "(?:MAD|DHS?|EUR|USD|[€$£])?";

        /// <summary>Longer text is not a number, and is not worth examining.</summary>
        private const int MaxLength = 100;

        private static readonly Regex Number = new Regex(
            @"\A([+-]?) *" + Currency + @" *([+-]?) *([0-9., ']*[0-9][0-9.,]*)(?:e([+-]?[0-9]{1,3}))? *" + Currency + @"\z",
            RegexOptions.IgnoreCase | RegexOptions.CultureInvariant);

        /// <summary>Every separator must be the same one, with three digits after each.</summary>
        private static readonly Regex Grouped = new Regex(@"\A[0-9]{1,3}([., '])[0-9]{3}(?:\1[0-9]{3})*\z");

        /// <summary>"2,500", but not "0,125", which nobody writes for 125.</summary>
        private static readonly Regex ThousandsComma = new Regex(@"\A[1-9][0-9]{0,2},[0-9]{3}\z");

        /// <summary>
        /// The number as the calculator would type it, or null when the text is
        /// not one number. A comma before exactly three digits separates
        /// thousands; any other single mark is the decimal mark.
        /// </summary>
        public static string? Read(string text)
        {
            string plain = text.Trim();
            plain = Regex.Replace(plain, "[\u200e\u200f\u061c]", ""); // invisible text-direction marks
            plain = Regex.Replace(plain, "[ \u00a0\u2000-\u200a\u202f\u3000]+", " ");
            plain = Regex.Replace(plain, "[\u2212\u2013]", "-").Replace('\u2019', '\'');
            if (plain.Length > MaxLength) return null;
            Match match = Number.Match(plain);
            string signs = match.Groups[1].Value + match.Groups[2].Value;
            if (!match.Success || signs.Length > 1) return null;

            string body = match.Groups[3].Value;
            int mark = body.LastIndexOfAny(new[] { '.', ',' });
            // The same mark twice separates thousands: "1.234.567".
            if (mark >= 0 && body.IndexOf(body[mark]) != mark) mark = -1;
            if (ThousandsComma.IsMatch(body)) mark = -1;
            string? whole = Ungroup(mark < 0 ? body : body.Substring(0, mark));
            string fraction = mark < 0 ? "" : body.Substring(mark + 1);
            if (whole == null || !fraction.All(IsDigit)) return null;

            // Move the decimal mark by the power of ten.
            int power = match.Groups[4].Success
                ? int.Parse(match.Groups[4].Value, NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture)
                : 0;
            int point = whole.Length + power;
            string digits = new string('0', Math.Max(-point, 0)) + whole + fraction;
            int split = Math.Max(point, 0);
            string wholeDigits = digits.Substring(0, Math.Min(split, digits.Length)).PadRight(split, '0').TrimStart('0');
            string fractionDigits = split < digits.Length ? digits.Substring(split) : "";
            bool isZero = (wholeDigits + fractionDigits).All(c => c == '0');
            return (signs == "-" && !isZero ? "-" : "")
                + (wholeDigits.Length == 0 ? "0" : wholeDigits)
                + (fractionDigits.Length == 0 ? "" : "." + fractionDigits);
        }

        /// <summary>Digits of the whole part without separators, or null when badly grouped.</summary>
        private static string? Ungroup(string whole)
        {
            if (whole.All(IsDigit)) return whole;
            return Grouped.IsMatch(whole) ? new string(whole.Where(IsDigit).ToArray()) : null;
        }

        private static bool IsDigit(char c) => c >= '0' && c <= '9';
    }
}
