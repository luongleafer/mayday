import { getPageItems } from '../pagination.js'

export function PaginationNumbers({
  currentPage,
  totalPages,
  buttonClass = '',
  disabled = false,
  onPageChange,
}) {
  return getPageItems(currentPage, totalPages).map((item) => {
    if (typeof item !== 'number') {
      return (
        <span key={item} className="pagination-ellipsis" aria-hidden="true">
          …
        </span>
      )
    }
    const active = item === currentPage
    return (
      <button
        key={item}
        type="button"
        className={`button ${buttonClass} ${active ? 'button-primary' : 'button-secondary'}`.trim()}
        aria-current={active ? 'page' : undefined}
        disabled={disabled}
        onClick={() => {
          if (!active) onPageChange(item)
        }}
      >
        {item}
      </button>
    )
  })
}
