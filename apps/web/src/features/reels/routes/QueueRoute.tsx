import type { PauseResponse, ReelSummaryResponse } from '@reels/api-client'

import type { ReelFilters } from '@/features/reels/api'
import { titleOf } from '@/features/reels/components/ReelCard'
import RetryButton from '@/features/reels/components/RetryButton'
import StatusBadge from '@/features/reels/components/StatusBadge'
import { pendingStatuses, stepLabels } from '@/features/reels/labels'
import { useQueue, useReels } from '@/features/reels/state/queries'
import { formatMoment } from '@/shared/format'
import { buildHash } from '@/shared/hooks/useHashRoute'
import LoadError from '@/shared/ui/LoadError'

/** Dłuższą listę pokazuje ekran notatek z filtrem stanu. */
const SIZE = 50
const PENDING: ReelFilters = { status: pendingStatuses, size: SIZE }
const FAILED: ReelFilters = { status: ['FAILED'], size: SIZE }

export default function QueueRoute() {
  const { data: queue, error, refetch } = useQueue()
  return (
    <>
      <title>Kolejka · Rolki</title>
      <h1>Kolejka</h1>
      {error && <LoadError error={error} onRetry={refetch} />}
      {queue?.pauses.map((pause) => (
        <Pause key={pause.step} pause={pause} />
      ))}
      {queue && (
        <dl className="counters">
          <Counter label="Do pobrania" value={queue.toDownload} />
          <Counter label="Do analizy" value={queue.toAnalyze} />
          <Counter label="Pobrane przez dobę" value={queue.downloadedLastDay} />
        </dl>
      )}
      {queue && queue.toDownload > queue.dailyImportLimit && (
        <p className="muted">
          Rolki z importu schodzą po {queue.dailyImportLimit} na dobę, a nowe linki je wyprzedzają.
        </p>
      )}
      <ReelList heading="W toku" filters={PENDING} empty="Nic nie czeka." />
      <ReelList heading="Nieudane" filters={FAILED} empty="Żadna rolka nie zawiodła." />
    </>
  )
}

function Pause({ pause }: { pause: PauseResponse }) {
  return (
    <div className="panel panel-warning" role="status">
      <p>
        <strong>{stepLabels[pause.step]} stoi.</strong> Następna próba: {formatMoment(pause.until)}
      </p>
      <p>{pause.reason}</p>
    </div>
  )
}

function Counter({ label, value }: { label: string; value: number }) {
  return (
    <div>
      <dt>{label}</dt>
      <dd>{value}</dd>
    </div>
  )
}

interface ReelListProps {
  heading: string
  filters: ReelFilters
  empty: string
}

function ReelList({ heading, filters, empty }: ReelListProps) {
  const { data, error, refetch } = useReels(filters, { live: true })
  return (
    <section>
      <h2>{heading}</h2>
      {error && <LoadError error={error} onRetry={refetch} />}
      {data?.totalElements === 0 && <p className="muted">{empty}</p>}
      <ul className="rows">
        {data?.content.map((reel) => (
          <Row key={reel.shortcode} reel={reel} />
        ))}
      </ul>
      {data && data.totalElements > SIZE && (
        <p className="muted">
          Pokazuję {SIZE} z {data.totalElements}
        </p>
      )}
    </section>
  )
}

function Row({ reel }: { reel: ReelSummaryResponse }) {
  return (
    <li>
      <div>
        <a href={buildHash('reels', 'reel', { code: reel.shortcode })}>{titleOf(reel)}</a>
        {reel.lastError && <p className="muted">{reel.lastError}</p>}
        {reel.nextAttemptAt && (
          <p className="muted">Następna próba: {formatMoment(reel.nextAttemptAt)}</p>
        )}
      </div>
      {reel.status === 'FAILED' ? (
        <RetryButton url={reel.url} />
      ) : (
        <StatusBadge status={reel.status} />
      )}
    </li>
  )
}
