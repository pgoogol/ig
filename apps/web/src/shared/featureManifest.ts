// Kontrakt między powłoką a domeną. Powłoka zna tylko ten typ, nigdy nazwę domeny.

import type { ComponentType, LazyExoticComponent, ReactNode } from 'react'

/** `path` jest względny wobec domeny, a pusty to jej strona główna. */
export interface FeatureRoute {
  path: string
  Component: LazyExoticComponent<ComponentType>
}

export interface FeatureNavItem {
  label: string
  to: string
  Icon: ComponentType
}

export interface FeatureManifest {
  /** Pierwszy człon adresu: `#/<id>/<ekran>`. */
  id: string
  title: string
  routes: FeatureRoute[]
  nav: FeatureNavItem[]
  /** Przyciski domeny w nagłówku, np. wylogowanie. */
  Actions?: ComponentType
  /** Obejmuje całą stronę razem z nawigacją, więc może ją ukryć, np. przed zalogowaniem. */
  Provider: ComponentType<{ children: ReactNode }>
}
