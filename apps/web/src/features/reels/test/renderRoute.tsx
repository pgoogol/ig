import { render } from '@testing-library/react'
import type { ReactElement } from 'react'

import { ReelsProvider } from '@/features/reels/state/ReelsProvider'
import { ToastProvider } from '@/shared/ui/Toasts'

/** Ekran w tym samym otoczeniu co w aplikacji, razem z bramką logowania. */
export function renderRoute(ui: ReactElement) {
  return render(
    <ToastProvider>
      <ReelsProvider>{ui}</ReelsProvider>
    </ToastProvider>,
  )
}
