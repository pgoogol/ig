import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

import {
  API,
  http,
  HttpResponse,
  installChrome,
  recordImports,
  SERVER,
  server,
  shownMessage,
} from './test/chrome'
import { reels, showSavedList } from './test/instagram'

const REEL = 'https://www.instagram.com/autor/reel/ROLKA000001/'

/** Serwer z jednym wynikiem dla każdej rolki. Zapisuje treść i token kolejnych żądań. */
function recordReels(outcome: string, position?: number) {
  const requests: { token: string | null; body: unknown }[] = []
  server.use(
    http.post(`${API}/reels`, async ({ request }) => {
      requests.push({ token: request.headers.get('Authorization'), body: await request.json() })
      return HttpResponse.json({ queued: 1, items: [{ url: REEL, outcome, position }] })
    }),
  )
  return requests
}

describe('kliknięcie ikony', () => {
  let onClick: typeof import('./background').onClick
  const click = (url?: string) => onClick({ id: 7, url } as chrome.tabs.Tab)

  beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
  beforeEach(async () => {
    installChrome()
    document.body.innerHTML = ''
    vi.resetModules()
    onClick = (await import('./background')).onClick
  })
  afterEach(() => {
    server.resetHandlers()
    vi.unstubAllGlobals()
  })
  afterAll(() => server.close())

  it('na rolce wysyła ją do kolejki i mówi, na którym jest miejscu', async () => {
    const requests = recordReels('QUEUED', 3)

    await click(REEL)

    expect(requests).toEqual([
      { token: `Bearer ${SERVER.token}`, body: { urls: [REEL], source: 'CHROME_EXT' } },
    ])
    expect(shownMessage()).toBe('Rolka jest w kolejce, miejsce 3')
  })

  it.each([
    ['ALREADY_ANALYZED', 'Notatka z tej rolki już jest'],
    ['INVALID_LINK', 'Tu nie ma rolki. Otwórz ją albo jedną z list zapisanych.'],
  ])('wynik %s tłumaczy na zdanie', async (outcome, message) => {
    recordReels(outcome)

    await click('https://www.instagram.com/ja/saved/')

    expect(shownMessage()).toBe(message)
  })

  it('na liście zapisanych synchronizuje, a drugie kliknięcie w trakcie nic nie robi', async () => {
    const imports = recordImports()
    showSavedList('Remont', reels(4))
    const list = 'https://www.instagram.com/ja/saved/remont/17900000000000000/'

    await Promise.all([click(list), click(list)])

    expect(imports).toHaveLength(1)
  })

  it('zły token i niedziałający serwer kończą się wskazówką', async () => {
    server.use(http.post(`${API}/reels`, () => new HttpResponse(null, { status: 401 })))
    await click(REEL)
    expect(shownMessage()).toBe('Serwer odrzucił token. Popraw go w opcjach')

    server.use(http.post(`${API}/reels`, () => HttpResponse.error()))
    await click(REEL)
    expect(shownMessage()).toContain(`Nie mogę się połączyć z ${SERVER.address}`)
  })

  it.each([
    ['poza Instagramem', { server: SERVER }, 'https://example.com/'],
    ['na stronie, której adresu nie zna', { server: SERVER }, undefined],
    ['przed podaniem serwera', {}, REEL],
  ])('%s otwiera opcje', async (_, stored, url) => {
    const { openOptionsPage } = installChrome(stored)

    await click(url)

    expect(openOptionsPage).toHaveBeenCalledOnce()
    expect(shownMessage()).toBeUndefined()
  })
})
