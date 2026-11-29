export function normalizeSearch(value) {
  return String(value ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLocaleLowerCase('vi')
}

export function searchRows(rows, columns, query) {
  const term = normalizeSearch(query.trim())
  if (!term) return rows

  return rows.filter((row) => columns.some(({ key }) => normalizeSearch(row[key]).includes(term)))
}
