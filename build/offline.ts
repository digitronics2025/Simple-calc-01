import { createHash } from 'node:crypto';
import { readFileSync, readdirSync, writeFileSync } from 'node:fs';
import { join, relative, resolve, sep } from 'node:path';
import type { Plugin } from 'vite';

export interface BuiltFile {
  /** Path from the site root, with forward slashes. */
  path: string;
  content: Uint8Array | string;
}

/** Fills in the worker with the files to store and a version derived from them. */
export function renderServiceWorker(template: string, files: readonly BuiltFile[]): string {
  const sorted = [...files].sort((a, b) => (a.path < b.path ? -1 : 1));
  const hash = createHash('sha256').update(template);
  for (const file of sorted) hash.update(`\0${file.path}\0`).update(file.content);
  // The host redirects index.html to its folder, and browsers refuse a stored
  // redirect as a page, so the page is listed by its folder address.
  const paths = sorted.map(({ path }) => (path === 'index.html' ? './' : `./${path}`));
  return template
    .replace('__VERSION__', () => hash.digest('hex').slice(0, 16))
    .replace('__FILES__', () => JSON.stringify(paths));
}

/** Writes dist/sw.js after a build, listing every file that was built. */
export function offline(): Plugin {
  let outDir = '';
  return {
    name: 'simple-calc-offline',
    apply: 'build',
    configResolved(config) {
      outDir = resolve(config.root, config.build.outDir);
    },
    closeBundle() {
      const files = readdirSync(outDir, { recursive: true, withFileTypes: true })
        .filter((entry) => entry.isFile())
        .map((entry) => join(entry.parentPath, entry.name))
        .map((file) => ({ path: relative(outDir, file).split(sep).join('/'), content: readFileSync(file) }))
        .filter(({ path }) => path !== 'sw.js');
      const template = readFileSync(new URL('./service-worker.js', import.meta.url), 'utf8');
      writeFileSync(join(outDir, 'sw.js'), renderServiceWorker(template, files));
    },
  };
}
