using System;
using System.Collections.Generic;
using System.Linq;

namespace SimpleCalc.Calc
{
    /// <summary>What the two display lines show.</summary>
    public sealed class Display
    {
        public Display(string expression, string result, bool isError = false)
        {
            Expression = expression;
            Result = result;
            IsError = isError;
        }

        public string Expression { get; }
        public string Result { get; }
        public bool IsError { get; }
    }

    /// <summary>A finished calculation, for the history.</summary>
    public sealed class Calculation
    {
        public Calculation(string expression, Rational value)
        {
            Expression = expression;
            Value = value;
        }

        public string Expression { get; }
        public Rational Value { get; }
        public string Result => Calculator.Shown(Value.ToString());

        /// <summary>What a screen reader says for the button that uses the result.</summary>
        public string UseLabel => "Use " + Result + ", from " + Expression;
    }

    /// <summary>
    /// The calculator's rules, with no user interface. It behaves exactly like
    /// src/calc/engine.ts; the shared cases in test/shared prove it.
    /// Keys are '0'-'9', '.', '+', '-', '*', '/', '=' and the three constants.
    /// </summary>
    public sealed class Calculator
    {
        public const char Clear = 'C';
        public const char Backspace = 'B';
        public const char Negate = 'N';

        public const string DivideByZeroMessage = "Cannot divide by zero";

        /// <summary>Upper bound on digits in one typed number.</summary>
        private const int MaxEntryDigits = 40;

        private struct Step
        {
            public Rational Value;
            public string Text;
            public char Operator;
        }

        /// <summary>Completed numbers, each with the operator that follows it.</summary>
        private readonly List<Step> steps = new List<Step>();

        /// <summary>The number being typed. Unused while <see cref="carried"/> is set.</summary>
        private string typed = "";

        /// <summary>A result carried into the next calculation at full precision.</summary>
        private Rational? carried;

        /// <summary>Expression just evaluated by "=", or null while editing.</summary>
        private string? evaluated;

        private bool failed;

        /// <summary>Applies one key. Returns false when the key does nothing.</summary>
        public bool Press(char key)
        {
            bool isEntry = IsDigit(key) || key == '.';
            if (key == Clear)
            {
                Reset();
                return true;
            }
            if (failed)
            {
                // After an error only fresh input or clearing does anything.
                if (!isEntry && key != Backspace) return false;
                Reset();
                return !isEntry || PressEntry(key);
            }
            if (isEntry)
            {
                StartInput();
                carried = null; // A digit replaces a result taken from the history.
                return PressEntry(key);
            }
            switch (key)
            {
                case '+':
                case '-':
                case '*':
                case '/':
                    return PressOperator(key);
                case '=':
                    return PressEquals();
                case Backspace:
                    return PressBackspace();
                case Negate:
                    return PressNegate();
                default:
                    return false;
            }
        }

        /// <summary>The calculation just finished by "=", or null.</summary>
        public Calculation? Finished =>
            evaluated != null && carried != null ? new Calculation(evaluated, carried) : null;

        /// <summary>
        /// Puts a copied number in place of the number being entered. Returns
        /// false when the text is not one number or has too many digits.
        /// </summary>
        public bool Paste(string text)
        {
            string? number = PastedNumber.Read(text);
            if (number == null || number.Count(IsDigit) > MaxEntryDigits) return false;
            StartInput();
            carried = null;
            typed = number;
            return true;
        }

        /// <summary>Puts an earlier result, at full precision, in place of the number being entered.</summary>
        public void Recall(Rational value)
        {
            StartInput();
            carried = value;
            typed = "";
        }

        /// <summary>New input after a finished calculation or an error starts over.</summary>
        private void StartInput()
        {
            if (evaluated != null) Reset();
        }

        public Display GetDisplay()
        {
            if (failed) return new Display(evaluated + " =", DivideByZeroMessage, true);
            if (evaluated != null) return new Display(evaluated + " =", Shown(EntryText()));

            string expression = ExpressionText(EntryText());
            // Preview the complete part of the expression, ignoring a trailing operator.
            Rational? last = EntryValue();
            IReadOnlyList<Step> complete = steps;
            if (last == null)
            {
                if (steps.Count == 0) return new Display(expression, "0");
                last = steps[steps.Count - 1].Value;
                complete = steps.Take(steps.Count - 1).ToList();
            }
            try
            {
                return new Display(expression, Shown(Evaluate(complete, last).ToString()));
            }
            catch (DivideByZeroException)
            {
                // The error is only reported on "="; the preview just stays blank.
                return new Display(expression, "");
            }
        }

