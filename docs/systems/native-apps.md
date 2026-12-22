# Windows and Android apps

Last verified: 2026-12-22

Two native apps next to the web app. Each has its own code and its own copy of the
calculation rules; neither contains a web page or uses the network.

| | Windows | Android |
|---|---|---|
| Code | [apps/windows](../../apps/windows/) | [apps/android](../../apps/android/) |
| Language and screen | C#, WPF | Kotlin, Jetpack Compose |
| Rules | `SimpleCalc/Calc/` | `calc/` package |
| Runs on | Windows 11, Windows 10 1903 or later | Android 8.0 or later |
| Needs | .NET Framework 4.8, already part of those Windows versions | Nothing |
| Identity | Uninstall key `SimpleCalc`, installed per user | `app.digitronics.simplecalc` |

## Keep the three versions the same

[calculator-cases.tsv](../../test/shared/calculator-cases.tsv) records what the web
engine shows after every key press. All three test suites replay it.

To change a rule:

1. Change `src/calc/` and its tests, then [calculator.md](calculator.md).
2. Run `npx vitest run -u` and read the difference in the recorded file.
3. Change `Calculator.cs` and `Calculator.kt` until their tests pass again.

Colours and labels are also copied by hand: `src/styles.css` to `Theme.cs` and
`Palette.kt`, and `index.html` to `MainWindow.xaml` and `CalculatorScreen.kt`.

## Differences from the web app

- Windows: Ctrl+H opens the history, which is kept in
  `%LOCALAPPDATA%\Simple Calc\history.tsv` and removed when the app is uninstalled.
- Android: the history is in the app's private storage and is not backed up.
- Windows: a Windows contrast theme replaces the colours.
- Android: the calculation survives rotation and Android closing the app in the
  background. Keys give a light vibration when the phone has that turned on.

## Build and test

Windows, on Windows or Linux with the .NET SDK 10 and NSIS, from `apps/windows`:

```sh
dotnet test SimpleCalc.Tests
dotnet build SimpleCalc -c Release
mkdir -p out && makensis -WX -DVERSION=1.1.0 installer.nsi   # out/SimpleCalc-Setup-1.1.0.exe
```

Android, with JDK 21 and `ANDROID_HOME` set, from `apps/android`:

```sh
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

The screen tests save pictures in `app/build/screenshots/`.

## Release

- **Versions:** raise `Version` in `SimpleCalc.csproj` and in `app.manifest`, and
  `versionCode` and `versionName` in `app/build.gradle.kts`. `versionCode` must
  always go up.
- **Android signing:** `sign.sh` reads the key from standard input. The key is in
  MyVault as "Simple Calc — Android signing key"; ask for it there with `--stdin`.
  Never replace it: phones refuse an update signed with another key. `sign.sh`
  checks the result against `release-certificate.sha256`, which is public.
- **Windows signing:** there is no code signing certificate, so Windows SmartScreen
  can warn the first time the installer runs.
- There are no automatic updates. Installing a newer version over the old one works
  on both systems.
