import { runInNewContext } from 'node:vm';
import { describe, expect, it } from 'vitest';
import template from '../build/service-worker.js?raw';
import { type BuiltFile, renderServiceWorker } from '../build/offline';

const ORIGIN = 'https://calc.test/';
const FILES: BuiltFile[] = [
  { path: 'index.html', content: '<html>' },
  { path: 'assets/app.js', content: 'app' },
];

type Listener = (event: Record<string, unknown>) => void;

/** Runs the rendered worker against an in-memory cache store and a fake network. */
function startWorker(source: string, network: (url: string) => Response, stores = new Map<string, Map<string, Response>>()) {
  const listeners = new Map<string, Listener>();
  runInNewContext(source, {
    self: {
      registration: { scope: ORIGIN },
      addEventListener: (type: string, listener: Listener) => listeners.set(type, listener),
    },
    caches: {
      open: async (name: string) => {
        const store = stores.get(name) ?? new Map<string, Response>();
        stores.set(name, store);
        return {
          put: async (url: string, response: Response) => void store.set(url, response),
          match: async (url: string) => store.get(url)?.clone(),
        };
      },
      keys: async () => [...stores.keys()],
      delete: async (name: string) => stores.delete(name),
    },
    fetch: async (request: Request) => network(request.url),
    Request,
    URL,
  });
  return {
    stores,
    async run(type: 'install' | 'activate') {
      let work: unknown;
      listeners.get(type)?.({ waitUntil: (promise: unknown) => (work = promise) });
      await work;
    },
    /** The worker's answer, or undefined when it leaves the request alone. */
    async get(path: string, method = 'GET'): Promise<string | undefined> {
      let answer: Promise<Response> | undefined;
      listeners.get('fetch')?.({
        request: new Request(new URL(path, ORIGIN), { method }),
        respondWith: (response: Promise<Response>) => (answer = response),
      });
      return (await answer)?.text();
    },
  };
}

const reply = (body: string, type: string) => new Response(body, { headers: { 'content-type': type } });
const online = (url: string) => (url === ORIGIN ? reply('page', 'text/html') : reply('script', 'text/javascript'));

describe('offline worker', () => {
  it('serves every stored file without the network', async () => {
    let connected = true;
    const worker = startWorker(renderServiceWorker(template, FILES), (url) => {
      if (!connected) throw new Error('offline');
      return online(url);
    });
    await worker.run('install');
    connected = false;
    expect(await worker.get('./')).toBe('page');
    expect(await worker.get('./?source=shortcut')).toBe('page');
    expect(await worker.get('./index.html')).toBe('page');
    expect(await worker.get('./assets/app.js')).toBe('script');
  });

  it('leaves other requests alone', async () => {
    const worker = startWorker(renderServiceWorker(template, FILES), online);
    await worker.run('install');
    expect(await worker.get('./unknown')).toBeUndefined();
    expect(await worker.get('https://elsewhere.test/')).toBeUndefined();
    expect(await worker.get('./', 'POST')).toBeUndefined();
  });

  it('refuses a release when the host sends the page in place of a file', async () => {
    const worker = startWorker(renderServiceWorker(template, FILES), () => reply('page', 'text/html'));
    await expect(worker.run('install')).rejects.toThrow('./assets/app.js');
    expect(worker.stores.size).toBe(0);
  });

  it('removes only its own old releases', async () => {
    const stores = new Map([
      ['simple-calc-old', new Map<string, Response>()],
      ['another-app', new Map<string, Response>()],
    ]);
    const worker = startWorker(renderServiceWorker(template, FILES), online, stores);
    await worker.run('install');
    await worker.run('activate');
    expect([...stores.keys()]).toEqual(['another-app', expect.stringMatching(/^simple-calc-[0-9a-f]{16}$/)]);
  });

  it('gets a new version whenever a file changes', () => {
    const changed = FILES.map((file) => ({ ...file, content: `${String(file.content)}!` }));
    expect(renderServiceWorker(template, FILES)).toBe(renderServiceWorker(template, [...FILES].reverse()));
    expect(renderServiceWorker(template, changed)).not.toBe(renderServiceWorker(template, FILES));
  });
});
