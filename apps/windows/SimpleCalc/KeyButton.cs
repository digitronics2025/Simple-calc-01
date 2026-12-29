using System;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Media;
using System.Windows.Threading;

namespace SimpleCalc
{
    /// <summary>A calculator key. It lights up briefly when its keyboard key is used.</summary>
    public sealed class KeyButton : Button
    {
        public static readonly DependencyProperty HoverBackgroundProperty = DependencyProperty.Register(
            nameof(HoverBackground), typeof(Brush), typeof(KeyButton));

        public static readonly DependencyProperty HoverForegroundProperty = DependencyProperty.Register(
            nameof(HoverForeground), typeof(Brush), typeof(KeyButton));

        public static readonly DependencyProperty IsLitProperty = DependencyProperty.Register(
            nameof(IsLit), typeof(bool), typeof(KeyButton));

        private readonly DispatcherTimer timer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(120) };

        public KeyButton()
        {
            timer.Tick += (_, _) =>
            {
                timer.Stop();
                IsLit = false;
            };
        }

        /// <summary>The key given to the calculator.</summary>
        public char Key { get; set; }

        public Brush HoverBackground
        {
            get => (Brush)GetValue(HoverBackgroundProperty);
            set => SetValue(HoverBackgroundProperty, value);
        }

        public Brush HoverForeground
        {
            get => (Brush)GetValue(HoverForegroundProperty);
            set => SetValue(HoverForegroundProperty, value);
        }

        public bool IsLit
        {
            get => (bool)GetValue(IsLitProperty);
            private set => SetValue(IsLitProperty, value);
        }

        public void Flash()
        {
            timer.Stop();
            IsLit = true;
            timer.Start();
        }
    }
}
