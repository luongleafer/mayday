export function displayDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value ?? '')) return ''
  const [year, month, day] = value.split('-')
  return `${day}/${month}/${year}`
}

export function parseDate(value) {
  const match = String(value).trim().match(/^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$/)
  if (!match) return ''
  const [, day, month, year] = match
  const result = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}`
  const date = new Date(result + 'T00:00:00Z')
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === result ? result : ''
}
