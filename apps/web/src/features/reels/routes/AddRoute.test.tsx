import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'

import AddRoute from '@/features/reels/routes/AddRoute'
import { renderRoute } from '@/features/reels/test/renderRoute'
import { recordAddedLinks, useReelsApi } from '@/features/reels/test/server'

describe('dodawanie', () => {
  useReelsApi()

  it('dzieli tekst na linki i podaje wynik każdego', async () => {
    const links = recordAddedLinks()
    const user = userEvent.setup()
    renderRoute(<AddRoute />)

    await user.click(await screen.findByLabelText('Linki z Instagrama'))
    await user.paste('https://www.instagram.com/reel/AAAAAAAAAAA/\n\n  to-nie-link ')
    await user.click(screen.getByRole('button', { name: 'Dodaj' }))

    expect(await screen.findByRole('link', { name: 'AAAAAAAAAAA' })).toHaveAttribute(
      'href',
      '#/reels/reel?code=AAAAAAAAAAA',
    )
    expect(screen.getByText('W kolejce, miejsce 1')).toBeInTheDocument()
    expect(screen.getByText('Ten link nie prowadzi do rolki')).toBeInTheDocument()
    expect(links).toEqual(['https://www.instagram.com/reel/AAAAAAAAAAA/', 'to-nie-link'])
    expect(screen.getByLabelText('Linki z Instagrama')).toHaveValue('')
  })

  it('pustego pola nie wysyła', async () => {
    const links = recordAddedLinks()
    const user = userEvent.setup()
    renderRoute(<AddRoute />)

    await user.type(await screen.findByLabelText('Linki z Instagrama'), '   ')
    await user.click(screen.getByRole('button', { name: 'Dodaj' }))

    expect(await screen.findByText('Wklej co najmniej jeden link')).toBeInTheDocument()
    expect(links).toEqual([])
  })

  it('za długiej listy też nie wysyła', async () => {
    const links = recordAddedLinks()
    const user = userEvent.setup()
    renderRoute(<AddRoute />)

    await user.click(await screen.findByLabelText('Linki z Instagrama'))
    await user.paste('https://www.instagram.com/reel/AAAAAAAAAAA/ '.repeat(201))
    await user.click(screen.getByRole('button', { name: 'Dodaj' }))

    expect(await screen.findByText('Naraz mieści się 200 linków')).toBeInTheDocument()
    expect(links).toEqual([])
  })
})
