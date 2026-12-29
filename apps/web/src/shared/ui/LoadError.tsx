interface Props {
  error: Error
  onRetry: () => void
}

export default function LoadError({ error, onRetry }: Props) {
  return (
    <div className="panel panel-danger" role="alert">
      <p>{error.message}</p>
      <button type="button" onClick={onRetry}>
        Spróbuj ponownie
      </button>
    </div>
  )
}
