import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import ImportForm from '@/features/reels/components/ImportForm'
import { anExport } from '@/features/reels/test/fixtures'
import { renderRoute } from '@/features/reels/test/renderRoute'
import {
  BASE,
  http,
  HttpResponse,
  refusal,
  server,
  useReelsApi,
} from '@/features/reels/test/server'

/** Treść żądań importu, w kolejności. */
function recordImports(): unknown[] {
  const requests: unknown[] = []
  server.use(
    http.post(`${BASE}/imports`, async ({ request }) => {
      requests.push(await request.json())
      return HttpResponse.json({ added: 2, skipped: 1 })
    }),
  )
  return requests
}

async function openExport() {
  const user = userEvent.setup()
  renderRoute(<ImportForm />)
  await user.upload(await screen.findByLabelText('Eksport z Instagrama, plik ZIP'), anExport())
  await screen.findByRole('group', { name: 'Kolekcje' })
  return user
}

describe('import z Instagrama', () => {
  useReelsApi()

  it('pokazuje kolekcje od największej i liczy, ile potrwa import', async () => {
    const user = await openExport()

    const rows = within(screen.getByRole('group', { name: 'Kolekcje' })).getAllByRole('listitem')
    expect(rows.map((row) => row.textContent)).toEqual(['Święta2', 'Remont2', 'Bez kolekcji1'])
    expect(screen.getByText('Pominięte posty, które nie są rolkami: 1.')).toBeInTheDocument()

    await user.click(screen.getByRole('checkbox', { name: /Remont/ }))

    expect(
      screen.getByText(/^Wybrane rolki: 2\. .* po 15 na dobę, .* mniej więcej 1 dzień\.$/),
    ).toBeVisible()
  })

  it('wysyła każdą rolkę raz, od ostatnio zapisanej, i podaje wynik', async () => {
    const requests = recordImports()
    const user = await openExport()

    await user.click(screen.getByRole('button', { name: 'Zaznacz wszystkie' }))
    await user.click(screen.getByRole('checkbox', { name: /Święta/ }))
    await user.click(screen.getByRole('button', { name: 'Importuj' }))

    expect(await screen.findByText(/Dodane: 2\. Były już wcześniej: 1\./)).toBeInTheDocument()
    expect(requests).toEqual([
      {
        reels: [
          { url: 'https://www.instagram.com/reel/LAMPA000001/', collection: 'Remont' },
          { url: 'https://www.instagram.com/reel/LUZEM000001/' },
          { url: 'https://www.instagram.com/tv/NAGRANIE001/', collection: 'Remont' },
        ],
      },
    ])
    expect(screen.getByRole('checkbox', { name: /Remont/ })).not.toBeChecked()
  })

  it('bez wybranej kolekcji nic nie wysyła', async () => {
    const requests = recordImports()
    const user = await openExport()

    await user.click(screen.getByRole('button', { name: 'Zaznacz wszystkie' }))
    await user.click(screen.getByRole('button', { name: 'Odznacz wszystkie' }))
    await user.click(screen.getByRole('button', { name: 'Importuj' }))

    expect(await screen.findByText('Zaznacz co najmniej jedną kolekcję')).toBeInTheDocument()
    expect(requests).toEqual([])

    await user.click(screen.getByRole('button', { name: 'Zaznacz wszystkie' }))
    expect(screen.queryByText('Zaznacz co najmniej jedną kolekcję')).not.toBeInTheDocument()
  })

  it('po błędzie wybór zostaje, więc wystarczy kliknąć jeszcze raz', async () => {
    server.use(http.post(`${BASE}/imports`, () => refusal(500, 'INTERNAL', 'Coś poszło nie tak')))
    const user = await openExport()

    await user.click(screen.getByRole('checkbox', { name: /Remont/ }))
    await user.click(screen.getByRole('button', { name: 'Importuj' }))

    expect(await screen.findByText('Coś poszło nie tak')).toBeInTheDocument()
    expect(screen.getByRole('checkbox', { name: /Remont/ })).toBeChecked()
  })

  it('zły plik kończy się komunikatem przy polu', async () => {
    const user = userEvent.setup()
    renderRoute(<ImportForm />)

    const field = await screen.findByLabelText('Eksport z Instagrama, plik ZIP')
    await user.upload(field, new File(['to nie ZIP'], 'notatka.zip'))

    expect(await screen.findByText(/Nie widzę tu listy zapisanych rolek/)).toBeInTheDocument()
    expect(screen.queryByRole('group', { name: 'Kolekcje' })).not.toBeInTheDocument()
  })
})
