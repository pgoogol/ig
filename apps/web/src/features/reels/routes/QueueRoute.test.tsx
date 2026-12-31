import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'

import QueueRoute from '@/features/reels/routes/QueueRoute'
import { aFailedReel, aPage, aQueue, aSummary } from '@/features/reels/test/fixtures'
import { renderRoute } from '@/features/reels/test/renderRoute'
import {
  BASE,
  http,
  HttpResponse,
  recordAddedLinks,
  server,
  useReelsApi,
} from '@/features/reels/test/server'

describe('kolejka', () => {
  useReelsApi()
  let links: string[]

  beforeEach(() => {
    const waiting = aSummary({
      title: null,
      status: 'NEW',
      lastError: 'Pobieranie trwało za długo',
    })
    links = recordAddedLinks()
    server.use(
      http.get(`${BASE}/reels`, ({ request }) => {
        const statuses = new URL(request.url).searchParams.getAll('status')
        if (!statuses.includes('FAILED')) return HttpResponse.json(aPage([waiting]))
        // ponowiona rolka znika z listy nieudanych, razem z przyciskiem
        return HttpResponse.json(aPage(links.length > 0 ? [] : [aSummary(aFailedReel)]))
      }),
    )
  })

  it('pokazuje liczby, powód przerwy i to, na co czeka rolka', async () => {
    const pause = {
      step: 'ANALYSIS',
      until: '2026-12-28T10:30:00Z',
      reason: 'Dzienny limit',
    } as const
    server.use(http.get(`${BASE}/queue`, () => HttpResponse.json(aQueue({ pauses: [pause] }))))

    renderRoute(<QueueRoute />)

    expect(await screen.findByText('Analiza stoi.')).toBeInTheDocument()
    expect(screen.getByText('Dzienny limit')).toBeInTheDocument()
    expect(screen.getByText('Pobrane przez dobę').nextSibling).toHaveTextContent('7')
    expect(await screen.findByText('Czeka na pobranie')).toBeInTheDocument()
    expect(screen.getByText('Pobieranie trwało za długo')).toBeInTheDocument()
  })

  it('przy długiej kolejce tłumaczy, dlaczego import schodzi powoli', async () => {
    server.use(http.get(`${BASE}/queue`, () => HttpResponse.json(aQueue({ toDownload: 16 }))))

    renderRoute(<QueueRoute />)

    expect(await screen.findByText(/^Rolki z importu schodzą po 15 na dobę/)).toBeInTheDocument()
  })

  it('krótka kolejka obywa się bez tego zdania', async () => {
    server.use(http.get(`${BASE}/queue`, () => HttpResponse.json(aQueue({ toDownload: 15 }))))

    renderRoute(<QueueRoute />)

    expect(await screen.findByText('Do pobrania')).toBeInTheDocument()
    expect(screen.queryByText(/^Rolki z importu/)).not.toBeInTheDocument()
  })

  it('nieudaną rolkę można ponowić z listy, a potwierdzenie zostaje, choć ona znika', async () => {
    const user = userEvent.setup()
    renderRoute(<QueueRoute />)

    const reason = await screen.findByText('W tym poście nie ma filmu')
    const row = reason.closest('li')!
    await user.click(within(row).getByRole('button', { name: 'Ponów' }))

    expect(await screen.findByText('Żadna rolka nie zawiodła.')).toBeInTheDocument()
    expect(screen.getByText('Rolka wróciła do kolejki')).toBeInTheDocument()
    expect(links).toEqual(['https://www.instagram.com/p/ZDJECIE0001/'])
  })
})
