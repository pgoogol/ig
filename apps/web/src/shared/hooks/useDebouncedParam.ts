// Pole tekstowe związane z adresem. Wpisywanie trafia tam dopiero po chwili bezczynności,
// inaczej każda litera byłaby osobnym zapytaniem.

import { useEffect, useState } from 'react'

const DEBOUNCE_MS = 300

export function useDebouncedParam(value: string, push: (next: string) => void) {
  const [draft, setDraft] = useState(value)
  const [lastValue, setLastValue] = useState(value)

  // zmiana z zewnątrz, np. wyczyszczenie filtrów, dogania pole
  if (value !== lastValue) {
    setLastValue(value)
    setDraft(value)
  }

  useEffect(() => {
    if (draft === value) return
    const timer = window.setTimeout(() => push(draft), DEBOUNCE_MS)
    return () => window.clearTimeout(timer)
  }, [draft, value, push])

  return [draft, setDraft] as const
}
