using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using SimpleCalc.Calc;

namespace SimpleCalc
{
    /// <summary>
    /// Finished calculations, newest first, kept in one file for this Windows
    /// user. If the file cannot be used, the history lasts until the app closes.
    /// </summary>
    internal sealed class History
    {
        private const int MaxEntries = 100;

        private readonly string file;

        public History(string file)
        {
            this.file = file;
            Entries = Load();
        }

        /// <summary>The installer removes this folder when the app is uninstalled.</summary>
        public static string DefaultFile => Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Simple Calc", "history.tsv");

        public IReadOnlyList<Calculation> Entries { get; private set; }

        /// <summary>A lone number followed by "=" is not worth keeping.</summary>
        public void Add(Calculation calculation)
        {
            if (calculation.Expression.Contains(" "))
                Save(new[] { calculation }.Concat(Entries).Take(MaxEntries).ToList());
        }

        public void Clear() => Save(new List<Calculation>());

        private IReadOnlyList<Calculation> Load()
        {
            var entries = new List<Calculation>();
            try
            {
                foreach (string line in File.ReadAllLines(file))
                {
                    string[] parts = line.Split('\t');
                    // A damaged line is skipped rather than losing the rest.
                    if (parts.Length == 2 && Rational.TryDeserialize(parts[1], out Rational? value))
                        entries.Add(new Calculation(parts[0], value!));
                }
            }
            catch (Exception e) when (e is IOException || e is UnauthorizedAccessException)
            {
                // No history yet, or it cannot be read.
            }
            return entries;
        }

        private void Save(IReadOnlyList<Calculation> entries)
        {
            Entries = entries;
            try
            {
                Directory.CreateDirectory(Path.GetDirectoryName(file)!);
                // Written beside the old file first, so a crash cannot leave half a history.
                string next = file + ".new";
                File.WriteAllLines(next, entries.Select(e => e.Expression + "\t" + e.Value.Serialize()));
                if (File.Exists(file)) File.Replace(next, file, null);
                else File.Move(next, file);
            }
            catch (Exception e) when (e is IOException || e is UnauthorizedAccessException)
            {
                // Keep going without the file.
            }
        }
    }
}
