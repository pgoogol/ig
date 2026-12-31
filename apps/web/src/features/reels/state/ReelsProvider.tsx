import { MutationCache, QueryCache, QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'

import LoginForm from '@/features/reels/components/LoginForm'
import { sessionKey, useSession } from '@/features/reels/state/queries'
import { ApiError } from '@/shared/http/client'
import LoadError from '@/shared/ui/LoadError'

/** Sesja może wygasnąć w trakcie pracy. Wtedy każde żądanie wraca do logowania. */
function createClient(): QueryClient {
  const onError = (error: Error) => {
    if (error instanceof ApiError && error.status === 401) client.setQueryData(sessionKey, false)
  }
  const client = new QueryClient({
    // lista zostaje w pamięci, choćby notatka była otwarta godzinę: „wstecz" wraca w to samo miejsce
    defaultOptions: { queries: { retry: false, gcTime: Infinity } },
    queryCache: new QueryCache({ onError }),
    mutationCache: new MutationCache({ onError }),
  })
  return client
}

export function ReelsProvider({ children }: { children: ReactNode }) {
  const [client] = useState(createClient)
  return (
    <QueryClientProvider client={client}>
      <SessionGate>{children}</SessionGate>
    </QueryClientProvider>
  )
}

function SessionGate({ children }: { children: ReactNode }) {
  const { data: loggedIn, error, refetch } = useSession()
  if (error) return <LoadError error={error} onRetry={refetch} />
  if (loggedIn === undefined) return null
  return loggedIn ? children : <LoginForm />
}
