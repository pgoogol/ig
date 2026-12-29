import { ANY_STATUS, sourceLabels, statusLabels } from '@/features/reels/labels'
import { useFilters } from '@/features/reels/state/queries'

type FilterName = 'type' | 'collection' | 'source' | 'status'
type Option = [value: string, label: string]

interface Props {
  params: URLSearchParams
  onChange: (name: FilterName, value: string) => void
}

const toOption = (value: string): Option => [value, value]
const unfinished = Object.entries(statusLabels).filter(([status]) => status !== 'ANALYZED')

export default function FilterBar({ params, onChange }: Props) {
  const { data } = useFilters()
  const all: Option = ['', 'Wszystkie']
  const filters: { name: FilterName; label: string; options: Option[] }[] = [
    { name: 'type', label: 'Typ', options: [all, ...(data?.contentTypes ?? []).map(toOption)] },
    {
      name: 'collection',
      label: 'Kolekcja',
      options: [all, ...(data?.collections ?? []).map(toOption)],
    },
    {
      name: 'status',
      label: 'Stan',
      options: [['', 'Gotowe'], ...unfinished, [ANY_STATUS, 'Wszystkie']],
    },
    { name: 'source', label: 'Skąd', options: [all, ...Object.entries(sourceLabels)] },
  ]
  const active = filters.filter(({ name }) => params.has(name)).length

  return (
    <details className="filter-panel">
      <summary>Filtry{active > 0 && ` (${active})`}</summary>
      <div className="filters">
        {filters
          // sama pozycja „Wszystkie" nie ma czego zawęzić, chyba że wartość przyszła z linku
          .filter(({ name, options }) => options.length > 1 || params.has(name))
          .map(({ name, label, options }) => (
            <label key={name}>
              {label}
              <select
                value={params.get(name) ?? ''}
                onChange={(event) => onChange(name, event.target.value)}
              >
                {options.map(([value, text]) => (
                  <option key={value} value={value}>
                    {text}
                  </option>
                ))}
              </select>
            </label>
          ))}
      </div>
    </details>
  )
}
