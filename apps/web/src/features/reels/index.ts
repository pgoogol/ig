// Jedyny publiczny plik domeny.

import { lazy } from 'react'

import LogOutButton from '@/features/reels/components/LogOutButton'
import { ReelsProvider } from '@/features/reels/state/ReelsProvider'
import type { FeatureManifest } from '@/shared/featureManifest'
import { AddIcon, NotesIcon, QueueIcon } from '@/shared/ui/icons'

export const reelsFeature: FeatureManifest = {
  id: 'reels',
  title: 'Rolki',
  Provider: ReelsProvider,
  Actions: LogOutButton,
  routes: [
    { path: '', Component: lazy(() => import('./routes/ListRoute')) },
    { path: 'reel', Component: lazy(() => import('./routes/ReelRoute')) },
    { path: 'queue', Component: lazy(() => import('./routes/QueueRoute')) },
    { path: 'add', Component: lazy(() => import('./routes/AddRoute')) },
  ],
  nav: [
    { label: 'Notatki', to: '', Icon: NotesIcon },
    { label: 'Kolejka', to: 'queue', Icon: QueueIcon },
    { label: 'Dodaj', to: 'add', Icon: AddIcon },
  ],
}
