import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import ListRoute from '@/features/reels/routes/ListRoute'
import { aFailedReel, aPage, aSummary } from '@/features/reels/test/fixtures'
import { renderRoute } from '@/features/reels/test/renderRoute'
import {
  BASE,
  http,
  HttpResponse,
  recordListRequests,
  refusal,
  server,
  useReelsApi,
} from '@/features/reels/test/server'

describe('lista notatek', () => {
  useReelsApi()

  it('bez wyboru stanu pyta tylko o gotowe notatki, a „Wszystkie" znosi to ograniczenie', async () => {
    const requests = recordListRequests()
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await user.selectOptions(await screen.findByLabelText('Stan'), 'Wszystkie')

    expect(requests[0].searchParams.getAll('status')).toEqual(['ANALYZED'])
    await waitFor(() => expect(requests.at(-1)?.searchParams.has('status')).toBe(false))
    expect(screen.getByText('Filtry (1)')).toBeInTheDocument()
  })

  it('pokazuje tytuł, typ i podsumowanie, a nieudanej rolce stan', async () => {
    server.use(
      http.get(`${BASE}/reels`, () =>
        HttpResponse.json(aPage([aSummary(), aSummary({ ...aFailedReel, contentType: null })])),
      ),
    )

    renderRoute(<ListRoute />)

    expect(await screen.findByRole('link', { name: 'Zakopane zimą bez nart' })).toHaveAttribute(
      'href',
      '#/reels/reel?code=ZAKOPANE001',
    )
    expect(screen.getByText('Trzy spacery i termy na jeden dzień.')).toBeInTheDocument()
    const failed = screen.getByRole('link', { name: 'Rolka ZDJECIE0001' }).closest('li')!
    expect(within(failed).getByText('Nieudana')).toBeInTheDocument()
  })

  it('wpisane słowa trafiają do adresu i zapytania, a lista wraca na pierwszą stronę', async () => {
    window.location.hash = '#/reels?page=2'
    const requests = recordListRequests()
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await user.type(await screen.findByRole('searchbox'), 'żurek babci')

    await waitFor(() => expect(requests.at(-1)?.searchParams.get('q')).toBe('żurek babci'))
    expect(requests.at(-1)?.searchParams.has('page')).toBe(false)
    expect(window.location.hash).toBe('#/reels?q=%C5%BCurek+babci')
  })

  it('każda litera nie jest osobnym zapytaniem', async () => {
    const requests = recordListRequests()
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await user.type(await screen.findByRole('searchbox'), 'termy')

    await waitFor(() => expect(requests.at(-1)?.searchParams.get('q')).toBe('termy'))
    expect(requests).toHaveLength(2)
  })

  it('filtry z adresu działają po otwarciu linku, a nieznana wartość jest pomijana', async () => {
    window.location.hash = '#/reels?type=Podr%C3%B3%C5%BCe&status=FAILED&source=NIEZNANE'
    const requests = recordListRequests()

    renderRoute(<ListRoute />)

    expect(await screen.findByLabelText('Stan')).toHaveValue('FAILED')
    expect(await screen.findByRole('option', { name: 'Podróże' })).toBeInTheDocument()
    expect(screen.getByLabelText('Typ')).toHaveValue('Podróże')
    expect(requests[0].searchParams.get('status')).toBe('FAILED')
    expect(requests[0].searchParams.has('source')).toBe(false)
  })

  it('kolekcje stoją po polsku, a nie po kodach znaków', async () => {
    const collections = ['Dom', 'Zakupy', 'ananas', 'Ćwiczenia', 'Święta']
    server.use(
      http.get(`${BASE}/filters`, () => HttpResponse.json({ contentTypes: [], collections })),
    )

    renderRoute(<ListRoute />)

    const select = await screen.findByLabelText('Kolekcja')
    const names = within(select).getAllByRole('option')
    expect(names.map((option) => option.textContent)).toEqual([
      'Wszystkie',
      'ananas',
      'Ćwiczenia',
      'Dom',
      'Święta',
      'Zakupy',
    ])
  })

  it('wybrany filtr zmienia zapytanie', async () => {
    const requests = recordListRequests()
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await screen.findByRole('option', { name: 'Przepis' })
    await user.selectOptions(screen.getByLabelText('Typ'), 'Przepis')

    await waitFor(() => expect(requests.at(-1)?.searchParams.get('type')).toBe('Przepis'))
  })

  it('następna strona to link, który zachowuje filtry', async () => {
    window.location.hash = '#/reels?type=Przepis'
    recordListRequests()

    renderRoute(<ListRoute />)

    expect(await screen.findByRole('link', { name: 'Następna' })).toHaveAttribute(
      'href',
      '#/reels?type=Przepis&page=1',
    )
    expect(screen.getByText('Strona 1 z 3')).toBeInTheDocument()
  })

  it('pusty wynik wyszukiwania i pusta biblioteka podpowiadają co innego', async () => {
    server.use(http.get(`${BASE}/reels`, () => HttpResponse.json(aPage([]))))
    const { unmount } = renderRoute(<ListRoute />)
    expect(await screen.findByRole('link', { name: 'Dodaj rolkę' })).toBeInTheDocument()
    unmount()

    window.location.hash = '#/reels?q=nic'
    renderRoute(<ListRoute />)
    expect(await screen.findByRole('link', { name: 'Pokaż wszystkie' })).toBeInTheDocument()
  })

  it('po błędzie da się spróbować jeszcze raz', async () => {
    server.use(
      http.get(`${BASE}/reels`, () => refusal(500, 'INTERNAL_ERROR', 'Wystąpił błąd'), {
        once: true,
      }),
    )
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Wystąpił błąd')
    await user.click(screen.getByRole('button', { name: 'Spróbuj ponownie' }))

    expect(await screen.findByRole('link', { name: 'Zakopane zimą bez nart' })).toBeInTheDocument()
  })
})
