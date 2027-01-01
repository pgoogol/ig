// Przeglądarka i serwer na niby.

import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { vi } from 'vitest'

export const SERVER = { address: 'http://notatki.example', token: 'x'.repeat(32) }
export const API = `${SERVER.address}/reels/api/v1`

export const server = setupServer()

/** Nowa, pusta przeglądarka. Zwraca pamięć rozszerzenia i to, o co je zapytano. */
export function installChrome(stored: Record<string, unknown> = { server: SERVER }) {
  const calls = {
    openOptionsPage: vi.fn(async () => {}),
    requestPermission: vi.fn<(wanted: chrome.permissions.Permissions) => Promise<boolean>>(
      async () => true,
    ),
  }
  vi.stubGlobal('chrome', {
    action: { onClicked: { addListener: vi.fn() } },
    permissions: { request: calls.requestPermission },
    runtime: { openOptionsPage: calls.openOptionsPage },
    scripting: {
      executeScript: async ({ func, args }: { func: () => unknown; args: unknown[] }) => [
        { result: await rebuild(func)(...args) },
      ],
    },
    storage: {
      local: {
        get: async (key: string) => ({ [key]: stored[key] }),
        set: async (values: object) => void Object.assign(stored, values),
      },
    },
  })
  return { stored, ...calls }
}

/**
 * Prawdziwa przeglądarka przenosi na stronę sam tekst funkcji, więc tu też nie ma ona dostępu do
 * swojego modułu. Sekundy na wczytanie strony mijają od razu, a pasek z komunikatem zostaje.
 */
function rebuild(func: () => unknown): (...args: unknown[]) => unknown {
  const soon = (callback: () => void, delay: number) => delay <= 1000 && queueMicrotask(callback)
  return new Function('setTimeout', `return ${func}`)(soon)
}

export interface Import {
  dryRun: boolean
  reels: { url: string; collection?: string }[]
}

/** Serwer, który zna podane rolki. Zapisuje kolejne żądania importu. */
export function recordImports(known: (url: string) => boolean = () => false): Import[] {
  const imports: Import[] = []
  server.use(
    http.post<never, { reels: Import['reels'] }>(`${API}/imports`, async ({ request }) => {
      if (request.headers.get('Authorization') !== `Bearer ${SERVER.token}`) {
        return new HttpResponse(null, { status: 401 })
      }
      const { reels } = await request.json()
      imports.push({ dryRun: request.url.endsWith('?dryRun=true'), reels })
      const added = reels.filter((reel) => !known(reel.url)).length
      return HttpResponse.json({ added, skipped: reels.length - added })
    }),
  )
  return imports
}

export function shownMessage(): string | undefined {
  return document.getElementById('reels-message')?.textContent ?? undefined
}

export { http, HttpResponse }
