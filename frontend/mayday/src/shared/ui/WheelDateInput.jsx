import { useEffect, useRef, useState } from 'react'
import './wheel-date-input.css'

const months = ['Tháng 1', 'Tháng 2', 'Tháng 3', 'Tháng 4', 'Tháng 5', 'Tháng 6', 'Tháng 7', 'Tháng 8', 'Tháng 9', 'Tháng 10', 'Tháng 11', 'Tháng 12']

function todayVietnam() {
  const parts = new Intl.DateTimeFormat('en', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(new Date())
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

function WheelColumn({ label, values, selected, format, onSelect }) {
  const ref = useRef(null)
  useEffect(() => {
    const index = values.indexOf(selected)
    if (index >= 0 && ref.current) ref.current.scrollTop = Math.max(0, (index - 2) * 36)
  }, [selected, values])
  return <div className="wheel-date-column"><small>{label}</small><div ref={ref} className="wheel-date-list" role="listbox" aria-label={label}>{values.map(value => <button key={value} type="button" role="option" aria-selected={value === selected} className={value === selected ? 'is-selected' : ''} onClick={() => onSelect(value)}>{format(value)}</button>)}</div></div>
}

export function WheelDateInput({ id, value, onChange, disabled = false, min = '', max = '', required = false, placeholder = 'dd/mm/yyyy' }) {
  const [open, setOpen] = useState(false)
  const [display, setDisplay] = useState(() => displayDate(value))
  const [error, setError] = useState('')
  const [today, setToday] = useState(todayVietnam)
  const effectiveMax = max === null ? '' : max || today
  const initial = value || min || effectiveMax || today
  const initialDate = new Date(initial + 'T00:00:00Z')
  const [cursor, setCursor] = useState({ year: initialDate.getUTCFullYear(), month: initialDate.getUTCMonth() })

  useEffect(() => { const timer = setInterval(() => setToday(todayVietnam()), 60000); return () => clearInterval(timer) }, [])
  useEffect(() => { setDisplay(displayDate(value)); if (value) { const date = new Date(value + 'T00:00:00Z'); setCursor({ year: date.getUTCFullYear(), month: date.getUTCMonth() }) } }, [value])

  function emit(next) { onChange({ target: { id, name: id, value: next } }) }
  function commit(text) {
    const next = parseDate(text)
    if (!next) {
      if (text.trim()) setError('Ngày không hợp lệ. Nhập theo dạng dd/mm/yyyy.')
      else { setError(''); emit('') }
      if (text.trim()) emit('')
      return
    }
    if ((min && next < min) || (effectiveMax && next > effectiveMax)) { setError('Ngày nằm ngoài khoảng cho phép.'); emit(''); return }
    setError(''); setDisplay(displayDate(next)); emit(next)
  }
  function selectDate(next) {
    if ((min && next < min) || (effectiveMax && next > effectiveMax)) return
    setError(''); setDisplay(displayDate(next)); emit(next); setOpen(false)
  }

  const maxDate = effectiveMax ? new Date(effectiveMax + 'T00:00:00Z') : null
  const maxYear = maxDate ? maxDate.getUTCFullYear() : new Date().getUTCFullYear() + 100
  const maxMonth = maxDate ? maxDate.getUTCMonth() : 11
  const daysInMonth = new Date(Date.UTC(cursor.year, cursor.month + 1, 0)).getUTCDate()
  const days = Array.from({ length: daysInMonth }, (_, i) => i + 1).filter(day => { const candidate = `${cursor.year}-${String(cursor.month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`; return (!min || candidate >= min) && (!effectiveMax || candidate <= effectiveMax) })
  const availableMonths = Array.from({ length: 12 }, (_, i) => i).filter(month => !effectiveMax || cursor.year < maxYear || month <= maxMonth)
  const years = Array.from({ length: Math.max(1, maxYear - 1900 + 1) }, (_, i) => 1900 + i)
  const selected = value ? new Date(value + 'T00:00:00Z') : new Date(effectiveMax + 'T00:00:00Z')
  const selectedDay = selected.getUTCDate()
  const selectedMonth = cursor.month
  const selectedYear = cursor.year

  function changePart(part, next) {
    const year = part === 'year' ? next : selectedYear
    const month = part === 'month' ? next : selectedMonth
    const last = new Date(Date.UTC(year, month + 1, 0)).getUTCDate()
    const day = Math.min(selectedDay, last)
    const nextValue = `${year}-${String(month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`
    if ((min && nextValue < min) || (effectiveMax && nextValue > effectiveMax)) return
    setCursor({ year, month }); selectDate(nextValue)
  }

  return <span className={'wheel-date-input' + (error ? ' has-error' : '')}>
    <span className="wheel-date-control"><input id={id} className="wheel-date-text" type="text" inputMode="numeric" placeholder={placeholder} required={required} disabled={disabled} value={display} aria-invalid={Boolean(error)} onChange={event => { setDisplay(event.target.value); if (error) setError('') }} onBlur={() => commit(display)} /><button className="wheel-date-button" type="button" aria-label="Mở lịch chọn ngày" disabled={disabled} onClick={() => setOpen(current => !current)}>▣</button></span>
    {open && <span className="wheel-date-popup" role="dialog" aria-label="Lịch chọn ngày"><strong>Chọn ngày</strong><span className="wheel-date-picker"><WheelColumn label="Ngày" values={days} selected={selectedDay} format={day => String(day).padStart(2, '0')} onSelect={day => selectDate(`${selectedYear}-${String(selectedMonth + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`)} /><WheelColumn label="Tháng" values={availableMonths} selected={selectedMonth} format={month => months[month].replace('Tháng ', '')} onSelect={month => changePart('month', month)} /><WheelColumn label="Năm" values={years} selected={selectedYear} format={String} onSelect={year => changePart('year', year)} /></span></span>}
    {error && <small className="wheel-date-error" role="alert">{error}</small>}
  </span>
}
