// Ikony z jednej rodziny: obrys 2 px na siatce 24 px. Ozdobne, bo obok zawsze stoi tekst.

import type { ReactNode } from 'react'

function Icon({ children }: { children: ReactNode }) {
  return (
    <svg className="icon" viewBox="0 0 24 24" aria-hidden="true">
      {children}
    </svg>
  )
}

export const NotesIcon = () => (
  <Icon>
    <path d="M5 4h14v16H5zM9 9h6M9 13h6M9 17h3" />
  </Icon>
)

export const QueueIcon = () => (
  <Icon>
    <circle cx="12" cy="12" r="8" />
    <path d="M12 8v4l3 2" />
  </Icon>
)

export const AddIcon = () => (
  <Icon>
    <path d="M12 5v14M5 12h14" />
  </Icon>
)

export const LogOutIcon = () => (
  <Icon>
    <path d="M10 4H5v16h5M15 8l4 4-4 4M19 12H9" />
  </Icon>
)

export const ExternalIcon = () => (
  <Icon>
    <path d="M9 5H5v14h14v-4M13 5h6v6M19 5l-9 9" />
  </Icon>
)

export const DownloadIcon = () => (
  <Icon>
    <path d="M12 4v11M7 11l5 5 5-5M5 20h14" />
  </Icon>
)

export const RetryIcon = () => (
  <Icon>
    <path d="M19 12a7 7 0 1 1-2-5M19 4v4h-4" />
  </Icon>
)
