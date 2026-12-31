// Krótkie komunikaty o wyniku akcji. Nie zabierają fokusu, a czytnik ekranu je odczyta.

import { createContext, useContext, useRef, useState, type ReactNode } from 'react'

type ToastKind = 'success' | 'error'

interface Toast {
  id: number
  kind: ToastKind
  message: string
}

type Notify = (message: string, kind?: ToastKind) => void

const DISMISS_MS = 5000

const ToastContext = createContext<Notify | null>(null)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])
  const nextId = useRef(1)

  const notify: Notify = (message, kind = 'success') => {
    const id = nextId.current++
    setToasts((current) => [...current, { id, kind, message }])
    window.setTimeout(
      () => setToasts((current) => current.filter((toast) => toast.id !== id)),
      DISMISS_MS,
    )
  }

  return (
    <ToastContext value={notify}>
      {children}
      <div className="toasts" role="status">
        {toasts.map((toast) => (
          <p key={toast.id} className={`toast toast-${toast.kind}`}>
            {toast.message}
          </p>
        ))}
      </div>
    </ToastContext>
  )
}

export function useToast(): Notify {
  const notify = useContext(ToastContext)
  if (!notify) throw new Error('useToast wymaga ToastProvider')
  return notify
}
