using System;
using System.Linq;
using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Automation.Peers;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Threading;
using SimpleCalc.Calc;

namespace SimpleCalc
{
    public partial class MainWindow : Window
    {
        private readonly Calculator calculator = new Calculator();

        public MainWindow()
        {
            InitializeComponent();
            Render();
        }

        protected override void OnSourceInitialized(EventArgs e)
        {
            base.OnSourceInitialized(e);
            Theme.ApplyToTitleBar(this);
        }

        /// <summary>
        /// Characters are read as text, not as key positions, so every keyboard
        /// layout works, including French ones where digits need Shift.
        /// </summary>
        protected override void OnPreviewTextInput(TextCompositionEventArgs e)
        {
            base.OnPreviewTextInput(e);
            if (e.Text.Length != 1) return;
            // Some layouts send a comma from the numpad decimal key.
            char key = e.Text[0] == ',' ? '.' : e.Text[0];
            if ("0123456789.+-*/=".IndexOf(key) < 0) return;
            e.Handled = true;
            PressFromKeyboard(key);
        }

        protected override void OnPreviewKeyDown(KeyEventArgs e)
        {
            base.OnPreviewKeyDown(e);
            if (Keyboard.Modifiers == ModifierKeys.Control && e.Key == Key.C)
            {
                e.Handled = true;
                CopyResult();
                return;
            }
            if ((Keyboard.Modifiers & ~ModifierKeys.Shift) != ModifierKeys.None) return;
            char? key = e.Key switch
            {
                Key.Enter => '=',
                Key.Back => Calculator.Backspace,
                Key.Escape => Calculator.Clear,
                _ => null,
            };
            if (key == null) return;
            // Handled here so that Enter does not also click a focused button.
            e.Handled = true;
            PressFromKeyboard(key.Value);
        }

        private void OnKeyClick(object sender, RoutedEventArgs e) => Press(((KeyButton)sender).Key);

        private void OnDisplayWheel(object sender, MouseWheelEventArgs e)
        {
            var line = (ScrollViewer)sender;
            line.ScrollToHorizontalOffset(line.HorizontalOffset - e.Delta);
            e.Handled = true;
        }

        private void PressFromKeyboard(char key)
        {
            Press(key);
            Keypad.Children.OfType<KeyButton>().First(button => button.Key == key).Flash();
        }

        private void Press(char key)
        {
            bool wasError = calculator.GetDisplay().IsError;
            if (!calculator.Press(key)) return;
            Render();
            Announce(key, wasError);
        }

        private void Render()
        {
            Display display = calculator.GetDisplay();
            ExpressionText.Text = display.Expression;
            ResultText.Text = display.Result;
            ResultText.FontSize = display.IsError ? 24 : display.Result.Length <= 9 ? 46 : display.Result.Length <= 14 ? 34 : 25;
            ResultText.SetResourceReference(TextBlock.ForegroundProperty, display.IsError ? "Error" : "Text");
            // Keep the latest digits in view when a line is wider than the window.
            Dispatcher.BeginInvoke(DispatcherPriority.Loaded, new Action(() =>
            {
                ExpressionScroll.ScrollToRightEnd();
                ResultScroll.ScrollToRightEnd();
            }));
        }

        /// <summary>Tells screen readers about outcomes, not about every digit.</summary>
        private void Announce(char key, bool wasError)
        {
            Display display = calculator.GetDisplay();
            string text = display.IsError ? display.Result
                : key == '=' ? "equals " + display.Result
                : key == Calculator.Clear ? "cleared"
                : wasError ? display.Result
                : "";
            Announcer.Text = text;
            if (text.Length == 0) return;
            UIElementAutomationPeer.CreatePeerForElement(Announcer)?.RaiseAutomationEvent(AutomationEvents.LiveRegionChanged);
        }

        private void CopyResult()
        {
            Display display = calculator.GetDisplay();
            if (display.IsError || display.Result.Length == 0) return;
            try
            {
                // A plain minus, so the number can be pasted into a spreadsheet.
                Clipboard.SetText(display.Result.Replace('−', '-'));
            }
            catch (ExternalException)
            {
                // Another program is holding the clipboard. The user can press again.
            }
        }
    }
}
