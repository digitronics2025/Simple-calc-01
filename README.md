# Simple Calc

A small calculator web app. It uses standard operator precedence (2 + 3 × 4 = 14)
and exact decimal arithmetic (0.1 + 0.2 = 0.3). You can use it with touch, mouse or
keyboard, on a phone or a desktop, in light or dark mode. It is a static site: no
server and no accounts. After the first visit it needs no network.

## Install it on Windows and Android

Simple Calc is an installable web app. Open its web address once while online, then:

- **Windows (Edge or Chrome):** use the install icon at the right of the address bar.
- **Android (Chrome):** open the ⋮ menu and choose the install or Add to Home screen option.

There are also separate native apps, a Windows installer and an Android APK. See
[docs/systems/native-apps.md](docs/systems/native-apps.md).

The installed web app has its own icon and window, and opens with no network. How updates and
offline storage work: [docs/systems/offline.md](docs/systems/offline.md).

## Run it

Requires Node.js 22.13 or newer on the 22 line, or Node.js 24 or 26 and later. The
test and lint tools do not support Node 20 or the odd-numbered Node 25.

```sh
npm install
npm run dev        # development server with live reload
```

```sh
npm run build      # static site in dist/
npm run preview    # serve dist/ locally
```

`dist/` can be hosted by any static file server. Opening `index.html` straight from
disk does not work, because browsers block ES modules on `file://`.

## Checks

```sh
npm test           # unit and DOM tests (Vitest + jsdom)
npm run lint       # ESLint
npm run typecheck  # TypeScript
```

## Keyboard

| Key | Action |
|---|---|
| `0`–`9`, `.` (or numpad `,`) | Enter a number |
| `+` `-` `*` `/` | Operators |
| `Enter` or `=` | Equals |
| `Backspace` | Delete the last digit |
| `Escape` | Clear, or close the history |
| `Ctrl+C` | Copy the result |
| `Ctrl+V` | Paste a number |

Copied numbers may use spaces, commas or points and a currency, such as `1 234,56` or
`2 490 DH`. A comma before exactly three digits separates thousands, so
`2,500` is 2500, while `2,5` and `2.500` have decimals.

## Layout

- `src/calc/` holds the calculation engine: exact arithmetic and the key-press
  state machine. It is pure TypeScript with no DOM. See
  [docs/systems/calculator.md](docs/systems/calculator.md).
- `src/ui/` holds the DOM wiring: button clicks, keyboard mapping and rendering.
- `public/` holds the install details (`manifest.webmanifest`) and the app icons.
- `build/` holds the build step that writes the offline worker, `dist/sw.js`.
- `apps/windows/` and `apps/android/` hold the native apps, each with its own copy of
  the calculation rules.
- `test/` holds the Vitest suites, and in `test/shared/` the recorded cases that all
  three versions must pass.
