import { describe, expect, it } from 'vitest'

import { readInstagramExport } from '@/features/reels/instagramExport'
import { anArchive, anExport } from '@/features/reels/test/fixtures'

describe('eksport z Instagrama', () => {
  it('oddaje rolki w kolejności zapisania, z nazwami kolekcji, a zwykłe posty tylko liczy', async () => {
    expect(await readInstagramExport(anExport())).toEqual({
      reels: [
        {
          url: 'https://www.instagram.com/reel/LAMPA000001/',
          collections: ['Święta', 'Remont'],
        },
        { url: 'https://www.instagram.com/reel/TATRY000001/', collections: ['Święta'] },
        { url: 'https://www.instagram.com/reel/LUZEM000001/', collections: [''] },
        { url: 'https://www.instagram.com/tv/NAGRANIE001/', collections: ['Remont'] },
      ],
      otherPosts: 1,
    })
  })

  it.each([
    ['nie jest archiwum', new File(['to nie ZIP'], 'notatka.zip')],
    ['jest w HTML', anArchive({ 'saved_posts.html': '<html></html>' })],
    ['ma inną budowę', anArchive({ 'saved_posts.json': { saved_saved_media: [] } })],
  ])('plik, który %s, daje jeden zrozumiały błąd', async (_, file) => {
    await expect(readInstagramExport(file)).rejects.toThrow('Nie widzę tu listy zapisanych rolek')
  })
})
