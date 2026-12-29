import { useId } from 'react'
import { PaginationNumbers } from './PaginationNumbers.jsx'
import { NumberInput } from './NumberInput.jsx'

// An absent total means the API only returns a page of rows. Never invent a total.
export function ListPagination({
  page, pageSize, totalItems, rowCount, hasNext = false,
  onPageChange, onPageSizeChange, disabled = false, itemLabel = 'mục',
}) {
  const id = useId()
  const knownTotal = Number.isFinite(totalItems)
  const totalPages = knownTotal ? Math.max(1, Math.ceil(totalItems / pageSize)) : null
  const current = Math.max(1, knownTotal ? Math.min(page, totalPages) : page)
  const count = rowCount ?? Math.max(0, Math.min(pageSize, (totalItems ?? 0) - (current - 1) * pageSize))
  const start = count ? (current - 1) * pageSize + 1 : 0
  const end = count ? start + count - 1 : 0
  function applySize(event) {
    const size = Number(event.currentTarget.value)
    if (Number.isInteger(size) && size >= 1 && size <= 100) onPageSizeChange(size)
    else event.currentTarget.value = String(pageSize)
  }

  return <footer className="list-pagination" aria-label={`Phân trang ${itemLabel}`}>
    <span className="list-pagination-summary" role="status" aria-live="polite"
      title={`Hiển thị ${start}–${end}${knownTotal ? ` trên ${totalItems}` : ''} ${itemLabel}`}>
      {knownTotal ? `Tổng ${totalItems} ${itemLabel}` : `${start}–${end} ${itemLabel}`}
    </span>
    {knownTotal ? <PaginationNumbers currentPage={current} totalPages={totalPages}
      disabled={disabled} onPageChange={onPageChange} /> : <nav className="pagination-number-group" aria-label="Chuyển trang">
      <button className="button button-secondary" type="button" disabled={disabled || current <= 1}
        onClick={() => onPageChange(current - 1)}>Trang trước</button>
      <span className="list-pagination-current">Trang {current}</span>
      <button className="button button-secondary" type="button" disabled={disabled || !hasNext}
        onClick={() => onPageChange(current + 1)}>Trang sau</button>
    </nav>}
    <label className="list-pagination-size" htmlFor={id}>
      <span>Hiển thị</span>
      <NumberInput key={pageSize} id={id} type="number" inputMode="numeric" min="1" max="100" step="1"
        defaultValue={pageSize} disabled={disabled} aria-label="Số dòng mỗi trang"
        title="Nhập số nguyên từ 1 đến 100. Enter để áp dụng, Esc để hủy."
        onBlur={applySize} onStep={applySize} onKeyDown={event => {
          if (event.key === 'Enter') { event.preventDefault(); event.currentTarget.blur() }
          if (event.key === 'Escape') { event.currentTarget.value = String(pageSize); event.currentTarget.blur() }
        }} />
      <span>dòng/trang</span>
    </label>
  </footer>
}
