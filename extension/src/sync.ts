// Synchronizacja listy zapisanych, która jest otwarta na karcie.

import type { ImportRequest, ImportResponse } from '@reels/api-client'

import { goToTop, readList, runOnPage, scrollOn, showMessage } from './page'
import { post } from './server'

/** Lista idzie od najnowszych, więc za tyloma znanymi rolkami z rzędu leżą już same znane. */
const KNOWN_IN_A_ROW = 20

type SavedReel = ImportRequest['reels'][number]

/**
 * Zbiera rolki aż do znanych i dopiero wtedy wysyła wszystkie naraz. Zamknięcie karty w połowie
 * niczego więc nie zapisuje, a następna próba nie pominie reszty.
 */
export async function syncList(tabId: number, url: string): Promise<string> {
  const isCollection = !url.includes('/saved/all-posts')
  const found = new Map<string, SavedReel>()
  let unchecked: SavedReel[] = []
  let searching = true

  await runOnPage(tabId, goToTop)
  while (searching) {
    const { name, reels } = await runOnPage(tabId, readList)
    const collection = (isCollection && name) || undefined
    const fresh = reels
      .filter((reel) => !found.has(reel))
      .map((reel) => ({ url: reel, collection }))
    fresh.forEach((reel) => found.set(reel.url, reel))
    unchecked.push(...fresh)
    const progress = `Szukam nowych rolek, przejrzane: ${found.size}. Zostaw tę kartę na wierzchu.`
    await runOnPage(tabId, showMessage, progress)
    if (unchecked.length >= KNOWN_IN_A_ROW) {
      searching = (await countNew(unchecked)) > 0
      unchecked = []
    }
    searching &&= await runOnPage(tabId, scrollOn)
  }

  if (found.size === 0) return 'Nie widzę tu rolek. Poczekaj, aż lista się wczyta, i kliknij znowu.'
  const { added } = await importReels([...found.values()])
  return added > 0 ? `Nowe rolki w kolejce: ${added}` : 'Nie ma tu nowych rolek'
}

async function countNew(reels: SavedReel[]): Promise<number> {
  const { added } = await importReels(reels, '?dryRun=true')
  return added
}

function importReels(reels: SavedReel[], query = ''): Promise<ImportResponse> {
  const request: ImportRequest = { reels }
  return post(`/imports${query}`, request)
}
