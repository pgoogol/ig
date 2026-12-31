import { afterAll, afterEach, beforeAll, beforeEach, describe, expect, it, vi } from 'vitest'

import { syncList } from './sync'
import { installChrome, recordImports, server, shownMessage } from './test/chrome'
import { linkTo, reels, showSavedList } from './test/instagram'

const COLLECTION = 'https://www.instagram.com/ja/saved/remont/17900000000000000/'
const ALL = 'https://www.instagram.com/ja/saved/all-posts/'

describe('synchronizacja listy zapisanych', () => {
  beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
  beforeEach(() => void installChrome())
  afterEach(() => {
    server.resetHandlers()
    vi.unstubAllGlobals()
  })
  afterAll(() => server.close())

  it('przechodzi całą listę i wysyła wszystkie rolki naraz, z nazwą kolekcji', async () => {
    const imports = recordImports()
    const tiles = reels(70)
    showSavedList('Remont', tiles)

    expect(await syncList(1, COLLECTION)).toBe('Nowe rolki w kolejce: 70')

    const saved = imports.filter((it) => !it.dryRun)
    expect(saved).toHaveLength(1)
    expect(saved[0].reels).toEqual(
      tiles.map((tile) => ({ url: linkTo(tile), collection: 'Remont' })),
    )
  })

  it('kończy, gdy serwer zna dwadzieścia rolek z rzędu', async () => {
    const [fresh, old] = [reels(5, 'NOWA'), reels(300, 'ZNANA')]
    const imports = recordImports((url) => url.includes('ZNANA'))
    showSavedList('Remont', [...fresh, ...old])

    expect(await syncList(1, COLLECTION)).toBe('Nowe rolki w kolejce: 5')

    const sent = imports.at(-1)!
    expect(sent.dryRun).toBe(false)
    expect(sent.reels.slice(0, 5).map((reel) => reel.url)).toEqual(fresh.map(linkTo))
    expect(sent.reels.length).toBeLessThan(80)
  })

  it('zaczyna od góry, choćby lista była już przewinięta', async () => {
    const imports = recordImports()
    showSavedList('Remont', reels(120), { startAt: 25 })

    await syncList(1, COLLECTION)

    expect(imports.at(-1)!.reels).toHaveLength(120)
  })

  it('pomija zdjęcia i karuzele, a na liście wszystkich nie zmyśla kolekcji', async () => {
    const imports = recordImports()
    const reel = { href: '/p/ROLKA000001/', icon: 'Clip' }
    const others = [{ href: '/p/ZDJECIE0001/' }, { href: '/p/KARUZELA001/', icon: 'Karuzela' }]
    showSavedList('Wszystkie posty', [...others, reel])

    await syncList(1, ALL)

    expect(imports).toEqual([{ dryRun: false, reels: [{ url: linkTo(reel) }] }])
  })

  it('przerwana w połowie niczego nie zapisuje', async () => {
    const imports = recordImports()
    showSavedList('Remont', reels(200))
    const scrollBy = window.scrollBy as (x: number, y: number) => void
    let steps = 0
    vi.stubGlobal('scrollBy', (x: number, y: number) => {
      steps += 1
      if (steps > 12) throw new Error('No tab with id: 1')
      scrollBy(x, y)
    })

    await expect(syncList(1, COLLECTION)).rejects.toThrow('No tab with id')

    expect(imports.length).toBeGreaterThan(0)
    expect(imports.every((it) => it.dryRun)).toBe(true)
  })

  it('mówi, ile już przejrzała, a na pustej liście prosi o cierpliwość', async () => {
    const imports = recordImports()
    showSavedList('Remont', [{ href: '/p/ZDJECIE0001/' }])

    expect(await syncList(1, COLLECTION)).toContain('Nie widzę tu rolek')

    expect(imports).toEqual([])
    expect(shownMessage()).toContain('przejrzane: 0')
  })
})
