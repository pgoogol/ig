import { expect, test, type Page } from '@playwright/test'
import { strToU8, zipSync } from 'fflate'

async function logIn(page: Page) {
  await page.goto('/')
  await page.getByLabel('Hasło').fill('test-password')
  await page.getByRole('button', { name: 'Zaloguj' }).click()
  await expect(page.getByRole('searchbox')).toBeVisible()
}

test('bez logowania nic nie widać, a po wylogowaniu znowu', async ({ page }) => {
  await page.goto('/#/reels/reel?code=ZUREK000001')
  await expect(page.getByLabel('Hasło')).toBeVisible()
  await expect(page.getByText('Żurek')).toHaveCount(0)
  expect((await page.request.get('/reels/api/v1/reels')).status()).toBe(401)

  await logIn(page)
  await page.getByRole('button', { name: 'Wyloguj' }).click()

  await expect(page.getByLabel('Hasło')).toBeVisible()
  expect((await page.request.get('/reels/api/v1/reels')).status()).toBe(401)
})

test('pliki widoku zostają w przeglądarce na rok, a strona startowa nie', async ({ request }) => {
  const start = await request.get('/')
  const [script] = (await start.text()).match(/\/assets\/[^"]+\.js/)!
  const asset = await request.get(script)

  expect(start.headers()['cache-control']).toBe('no-cache')
  expect(asset.headers()['cache-control']).toContain('immutable')
})

test('notatkę znajduje się po słowie z jej treści, bez polskich znaków', async ({ page }) => {
  await logIn(page)

  await page.getByRole('searchbox').fill('kielbasa zakwas')

  await expect(page.getByText('Znalezione: 1')).toBeVisible()
  await page.getByRole('link', { name: 'Żurek na zakwasie w 40 minut' }).click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Żurek na zakwasie w 40 minut')
  await expect(page.getByText('czosnek: 3 ząbki')).toBeVisible()

  await page.goBack()
  await expect(page.getByRole('searchbox')).toHaveValue('kielbasa zakwas')
})

test('rolka otwiera się od góry, a „wstecz" wraca w to samo miejsce listy', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 500 })
  await logIn(page)
  const position = () => page.evaluate(() => Math.round(window.scrollY))
  const last = page.getByRole('link', { name: 'Lawenda z własnych sadzonek' })
  await expect(last).toBeVisible()
  await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight))
  const before = await position()
  expect(before).toBeGreaterThan(0)

  await last.click()
  await expect(page.getByRole('heading', { level: 1 })).toHaveText('Lawenda z własnych sadzonek')
  expect(await position()).toBe(0)

  await page.goBack()
  await expect.poll(position).toBe(before)
})

test('film da się przewinąć, a notatkę pobrać', async ({ page }) => {
  await logIn(page)
  await page.goto('/#/reels/reel?code=ZUREK000001')
  const video = page.locator('video')
  await expect(video).toBeVisible()

  const position = await video.evaluate(async (element: HTMLVideoElement) => {
    element.currentTime = 4
    await new Promise((resolve) => element.addEventListener('seeked', resolve, { once: true }))
    return element.currentTime
  })
  expect(position).toBe(4)

  const download = page.waitForEvent('download')
  await page.getByRole('link', { name: 'Pobierz .md' }).click()
  expect((await download).suggestedFilename()).toBe('ZUREK000001.md')
})

test('nieudaną rolkę da się ponowić, a nową dodać', async ({ page }) => {
  await logIn(page)
  await page.getByRole('link', { name: 'Kolejka' }).click()
  await expect(page.getByText('Analiza stoi.')).toBeVisible()

  const failed = page.getByRole('listitem').filter({ hasText: 'W tym poście nie ma filmu' })
  await expect(failed.first()).toBeVisible()
  const count = await failed.count()
  await failed.first().getByRole('button', { name: 'Ponów' }).click()
  await expect(page.getByText('Rolka wróciła do kolejki')).toBeVisible()
  await expect(failed).toHaveCount(count - 1)

  await page.getByRole('link', { name: 'Dodaj' }).click()
  await page.getByLabel('Linki z Instagrama').fill('https://www.instagram.com/reel/NOWA0000001/')
  await page.getByRole('button', { name: 'Dodaj' }).click()
  await expect(page.getByRole('link', { name: 'NOWA0000001' })).toBeVisible()
})

/** Zmyślony eksport z jedną rolką w kolekcji „Remont". */
function anExport(code: string): Buffer {
  const url = `https://www.instagram.com/reel/${code}/`
  const post = [{ label: 'Adres URL', value: url, href: url }]
  const name = { label: 'Nazwa', value: 'Remont' }
  const lists = {
    'saved_posts.json': [{ label_values: post }],
    'saved_collections.json': [{ label_values: [name, { dict: [{ dict: post }] }] }],
  }
  const files = Object.entries(lists).map(([file, list]) => [
    `your_instagram_activity/saved/${file}`,
    strToU8(JSON.stringify(list)),
  ])
  return Buffer.from(zipSync(Object.fromEntries(files)))
}

test('z eksportu Instagrama wchodzą rolki z wybranej kolekcji', async ({ page }, testInfo) => {
  const code = `IMPORT-${testInfo.project.name}`
  const archive = { name: 'instagram.zip', mimeType: 'application/zip', buffer: anExport(code) }
  await logIn(page)
  await page.getByRole('link', { name: 'Dodaj' }).click()

  await page.getByLabel('Eksport z Instagrama, plik ZIP').setInputFiles(archive)
  await page.getByRole('checkbox', { name: 'Remont' }).check()
  await page.getByRole('button', { name: 'Importuj' }).click()
  await expect(page.getByText('Dodane: 1. Były już wcześniej: 0.')).toBeVisible()

  await page.getByRole('link', { name: 'Zobacz kolejkę' }).click()
  await expect(page.getByRole('link', { name: code })).toBeVisible()
  await page.goto('/#/reels?collection=Remont&status=ALL')
  await expect(page.getByRole('link', { name: code })).toBeVisible()
})

test('żaden ekran nie wychodzi poza szerokość okna', async ({ page }) => {
  await logIn(page)

  for (const path of ['', '/reel?code=ZUREK000001', '/queue', '/add']) {
    await page.goto(`/#/reels${path}`)
    await expect(page.locator('main')).not.toContainText('Wczytywanie')
    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
    )
    expect(overflow, path).toBeLessThanOrEqual(0)
  }
})
