import { useLogOut } from '@/features/reels/state/queries'
import { LogOutIcon } from '@/shared/ui/icons'
import { useToast } from '@/shared/ui/Toasts'

export default function LogOutButton() {
  const notify = useToast()
  const logOut = useLogOut()
  return (
    <button
      type="button"
      className="quiet"
      disabled={logOut.isPending}
      onClick={() =>
        logOut.mutate(undefined, { onError: (error) => notify(error.message, 'error') })
      }
    >
      <LogOutIcon />
      Wyloguj
    </button>
  )
}
