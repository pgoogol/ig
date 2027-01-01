import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation } from '@tanstack/react-query'
import { useForm, useWatch } from 'react-hook-form'

import {
  NO_COLLECTION,
  readInstagramExport,
  type ExportedReel,
  type InstagramExport,
} from '@/features/reels/instagramExport'
import { useImportReels, useQueue } from '@/features/reels/state/queries'
import { formatDays } from '@/shared/format'
import { buildHash } from '@/shared/hooks/useHashRoute'
import { validationMessages } from '@/shared/validationMessages'
import { z } from '@/shared/zod'

export default function ImportForm() {
  const reading = useMutation({ mutationFn: readInstagramExport })
  return (
    <section className="form">
      <h2>Zapisane na Instagramie</h2>
      <label htmlFor="export">Eksport z Instagrama, plik ZIP</label>
      <input
        id="export"
        type="file"
        accept=".zip"
        aria-describedby="export-help export-error"
        onChange={({ target }) => target.files?.[0] && reading.mutate(target.files[0])}
      />
      <p id="export-help" className="muted">
        Zamów go w ustawieniach konta na Instagramie, w formacie JSON. Plik zostaje na tym
        urządzeniu, a do serwera idą tylko linki wybranych rolek i nazwy ich kolekcji.
      </p>
      <p id="export-error" className="field-error" role="alert">
        {reading.error?.message}
      </p>
      {reading.isPending && <p role="status">Czytam archiwum…</p>}
      {reading.data && <CollectionForm key={reading.submittedAt} exported={reading.data} />}
    </section>
  )
}

const collectionSchema = z.object({
  collections: z.array(z.string()).min(1, validationMessages.requiredCollections),
})

function CollectionForm({ exported }: { exported: InstagramExport }) {
  const importReels = useImportReels()
  const form = useForm<z.infer<typeof collectionSchema>>({
    resolver: zodResolver(collectionSchema),
    defaultValues: { collections: [] },
  })
  const chosen = useWatch({ control: form.control, name: 'collections' })
  const groups = countByCollection(exported.reels)
  const reels = pick(exported.reels, chosen)
  const allChosen = chosen.length === groups.length
  const error = form.formState.errors.collections?.message ?? importReels.error?.message

  return (
    <form
      className="form"
      onSubmit={form.handleSubmit(() =>
        importReels.mutate(reels, { onSuccess: () => form.reset() }),
      )}
    >
      <fieldset aria-describedby="collections-error">
        <legend>Kolekcje</legend>
        <button
          type="button"
          onClick={() => {
            form.setValue('collections', allChosen ? [] : groups.map(({ name }) => name))
            form.clearErrors()
          }}
        >
          {allChosen ? 'Odznacz wszystkie' : 'Zaznacz wszystkie'}
        </button>
        <ul className="choices">
          {groups.map(({ name, count }) => (
            <li key={name}>
              <label>
                <input type="checkbox" value={name} {...form.register('collections')} />
                {name === NO_COLLECTION ? 'Bez kolekcji' : name}
                <span className="muted">{count}</span>
              </label>
            </li>
          ))}
        </ul>
      </fieldset>
      {exported.otherPosts > 0 && (
        <p className="muted">Pominięte posty, które nie są rolkami: {exported.otherPosts}.</p>
      )}
      {reels.length > 0 && <Forecast count={reels.length} />}
      <p id="collections-error" className="field-error" role="alert">
        {error}
      </p>
      <button type="submit" className="primary" disabled={importReels.isPending}>
        {importReels.isPending ? 'Importuję…' : 'Importuj'}
      </button>
      {importReels.data && (
        <p role="status">
          Dodane: {importReels.data.added}. Były już wcześniej: {importReels.data.skipped}.{' '}
          <a href={buildHash('reels', 'queue')}>Zobacz kolejkę</a>
        </p>
      )}
    </form>
  )
}

/** Szacunek: część rolek może już stać w kolejce, a usunięte z Instagrama też zajmują limit. */
function Forecast({ count }: { count: number }) {
  const { data: queue } = useQueue()
  if (!queue) return null
  const days = Math.ceil((queue.toDownload + count) / queue.dailyImportLimit)
  return (
    <p>
      Wybrane rolki: {count}. Schodzą po {queue.dailyImportLimit} na dobę, więc razem z tym, co już
      czeka, potrwa to mniej więcej {formatDays(days)}.
    </p>
  )
}

/** Kolekcje od największej, bo to one decydują, jak długo potrwa import. */
function countByCollection(reels: ExportedReel[]) {
  const names = reels.flatMap((reel) => reel.collections)
  const groups = [...Map.groupBy(names, (name) => name)]
  return groups
    .map(([name, { length }]) => ({ name, count: length }))
    .sort((one, other) => other.count - one.count)
}

/** Rolka idzie raz, choćby była w kilku wybranych kolekcjach. */
function pick(reels: ExportedReel[], chosen: string[]) {
  return reels.flatMap(({ url, collections }) => {
    const collection = collections.find((name) => chosen.includes(name))
    return collection === undefined ? [] : [{ url, collection: collection || undefined }]
  })
}
