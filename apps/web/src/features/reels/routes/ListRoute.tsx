import type { ReelSource, ReelStatus } from '@reels/api-client'
import { useCallback } from 'react'

import type { ReelFilters } from '@/features/reels/api'
import FilterBar from '@/features/reels/components/FilterBar'
import ReelCard from '@/features/reels/components/ReelCard'
import { ANY_STATUS, sourceLabels, statusLabels } from '@/features/reels/labels'
import { useReels } from '@/features/reels/state/queries'
import { useDebouncedParam } from '@/shared/hooks/useDebouncedParam'
import { buildHash, useHashRoute } from '@/shared/hooks/useHashRoute'
import LoadError from '@/shared/ui/LoadError'
import Pager from '@/shared/ui/Pager'

/** Ręcznie zmieniony adres może nieść cokolwiek, a serwer przyjmie tylko znane wartości. */
function knownKey<T extends string>(labels: Record<T, string>, value: string | null) {
  return value && Object.hasOwn(labels, value) ? (value as T) : undefined
}

function readStatus(value: string | null): ReelStatus[] | undefined {
  if (value === ANY_STATUS) return undefined
  return [knownKey<ReelStatus>(statusLabels, value) ?? 'ANALYZED']
}

function readFilters(params: URLSearchParams): ReelFilters {
  return {
    q: params.get('q') ?? undefined,
    type: params.get('type') ?? undefined,
    collection: params.get('collection') ?? undefined,
    source: knownKey<ReelSource>(sourceLabels, params.get('source')),
    status: readStatus(params.get('status')),
    page: Math.max(0, Number(params.get('page')) || 0),
  }
}

export default function ListRoute() {
  const { params, setParams } = useHashRoute()
  const search = useCallback((q: string) => setParams({ q, page: null }), [setParams])
  const [words, setWords] = useDebouncedParam(params.get('q') ?? '', search)
  const filters = readFilters(params)
  const { data, error, refetch, isPlaceholderData } = useReels(filters)
  const isFiltered = [...params.keys()].some((name) => name !== 'page')

  return (
    <>
      <title>Notatki · Rolki</title>
      <h1 className="visually-hidden">Notatki</h1>
      <search>
        <label className="visually-hidden" htmlFor="search">
          Szukaj w notatkach
        </label>
        <input
          id="search"
          type="search"
          placeholder="Szukaj, np. żurek albo Zakopane"
          maxLength={200}
          value={words}
          onChange={(event) => setWords(event.target.value)}
        />
        <FilterBar
          params={params}
          onChange={(name, value) => setParams({ [name]: value, page: null })}
        />
      </search>

      {error && <LoadError error={error} onRetry={refetch} />}
      {data && data.totalElements > 0 && (
        <>
          <p className="muted" role="status">
            Znalezione: {data.totalElements}
          </p>
          <ul className="cards" aria-busy={isPlaceholderData}>
            {data.content.map((reel) => (
              <ReelCard key={reel.shortcode} reel={reel} />
            ))}
          </ul>
          <Pager
            page={data.page}
            totalPages={data.totalPages}
            hrefOf={(page) => buildHash('reels', '', { ...Object.fromEntries(params), page })}
          />
        </>
      )}
      {data?.totalElements === 0 && <EmptyList isFiltered={isFiltered} />}
    </>
  )
}

function EmptyList({ isFiltered }: { isFiltered: boolean }) {
  if (isFiltered) {
    return (
      <div className="panel empty">
        <p>Nic nie pasuje do wyszukiwania i filtrów.</p>
        <a className="button" href={buildHash('reels', '')}>
          Pokaż wszystkie
        </a>
      </div>
    )
  }
  return (
    <div className="panel empty">
      <p>Nie ma jeszcze żadnej notatki. Wyślij link botowi na Telegramie albo wklej go tutaj.</p>
      <a className="button primary" href={buildHash('reels', 'add')}>
        Dodaj rolkę
      </a>
    </div>
  )
}
