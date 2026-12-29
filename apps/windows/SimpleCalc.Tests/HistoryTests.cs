using System;
using System.IO;
using System.Linq;
using SimpleCalc.Calc;
using Xunit;

namespace SimpleCalc.Tests
{
    public sealed class HistoryTests : IDisposable
    {
        private readonly string folder = Path.Combine(Path.GetTempPath(), Path.GetRandomFileName());

        private string HistoryFile => Path.Combine(folder, "app", "history.tsv");

        public void Dispose()
        {
            if (Directory.Exists(folder)) Directory.Delete(folder, true);
        }

        private static Calculation Calculate(string keys)
        {
            var calculator = new Calculator();
            foreach (char key in keys) calculator.Press(key);
            return calculator.Finished!;
        }

        [Fact]
        public void KeepsCalculationsForNextTime()
        {
            var history = new History(HistoryFile);
            history.Add(Calculate("1/3="));
            history.Add(Calculate("2-5="));
            history.Add(Calculate("5="));
            var reopened = new History(HistoryFile);
            Assert.Equal(new[] { "2 − 5", "1 ÷ 3" }, reopened.Entries.Select(e => e.Expression));
            Assert.Equal(new[] { "−3", "0.333333333333" }, reopened.Entries.Select(e => e.Result));
            Assert.Equal("1/3", reopened.Entries[1].Value.Serialize());
            reopened.Clear();
            Assert.Empty(new History(HistoryFile).Entries);
        }

        [Fact]
        public void KeepsTheNewestHundred()
        {
            var history = new History(HistoryFile);
            for (int i = 0; i < 105; i++) history.Add(Calculate($"{i}+1="));
            Assert.Equal(100, history.Entries.Count);
            Assert.Equal("105", history.Entries[0].Result);
        }

        [Fact]
        public void SkipsDamagedLines()
        {
            Directory.CreateDirectory(Path.GetDirectoryName(HistoryFile)!);
            File.WriteAllLines(HistoryFile, new[] { "nonsense", "1 + 1\t2/0", "1 + 1\tx/1", "1 + 1\t2/1", "" });
            Assert.Equal("2", Assert.Single(new History(HistoryFile).Entries).Result);
        }
    }
}
