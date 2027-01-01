// Wywołania REST. Typy pochodzą z kontraktu, przez @reels/api-client.

import type {
  FiltersResponse,
  ImportRequest,
  ImportResponse,
  LoginRequest,
  QueueResponse,
  ReelOrder,
  ReelPageResponse,
  ReelResponse,
  ReelSource,
  ReelStatus,
  SubmitReelsRequest,
  SubmitReelsResponse,
} from '@reels/api-client'

import { ApiError, getJson, mutate, send } from '@/shared/http/client'

const BASE = '/reels/api/v1'

/** Puste filtry nie zawężają listy. */
export interface ReelFilters {
  q?: string
  type?: string
  collection?: string
  source?: ReelSource
  status?: readonly ReelStatus[]
  order?: ReelOrder
  page?: number
  size?: number
}

function reelUrl(shortcode: string): string {
  return `${BASE}/reels/${encodeURIComponent(shortcode)}`
}

function query({ status = [], ...filters }: ReelFilters): string {
  const search = new URLSearchParams()
  Object.entries(filters).forEach(([key, value]) => {
    if (value) search.set(key, String(value))
  })
  status.forEach((value) => search.append('status', value))
  return search.toString()
}

export const api = {
  async isLoggedIn(): Promise<boolean> {
    try {
      await send(`${BASE}/session`)
      return true
    } catch (error) {
      if (error instanceof ApiError && error.status === 401) return false
      throw error
    }
  },

  async logIn(password: string): Promise<void> {
    const request: LoginRequest = { password }
    await mutate('POST', `${BASE}/session`, request)
  },

  async logOut(): Promise<void> {
    await mutate('DELETE', `${BASE}/session`)
  },

  listReels(filters: ReelFilters): Promise<ReelPageResponse> {
    return getJson(`${BASE}/reels?${query(filters)}`)
  },

  getReel(shortcode: string): Promise<ReelResponse> {
    return getJson(reelUrl(shortcode))
  },

  /** Nieudana rolka wysłana jeszcze raz zaczyna od zera, więc tym samym działa „Ponów". */
  async addReels(urls: string[]): Promise<SubmitReelsResponse> {
    const request: SubmitReelsRequest = { urls, source: 'API' }
    const response = await mutate('POST', `${BASE}/reels`, request)
    return response.json()
  },

  async importReels(reels: ImportRequest['reels']): Promise<ImportResponse> {
    const request: ImportRequest = { reels }
    const response = await mutate('POST', `${BASE}/imports`, request)
    return response.json()
  },

  getFilters(): Promise<FiltersResponse> {
    return getJson(`${BASE}/filters`)
  },

  getQueue(): Promise<QueueResponse> {
    return getJson(`${BASE}/queue`)
  },

  videoUrl: (shortcode: string) => `${reelUrl(shortcode)}/video`,

  markdownUrl: (shortcode: string) => `${reelUrl(shortcode)}/markdown`,
}
