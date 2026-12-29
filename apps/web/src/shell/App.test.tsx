import { render, screen, waitFor, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { setupServer } from 'msw/node'
import { afterAll, afterEach, beforeAll, describe, expect, it, vi } from 'vitest'

import { features } from '@/registry'
import App from '@/shell/App'

// Powłoka nie zna żadnej domeny, więc jej test też czyta wszystko z rejestru, a serwer
// odpowiada na każdy adres tak samo.
const server = setupServer(http.get('*', () => HttpResponse.json({ content: [], pauses: [] })))
const [feature] = features

describe('powłoka', () => {
  beforeAll(() => server.listen())
  afterEach(() => vi.unstubAllGlobals())
  afterAll(() => server.close())

  it('buduje nawigację z manifestu i zaznacza bieżący ekran', async () => {
    window.location.hash = `#/${feature.id}/${feature.nav[1].to}`

    render(<App />)

    const nav = await screen.findByRole('navigation', { name: 'Ekrany' })
    const links = within(nav).getAllByRole('link')
    expect(links.map((link) => link.textContent)).toEqual(feature.nav.map(({ label }) => label))
    expect(links[1]).toHaveAttribute('aria-current', 'page')
  })

  it('nowy ekran zaczyna się od góry, a „wstecz" wraca w to samo miejsce', async () => {
    render(<App />)
    vi.stubGlobal('scrollY', 375)
    window.dispatchEvent(new Event('scrollend'))

    window.location.hash = `#/${feature.id}/${feature.nav[1].to}`
    await waitFor(() => expect(window.scrollTo).toHaveBeenLastCalledWith(0, 0))
    window.history.back()

    await waitFor(() => expect(window.scrollTo).toHaveBeenLastCalledWith(0, 375))
  })

  it('nieznany adres otwiera pierwszy ekran pierwszej domeny', async () => {
    window.location.hash = '#/nieznana/strona'

    render(<App />)

    const nav = await screen.findByRole('navigation', { name: 'Ekrany' })
    expect(within(nav).getAllByRole('link')[0]).toHaveAttribute('aria-current', 'page')
  })
})
