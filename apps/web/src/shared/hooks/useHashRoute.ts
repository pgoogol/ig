// Adres ma postać `#/<domena>/<ekran>?<filtry>`. Bez biblioteki routera: pliki są statyczne,
// a odświeżenie strony wraca do tego samego ekranu z tymi samymi filtrami.

import { useCallback, useSyncExternalStore } from 'react'

export type RouteParams = Record<string, string | number | null | undefined>

export interface HashRoute {
  featureId: string
  path: string
  params: URLSearchParams
}

export function parseHash(hash: string): HashRoute {
  const [fullPath = '', query = ''] = hash.replace(/^#\/?/, '').split('?')
  const [featureId = '', ...rest] = fullPath.split('/').filter(Boolean)
  return { featureId, path: rest.join('/'), params: new URLSearchParams(query) }
}

/** Puste wartości nie trafiają do adresu. */
export function buildHash(featureId: string, path: string, params: RouteParams = {}): string {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== null && value !== undefined && value !== '') search.set(key, String(value))
  })
  const target = [featureId, path].filter(Boolean).join('/')
  const query = search.toString()
  return query ? `#/${target}?${query}` : `#/${target}`
}

function subscribe(onChange: () => void) {
  window.addEventListener('hashchange', onChange)
  return () => window.removeEventListener('hashchange', onChange)
}

export function useHashRoute() {
  const hash = useSyncExternalStore(subscribe, () => window.location.hash)

  /** Zmienia filtry bez nowego wpisu w historii: „wstecz" ma wrócić do poprzedniego ekranu. */
  const setParams = useCallback((patch: RouteParams) => {
    const { featureId, path, params } = parseHash(window.location.hash)
    const next = buildHash(featureId, path, { ...Object.fromEntries(params), ...patch })
    window.location.replace(next)
  }, [])

  return { hash, ...parseHash(hash), setParams }
}
