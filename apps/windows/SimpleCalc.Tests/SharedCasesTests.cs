using System;
using System.Collections.Generic;
using System.IO;
using SimpleCalc.Calc;
using Xunit;

namespace SimpleCalc.Tests
{
    public class SharedCasesTests
    {
        /// <summary>Replays the key presses recorded from the web engine.</summary>
        [Fact]
        public void ShowsTheSameAsTheWebApp()
        {
            string[] lines = File.ReadAllLines(Path.Combine(AppContext.BaseDirectory, "calculator-cases.tsv"));
            Assert.True(lines.Length > 1000);
            var calculator = new Calculator();
            var results = new List<Rational>();
            for (int i = 0; i < lines.Length; i++)
            {
                if (lines[i].Length == 0)
                {
                    calculator = new Calculator();
                    results.Clear();
                    continue;
                }
                string[] expected = lines[i].Split('\t');
                string action = expected[0];
                if (action.StartsWith("paste ")) calculator.Paste(action.Substring("paste ".Length));
                else if (action.StartsWith("recall ")) calculator.Recall(results[^int.Parse(action.Substring("recall ".Length))]);
                else calculator.Press(KeyFrom(action));
                if (action == "=" && calculator.Finished is Calculation finished)
                {
                    Assert.True(Rational.TryDeserialize(finished.Value.Serialize(), out Rational? saved));
                    results.Add(saved!);
                }
                Display shown = calculator.GetDisplay();
                string actual = string.Join("\t", expected[0], shown.Expression, shown.Result, shown.IsError ? "error" : "");
                Assert.True(lines[i] == actual, $"Line {i + 1}\nexpected {lines[i]}\nactual   {actual}");
            }
        }

        private static char KeyFrom(string name) => name switch
        {
            "clear" => Calculator.Clear,
            "backspace" => Calculator.Backspace,
            "negate" => Calculator.Negate,
            _ => Assert.Single(name),
        };
    }
}
