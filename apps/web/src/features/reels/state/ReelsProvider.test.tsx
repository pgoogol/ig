import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { delay } from 'msw'
import { beforeEach, describe, expect, it } from 'vitest'

import LogOutButton from '@/features/reels/components/LogOutButton'
import AddRoute from '@/features/reels/routes/AddRoute'
import ListRoute from '@/features/reels/routes/ListRoute'
import { renderRoute } from '@/features/reels/test/renderRoute'
import {
  BASE,
  http,
  HttpResponse,
  refusal,
  server,
  useReelsApi,
} from '@/features/reels/test/server'

describe('logowanie', () => {
  useReelsApi()

  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=token-z-ciasteczka'
    server.use(
      http.get(`${BASE}/session`, () => refusal(401, 'UNAUTHORIZED', 'Zaloguj się')),
      http.post<never, { password: string }>(`${BASE}/session`, async ({ request }) => {
        const { password } = await request.json()
        if (request.headers.get('X-XSRF-TOKEN') !== 'token-z-ciasteczka') {
          return refusal(403, 'FORBIDDEN', 'Odśwież stronę')
        }
        if (password !== 'dobre') return refusal(401, 'WRONG_PASSWORD', 'Złe hasło')
        return new HttpResponse(null, { status: 204 })
      }),
    )
  })

  it('bez sesji widać tylko logowanie', async () => {
    renderRoute(<ListRoute />)

    expect(await screen.findByLabelText('Hasło')).toBeInTheDocument()
    expect(screen.queryByRole('searchbox')).not.toBeInTheDocument()
  })

  it('złe hasło zostaje na formularzu z powodem, a dobre otwiera notatki', async () => {
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await user.type(await screen.findByLabelText('Hasło'), 'zle')
    await user.click(screen.getByRole('button', { name: 'Zaloguj' }))
    expect(await screen.findByText('Złe hasło')).toBeInTheDocument()

    await user.clear(screen.getByLabelText('Hasło'))
    await user.type(screen.getByLabelText('Hasło'), 'dobre{Enter}')
    expect(await screen.findByRole('link', { name: 'Zakopane zimą bez nart' })).toBeVisible()
  })

  it('puste hasło nie idzie na serwer', async () => {
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await user.click(await screen.findByRole('button', { name: 'Zaloguj' }))

    expect(await screen.findByText('Wpisz hasło')).toBeInTheDocument()
  })

  it('wylogowanie wraca do hasła i nie zostawia notatek w pamięci', async () => {
    server.use(
      http.get(`${BASE}/session`, () => new HttpResponse(null, { status: 204 })),
      http.delete(`${BASE}/session`, () => new HttpResponse(null, { status: 204 })),
    )
    const user = userEvent.setup()
    renderRoute(
      <>
        <LogOutButton />
        <ListRoute />
      </>,
    )
    await screen.findByRole('link', { name: 'Zakopane zimą bez nart' })

    await user.click(screen.getByRole('button', { name: 'Wyloguj' }))
    server.use(http.get(`${BASE}/reels`, () => delay('infinite')))
    await user.type(await screen.findByLabelText('Hasło'), 'dobre{Enter}')

    expect(await screen.findByRole('searchbox')).toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Zakopane zimą bez nart' })).not.toBeInTheDocument()
  })

  it('sesja, która wygasła w trakcie, wraca do logowania', async () => {
    server.use(
      http.get(`${BASE}/session`, () => new HttpResponse(null, { status: 204 })),
      http.get(`${BASE}/reels`, () => refusal(401, 'UNAUTHORIZED', 'Zaloguj się')),
    )

    renderRoute(<ListRoute />)

    expect(await screen.findByLabelText('Hasło')).toBeInTheDocument()
  })

  it('sesja, która wygasła przed wysłaniem formularza, też wraca do logowania', async () => {
    server.use(
      http.get(`${BASE}/session`, () => new HttpResponse(null, { status: 204 })),
      http.post(`${BASE}/reels`, () => refusal(401, 'UNAUTHORIZED', 'Zaloguj się')),
    )
    const user = userEvent.setup()
    renderRoute(<AddRoute />)

    await user.type(await screen.findByLabelText('Linki z Instagrama'), 'https://link')
    await user.click(screen.getByRole('button', { name: 'Dodaj' }))

    expect(await screen.findByLabelText('Hasło')).toBeInTheDocument()
  })

  it('odstępy są częścią hasła', async () => {
    const user = userEvent.setup()
    renderRoute(<ListRoute />)

    await user.type(await screen.findByLabelText('Hasło'), ' dobre {Enter}')

    expect(await screen.findByText('Złe hasło')).toBeInTheDocument()
  })

  it('bez serwera mówi o braku połączenia, a nie o złym haśle', async () => {
    server.use(http.get(`${BASE}/session`, () => HttpResponse.error()))

    renderRoute(<ListRoute />)

    expect(await screen.findByRole('alert')).toHaveTextContent('Brak połączenia z serwerem')
  })
})
