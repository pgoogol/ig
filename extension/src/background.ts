// Kliknięcie ikony. Na liście zapisanych synchronizuje ją, a wszędzie indziej na Instagramie
// wysyła otwartą rolkę. Poza Instagramem i przed podaniem serwera otwiera opcje.

import type { SubmitItemResponse, SubmitReelsRequest, SubmitReelsResponse } from '@reels/api-client'

import { runOnPage, showMessage } from './page'
import { loadServer, post } from './server'
import { syncList } from './sync'

const outcomes: Record<SubmitItemResponse['outcome'], string> = {
  QUEUED: 'Rolka jest w kolejce',
  IN_PROGRESS: 'Ta rolka już się przetwarza',
  ALREADY_ANALYZED: 'Notatka z tej rolki już jest',
  INVALID_LINK: 'Tu nie ma rolki. Otwórz ją albo jedną z list zapisanych.',
}

/** Karty, na których coś trwa. Drugie przewijanie naraz gubiłoby kafelki. */
const busy = new Set<number>()

chrome.action.onClicked.addListener(onClick)

export async function onClick({ id: tabId, url = '' }: chrome.tabs.Tab): Promise<void> {
  const onInstagram = url.startsWith('https://www.instagram.com/')
  if (!tabId || !onInstagram || !(await loadServer())) {
    await chrome.runtime.openOptionsPage()
    return
  }
  if (busy.has(tabId)) return

  busy.add(tabId)
  const isSavedList = /^https:\/\/[^/]+\/[^/]+\/saved\/[^/?]+/.test(url)
  const work = isSavedList ? syncList(tabId, url) : sendReel(url)
  const message = await work.catch((error: Error) => error.message)
  busy.delete(tabId)
  await runOnPage(tabId, showMessage, message)
}

async function sendReel(url: string): Promise<string> {
  const request: SubmitReelsRequest = { urls: [url], source: 'CHROME_EXT' }
  const { items } = await post<SubmitReelsResponse>('/reels', request)
  const [{ outcome, position }] = items
  return position ? `${outcomes[outcome]}, miejsce ${position}` : outcomes[outcome]
}
