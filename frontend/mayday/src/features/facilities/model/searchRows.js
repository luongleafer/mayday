import { rankedResults } from '../../../shared/search.js'
export { normalizeSearch } from '../../../shared/search.js'

export function searchRows(rows, columns, query) {
  return rankedResults(rows, query, row => columns.map(({ key }) => row[key]))
}
