# Install and offline use

Last verified: 2026-12-22 (Chromium, against the built site under `wrangler dev`)

This is the web app installed from the browser. The separate native apps are in
[native-apps.md](native-apps.md).

## Parts

| File | Role |
|---|---|
| [manifest.webmanifest](../../public/manifest.webmanifest) | Name, icons, colours and window style used when the app is installed. |
| [service-worker.js](../../build/service-worker.js) | Template of the worker that stores the app on the device and serves it. |
| [build/offline.ts](../../build/offline.ts) | Vite plugin: lists every built file, derives a version from their content, writes `dist/sw.js`. |
| [src/ui/offline.ts](../../src/ui/offline.ts) | Registers the worker. Built app only, never the dev server. |

## Rules

- **Keep the manifest `id` as `/`.** Changing it makes browsers treat installed
  copies as a different app.
- **Keep `sw.js` at the site root under that name.** Installed copies check that
  address for updates.
- All files of a release are stored together, and the release is served from that
  store, so an open app never mixes two releases.
- A new release downloads in the background and takes over after every window of
  the app is closed. It never reloads the page, so a calculation is not lost.
- Only files of the release are answered by the worker. Everything else goes to
  the network.

## Gotchas

- The host answers a missing file with `index.html` and status 200
  (`not_found_handling` in `wrangler.jsonc`). The worker refuses to store such an
  answer, and the previous release keeps working.
- The host redirects `/index.html` to `/`, and browsers reject a stored redirect
  as a page. The worker therefore stores the page as `./`.
- Offline use needs HTTPS or `localhost`, and one online visit first.

## Recheck

Run `npm run build` and `npm run preview`, open the page, switch the browser to
offline in its developer tools, and reload. The calculator must still open and work.
The PNG icons are drawn from [icon.svg](../../public/icons/icon.svg); the maskable
one has square corners and the symbols at 80% size.
