// Nowy ekran zaczyna się od góry, a „wstecz" wraca w to samo miejsce. Przeglądarce nie można
// tego zostawić: Safari przewija, zanim React narysuje poprzedni ekran.

import { useEffect, useLayoutEffect } from 'react'

export function useScrollMemory(hash: string): void {
  useEffect(() => {
    window.history.scrollRestoration = 'manual'
    // każdy wpis w historii pamięta własne miejsce
    const remember = () => window.history.replaceState({ scrollY: window.scrollY }, '')
    window.addEventListener('scrollend', remember)
    return () => window.removeEventListener('scrollend', remember)
  }, [])

  useLayoutEffect(() => {
    window.scrollTo(0, window.history.state?.scrollY ?? 0)
  }, [hash])
}
