import type {
  PauseResponse,
  ReelSource,
  ReelStatus,
  ReelSummaryResponse,
  SubmitItemResponse,
} from '@reels/api-client'

export const statusLabels: Record<ReelStatus, string> = {
  NEW: 'Czeka na pobranie',
  DOWNLOADING: 'Pobieranie',
  DOWNLOADED: 'Czeka na analizę',
  ANALYZING: 'Analiza',
  ANALYZED: 'Gotowa',
  FAILED: 'Nieudana',
}

export const sourceLabels: Record<ReelSource, string> = {
  TELEGRAM: 'Telegram',
  META_EXPORT: 'Import z Instagrama',
  CHROME_EXT: 'Rozszerzenie Chrome',
  API: 'Strona',
}

export const stepLabels: Record<PauseResponse['step'], string> = {
  DOWNLOAD: 'Pobieranie',
  ANALYSIS: 'Analiza',
}

export const outcomeLabels: Record<SubmitItemResponse['outcome'], string> = {
  QUEUED: 'W kolejce',
  IN_PROGRESS: 'Już się przetwarza',
  ALREADY_ANALYZED: 'Notatka już jest',
  INVALID_LINK: 'Ten link nie prowadzi do rolki',
}

/** Lista pokazuje zwykle tylko gotowe notatki. Ta wartość filtra wpuszcza też pozostałe rolki. */
export const ANY_STATUS = 'ALL'

/** Rolki, które jeszcze nie skończyły. */
export const pendingStatuses: readonly ReelStatus[] = [
  'NEW',
  'DOWNLOADING',
  'DOWNLOADED',
  'ANALYZING',
]

export function isPending(status: ReelStatus): boolean {
  return pendingStatuses.includes(status)
}

/** „Ponów" ma sens po porażce, a także zamiast czekania na następną próbę. */
export function canRetry({
  status,
  nextAttemptAt,
}: Pick<ReelSummaryResponse, 'status' | 'nextAttemptAt'>): boolean {
  return status === 'FAILED' || Boolean(nextAttemptAt)
}
