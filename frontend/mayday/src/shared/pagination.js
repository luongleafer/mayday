/**
 * Returns a compact list of page numbers and ellipsis tokens for pagination bars.
 * Shows all pages when totalPages <= 7; otherwise keeps 7 slots with `...` markers.
 */
export function getPageItems(currentPage, totalPages) {
  const total = Math.max(1, Number(totalPages) || 1)
  if (total <= 7) {
    return Array.from({ length: total }, (_, idx) => idx + 1)
  }
  const safe = Math.min(Math.max(1, Number(currentPage) || 1), total)
  if (safe <= 4) {
    return [1, 2, 3, 4, 5, 'ellipsis-end', total]
  }
  if (safe >= total - 3) {
    return [1, 'ellipsis-start', total - 4, total - 3, total - 2, total - 1, total]
  }
  return [1, 'ellipsis-start', safe - 1, safe, safe + 1, 'ellipsis-end', total]
}

export function readListPage(value) {
  const raw = value?.data ?? value
  const items = Array.isArray(raw) ? raw : Array.isArray(raw?.items) ? raw.items : []
  const count = value?.total_records ?? value?.totalRecords ?? value?.total
    ?? raw?.total_records ?? raw?.totalRecords ?? raw?.total
  const total = count == null ? undefined : Number(count)
  return { items, totalRecords: Number.isFinite(total) && total >= 0 ? total : undefined }
}
