interface Props {
  page: number
  totalPages: number
  /** Adres strony o podanym numerze, licząc od zera. */
  hrefOf: (page: number) => string
}

/** Zwykłe linki, więc „wstecz" wraca na poprzednią stronę listy. */
export default function Pager({ page, totalPages, hrefOf }: Props) {
  if (totalPages <= 1) return null
  return (
    <nav className="pager" aria-label="Strony">
      {page > 0 && (
        <a className="button" href={hrefOf(page - 1)}>
          Poprzednia
        </a>
      )}
      <span>
        Strona {page + 1} z {totalPages}
      </span>
      {page < totalPages - 1 && (
        <a className="button" href={hrefOf(page + 1)}>
          Następna
        </a>
      )}
    </nav>
  )
}
