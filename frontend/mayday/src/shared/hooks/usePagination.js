import { useState } from 'react'

export const PAGE_SIZES = [10, 20, 50, 100]

export function usePagination(initialSize = 10) {
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(initialSize)

  function changePageSize(value) {
    const size = Number(value)
    if (!Number.isInteger(size) || size < 1 || size > 100) return
    setPageSize(size)
    setPage(1)
  }

  return { page, setPage, pageSize, changePageSize }
}
