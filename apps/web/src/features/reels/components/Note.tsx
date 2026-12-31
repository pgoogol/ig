import type { NoteResponse, SectionResponse } from '@reels/api-client'

import { buildHash } from '@/shared/hooks/useHashRoute'

export default function Note({ note }: { note: NoteResponse }) {
  return (
    <>
      {note.sections
        .filter((section) => section.items.length > 0)
        .map((section, index) => (
          <Section key={index} section={section} />
        ))}
      {note.missingInfo.length > 0 && (
        <section className="panel panel-warning">
          <h2>Czego brakuje w rolce</h2>
          <Items items={note.missingInfo} />
        </section>
      )}
      {note.tags.length > 0 && (
        <ul className="tags" aria-label="Tagi">
          {note.tags.map((tag, index) => (
            <li key={index}>
              <a href={buildHash('reels', '', { q: tag })}>{tag}</a>
            </li>
          ))}
        </ul>
      )}
    </>
  )
}

function Section({ section }: { section: SectionResponse }) {
  return (
    <section>
      <h2>{section.heading}</h2>
      <Items items={section.items} numbered={section.numbered} />
    </section>
  )
}

function Items({ items, numbered = false }: { items: string[]; numbered?: boolean }) {
  const List = numbered ? 'ol' : 'ul'
  return (
    <List>
      {items.map((item, index) => (
        <li key={index}>{item}</li>
      ))}
    </List>
  )
}
