// Stan z serwera. Klucz niesie wszystkie parametry, od których zależy odpowiedź.

import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'

import { api, type ReelFilters } from '@/features/reels/api'
import { isPending } from '@/features/reels/labels'

/** Tak często odświeża się to, co właśnie się przetwarza. */
const LIVE_MS = 5000

export const sessionKey = ['session'] as const
const reelsKey = ['reels'] as const

export function useSession() {
  return useQuery({ queryKey: sessionKey, queryFn: api.isLoggedIn, staleTime: Infinity })
}

export function useLogIn() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: api.logIn,
    onSuccess: () => client.setQueryData(sessionKey, true),
  })
}

export function useLogOut() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: api.logOut,
    onSuccess: () => {
      client.setQueryData(sessionKey, false)
      // w pamięci przeglądarki nie zostaje żadna notatka
      client.removeQueries({ queryKey: reelsKey })
    },
  })
}

export function useReels(filters: ReelFilters, { live = false } = {}) {
  return useQuery({
    queryKey: [...reelsKey, 'list', filters],
    queryFn: () => api.listReels(filters),
    placeholderData: keepPreviousData,
    refetchInterval: live && LIVE_MS,
  })
}

export function useReel(shortcode: string) {
  return useQuery({
    queryKey: [...reelsKey, 'one', shortcode],
    queryFn: () => api.getReel(shortcode),
    refetchInterval: ({ state }) => state.data && isPending(state.data.status) && LIVE_MS,
  })
}

export function useFilters() {
  return useQuery({ queryKey: [...reelsKey, 'filters'], queryFn: api.getFilters })
}

export function useQueue() {
  return useQuery({
    queryKey: [...reelsKey, 'queue'],
    queryFn: api.getQueue,
    refetchInterval: LIVE_MS,
  })
}

export function useAddReels() {
  const client = useQueryClient()
  return useMutation({
    mutationFn: api.addReels,
    // bez czekania na odświeżenie: ponowiona rolka znika z listy razem z przyciskiem, a jego
    // komunikat musi zdążyć się pokazać
    onSuccess: () => {
      void client.invalidateQueries({ queryKey: reelsKey })
    },
  })
}

export function useImportReels() {
  return useMutation({ mutationFn: api.importReels })
}
