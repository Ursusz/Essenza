import { vi } from 'vitest';

type Reply = { status?: number; body?: unknown };
type Route = Reply | Reply[] | ((request: { url: URL; init?: RequestInit }) => Reply);

/**
 * Stubs fetch for the API: keys are "METHOD /path" without /api/v1 (query string ignored).
 * An array answers in order and then repeats its last reply. Unknown routes answer 404.
 */
export function mockApi(routes: Record<string, Route>) {
  const calls: { method: string; path: string; init?: RequestInit }[] = [];
  const counters = new Map<string, number>();

  const fetchMock = vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(String(input), 'https://essenza.test');
    const method = (init?.method ?? 'GET').toUpperCase();
    const path = url.pathname.replace(/^\/api\/v1/, '');
    const key = `${method} ${path}`;
    calls.push({ method, path: path + url.search, init });

    const route = routes[key];
    let reply: Reply;
    if (route === undefined) {
      reply = { status: 404, body: { code: 'NOT_FOUND', detail: `${key} nu există` } };
    } else if (typeof route === 'function') {
      reply = route({ url, init });
    } else if (Array.isArray(route)) {
      const n = counters.get(key) ?? 0;
      counters.set(key, n + 1);
      reply = route[Math.min(n, route.length - 1)];
    } else {
      reply = route;
    }
    const status = reply.status ?? 200;
    return new Response(status === 204 ? null : JSON.stringify(reply.body ?? {}), {
      status,
      headers: { 'Content-Type': 'application/json' },
    });
  });

  vi.stubGlobal('fetch', fetchMock);
  return { fetchMock, calls };
}

export const perfumeSummary = (id: number, name: string) => ({
  id,
  name,
  brand: `Brand ${id}`,
  concentration: 'EDP',
  ratingScore: 4.2,
});

export const perfumeDetail = (id: number, name: string) => ({
  ...perfumeSummary(id, name),
  releaseYear: 2019,
  description: null,
  ratingCount: 128,
  longevityAvg: 4.1,
  seasonShare: { AUTUMN: 0.7, WINTER: 0.5 },
  notes: { top: ['bergamotă', 'lămâie'], middle: ['iasomie'], base: ['santal', 'mosc'] },
});
