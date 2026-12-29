// Serwer MSW domeny. Zapytanie pod adres bez obsługi wywraca test, zamiast po cichu pokazać
// pusty ekran.

import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { afterAll, afterEach, beforeAll } from 'vitest'

import { aPage, aQueue, aSummary } from '@/features/reels/test/fixtures'

export const BASE = '/reels/api/v1'

export const server = setupServer(
  http.get(`${BASE}/session`, () => new HttpResponse(null, { status: 204 })),
  http.get(`${BASE}/reels`, () => HttpResponse.json(aPage([aSummary()]))),
  http.get(`${BASE}/filters`, () =>
    HttpResponse.json({ contentTypes: ['Podróże', 'Przepis'], collections: [] }),
  ),
  http.get(`${BASE}/queue`, () => HttpResponse.json(aQueue())),
)

export function useReelsApi(): void {
  beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
  afterEach(() => server.resetHandlers())
  afterAll(() => server.close())
}

export function refusal(status: number, errorCode: string, message: string) {
  return HttpResponse.json({ errorCode, message, timestamp: '2026-12-28T10:00:00Z' }, { status })
}

/** Adresy zapytań o listę rolek, w kolejności. */
export function recordListRequests(): URL[] {
  const requests: URL[] = []
  server.use(
    http.get(`${BASE}/reels`, ({ request }) => {
      requests.push(new URL(request.url))
      return HttpResponse.json(aPage([aSummary()], { totalElements: 45, totalPages: 3 }))
    }),
  )
  return requests
}

/** Linki wysłane do kolejki, w kolejności. */
export function recordAddedLinks(): string[] {
  const links: string[] = []
  server.use(
    http.post<never, { urls: string[] }>(`${BASE}/reels`, async ({ request }) => {
      const { urls } = await request.json()
      links.push(...urls)
      const items = urls.map((url, index) =>
        url.includes('/reel/') || url.includes('/p/')
          ? { url, shortcode: url.split('/')[4], outcome: 'QUEUED', position: index + 1 }
          : { url, shortcode: null, outcome: 'INVALID_LINK', position: null },
      )
      return HttpResponse.json({ queued: 1, items })
    }),
  )
  return links
}

export { http, HttpResponse }
