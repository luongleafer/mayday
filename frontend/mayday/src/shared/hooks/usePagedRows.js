import { usePagination } from './usePagination.js'

export function usePagedRows(rows) {
  const { page, setPage, pageSize, changePageSize } = usePagination()
  const currentPage = Math.min(page, Math.max(1, Math.ceil(rows.length / pageSize)))
  const visibleRows = rows.slice((currentPage - 1) * pageSize, currentPage * pageSize)
  return {
    visibleRows,
    resetPage: () => setPage(1),
    pagination: {
      page: currentPage, pageSize, totalItems: rows.length, rowCount: visibleRows.length,
      onPageChange: setPage, onPageSizeChange: changePageSize,
    },
  }
}
