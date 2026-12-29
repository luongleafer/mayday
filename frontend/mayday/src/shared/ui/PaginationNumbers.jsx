import { NumberInput } from './NumberInput.jsx'
import { useState } from 'react'
import { getPageItems } from '../pagination.js'

export const PAGE_SIZES = [5, 10, 20, 30]

export function PageSizeSelect({
  label = 'Số mục mỗi trang',
  value = 10,
  onChange,
  disabled = false,
  sizes = PAGE_SIZES,
}) {
  return (
    <label className="table-page-size">
      <span>{label}</span>
      <select
        className="text-input"
        value={value}
        disabled={disabled}
        onChange={(event) => onChange(Number(event.target.value))}
      >
        {sizes.map((size) => (
          <option key={size} value={size}>
            {size}
          </option>
        ))}
      </select>
    </label>
  )
}

function clampPage(value, totalPages) {
  const page = Number.parseInt(String(value).trim(), 10)
  if (!Number.isFinite(page)) return null
  return Math.min(Math.max(1, page), Math.max(1, Number(totalPages) || 1))
}

export function PaginationNumbers({
  currentPage,
  totalPages,
  buttonClass = '',
  disabled = false,
  onPageChange,
}) {
  const [jumpSlot, setJumpSlot] = useState(null)
  const [jumpValue, setJumpValue] = useState('')
  const total = Math.max(1, Number(totalPages) || 1)
  const safeCurrent = Math.min(Math.max(1, Number(currentPage) || 1), total)
  const buttonClasses = `button ${buttonClass}`.trim()

  function goTo(page) {
    const nextPage = clampPage(page, total)
    if (nextPage && nextPage !== safeCurrent) onPageChange(nextPage)
  }

  function openJump(slot) {
    if (disabled) return
    setJumpValue('')
    setJumpSlot(slot)
  }

  function closeJump(submit = false) {
    if (submit) goTo(jumpValue)
    setJumpSlot(null)
    setJumpValue('')
  }

  const firstLastButton = (label, page, symbol) => (
    <button
      key={label}
      type="button"
      className={`${buttonClasses} pagination-edge-button`}
      aria-label={label}
      title={label}
      disabled={disabled || safeCurrent === page}
      onClick={() => goTo(page)}
    >
      <span aria-hidden="true">{symbol}</span>
    </button>
  )

  return (
    <div className="pagination-number-group">
      {firstLastButton('Về trang đầu', 1, '«')}
      <button
        type="button"
        className={`${buttonClasses} pagination-edge-button`}
        aria-label="Trang trước"
        title="Trang trước"
        disabled={disabled || safeCurrent <= 1}
        onClick={() => goTo(safeCurrent - 1)}
      >
        <span aria-hidden="true">‹</span>
      </button>
      {getPageItems(safeCurrent, total).map((item) => {
        if (typeof item !== 'number') {
          if (jumpSlot === item) {
            return (
              <NumberInput
                key={item}
                className="pagination-jump-input"
                type="number"
                min="1"
                max={total}
                inputMode="numeric"
                aria-label={`Nhập số trang từ 1 đến ${total}`}
                autoFocus
                value={jumpValue}
                onChange={(event) => setJumpValue(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter') {
                    event.preventDefault()
                    closeJump(true)
                  }
                  if (event.key === 'Escape') closeJump()
                }}
                onBlur={() => closeJump(true)}
              />
            )
          }
          return (
            <button
              key={item}
              type="button"
              className="pagination-ellipsis"
              aria-label="Nhập số trang muốn đến"
              title="Nhập số trang"
              disabled={disabled}
              onClick={() => openJump(item)}
            >
              …
            </button>
          )
        }
        const active = item === safeCurrent
        return (
          <button
            key={item}
            type="button"
            className={`${buttonClasses} ${active ? 'button-primary' : 'button-secondary'}`.trim()}
            aria-current={active ? 'page' : undefined}
            disabled={disabled}
            onClick={() => goTo(item)}
          >
            {item}
          </button>
        )
      })}
      <button
        type="button"
        className={`${buttonClasses} pagination-edge-button`}
        aria-label="Trang sau"
        title="Trang sau"
        disabled={disabled || safeCurrent >= total}
        onClick={() => goTo(safeCurrent + 1)}
      >
        <span aria-hidden="true">›</span>
      </button>
      {firstLastButton('Về trang cuối', total, '»')}
    </div>
  )
}
