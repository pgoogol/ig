// Powłoka: nagłówek, nawigacja i miejsce na ekran. Nie zna żadnej domeny, czyta tylko rejestr
// i manifesty.

import { Suspense } from 'react'

import { features } from '@/registry'
import { buildHash, useHashRoute } from '@/shared/hooks/useHashRoute'
import { useScrollMemory } from '@/shared/hooks/useScrollMemory'
import { ToastProvider } from '@/shared/ui/Toasts'
import ErrorBoundary from '@/shell/ErrorBoundary'

export default function App() {
  const { hash, featureId, path } = useHashRoute()
  const feature = features.find((candidate) => candidate.id === featureId) ?? features[0]
  const route = feature.routes.find((candidate) => candidate.path === path) ?? feature.routes[0]
  const { Actions, Provider } = feature
  const Screen = route.Component
  useScrollMemory(hash)

  return (
    <ToastProvider>
      <Provider>
        <header className="app-header">
          <a className="brand" href={buildHash(feature.id, '')}>
            {feature.title}
          </a>
          <nav className="app-nav" aria-label="Ekrany">
            {feature.nav.map(({ label, to, Icon }) => (
              <a
                key={to}
                href={buildHash(feature.id, to)}
                aria-current={to === route.path ? 'page' : undefined}
              >
                <Icon />
                {label}
              </a>
            ))}
          </nav>
          {Actions && <Actions />}
        </header>
        <main>
          <ErrorBoundary key={route.path}>
            <Suspense fallback={<p className="muted">Wczytywanie…</p>}>
              <Screen />
            </Suspense>
          </ErrorBoundary>
        </main>
      </Provider>
    </ToastProvider>
  )
}
