import { normalizeSearch } from './search.js'

const collator = new Intl.Collator('vi', { numeric: true, sensitivity: 'base' })

// Apply explicit sorting to the whole filtered collection before pagination.
export function sortRows(rows, sort, allowedKeys) {
  const [key, direction] = String(sort).split(':')
  if (!allowedKeys.includes(key) || !['asc', 'desc'].includes(direction)) return rows
  return [...rows].sort((a, b) => {
    const left = normalizeSearch(a[key]).trim()
    const right = normalizeSearch(b[key]).trim()
    if (!left || !right) return Number(!left) - Number(!right)
    return collator.compare(left, right) * (direction === 'asc' ? 1 : -1)
  })
}
