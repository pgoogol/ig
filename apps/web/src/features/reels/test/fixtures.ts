import type {
  QueueResponse,
  ReelPageResponse,
  ReelResponse,
  ReelSummaryResponse,
} from '@reels/api-client'
import { strToU8, zipSync } from 'fflate'

const base = {
  shortcode: 'ZAKOPANE001',
  url: 'https://www.instagram.com/reel/ZAKOPANE001/',
  source: 'TELEGRAM',
  status: 'ANALYZED',
  contentType: 'Podróże',
  author: 'gorskie.sciezki',
  createdAt: '2026-12-28T10:00:00Z',
} as const

export function aSummary(overrides: Partial<ReelSummaryResponse> = {}): ReelSummaryResponse {
  return {
    ...base,
    title: 'Zakopane zimą bez nart',
    summary: 'Trzy spacery i termy na jeden dzień.',
    ...overrides,
  }
}

export function aPage(
  content: ReelSummaryResponse[],
  overrides: Partial<ReelPageResponse> = {},
): ReelPageResponse {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: 1,
    ...overrides,
  }
}

export function aReel(overrides: Partial<ReelResponse> = {}): ReelResponse {
  return {
    ...base,
    attempts: 0,
    caption: 'Da się!',
    downloadedAt: '2026-12-28T10:01:00Z',
    updatedAt: '2026-12-28T10:02:00Z',
    note: {
      title: 'Zakopane zimą bez nart',
      summary: 'Trzy spacery i termy na jeden dzień.',
      sections: [
        { heading: 'Miejsca', numbered: false, items: ['Kalatówki', 'Dolina Kościeliska'] },
        { heading: 'Plan dnia', numbered: true, items: ['8:30 bus do Kir', '18:00 termy'] },
      ],
      missingInfo: ['ceny biletów'],
      tags: ['Tatry'],
    },
    ...overrides,
  }
}

export const aFailedReel = {
  shortcode: 'ZDJECIE0001',
  url: 'https://www.instagram.com/p/ZDJECIE0001/',
  status: 'FAILED',
  lastError: 'W tym poście nie ma filmu',
  title: null,
  summary: null,
  author: null,
} as const

export function aQueue(overrides: Partial<QueueResponse> = {}): QueueResponse {
  return {
    toDownload: 2,
    toAnalyze: 1,
    downloadedLastDay: 7,
    dailyImportLimit: 15,
    pauses: [],
    ...overrides,
  }
}

/** Archiwum z plikami JSON, w tym samym katalogu i tak samo bez kompresji jak prawdziwe. */
export function anArchive(files: Record<string, unknown>): File {
  const entries = Object.entries(files).map(([name, content]) => [
    `your_instagram_activity/saved/${name}`,
    strToU8(JSON.stringify(content)),
  ])
  return new File([zipSync(Object.fromEntries(entries), { level: 0 })], 'instagram.zip')
}

/** Zmyślony eksport z polskiego konta, z budową i kodowaniem prawdziwego. */
export function anExport(): File {
  const lamp = exportedPost('reel/LAMPA000001')
  const tatry = exportedPost('reel/TATRY000001')
  const photo = exportedPost('p/ZDJECIE0001')
  const loose = exportedPost('reel/LUZEM000001')
  const live = exportedPost('tv/NAGRANIE001')
  return anArchive({
    'saved_posts.json': [lamp, tatry, photo, loose, live].map(entry),
    'saved_collections.json': [
      exportedCollection('Święta', [lamp, tatry, photo]),
      exportedCollection('Remont', [lamp, live]),
    ],
  })
}

function entry(fields: unknown[]) {
  return { timestamp: 1795686897, media: [], label_values: fields }
}

function exportedPost(path: string) {
  const url = `https://www.instagram.com/${path}/`
  const owner = [
    { label: 'Adres URL', value: 'https://autor.example/' },
    { label: bytes('Nazwa użytkownika'), value: 'autor' },
  ]
  return [
    { label: 'Adres URL', value: url, href: url },
    { label: 'Napisy', value: '' },
    { title: bytes('Właściciel'), dict: [{ title: '', dict: owner }] },
  ]
}

function exportedCollection(name: string, posts: unknown[][]) {
  return entry([
    { label: 'Nazwa', value: bytes(name) },
    { label: 'Czas aktualizacji', timestamp_value: 1795686897 },
    { title: 'Multimedia', dict: posts.map((dict) => ({ title: '', dict })) },
  ])
}

/** Tak eksport zapisuje tekst: jeden znak na każdy bajt UTF-8. */
function bytes(text: string): string {
  return String.fromCharCode(...new TextEncoder().encode(text))
}
