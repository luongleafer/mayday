import { useEffect, useRef, useState } from 'react'
import './wheel-date-input.css'

const weekDays = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN']
const monthNames = [
  'Tháng 1', 'Tháng 2', 'Tháng 3', 'Tháng 4', 'Tháng 5', 'Tháng 6',
  'Tháng 7', 'Tháng 8', 'Tháng 9', 'Tháng 10', 'Tháng 11', 'Tháng 12',
]

function todayVietnam() {
  const parts = new Intl.DateTimeFormat('en', {
    timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(new Date())
  const values = Object.fromEntries(parts.map(part => [part.type, part.value]))
  return `${values.year}-${values.month}-${values.day}`
}

function displayDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value ?? '')) return ''
  const [year, month, day] = value.split('-')
  return `${day}/${month}/${year}`
}

function parseDate(value) {
  const match = String(value).trim().match(/^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$/)
  if (!match) return ''
  const [, day, month, year] = match
  const result = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}`
  const date = new Date(result + 'T00:00:00Z')
  return date.toISOString().slice(0, 10) === result ? result : ''
}

function monthKey(year, month) {
  return year * 12 + month
}

function dateFromParts(year, month, day) {
  return `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`
}

export function WheelDateInput({ id, value, onChange, disabled = false, min = '', max = '', required = false, placeholder = 'dd/mm/yyyy' }) {
  const [open, setOpen] = useState(false)
  const [display, setDisplay] = useState(() => displayDate(value))
  const [error, setError] = useState('')
  const [today, setToday] = useState(todayVietnam)
  const wrapperRef = useRef(null)
  const effectiveMax = max === null ? '' : max || today
  const initial = value || min || effectiveMax || today
  const initialDate = new Date(initial + 'T00:00:00Z')
  const [cursor, setCursor] = useState({ year: initialDate.getUTCFullYear(), month: initialDate.getUTCMonth() })

  useEffect(() => {
    const timer = setInterval(() => setToday(todayVietnam()), 60000)
    return () => clearInterval(timer)
  }, [])

  useEffect(() => {
    setDisplay(displayDate(value))
    if (value) {
      const date = new Date(value + 'T00:00:00Z')
      setCursor({ year: date.getUTCFullYear(), month: date.getUTCMonth() })
    }
  }, [value])

  useEffect(() => {
    if (!open) return undefined
    function closeOnOutside(event) {
      if (!wrapperRef.current?.contains(event.target)) setOpen(false)
    }
    function closeOnEscape(event) {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('pointerdown', closeOnOutside)
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.removeEventListener('pointerdown', closeOnOutside)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [open])

  function emit(next) { onChange({ target: { id, name: id, value: next } }) }

  function commit(text) {
    const next = parseDate(text)
    if (!next) {
      if (text.trim()) setError('Ngày không hợp lệ. Nhập theo dạng dd/mm/yyyy.')
      else setError('')
      emit('')
      return
    }
    if ((min && next < min) || (effectiveMax && next > effectiveMax)) {
      setError('Ngày nằm ngoài khoảng cho phép.')
      emit('')
      return
    }
    setError('')
    setDisplay(displayDate(next))
    emit(next)
  }

  function selectDate(next) {
    if ((min && next < min) || (effectiveMax && next > effectiveMax)) return
    setError('')
    setDisplay(displayDate(next))
    emit(next)
    setOpen(false)
  }

  const minDate = min ? new Date(min + 'T00:00:00Z') : null
  const maxDate = effectiveMax ? new Date(effectiveMax + 'T00:00:00Z') : null
  const minMonth = minDate ? monthKey(minDate.getUTCFullYear(), minDate.getUTCMonth()) : -Infinity
  const maxMonth = maxDate ? monthKey(maxDate.getUTCFullYear(), maxDate.getUTCMonth()) : Infinity
  const currentMonth = monthKey(cursor.year, cursor.month)
  const daysInMonth = new Date(Date.UTC(cursor.year, cursor.month + 1, 0)).getUTCDate()
  const firstDay = new Date(Date.UTC(cursor.year, cursor.month, 1)).getUTCDay()
  const leadingDays = (firstDay + 6) % 7
  const calendarDays = Array.from({ length: leadingDays + daysInMonth }, (_, index) => {
    const day = index - leadingDays + 1
    return day > 0 ? dateFromParts(cursor.year, cursor.month, day) : null
  })
  while (calendarDays.length % 7) calendarDays.push(null)
  const selected = value || ''
  const previousDisabled = currentMonth <= minMonth
  const nextDisabled = currentMonth >= maxMonth

  function moveMonth(offset) {
    if ((offset < 0 && previousDisabled) || (offset > 0 && nextDisabled)) return
    const next = new Date(Date.UTC(cursor.year, cursor.month + offset, 1))
    setCursor({ year: next.getUTCFullYear(), month: next.getUTCMonth() })
  }

  return <span className={'wheel-date-input' + (error ? ' has-error' : '')} ref={wrapperRef}>
    <span className="wheel-date-control">
      <input id={id} className="wheel-date-text" type="text" inputMode="numeric" placeholder={placeholder} required={required} disabled={disabled} value={display} aria-invalid={Boolean(error)} onFocus={() => setOpen(false)} onChange={event => { setOpen(false); setDisplay(event.target.value); if (error) setError('') }} onBlur={() => commit(display)} />
      <button className="wheel-date-button" type="button" aria-label="Mở lịch chọn ngày" disabled={disabled} onClick={() => setOpen(current => !current)}>▣</button>
    </span>
    {open && <span className="wheel-date-popup" role="dialog" aria-label="Lịch chọn ngày">
      <span className="calendar-header">
        <button type="button" className="calendar-nav" aria-label="Tháng trước" disabled={previousDisabled} onClick={() => moveMonth(-1)}>‹</button>
        <strong>{monthNames[cursor.month]} {cursor.year}</strong>
        <button type="button" className="calendar-nav" aria-label="Tháng sau" disabled={nextDisabled} onClick={() => moveMonth(1)}>›</button>
      </span>
      <span className="calendar-grid calendar-weekdays" aria-hidden="true">{weekDays.map(day => <small key={day}>{day}</small>)}</span>
      <span className="calendar-grid calendar-days">
        {calendarDays.map((date, index) => {
          if (!date) return <span key={`empty-${index}`} aria-hidden="true" />
          const dateObject = new Date(date + 'T00:00:00Z')
          const isDisabled = (min && date < min) || (effectiveMax && date > effectiveMax)
          const isToday = date === today
          const isSelected = date === selected
          return <button key={date} type="button" disabled={isDisabled} className={(isToday ? 'is-today ' : '') + (isSelected ? 'is-selected' : '')} aria-current={isToday ? 'date' : undefined} onClick={() => selectDate(date)}>{dateObject.getUTCDate()}</button>
        })}
      </span>
    </span>}
    {error && <small className="wheel-date-error" role="alert">{error}</small>}
  </span>
}
