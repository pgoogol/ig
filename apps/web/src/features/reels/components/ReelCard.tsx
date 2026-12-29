import type { ReelSummaryResponse } from '@reels/api-client'

import StatusBadge from '@/features/reels/components/StatusBadge'
import { formatDate } from '@/shared/format'
import { buildHash } from '@/shared/hooks/useHashRoute'

/** Przed analizą rolka nie ma tytułu, więc rozpoznaje się ją po autorze albo kodzie. */
export function titleOf({ title, author, shortcode }: ReelSummaryResponse): string {
  if (title) return title
  return author ? `Rolka od ${author}` : `Rolka ${shortcode}`
}

export default function ReelCard({ reel }: { reel: ReelSummaryResponse }) {
  return (
    <li className="card">
      <p className="card-meta">
        {reel.contentType && <span className="type">{reel.contentType}</span>}
        {reel.status !== 'ANALYZED' && <StatusBadge status={reel.status} />}
      </p>
      <h2>
        <a href={buildHash('reels', 'reel', { code: reel.shortcode })}>{titleOf(reel)}</a>
      </h2>
      {reel.summary && <p className="card-summary">{reel.summary}</p>}
      <p className="card-meta muted">
        {reel.title && reel.author && <span>{reel.author}</span>}
        <time dateTime={reel.createdAt}>{formatDate(reel.createdAt)}</time>
      </p>
    </li>
  )
}