        private void Reset()
        {
            steps.Clear();
            typed = "";
            carried = null;
            evaluated = null;
            failed = false;
        }

        private bool PressEntry(char key)
        {
            if (key == '.')
            {
                if (typed.Contains(".")) return false;
                typed = typed.Length == 0 ? "0." : typed + ".";
                return true;
            }
            if (typed == "0") typed = key.ToString();
            else if (typed.Count(IsDigit) >= MaxEntryDigits) return false;
            else typed += key;
            return true;
        }

        private bool PressOperator(char op)
        {
            Rational? value = EntryValue();
            if (value != null)
            {
                steps.Add(new Step { Value = value, Text = CompleteText(), Operator = op });
            }
            else if (steps.Count > 0)
            {
                // Consecutive operators: the newest replaces the pending one.
                Step last = steps[steps.Count - 1];
                last.Operator = op;
                steps[steps.Count - 1] = last;
            }
            else
            {
                // An operator before any number continues from zero.
                steps.Add(new Step { Value = Rational.Zero, Text = "0", Operator = op });
            }
            typed = "";
            carried = null;
            evaluated = null;
            return true;
        }

        private bool PressEquals()
        {
            if (evaluated != null) return false;
            Rational? last = EntryValue();
            if (last == null) return false; // Nothing entered, or a trailing operator.
            string expression = ExpressionText(CompleteText());
            Rational? value = null;
            try
            {
                value = Evaluate(steps, last);
            }
            catch (DivideByZeroException)
            {
                // Reported below.
            }
            Reset();
            evaluated = expression;
            carried = value;
            failed = value == null;
            return true;
        }

        private bool PressBackspace()
        {
            if (carried != null)
            {
                // A result is not editable text: backspace removes all of it.
                carried = null;
                evaluated = null;
                return true;
            }
            if (typed.Length == 0) return false;
            typed = typed.Substring(0, typed.Length - 1);
            if (typed == "-") typed = "";
            if (typed == "-0") typed = "0";
            return true;
        }

        private bool PressNegate()
        {
            Rational? value = EntryValue();
            if (value == null || value.IsZero) return false; // Zero stays unsigned.
            if (carried != null)
            {
                carried = -carried;
                evaluated = null;
            }
            else
            {
                typed = typed[0] == '-' ? typed.Substring(1) : "-" + typed;
            }
            return true;
        }

        /// <summary>× and ÷ bind tighter than + and −; both levels go left to right.</summary>
        private static Rational Evaluate(IReadOnlyList<Step> steps, Rational last)
        {
            Rational total = Rational.Zero;
            Rational term = steps.Count > 0 ? steps[0].Value : last;
            bool subtract = false;
            for (int i = 0; i < steps.Count; i++)
            {
                Rational next = i + 1 < steps.Count ? steps[i + 1].Value : last;
                char op = steps[i].Operator;
                if (op == '*') term *= next;
                else if (op == '/') term /= next;
                else
                {
                    total = subtract ? total - term : total + term;
                    subtract = op == '-';
                    term = next;
                }
            }
            return subtract ? total - term : total + term;
        }

        private Rational? EntryValue() => carried ?? (typed.Length == 0 ? null : Rational.Parse(typed));

        private string EntryText() => carried?.ToString() ?? typed;

        /// <summary>"5." is shown as "5" once the number is complete.</summary>
        private string CompleteText() => EntryText().TrimEnd('.');

        private string ExpressionText(string entry)
        {
            IEnumerable<string> parts = steps.SelectMany(s => new[] { Shown(s.Text), Symbol(s.Operator) });
            return string.Join(" ", entry.Length == 0 ? parts : parts.Concat(new[] { Shown(entry) }));
        }

        private static bool IsDigit(char c) => c >= '0' && c <= '9';

        /// <summary>A typographic minus in front of negative numbers.</summary>
        internal static string Shown(string number) => number.StartsWith("-", StringComparison.Ordinal) ? "−" + number.Substring(1) : number;

        private static string Symbol(char op)
        {
            switch (op)
            {
                case '-': return "−";
                case '*': return "×";
                case '/': return "÷";
                default: return "+";
            }
        }
    }
}
