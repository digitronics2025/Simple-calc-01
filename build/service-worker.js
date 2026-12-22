/*
 * Offline support for the built app. vite.config.ts fills in the two
 * placeholders below and writes the result to dist/sw.js.
 *
 * Every file of a release is stored together and served from that store, so the
 * app opens with no network and never mixes two releases. A new release is
 * stored in the background and takes over once every window of the old one is
 * closed, so an update cannot interrupt a calculation.
 */
const CACHE_PREFIX = 'simple-calc-';
const CACHE = CACHE_PREFIX + '__VERSION__';
const SHELL = './';
const FILES = __FILES__;

const absolute = (path) => new URL(path, self.registration.scope).href;

async function download(path) {
  const response = await fetch(new Request(absolute(path), { cache: 'reload' }));
  // The host answers a missing file with the HTML page and status 200. Storing
  // that in place of a script would break the app until the next release.
  const isHtml = (response.headers.get('content-type') ?? '').includes('text/html');
  if (!response.ok || response.redirected || isHtml !== (path === SHELL)) {
    throw new Error(`Cannot store ${path} for offline use`);
  }
  return response;
}

async function install() {
  // Download everything first: a failed release leaves nothing half-stored.
  const responses = await Promise.all(FILES.map(download));
  const cache = await caches.open(CACHE);
  await Promise.all(FILES.map((path, i) => cache.put(absolute(path), responses[i])));
}

async function removeOldReleases() {
  const names = await caches.keys();
  await Promise.all(names.filter((n) => n.startsWith(CACHE_PREFIX) && n !== CACHE).map((n) => caches.delete(n)));
}

self.addEventListener('install', (event) => event.waitUntil(install()));
self.addEventListener('activate', (event) => event.waitUntil(removeOldReleases()));

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  const url = new URL(event.request.url);
  url.search = '';
  url.hash = '';
  if (url.href === absolute('./index.html')) url.href = absolute(SHELL);
  // Anything that is not a file of this release goes to the network untouched.
  if (!FILES.some((path) => absolute(path) === url.href)) return;
  event.respondWith(
    caches
      .open(CACHE)
      .then((cache) => cache.match(url.href, { ignoreVary: true }))
      .then((stored) => stored ?? fetch(event.request)),
  );
});
