import type { ReelResponse } from '@reels/api-client'

import { api } from '@/features/reels/api'
import Note from '@/features/reels/components/Note'
import RetryButton from '@/features/reels/components/RetryButton'
import StatusBadge from '@/features/reels/components/StatusBadge'
import { canRetry } from '@/features/reels/labels'
import { useReel } from '@/features/reels/state/queries'
import { formatDate, formatMoment } from '@/shared/format'
import { useHashRoute } from '@/shared/hooks/useHashRoute'
import { DownloadIcon, ExternalIcon } from '@/shared/ui/icons'
import LoadError from '@/shared/ui/LoadError'

export default function ReelRoute() {
  const { params } = useHashRoute()
  const { data: reel, error, refetch } = useReel(params.get('code') ?? '')
  if (error) return <LoadError error={error} onRetry={refetch} />
  if (!reel) return <p className="muted">Wczytywanie…</p>
  return <Reel reel={reel} />
}

function Reel({ reel }: { reel: ReelResponse }) {
  const { note, shortcode } = reel
  const title = note?.title ?? `Rolka ${shortcode}`

  return (
    <article className="reel">
      <title>{`${title} · Rolki`}</title>
      <header>
        <p className="card-meta">
          {reel.contentType && <span className="type">{reel.contentType}</span>}
          {reel.author && <span className="muted">{reel.author}</span>}
          <time className="muted" dateTime={reel.createdAt}>
            {formatDate(reel.createdAt)}
          </time>
        </p>
        <h1>{title}</h1>
        {note && <p className="lead">{note.summary}</p>}
        <p className="actions">
          <a className="button" href={reel.url} target="_blank" rel="noreferrer">
            <ExternalIcon />
            Instagram
          </a>
          {note && (
            <a className="button" href={api.markdownUrl(shortcode)} download={`${shortcode}.md`}>
              <DownloadIcon />
              Pobierz .md
            </a>
          )}
        </p>
      </header>

      {reel.downloadedAt && (
        <video controls playsInline preload="metadata" src={api.videoUrl(shortcode)} />
      )}

      <div className="reel-body">
        {note ? <Note note={note} /> : <Progress reel={reel} />}
        {reel.caption && (
          <details>
            <summary>Opis z Instagrama</summary>
            <p className="caption">{reel.caption}</p>
          </details>
        )}
      </div>
    </article>
  )
}

function Progress({ reel }: { reel: ReelResponse }) {
  const failed = reel.status === 'FAILED'
  return (
    <div className={failed ? 'panel panel-danger' : 'panel'}>
      <StatusBadge status={reel.status} />
      {reel.lastError && <p>{reel.lastError}</p>}
      {reel.nextAttemptAt && <p>Następna próba: {formatMoment(reel.nextAttemptAt)}</p>}
      {canRetry(reel) && <RetryButton url={reel.url} />}
    </div>
  )
}
