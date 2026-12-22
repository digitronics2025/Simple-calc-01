using System;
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
            for (int i = 0; i < lines.Length; i++)
            {
                if (lines[i].Length == 0)
                {
                    calculator = new Calculator();
                    continue;
                }
                string[] expected = lines[i].Split('\t');
                calculator.Press(KeyFrom(expected[0]));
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
