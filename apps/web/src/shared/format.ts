const date = new Intl.DateTimeFormat('pl', { day: 'numeric', month: 'short', year: 'numeric' })
const time = new Intl.DateTimeFormat('pl', { hour: '2-digit', minute: '2-digit' })
const dateTime = new Intl.DateTimeFormat('pl', {
  day: 'numeric',
  month: 'short',
  hour: '2-digit',
  minute: '2-digit',
})

export function formatDate(iso: string): string {
  return date.format(new Date(iso))
}

/** Sama godzina, a dla innego dnia także data. */
export function formatMoment(iso: string): string {
  const moment = new Date(iso)
  const today = new Date().toDateString() === moment.toDateString()
  return today ? time.format(moment) : dateTime.format(moment)
}
