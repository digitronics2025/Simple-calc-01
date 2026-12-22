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
        private const string ClearHistoryLabel = "Clear history";

        private readonly Calculator calculator = new Calculator();
        private readonly History history = new History(History.DefaultFile);
        private readonly DispatcherTimer messageTimer = new DispatcherTimer { Interval = TimeSpan.FromSeconds(2) };

        public MainWindow()
        {
            InitializeComponent();
            messageTimer.Tick += (_, _) =>
            {
                messageTimer.Stop();
                MessageText.Text = "";
            };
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
            if (Keyboard.Modifiers == ModifierKeys.Control)
            {
                Action? shortcut = e.Key switch
                {
                    Key.C => CopyShownResult,
                    Key.V => PasteFromClipboard,
                    Key.H => () => ShowHistory(!IsHistoryOpen),
                    _ => null,
                };
                if (shortcut == null) return;
                e.Handled = true;
                shortcut();
                return;
            }
            if ((Keyboard.Modifiers & ~ModifierKeys.Shift) != ModifierKeys.None) return;
            if (IsHistoryOpen && e.Key == Key.Enter) return; // Chooses from the history.
            if (IsHistoryOpen && e.Key == Key.Escape)
            {
                e.Handled = true;
                ShowHistory(false);
                return;
            }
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
            ShowHistory(false);
            bool wasError = calculator.GetDisplay().IsError;
            if (!calculator.Press(key)) return;
            if (key == '=' && calculator.Finished is Calculation finished) history.Add(finished);
            Render();
            Announce(key, wasError);
        }

        private void Render()
        {
            Display display = calculator.GetDisplay();
            ExpressionText.Text = display.Expression;
            ResultText.Text = display.Result;
            ResultText.FontSize = display.IsError ? 22 : display.Result.Length <= 9 ? 46 : display.Result.Length <= 14 ? 34 : 25;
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
            Speak(text);
        }

        private void Speak(string text)
        {
            Announcer.Text = text;
            if (text.Length == 0) return;
            UIElementAutomationPeer.CreatePeerForElement(Announcer)?.RaiseAutomationEvent(AutomationEvents.LiveRegionChanged);
        }

        /// <summary>Shows a short confirmation next to the tools, and says it.</summary>
        private void Say(string message)
        {
            messageTimer.Stop();
            MessageText.Text = message;
            messageTimer.Start();
            Speak(message);
        }

        private void OnCopyClick(object sender, RoutedEventArgs e) => CopyShownResult();

        private void OnPasteClick(object sender, RoutedEventArgs e) => PasteFromClipboard();

        private void OnHistoryClick(object sender, RoutedEventArgs e) => ShowHistory(!IsHistoryOpen);

        private void OnCopyRowClick(object sender, RoutedEventArgs e) => Copy(CalculationOf(sender).Result);

        private void OnUseRowClick(object sender, RoutedEventArgs e)
        {
            calculator.Recall(CalculationOf(sender).Value);
            ShowHistory(false);
            Render();
            Speak(CalculationOf(sender).Result);
        }

        private void OnClearHistoryClick(object sender, RoutedEventArgs e)
        {
            // A second press confirms, because clearing cannot be undone.
            if (Equals(ClearHistoryButton.Content, ClearHistoryLabel))
            {
                ClearHistoryButton.Content = "Press again to clear";
                return;
            }
            history.Clear();
            RenderHistory();
            HistoryButton.Focus();
            Say("History cleared");
        }

        private static Calculation CalculationOf(object sender) => (Calculation)((FrameworkElement)sender).DataContext;

        private bool IsHistoryOpen => HistoryPanel.Visibility == Visibility.Visible;

        private void ShowHistory(bool open)
        {
            if (open == IsHistoryOpen) return;
            bool hadFocus = HistoryPanel.IsKeyboardFocusWithin;
            HistoryPanel.Visibility = open ? Visibility.Visible : Visibility.Collapsed;
            // Hidden, not collapsed, so that the window layout stays the same.
            Keypad.Visibility = open ? Visibility.Hidden : Visibility.Visible;
            HistoryButton.Content = open ? "Keypad" : "History";
            if (open)
            {
                RenderHistory();
                HistoryScroll.ScrollToTop();
                HistoryButton.Focus();
            }
            else if (hadFocus)
            {
                HistoryButton.Focus();
            }
        }

        private void RenderHistory()
        {
            bool isEmpty = history.Entries.Count == 0;
            HistoryList.ItemsSource = history.Entries;
            HistoryEmptyText.Visibility = isEmpty ? Visibility.Visible : Visibility.Collapsed;
            ClearHistoryButton.Visibility = isEmpty ? Visibility.Collapsed : Visibility.Visible;
            ClearHistoryButton.Content = ClearHistoryLabel;
        }

        private void CopyShownResult()
        {
            Display display = calculator.GetDisplay();
            if (display.IsError || display.Result.Length == 0) Say("Nothing to copy");
            else Copy(display.Result);
        }

        /// <summary>Copies a plain minus, so the number can be pasted into a spreadsheet.</summary>
        private void Copy(string number)
        {
            string text = number.Replace('−', '-');
            Say(TryCopy(text) || TryCopy(text) ? "Copied" : "Could not copy");
        }

        private static bool TryCopy(string text)
        {
            try
            {
                Clipboard.SetText(text);
                return true;
            }
            catch (ExternalException)
            {
                // Another program opened the clipboard at the same moment. That
                // can happen after the text was stored, so look before giving up.
                return ClipboardText() == text;
            }
        }

        /// <summary>The copied text, empty for other content, or null while the clipboard is in use.</summary>
        private static string? ClipboardText()
        {
            try
            {
                return Clipboard.GetText();
            }
            catch (ExternalException)
            {
                return null;
            }
        }

        private void PasteFromClipboard()
        {
            string? text = ClipboardText();
            if (text == null)
            {
                Say("Could not paste");
                return;
            }
            if (!calculator.Paste(text))
            {
                Say("No number to paste");
                return;
            }
            ShowHistory(false);
            Render();
            Say("Pasted");
        }
    }
}
