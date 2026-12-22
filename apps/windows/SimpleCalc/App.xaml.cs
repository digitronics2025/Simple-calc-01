using System.Windows;
using Microsoft.Win32;

namespace SimpleCalc
{
    public partial class App : Application
    {
        protected override void OnStartup(StartupEventArgs e)
        {
            base.OnStartup(e);
            Theme.Apply(Resources);
            SystemEvents.UserPreferenceChanged += OnUserPreferenceChanged;
        }

        protected override void OnExit(ExitEventArgs e)
        {
            SystemEvents.UserPreferenceChanged -= OnUserPreferenceChanged;
            base.OnExit(e);
        }

        /// <summary>Follows a switch between light, dark and contrast themes at once.</summary>
        private void OnUserPreferenceChanged(object sender, UserPreferenceChangedEventArgs e)
        {
            Dispatcher.BeginInvoke(() =>
            {
                Theme.Apply(Resources);
                foreach (Window window in Windows) Theme.ApplyToTitleBar(window);
            });
        }
    }
}
