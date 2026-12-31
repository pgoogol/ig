import type {
  QueueResponse,
  ReelPageResponse,
  ReelResponse,
  ReelSummaryResponse,
} from '@reels/api-client'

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
  return { toDownload: 2, toAnalyze: 1, downloadedLastDay: 7, pauses: [], ...overrides }
}
