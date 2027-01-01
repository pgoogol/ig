import { readFileSync } from 'node:fs'

import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'

import { API, http, HttpResponse, installChrome, SERVER, server } from './test/chrome'

const input = (name: string) => document.querySelector<HTMLInputElement>(`[name="${name}"]`)!

async function openOptions(stored: Record<string, unknown> = {}) {
  const browser = installChrome(stored)
  document.documentElement.innerHTML = readFileSync('options.html', 'utf8')
  vi.resetModules()
  await import('./options')
  return browser
}

async function submit(address: string, token: string): Promise<string> {
  input('address').value = address
  input('token').value = token
  document.querySelector('form')!.requestSubmit()
  const status = document.querySelector('output')!
  return vi.waitUntil(() => status.textContent)
}

describe('opcje', () => {
  beforeAll(() => server.listen({ onUnhandledFrame: 'error' }))
  afterEach(() => {
    server.resetHandlers()
    vi.unstubAllGlobals()
  })
  afterAll(() => server.close())

  it('proszą o dostęp do jednego adresu i zapisują serwer, który przyjął token', async () => {
    const tokens: (string | null)[] = []
    server.use(
      http.get(`${API}/session`, ({ request }) => {
        tokens.push(request.headers.get('Authorization'))
        return new HttpResponse(null, { status: 204 })
      }),
    )
    const { stored, requestPermission } = await openOptions()

    const message = await submit(`${SERVER.address}/#/reels`, ` ${SERVER.token} `)

    expect(message).toContain('Połączono')
    expect(requestPermission).toHaveBeenCalledWith({ origins: [`${SERVER.address}/*`] })
    expect(tokens).toEqual([`Bearer ${SERVER.token}`])
    expect(stored).toEqual({ server: SERVER })
  })

  it('złego tokenu nie zapisują', async () => {
    server.use(http.get(`${API}/session`, () => new HttpResponse(null, { status: 401 })))
    const { stored } = await openOptions()

    expect(await submit(SERVER.address, SERVER.token)).toContain('odrzucił token')
    expect(stored).toEqual({})
  })

  it('bez zgody przeglądarki nie próbują się łączyć', async () => {
    const { stored, requestPermission } = await openOptions()
    requestPermission.mockResolvedValue(false)

    expect(await submit(SERVER.address, SERVER.token)).toContain('Bez tej zgody')
    expect(stored).toEqual({})
  })

  it('pokazują zapisany serwer, a na początku adres z domowego komputera', async () => {
    await openOptions({ server: SERVER })
    expect(input('address')).toHaveProperty('value', SERVER.address)
    expect(input('token')).toHaveProperty('value', SERVER.token)

    await openOptions()
    expect(input('address')).toHaveProperty('value', 'http://localhost:8093')
  })
})
