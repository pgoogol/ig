import { zodResolver } from '@hookform/resolvers/zod'
import type { SubmitItemResponse } from '@reels/api-client'
import { useForm } from 'react-hook-form'

import ImportForm from '@/features/reels/components/ImportForm'
import { outcomeLabels } from '@/features/reels/labels'
import { useAddReels } from '@/features/reels/state/queries'
import { buildHash } from '@/shared/hooks/useHashRoute'
import { validationMessages } from '@/shared/validationMessages'
import { z } from '@/shared/zod'

/** Linki rozdziela dowolny odstęp, więc można wkleić całą listę naraz. */
const addSchema = z.object({
  links: z
    .string()
    .transform((text) => text.split(/\s+/).filter(Boolean))
    .pipe(
      z
        .array(z.string())
        .min(1, validationMessages.requiredLinks)
        .max(200, validationMessages.tooManyLinks),
    ),
})

type AddInput = z.input<typeof addSchema>
type AddOutput = z.output<typeof addSchema>

export default function AddRoute() {
  const addReels = useAddReels()
  const { register, handleSubmit, formState, reset } = useForm<AddInput, unknown, AddOutput>({
    resolver: zodResolver(addSchema),
  })
  const error = formState.errors.links?.message ?? addReels.error?.message

  return (
    <>
      <title>Dodaj · Rolki</title>
      <h1>Dodaj rolki</h1>
      <form
        className="form"
        onSubmit={handleSubmit(({ links }) => addReels.mutate(links, { onSuccess: () => reset() }))}
      >
        <label htmlFor="links">Linki z Instagrama</label>
        <textarea
          id="links"
          rows={5}
          placeholder="https://www.instagram.com/reel/…"
          aria-invalid={Boolean(error)}
          aria-describedby="links-help links-error"
          {...register('links')}
        />
        <p id="links-help" className="muted">
          Jeden albo wiele, każdy w osobnym wierszu.
        </p>
        <p id="links-error" className="field-error" role="alert">
          {error}
        </p>
        <button type="submit" className="primary" disabled={addReels.isPending}>
          {addReels.isPending ? 'Dodawanie…' : 'Dodaj'}
        </button>
      </form>
      {addReels.data && (
        <section aria-live="polite">
          <h2>Wynik</h2>
          <ul className="rows">
            {addReels.data.items.map((item, index) => (
              <Result key={index} item={item} />
            ))}
          </ul>
        </section>
      )}
      <ImportForm />
    </>
  )
}

function Result({ item }: { item: SubmitItemResponse }) {
  const { shortcode, outcome, position, url } = item
  const label = outcomeLabels[outcome]
  return (
    <li>
      {shortcode ? (
        <a href={buildHash('reels', 'reel', { code: shortcode })}>{shortcode}</a>
      ) : (
        <span className="link-text">{url}</span>
      )}
      <span className={outcome === 'INVALID_LINK' ? 'badge badge-danger' : 'badge'}>
        {position ? `${label}, miejsce ${position}` : label}
      </span>
    </li>
  )
}
