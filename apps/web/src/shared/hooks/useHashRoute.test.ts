import { describe, expect, it } from 'vitest'

import { buildHash, parseHash } from '@/shared/hooks/useHashRoute'

describe('adres w hashu', () => {
  it('niesie domenę, ekran i filtry w obie strony', () => {
    const hash = buildHash('reels', 'queue', { q: 'żurek & chrzan', page: 2 })

    const { featureId, path, params } = parseHash(hash)

    expect({ featureId, path }).toEqual({ featureId: 'reels', path: 'queue' })
    expect(params.get('q')).toBe('żurek & chrzan')
    expect(params.get('page')).toBe('2')
  })

  it('puste wartości nie zaśmiecają adresu', () => {
    expect(buildHash('reels', '', { q: '', type: null, page: undefined })).toBe('#/reels')
  })

  it('pusty adres nie wskazuje żadnej domeny', () => {
    expect(parseHash('')).toMatchObject({ featureId: '', path: '' })
  })
})
