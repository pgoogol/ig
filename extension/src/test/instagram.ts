// Lista zapisanych taka jak na Instagramie: po trzy kafelki w rzędzie, na stronie tylko te z
// okolicy, a następna porcja dochodzi dopiero po dojechaniu na dół.

import { vi } from 'vitest'

const TILE = 100
const SCREEN = 300
const PAGE = 21

export interface Tile {
  href: string
  /** Nazwa ikony na kafelku. Zdjęcie nie ma żadnej. */
  icon?: string
}

export function reels(count: number, prefix = 'ROLKA'): Tile[] {
  return Array.from({ length: count }, (_, index) => ({
    href: `/autor/reel/${prefix}${String(index).padStart(6, '0')}/`,
    icon: 'Klip',
  }))
}

export function linkTo({ href }: Tile): string {
  return new URL(href, window.location.href).href
}

/** @param startAt gdzie stoi strona, zanim ktoś kliknie ikonę */
export function showSavedList(name: string, tiles: Tile[], { startAt = 0 } = {}) {
  const main = document.createElement('main')
  let loaded = Math.max(PAGE, startAt * 3)
  let top = startAt * TILE

  const render = () => {
    const from = Math.max(0, Math.floor(top / TILE) - 1) * 3
    const visible = tiles.slice(0, loaded).slice(from, from + 18)
    const more = loaded < tiles.length ? '<div role="progressbar"></div>' : ''
    const html = visible.map(({ href, icon }) => {
      const svg = icon ? `<svg aria-label="${icon}"></svg>` : ''
      return `<a href="${href}"><img alt="">${svg}</a>`
    })
    main.innerHTML = `<h3>${name}</h3><article>${html.join('')}</article>${more}`
  }
  const scrollTo = (position: number) => {
    const height = Math.ceil(Math.min(loaded, tiles.length) / 3) * TILE
    const bottom = Math.max(0, height - SCREEN)
    if (position > bottom) loaded += PAGE
    top = Math.min(position, bottom)
    render()
  }

  vi.stubGlobal('innerHeight', SCREEN)
  vi.stubGlobal('scrollTo', (_: number, position: number) => scrollTo(position))
  vi.stubGlobal('scrollBy', (_: number, distance: number) => scrollTo(top + distance))
  Object.defineProperty(window, 'scrollY', { configurable: true, get: () => top })
  document.body.replaceChildren(main)
  render()
}
