import { defineConfig, devices } from '@playwright/test'

// Przeglądarka z systemu, bo w odróżnieniu od Chromium z Playwrighta odtwarza H.264
const channel = process.platform === 'win32' ? 'msedge' : 'chrome'

// Cała droga: przeglądarka, Caddy, serwis i baza. Szczegóły sprawdzają testy niższego poziomu,
// tu chodzi o to, czy części do siebie pasują.
export default defineConfig({
  testDir: './tests',
  globalSetup: './setup.ts',
  forbidOnly: Boolean(process.env.CI),
  reporter: 'list',
  use: {
    baseURL: 'http://localhost:8094',
    locale: 'pl-PL',
    trace: 'retain-on-failure',
  },
  projects: [
    { name: 'komputer', use: { ...devices['Desktop Chrome'], channel } },
    { name: 'telefon', use: { ...devices['Pixel 7'], channel } },
  ],
  // oba projekty pracują na tych samych rolkach
  workers: 1,
})
