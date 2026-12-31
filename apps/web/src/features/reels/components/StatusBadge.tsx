import type { ReelStatus } from '@reels/api-client'

import { statusLabels } from '@/features/reels/labels'

export default function StatusBadge({ status }: { status: ReelStatus }) {
  const tone = status === 'FAILED' ? 'badge badge-danger' : 'badge'
  return <span className={tone}>{statusLabels[status]}</span>
}
