// Funkcje, które działają na stronie Instagrama. Przeglądarka przenosi tam sam ich tekst, więc
// żadna nie może sięgać do niczego, co stoi poza nią.

export interface SavedList {
  /** Nagłówek listy, czyli nazwa kolekcji. */
  name: string
  /** Linki do rolek, które są teraz na stronie. */
  reels: string[]
}

/** Uruchamia na karcie jedną z funkcji poniżej. */
export async function runOnPage<Args extends unknown[], Result>(
  tabId: number,
  func: (...args: Args) => Result,
  ...args: Args
): Promise<Awaited<Result>> {
  const [injection] = await chrome.scripting.executeScript({ target: { tabId }, func, args })
  return injection.result
}

/** Rolkę od zdjęcia odróżnia tylko ikona na kafelku, a jej nazwa jest w języku strony. */
export function readList(): SavedList {
  const reel = 'svg[aria-label="Klip"], svg[aria-label="Clip"]'
  const tiles = document.querySelectorAll<HTMLAnchorElement>(`main a:has(${reel})`)
  const name = document.querySelector('main h3')?.textContent ?? ''
  return { name, reels: [...tiles].map((tile) => tile.href) }
}

export async function goToTop(): Promise<void> {
  window.scrollTo(0, 0)
  await new Promise((resolve) => setTimeout(resolve, 1000))
}

/**
 * Przewija o jeden ekran, bo Instagram trzyma na stronie tylko kafelki z najbliższej okolicy. Na
 * dole czeka na następne, dopóki kręci się tam znak wczytywania.
 *
 * @returns fałsz, gdy lista się skończyła
 */
export async function scrollOn(): Promise<boolean> {
  const before = window.scrollY
  let loading = true
  while (loading && window.scrollY === before) {
    loading = document.querySelector('main [role="progressbar"]') !== null
    window.scrollBy(0, window.innerHeight)
    await new Promise((resolve) => setTimeout(resolve, 1000))
  }
  return window.scrollY > before
}

/** Pasek na dole strony. Następny tekst zastępuje poprzedni, a kliknięcie zamyka całość. */
export function showMessage(text: string): void {
  const bar = document.getElementById('reels-message') ?? document.createElement('div')
  bar.id = 'reels-message'
  bar.role = 'status'
  bar.textContent = text
  bar.onclick = () => bar.remove()
  bar.style.cssText = `
    position: fixed; z-index: 2147483647; bottom: 24px; left: 50%; translate: -50%;
    max-width: min(90vw, 480px); padding: 12px 20px; border-radius: 10px;
    background: #0b6b55; color: #fff; font: 600 15px/1.4 system-ui, sans-serif;
    box-shadow: 0 4px 20px rgb(0 0 0 / 35%); cursor: pointer;`
  document.body.append(bar)
  setTimeout(() => bar.textContent === text && bar.remove(), 10_000)
}
