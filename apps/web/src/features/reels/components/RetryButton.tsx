import { useAddReels } from '@/features/reels/state/queries'
import { RetryIcon } from '@/shared/ui/icons'
import { useToast } from '@/shared/ui/Toasts'

export default function RetryButton({ url }: { url: string }) {
  const notify = useToast()
  const addReels = useAddReels()
  const retry = () =>
    addReels.mutate([url], {
      onSuccess: () => notify('Rolka wróciła do kolejki'),
      onError: (error) => notify(error.message, 'error'),
    })

  return (
    <button type="button" onClick={retry} disabled={addReels.isPending}>
      <RetryIcon />
      Ponów
    </button>
  )
}
