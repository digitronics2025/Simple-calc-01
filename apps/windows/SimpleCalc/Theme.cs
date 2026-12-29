using System;
using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Interop;
using System.Windows.Media;
using Microsoft.Win32;

namespace SimpleCalc
{
    /// <summary>
    /// The colours of the web app (src/styles.css), chosen by the Windows app
    /// mode. A Windows contrast theme always wins over both.
    /// </summary>
    internal static class Theme
    {
        private const int DwmUseImmersiveDarkMode = 20;

        private static readonly (string Name, string Light, string Dark, Func<Color> Contrast)[] Colors =
        {
            ("Window", "#FFFFFF", "#161A22", () => SystemColors.WindowColor),
            ("Text", "#111827", "#F3F4F6", () => SystemColors.WindowTextColor),
            ("MutedText", "#4B5563", "#A7AFBD", () => SystemColors.WindowTextColor),
            ("Error", "#B91C1C", "#FF9B94", () => SystemColors.WindowTextColor),
            ("Focus", "#7C3AED", "#C4B5FD", () => SystemColors.HighlightColor),
            ("KeyBorder", "#00FFFFFF", "#00FFFFFF", () => SystemColors.ControlTextColor),
            ("Key", "#F1F3F6", "#242A35", () => SystemColors.ControlColor),
            ("KeyHover", "#E4E8EE", "#2E3542", () => SystemColors.HighlightColor),
            ("KeyText", "#111827", "#F3F4F6", () => SystemColors.ControlTextColor),
            ("ToolHoverText", "#1D4ED8", "#A9C5FF", () => SystemColors.HighlightTextColor),
            ("KeyHoverText", "#111827", "#F3F4F6", () => SystemColors.HighlightTextColor),
            ("Function", "#E5E8EE", "#313846", () => SystemColors.ControlColor),
            ("FunctionHover", "#D7DCE4", "#3B4354", () => SystemColors.HighlightColor),
            ("Clear", "#B91C1C", "#FF9B94", () => SystemColors.ControlTextColor),
            ("ClearHover", "#B91C1C", "#FF9B94", () => SystemColors.HighlightTextColor),
            ("Operator", "#DCE7FD", "#1E3257", () => SystemColors.ControlColor),
            ("OperatorHover", "#C9D9FB", "#273F6D", () => SystemColors.HighlightColor),
            ("OperatorText", "#1D4ED8", "#A9C5FF", () => SystemColors.ControlTextColor),
            ("OperatorHoverText", "#1D4ED8", "#A9C5FF", () => SystemColors.HighlightTextColor),
            ("Equals", "#1D4ED8", "#7AA7FF", () => SystemColors.ControlColor),
            ("EqualsHover", "#1E40AF", "#97BAFF", () => SystemColors.HighlightColor),
            ("EqualsText", "#FFFFFF", "#0B1020", () => SystemColors.ControlTextColor),
            ("EqualsHoverText", "#FFFFFF", "#0B1020", () => SystemColors.HighlightTextColor),
        };

        public static void Apply(ResourceDictionary resources)
        {
            bool contrast = SystemParameters.HighContrast;
            bool dark = IsDark();
            foreach (var (name, light, darkColor, contrastColor) in Colors)
            {
                Color color = contrast
                    ? contrastColor()
                    : (Color)ColorConverter.ConvertFromString(dark ? darkColor : light);
                var brush = new SolidColorBrush(color);
                brush.Freeze();
                resources[name] = brush;
            }
        }

        public static void ApplyToTitleBar(Window window)
        {
            IntPtr handle = new WindowInteropHelper(window).Handle;
            int dark = IsDark() && !SystemParameters.HighContrast ? 1 : 0;
            // Windows versions without a dark title bar return an error, which is fine.
            if (handle != IntPtr.Zero) _ = DwmSetWindowAttribute(handle, DwmUseImmersiveDarkMode, ref dark, sizeof(int));
        }

        private static bool IsDark() =>
            Registry.GetValue(
                @"HKEY_CURRENT_USER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize",
                "AppsUseLightTheme",
                1) is int light && light == 0;

        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(IntPtr window, int attribute, ref int value, int size);
    }
}
