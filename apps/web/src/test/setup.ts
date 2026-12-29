import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, beforeEach, vi } from 'vitest'

beforeEach(() => {
  // ekrany trzymają stan w adresie, więc każdy test zaczyna z czystego
  window.location.hash = ''
  // jsdom nie umie przewijać, a nowy Chrome zwraca z tej funkcji obietnicę
  window.scrollTo = vi.fn(async () => {})
})

afterEach(cleanup)
