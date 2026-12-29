import type { ReelResponse } from '@reels/api-client'
import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'

import ReelRoute from '@/features/reels/routes/ReelRoute'
import { aFailedReel, aReel } from '@/features/reels/test/fixtures'
import { renderRoute } from '@/features/reels/test/renderRoute'
import {
  BASE,
  http,
  HttpResponse,
  recordAddedLinks,
  refusal,
  server,
  useReelsApi,
} from '@/features/reels/test/server'

function serverHas(reel: ReelResponse) {
  server.use(http.get(`${BASE}/reels/${reel.shortcode}`, () => HttpResponse.json(reel)))
}

describe('jedna rolka', () => {
  useReelsApi()

  beforeEach(() => {
    window.location.hash = '#/reels/reel?code=ZAKOPANE001'
  })

  it('pokazuje całą notatkę: kroki z numerami, braki i tagi', async () => {
    serverHas(aReel())

    renderRoute(<ReelRoute />)

    expect(
      await screen.findByRole('heading', { level: 1, name: 'Zakopane zimą bez nart' }),
    ).toBeInTheDocument()
    const plan = screen.getByRole('heading', { name: 'Plan dnia' }).parentElement!
    expect(within(plan).getByRole('list').tagName).toBe('OL')
    const places = screen.getByRole('heading', { name: 'Miejsca' }).parentElement!
    expect(within(places).getByRole('list').tagName).toBe('UL')
    expect(screen.getByText('ceny biletów')).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Tatry' })).toHaveAttribute('href', '#/reels?q=Tatry')
    expect(document.title).toBe('Zakopane zimą bez nart · Rolki')
  })

  it('daje film, plik z notatką i link do Instagrama', async () => {
    serverHas(aReel())

    const { container } = renderRoute(<ReelRoute />)

    expect(await screen.findByRole('link', { name: 'Instagram' })).toHaveAttribute(
      'href',
      'https://www.instagram.com/reel/ZAKOPANE001/',
    )
    const file = screen.getByRole('link', { name: 'Pobierz .md' })
    expect(file).toHaveAttribute('href', `${BASE}/reels/ZAKOPANE001/markdown`)
    expect(file).toHaveAttribute('download', 'ZAKOPANE001.md')
    expect(container.querySelector('video')).toHaveAttribute(
      'src',
      `${BASE}/reels/ZAKOPANE001/video`,
    )
  })

  it('nieudana rolka podaje powód, a „Ponów" wysyła jej link jeszcze raz', async () => {
    window.location.hash = '#/reels/reel?code=ZDJECIE0001'
    serverHas(aReel({ ...aFailedReel, note: null, downloadedAt: null, contentType: null }))
    const links = recordAddedLinks()
    const user = userEvent.setup()
    const { container } = renderRoute(<ReelRoute />)

    expect(await screen.findByText('W tym poście nie ma filmu')).toBeInTheDocument()
    expect(container.querySelector('video')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Ponów' }))

    expect(await screen.findByText('Rolka wróciła do kolejki')).toBeInTheDocument()
    expect(links).toEqual(['https://www.instagram.com/p/ZDJECIE0001/'])
  })

  it('nieznana rolka to czytelny błąd', async () => {
    server.use(
      http.get(`${BASE}/reels/ZAKOPANE001`, () =>
        refusal(404, 'REEL_NOT_FOUND', 'Nie ma rolki ZAKOPANE001'),
      ),
    )

    renderRoute(<ReelRoute />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Nie ma rolki ZAKOPANE001')
  })
})
