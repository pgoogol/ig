// Rozmowa z serwerem. Prowadzi ją samo rozszerzenie, a nie strona Instagrama, więc strona nigdy
// nie widzi tokenu.

export interface Server {
  address: string
  token: string
}

export async function loadServer(): Promise<Server | undefined> {
  const { server } = await chrome.storage.local.get('server')
  return server
}

export async function saveServer(server: Server): Promise<void> {
  await chrome.storage.local.set({ server })
}

/** Sprawdza adres i token, zanim trafią do pamięci. */
export async function checkServer(server: Server): Promise<void> {
  await call(server, '/session')
}

export async function post<Result>(path: string, body: unknown): Promise<Result> {
  const server = await loadServer()
  if (!server) throw new Error('Podaj adres serwera i token w opcjach rozszerzenia')
  const response = await call(server, path, { method: 'POST', body: JSON.stringify(body) })
  return response.json()
}

async function call({ address, token }: Server, path: string, init?: RequestInit) {
  const headers = { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' }
  const url = `${address}/reels/api/v1${path}`
  const response = await fetch(url, { ...init, headers }).catch(() => undefined)
  if (response?.status === 401) throw new Error('Serwer odrzucił token. Popraw go w opcjach')
  if (!response?.ok) {
    throw new Error(`Nie mogę się połączyć z ${address}. Sprawdź, czy serwer działa`)
  }
  return response
}
