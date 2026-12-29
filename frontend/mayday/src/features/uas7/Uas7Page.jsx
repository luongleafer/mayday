import { useCallback, useEffect, useRef, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getRouteState, navigate, usePathname } from '../../app/navigation.js'
import { canAccess } from '../../app/permissions.js'
import { Icon } from '../../shared/ui/Icon.jsx'
import { Modal } from '../../shared/ui/Modal.jsx'
import { PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { Card } from '../../shared/stageshow/parts/Card'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { patientErrorMessage, patientsApi } from '../patients/api/patients.js'
import { uas7Api, uas7Error } from './api.js'
import { addDays, cyclePayload, cycleStatusLabel, formatScoreDate, localToday, scorePayload, uas7Route } from './model.js'
import './uas7.css'
import { Uas7Chart, demoRecords } from './Uas7Chart.jsx'

function LoadingState({ message }) {
  return <Card pad="large" className="uas7-loading" role="status" aria-label={message}><span className="uas7-loading-icon" aria-hidden="true"><Icon name="department-allergy" /></span><span className="uas7-loading-copy">{message}</span><span className="uas7-loading-lines" aria-hidden="true"><i /><i /><i /></span></Card>
}

function ErrorState({ error, onRetry }) {
  return <div className="uas7-state" role="alert"><Icon name="info" /><h2>Không thể tải dữ liệu</h2><p>{uas7Error(error)}</p><button className="button button-secondary" type="button" onClick={onRetry}>Thử lại</button></div>
}

function dateDisplay(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value ?? '')) return ''
  const [year, month, day] = value.split('-')
  return `${day}/${month}/${year}`
}

function dateValue(display) {
  const match = String(display).trim().match(/^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$/)
  if (!match) return ''
  const [, day, month, year] = match
  const value = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}`
  const parsed = new Date(value + 'T00:00:00Z')
  return parsed.toISOString().slice(0, 10) === value ? value : ''
}

function invalidDateMessage(display, max = localToday()) {
  const match = String(display).trim().match(/^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$/)
  if (!match) return 'Nhập ngày theo dạng dd/mm/yyyy.'
  const [, day, month, year] = match
  const value = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}`
  if (value > max) return `Không thể chọn ngày sau hôm nay (${dateDisplay(max)}).`
  if (Number(month) === 2) {
    const leap = Number(year) % 4 === 0 && (Number(year) % 100 !== 0 || Number(year) % 400 === 0)
    return `Ngày không tồn tại. Tháng 2 năm ${year} chỉ có ${leap ? 29 : 28} ngày.`
  }
  return 'Ngày không tồn tại. Kiểm tra lại ngày và tháng.'
}

const monthNames = ['Tháng 1', 'Tháng 2', 'Tháng 3', 'Tháng 4', 'Tháng 5', 'Tháng 6', 'Tháng 7', 'Tháng 8', 'Tháng 9', 'Tháng 10', 'Tháng 11', 'Tháng 12']

function WheelColumn({ label, values, selected, format, onSelect }) {
  const listRef = useRef(null)
  useEffect(() => {
    const index = values.indexOf(selected)
    if (index < 0 || !listRef.current) return
    // Keep the selected value on the bottom visible row when opening, without jumping on subsequent clicks.
    listRef.current.scrollTop = Math.max(0, (index - 2) * 36)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  return <div className="uas7-wheel-column">
    <small>{label}</small>
    <div ref={listRef} className="uas7-wheel-list" role="listbox" aria-label={label}>
      {values.map(value => <button key={value} type="button" role="option" aria-selected={value === selected} className={value === selected ? 'is-selected' : ''} onClick={() => onSelect(value)}>{format(value)}</button>)}
    </div>
  </div>
}

function DateInput({ value, onChange, required = false, disabled = false, min = '', max = localToday(), placeholder = 'dd/mm/yyyy' }) {
  const [today, setToday] = useState(max)
  const [display, setDisplay] = useState(() => dateDisplay(value))
  const [error, setError] = useState('')
  const [open, setOpen] = useState(false)
  const rootRef = useRef(null)
  useEffect(() => {
    if (!open) return
    function handleOutsidePointerDown(event) {
      if (rootRef.current && !rootRef.current.contains(event.target)) setOpen(false)
    }
    function handleEscape(event) {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('pointerdown', handleOutsidePointerDown)
    document.addEventListener('keydown', handleEscape)
    return () => {
      document.removeEventListener('pointerdown', handleOutsidePointerDown)
      document.removeEventListener('keydown', handleEscape)
    }
  }, [open])
  useEffect(() => {
    const refreshToday = () => setToday(localToday())
    refreshToday()
    const timer = window.setInterval(refreshToday, 60000)
    return () => window.clearInterval(timer)
  }, [])
  const effectiveMax = today || max
  const initialDate = value ? new Date(value + 'T00:00:00Z') : min ? new Date(min + 'T00:00:00Z') : new Date(effectiveMax + 'T00:00:00Z')
  const [cursor, setCursor] = useState({ year: initialDate.getUTCFullYear(), month: initialDate.getUTCMonth() })
  useEffect(() => {
    setDisplay(dateDisplay(value))
    setError('')
    if (value) {
      const date = new Date(value + 'T00:00:00Z')
      setCursor({ year: date.getUTCFullYear(), month: date.getUTCMonth() })
    }
  }, [value])

  function commit(nextDisplay) {
    const trimmed = nextDisplay.trim()
    const nextValue = dateValue(trimmed)
    const outOfRange = nextValue && ((min && nextValue < min) || (effectiveMax && nextValue > effectiveMax))
    if (nextValue && !outOfRange) {
      setError('')
      setDisplay(dateDisplay(nextValue))
      onChange({ target: { value: nextValue } })
    } else if (!trimmed) {
      setError('')
      onChange({ target: { value: '' } })
    } else {
      setError(outOfRange
        ? min && nextValue < min
          ? `Không thể chọn ngày trước ngày bắt đầu (${dateDisplay(min)}).`
          : `Không thể chọn ngày sau hôm nay (${dateDisplay(effectiveMax)}).`
        : invalidDateMessage(trimmed, effectiveMax))
      onChange({ target: { value: '' } })
    }
  }

  function selectDate(nextValue) {
    setError('')
    setDisplay(dateDisplay(nextValue))
    onChange({ target: { value: nextValue } })
  }

  const selectedDate = value ? new Date(value + 'T00:00:00Z') : new Date(localToday() + 'T00:00:00Z')
  const wheelDay = selectedDate.getUTCDate()
  const wheelMonth = cursor.month
  const wheelYear = cursor.year
  const maxDate = new Date(effectiveMax + 'T00:00:00Z')
  const maxYear = maxDate.getUTCFullYear()
  const maxMonth = maxDate.getUTCMonth()
  const maxDay = maxDate.getUTCDate()
  const daysInCursorMonth = new Date(Date.UTC(cursor.year, cursor.month + 1, 0)).getUTCDate()
  const wheelDays = Array.from({ length: daysInCursorMonth }, (_, index) => index + 1).filter(day => {
    const candidate = `${cursor.year}-${String(cursor.month + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`
    return (!min || candidate >= min) && candidate <= effectiveMax
  })
  const wheelMonths = Array.from({ length: 12 }, (_, index) => index).filter(month => cursor.year < maxYear || month <= maxMonth)
  const wheelYears = Array.from({ length: maxYear - 1900 + 1 }, (_, index) => 1900 + index)
  function selectWheel(part, next) {
    const nextYear = part === 'year' ? next : wheelYear
    const nextMonth = part === 'month' ? next : wheelMonth
    const maxDayInMonth = new Date(Date.UTC(nextYear, nextMonth + 1, 0)).getUTCDate()
    const latestDay = nextYear === maxYear && nextMonth === maxMonth ? maxDay : maxDayInMonth
    const nextDay = Math.min(wheelDay, latestDay)
    const nextValue = `${nextYear}-${String(nextMonth + 1).padStart(2, '0')}-${String(nextDay).padStart(2, '0')}`
    if ((min && nextValue < min) || nextValue > effectiveMax) return
    setCursor({ year: nextYear, month: nextMonth })
    selectDate(nextValue)
  }
  return <span ref={rootRef} className={'uas7-date-input' + (error ? ' has-error' : '')}>
    <span className="uas7-date-control">
      <input className="uas7-date-text" type="text" inputMode="numeric" placeholder={placeholder}
        aria-label="Ngày, định dạng ngày tháng năm" aria-invalid={Boolean(error)} aria-describedby={error ? 'uas7-date-error' : undefined}
        required={required} disabled={disabled} value={display}
        onChange={event => { setDisplay(event.target.value); if (error) setError('') }}
        onBlur={() => commit(display)}
        onKeyDown={event => { if (event.key === 'Enter') { event.preventDefault(); event.currentTarget.blur() } }} />
      <button className="uas7-calendar-button" type="button" aria-label="Mở lịch chọn ngày" disabled={disabled} onClick={() => setOpen(current => !current)}>▣</button>
    </span>
    {open && <span className="uas7-calendar-popup" role="dialog" aria-label="Lịch chọn ngày">
      <span className="uas7-calendar-toolbar"><strong>Chọn ngày</strong></span>
      <span className="uas7-wheel-picker" aria-label="Chọn ngày tháng năm"><WheelColumn label="Ngày" values={wheelDays} selected={wheelDay} format={day => String(day).padStart(2, '0')} onSelect={day => selectDate(`${wheelYear}-${String(wheelMonth + 1).padStart(2, '0')}-${String(day).padStart(2, '0')}`)} /><WheelColumn label="Tháng" values={wheelMonths} selected={wheelMonth} format={month => monthNames[month].replace('Tháng ', '')} onSelect={month => selectWheel('month', month)} /><WheelColumn label="Năm" values={wheelYears} selected={wheelYear} format={String} onSelect={year => selectWheel('year', year)} /></span>
    </span>}
    {error && <small id="uas7-date-error" className="uas7-date-error" role="alert">{error}</small>}
  </span>
}

const PAGE_SIZE = 10

function Pagination({ page, totalItems, onPageChange }) {
  const totalPages = Math.max(1, Math.ceil(totalItems / PAGE_SIZE))
  if (totalItems <= PAGE_SIZE) return null
  const safePage = Math.min(page, totalPages)
  const start = (safePage - 1) * PAGE_SIZE + 1
  const end = Math.min(totalItems, safePage * PAGE_SIZE)
  return <div className="uas7-pagination">
    <span className="uas7-muted">Hiển thị {start}–{end} trên {totalItems} mục</span>
    <div className="uas7-pagination-controls">
      <button className="button button-secondary" type="button" disabled={safePage <= 1} onClick={() => onPageChange(safePage - 1)}>Trang trước</button>
      <PaginationNumbers
        currentPage={safePage}
        totalPages={totalPages}
        buttonClass="uas7-page-num"
        onPageChange={onPageChange}
      />
      <button className="button button-secondary" type="button" disabled={safePage >= totalPages} onClick={() => onPageChange(safePage + 1)}>Trang sau</button>
    </div>
  </div>
}

function CycleDailyStats({ cycle, session, onExpired, api }) {
  const [version, setVersion] = useState(0)
  const request = useFacilityRequest(api.cycleScores, { id: cycle.cycle_id, version, accessToken: session.accessToken, onExpired })
  if (request.status === 'loading') return <div className="uas7-cycle-detail"><p className="uas7-muted">Đang tải thống kê từng ngày…</p></div>
  if (request.status === 'error') return <div className="uas7-cycle-detail"><div className="uas7-error" role="alert">{uas7Error(request.error)}</div><button className="button button-secondary" type="button" onClick={() => setVersion(v => v + 1)}>Thử lại</button></div>

  const scores = Array.isArray(request.data) ? request.data : []
  const byDate = new Map(scores.map(row => [row.score_date, row]))
  const days = Array.from({ length: 7 }, (_, index) => {
    const date = addDays(cycle.start_date, index)
    const row = byDate.get(date)
    return {
      dayNumber: index + 1,
      date,
      iss7: row ? Number(row.iss7) : null,
      hss7: row ? Number(row.hss7) : null,
      dailyScore: row ? Number(row.daily_score ?? (Number(row.iss7) + Number(row.hss7))) : null,
    }
  })
  const scoredCount = days.filter(d => d.dailyScore !== null).length
  const totalScore = days.reduce((sum, d) => sum + (d.dailyScore ?? 0), 0)
  const averageScore = scoredCount ? (totalScore / scoredCount).toFixed(1) : '—'

  return <div className="uas7-cycle-detail">
    <div className="uas7-cycle-stats-grid">
      <div><span>Số ngày đã chấm</span><strong>{scoredCount} / 7 ngày</strong></div>
      <div><span>Tổng điểm đợt</span><strong>{totalScore} / 42</strong></div>
      <div><span>Trung bình ngày</span><strong>{scoredCount ? `${averageScore} / 6` : '—'}</strong></div>
    </div>
    {scores.length > 0 && <Uas7Chart records={scores} />}
    <div className="uas7-table-wrap">
      <table>
        <thead>
          <tr><th>Ngày thứ</th><th>Ngày chấm</th><th>ISS7 · Ngứa</th><th>HSS7 · Sẩn phù</th><th>Tổng ngày</th></tr>
        </thead>
        <tbody>
          {days.map(day => <tr key={day.date}>
            <td>Ngày {day.dayNumber}</td>
            <td>{formatScoreDate(day.date)}</td>
            <td>{day.iss7 ?? <span className="uas7-muted">Chưa chấm</span>}</td>
            <td>{day.hss7 ?? <span className="uas7-muted">Chưa chấm</span>}</td>
            <td>{day.dailyScore !== null ? <b className="uas7-score-pill">{day.dailyScore} / 6</b> : <span className="uas7-muted">Chưa chấm</span>}</td>
          </tr>)}
        </tbody>
      </table>
    </div>
  </div>
}

function PatientCyclesList({ session, onExpired, api, canCreateCycle }) {
  const [version, setVersion] = useState(0)
  const [page, setPage] = useState(1)
  const [expandedId, setExpandedId] = useState(null)
  const request = useFacilityRequest(api.cycles, { version, accessToken: session.accessToken, onExpired })
  const cycles = Array.isArray(request.data) ? request.data : []
  const totalPages = Math.max(1, Math.ceil(cycles.length / PAGE_SIZE))
  const safePage = Math.min(page, totalPages)
  const pagedCycles = cycles.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE)

  return <Card pad="large" className="uas7-cycles-card" gap={18}>
    <div className="uas7-cycles-heading">
      <div>
        <p className="uas7-eyebrow">CHU KỲ 7 NGÀY</p>
        <h2>Các đợt chấm điểm UAS7</h2>
      </div>
      <div className="uas7-cycles-actions">
        <button className="button button-secondary" type="button" onClick={() => setVersion(v => v + 1)}>Tải lại</button>
        {canCreateCycle && <RouteLink className="button button-primary" to="/uas7/cycles/new">Thêm đợt mới</RouteLink>}
      </div>
    </div>
    {request.status === 'loading' ? <p className="uas7-muted">Đang tải danh sách đợt chấm điểm…</p>
      : request.status === 'error' ? <div className="uas7-error" role="alert">{uas7Error(request.error)}</div>
      : cycles.length === 0 ? <div className="uas7-cycles-empty">
          <p>Bạn chưa có đợt chấm điểm UAS7 nào.</p>
          {canCreateCycle && <RouteLink className="button button-secondary" to="/uas7/cycles/new">Thêm đợt chấm điểm mới</RouteLink>}
        </div>
      : <><div className="uas7-cycle-list">
          {pagedCycles.map(cycle => {
            const isExpanded = expandedId === cycle.cycle_id
            return <div className={'uas7-cycle-item' + (isExpanded ? ' is-expanded' : '')} key={cycle.cycle_id}>
              <button
                type="button"
                className="uas7-cycle-trigger"
                aria-expanded={isExpanded}
                onClick={() => setExpandedId(current => current === cycle.cycle_id ? null : cycle.cycle_id)}
              >
                <div className="uas7-cycle-dates">
                  <strong>{formatScoreDate(cycle.start_date)} – {formatScoreDate(cycle.end_date)}</strong>
                  <span className="uas7-cycle-status">{cycleStatusLabel(cycle.status)}</span>
                </div>
                <div className="uas7-cycle-meta">
                  <span>Đã chấm: <b>{cycle.valid_days ?? 0} / 7 ngày</b></span>
                  <span>Tổng điểm: <b>{cycle.total_score ?? 0} / 42</b></span>
                  <span className="uas7-cycle-chevron" aria-hidden="true"><Icon name="down" /></span>
                </div>
              </button>
              {isExpanded && <CycleDailyStats cycle={cycle} session={session} onExpired={onExpired} api={api} />}
            </div>
          })}
        </div><Pagination page={safePage} totalItems={cycles.length} onPageChange={setPage} /></>}
  </Card>
}

function CreateCycleForm({ session, onExpired, api }) {
  const [startDate, setStartDate] = useState(localToday())
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const locked = useRef(false)
  const alive = useRef(true)
  const controller = useRef(null)
  useEffect(() => { alive.current = true; return () => { alive.current = false; controller.current?.abort() } }, [])
  const endDate = addDays(startDate, 6)

  async function submit(event) {
    event.preventDefault()
    if (locked.current) return
    let payload
    try { payload = cyclePayload({ startDate }) } catch (e) { setError(e.message); return }
    locked.current = true
    setBusy(true)
    setError('')
    controller.current = new AbortController()
    try {
      const data = await api.createCycle(payload, { accessToken: session.accessToken, signal: controller.current.signal })
      if (alive.current) setResult(data ?? { start_date: startDate, end_date: endDate, status: 'DANG_THEO_DOI' })
    } catch (e) {
      if (!alive.current) return
      if (e.status === 401) onExpired(session.accessToken)
      else setError(uas7Error(e))
    } finally { locked.current = false; if (alive.current) setBusy(false) }
  }

  return <>
    <form className="uas7-score-layout" onSubmit={submit}>
      <Card pad="large" className="uas7-form" gap={24}>
        <div>
          <p className="uas7-eyebrow">ĐỢT CHẤM ĐIỂM MỚI</p>
          <h2>Tạo chu kỳ theo dõi 7 ngày</h2>
          <p className="uas7-muted">Chọn ngày bắt đầu. Hệ thống tự động tính ngày kết thúc sau 6 ngày (tổng cộng 7 ngày).</p>
        </div>
        <label className="uas7-date">Ngày bắt đầu đợt
          <DateInput required value={startDate} disabled={busy} onChange={e => setStartDate(e.target.value)} />
        </label>
        {error && <p className="uas7-error" role="alert">{error}</p>}
        <div className="uas7-form-actions">
          <RouteLink to="/uas7">Quay lại</RouteLink>
          <button className={'button button-primary' + (busy ? ' uas7-submit-busy' : '')} type="submit" disabled={busy} aria-busy={busy}>
            {busy ? 'Đang tạo đợt…' : 'Tạo đợt chấm điểm'}
          </button>
        </div>
      </Card>
      <Card pad="large" className="uas7-summary">
        <p className="uas7-eyebrow">THÔNG TIN ĐỢT</p>
        <strong className="uas7-total">7<small> ngày</small></strong>
        <div className="uas7-record-ref"><span>Bắt đầu</span><b>{formatScoreDate(startDate)}</b></div>
        <div className="uas7-record-ref"><span>Kết thúc</span><b>{formatScoreDate(endDate)}</b></div>
        <small>Mỗi đợt kéo dài 7 ngày liên tiếp và không được trùng thời gian với đợt đã có.</small>
      </Card>
    </form>
    {result && <Modal
      compact
      eyebrow="HOÀN TẤT"
      title="Đã tạo đợt chấm điểm UAS7 mới"
      onDismiss={() => setResult(null)}
      footer={(close) => <>
        <button className="button button-secondary" type="button" onClick={() => { close(); navigate('/uas7') }}>Về theo dõi UAS7</button>
        <button className="button button-primary" type="button" onClick={() => { close(); navigate('/uas7/new') }}>Chấm điểm hôm nay</button>
      </>}
    >
      <div className="uas7-cycle-modal-body" role="status">
        <span className="uas7-success-mark">✓</span>
        <p>Chu kỳ 7 ngày: <b>{formatScoreDate(result.start_date)} – {formatScoreDate(result.end_date)}</b></p>
      </div>
    </Modal>}
  </>
}

function PatientJournal({ session, onExpired, page, api }) {
  const [version, setVersion] = useState(0)
  const request = useFacilityRequest(api.eligibility, { version, accessToken: session.accessToken, onExpired })
  const isHome = page === 'home'
  const eligible = request.data?.eligible === 'true' || request.data?.eligible === true
  let eligibilityNotice = null

  function retryEligibility() {
    setVersion(current => current + 1)
  }

  if (request.status === 'loading') {
    eligibilityNotice = <LoadingState message="Đang kiểm tra điều kiện chấm điểm…" />
  } else if (request.status === 'error') {
    eligibilityNotice = <ErrorState error={request.error} onRetry={retryEligibility} />
  } else if (!eligible) {
    eligibilityNotice = (
      <Card pad="large" className="uas7-state">
        <Icon name="lock" />
        <h2>Chưa thể chấm điểm mới</h2>
        <p>Bạn cần có hồ sơ bệnh án mạn đang điều trị để chấm điểm hoặc tạo đợt mới.</p>
        <button className="button button-secondary" type="button" onClick={retryEligibility}>Kiểm tra lại</button>
        {!isHome && <RouteLink to="/uas7">Xem các đợt đã chấm</RouteLink>}
      </Card>
    )
  }

  if (!isHome) {
    if (eligibilityNotice) return eligibilityNotice
    if (page === 'create') return <DailyScoreForm key={request.data.medical_record_id} medicalRecordId={request.data.medical_record_id} session={session} onExpired={onExpired} api={api} />
    return <CreateCycleForm session={session} onExpired={onExpired} api={api} />
  }

  return <div className="uas7-patient-home">
    {eligibilityNotice || <div className="uas7-patient-grid"><Card pad="large" className="uas7-start"><span className="uas7-ready">Đủ điều kiện chấm điểm</span><h2>Ghi lại tình trạng của bạn hôm nay</h2><p>Nhập hai điểm ngứa và sẩn phù theo hướng dẫn của bác sĩ. Điểm hằng ngày giúp bác sĩ theo dõi quá trình điều trị.</p><div className="uas7-record-ref">Hồ sơ bệnh án <b>#{request.data.medical_record_id}</b></div><RouteLink className="button button-primary" to="/uas7/new">Chấm điểm hằng ngày <span aria-hidden="true">→</span></RouteLink></Card><Card pad="large" className="uas7-help"><Icon name="department-allergy" /><h2>Hai chỉ số, một nhật ký</h2><p>ISS7 · Điểm ngứa, từ 0 đến 3.</p><p>HSS7 · Điểm sẩn phù, từ 0 đến 3.</p><small>Điểm trong ngày là tổng hai chỉ số, tối đa 6 điểm. Chọn điểm theo hướng dẫn của bác sĩ.</small></Card></div>}
    <PatientCyclesList session={session} onExpired={onExpired} api={api} canCreateCycle={eligible} />
  </div>
}

function DailyScoreForm({ medicalRecordId, session, onExpired, api }) {
  const [values, setValues] = useState({ date: localToday(), iss: '', hss: '' })
  const [result, setResult] = useState(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const locked = useRef(false)
  const alive = useRef(true)
  const controller = useRef(null)
  useEffect(() => { alive.current = true; return () => { alive.current = false; controller.current?.abort() } }, [])
  async function submit(event) {
    event.preventDefault()
    if (locked.current) return
    let payload
    try { payload = scorePayload(values, medicalRecordId) } catch (e) { setError(e.message); return }
    locked.current = true
    setBusy(true)
    setError('')
    controller.current = new AbortController()
    try {
      const data = await api.create(payload, { accessToken: session.accessToken, signal: controller.current.signal })
      if (alive.current) setResult(data?.[0] ?? { ...payload, daily_score: Number(values.iss) + Number(values.hss) })
    } catch (e) {
      if (!alive.current) return
      if (e.status === 401) onExpired(session.accessToken)
      else setError(uas7Error(e, 'daily-score'))
    } finally { locked.current = false; if (alive.current) setBusy(false) }
  }
  if (result) return <Card pad="large" className="uas7-state uas7-success" role="status"><span className="uas7-success-mark">✓</span><h2>Đã ghi nhận điểm hôm nay</h2><p>Ngày {formatScoreDate(result.score_date)} · Bệnh án #{result.medical_record_id}</p><strong className="uas7-total">{result.daily_score}<small> / 6 điểm trong ngày</small></strong><p>ISS7: {result.iss7} · HSS7: {result.hss7}</p><RouteLink className="button button-primary" to="/uas7">Về theo dõi UAS7</RouteLink></Card>
  return <form className="uas7-score-layout" onSubmit={submit}><Card pad="large" className="uas7-form" gap={24}><div><p className="uas7-eyebrow">NHẬT KÝ HẰNG NGÀY</p><h2>Chấm điểm triệu chứng</h2><p className="uas7-muted">Chọn điểm theo hướng dẫn của bác sĩ.</p></div><label className="uas7-date">Ngày chấm điểm<DateInput required value={values.date} disabled={busy} onChange={e => setValues({ ...values, date: e.target.value })} /></label>{[{ key: 'iss', title: 'Điểm ngứa', code: 'ISS7' }, { key: 'hss', title: 'Điểm sẩn phù', code: 'HSS7' }].map(field => <fieldset disabled={busy} key={field.key}><legend>{field.title} <span>{field.code}</span></legend><div className="uas7-score-options">{[0, 1, 2, 3].map(value => <label key={value}><input type="radio" name={field.key} value={value} required checked={values[field.key] === String(value)} onChange={e => setValues({ ...values, [field.key]: e.target.value })} /><span>{value}<small>điểm</small></span></label>)}</div></fieldset>)}{error && <p className="uas7-error" role="alert">{error}</p>}<div className="uas7-form-actions"><RouteLink to="/uas7">Quay lại</RouteLink><button className={"button button-primary" + (busy ? " uas7-submit-busy" : "")} type="submit" disabled={busy} aria-busy={busy}>{busy ? 'Đang gửi…' : 'Gửi điểm hôm nay'}</button></div></Card><Card pad="large" className="uas7-summary"><p className="uas7-eyebrow">TỔNG ĐIỂM TRONG NGÀY</p><strong className="uas7-total">{values.iss !== '' && values.hss !== '' ? Number(values.iss) + Number(values.hss) : '—'}<small> / 6</small></strong><p>ISS7 + HSS7</p><div className="uas7-record-ref">Bệnh án <b>#{medicalRecordId}</b></div><small>Mỗi ngày chỉ gửi một lần. Kiểm tra ngày và hai chỉ số trước khi gửi.</small></Card></form>
}

function searchPatients(keyword, options) {
  return patientsApi.search({ keyword, limit: 10 }, options)
}

function PatientLookup({ session, onExpired }) {
  const [keyword, setKeyword] = useState('')
  const [query, setQuery] = useState('')
  const [version, setVersion] = useState(0)
  const request = useFacilityRequest(query ? searchPatients : null, {
    id: query, version, accessToken: session.accessToken, onExpired,
  })
  const matches = request.data?.items ?? []

  function submit(event) {
    event.preventDefault()
    const value = keyword.trim()
    if (!value) return
    if (/^[1-9][0-9]*$/.test(value)) {
      navigate('/uas7/patient/' + value)
      return
    }
    setQuery(value)
    setVersion(current => current + 1)
  }

  return <Card pad="large" className="uas7-lookup" gap={16}>
    <form onSubmit={submit}>
      <label htmlFor="uas7-patient-query">Tìm bệnh nhân</label>
      <div>
        <input id="uas7-patient-query" required type="search" value={keyword} placeholder="Nhập tên hoặc mã bệnh nhân"
          onChange={event => setKeyword(event.target.value)} />
        <button className="button button-primary" type="submit">Tra cứu</button>
      </div>
    </form>
    {request.status === 'loading' && <p role="status">Đang tìm bệnh nhân…</p>}
    {request.status === 'error' && <p className="uas7-error" role="alert">{patientErrorMessage(request.error)}</p>}
    {request.status === 'success' && (matches.length ? <div className="uas7-table-wrap">
      <table>
        <thead><tr><th>Bệnh nhân</th><th>Mã</th><th>Năm sinh</th><th>Nhật ký</th></tr></thead>
        <tbody>{matches.map(patient => <tr key={patient.user_id}>
          <td>{patient.full_name}</td><td>#{patient.user_id}</td><td>{patient.year_of_birth ?? '—'}</td>
          <td><button className="button button-secondary" type="button"
            onClick={() => navigate('/uas7/patient/' + patient.user_id, { patient })}>Xem nhật ký</button></td>
        </tr>)}</tbody>
      </table>
    </div> : <p>Không tìm thấy bệnh nhân phù hợp.</p>)}
    {request.status === 'success' && request.data.totalRecords > matches.length &&
      <p className="uas7-muted">Hiển thị {matches.length} kết quả đầu tiên. Nhập thêm thông tin để thu hẹp tìm kiếm.</p>}
  </Card>
}

function ClinicianCycles({ request, onRetry, onSelectRange, recordId }) {
  const [page, setPage] = useState(1)
  const cycles = Array.isArray(request.data) ? request.data : []
  const safePage = Math.min(page, Math.max(1, Math.ceil(cycles.length / PAGE_SIZE)))
  return <Card pad="large" gap={16}>
    <h2>Đợt theo dõi 7 ngày</h2>
    {request.status === 'loading' && <p role="status">Đang tải các đợt theo dõi…</p>}
    {request.status === 'error' && <div>
      <p className="uas7-error" role="alert">{uas7Error(request.error)}</p>
      <button className="button button-secondary" type="button" onClick={onRetry}>Thử lại</button>
    </div>}
    {request.status === 'success' && (cycles.length ? <>
      <div className="uas7-table-wrap">
        <table>
          <thead><tr><th>Thời gian</th><th>Ngày hợp lệ</th><th>Tổng UAS7</th><th>Nhật ký</th></tr></thead>
          <tbody>{cycles.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE).map(cycle => <tr key={cycle.cycle_id}>
            <td>{formatScoreDate(cycle.start_date)} – {formatScoreDate(cycle.end_date)}</td>
            <td>{cycle.valid_days}/7 ngày</td>
            <td>{cycle.total_score != null ? <b className="uas7-score-pill">{cycle.total_score} / 42</b> : 'Chưa đủ dữ liệu'}</td>
            <td><button className="button button-secondary" type="button"
              onClick={() => onSelectRange({ from: cycle.start_date, to: cycle.end_date })}>Xem các ngày</button></td>
          </tr>)}</tbody>
        </table>
      </div>
      <Pagination page={safePage} totalItems={cycles.length} onPageChange={setPage} />
    </> : <p>{recordId ? 'Chưa có đợt nào ghi điểm cho bệnh án này.' : 'Bệnh nhân chưa có đợt theo dõi.'}</p>)}
  </Card>
}

function History({ patientId, recordId, patientName, session, onExpired, api }) {
  const [version, setVersion] = useState(0)
  const [range, setRange] = useState({ from: '', to: '' })
  const [preview, setPreview] = useState(false)
  const [page, setPage] = useState(1)
  const loadHistory = useCallback((id, options) => api.history(id, options, recordId), [api, recordId])
  const loadCycles = useCallback((id, options) => api.patientCycles(id, options, recordId), [api, recordId])
  const options = { id: patientId, version, accessToken: session.accessToken, onExpired }
  const request = useFacilityRequest(loadHistory, options)
  const cycleRequest = useFacilityRequest(loadCycles, options)
  const retry = () => setVersion(value => value + 1)

  function updateRange(next) {
    setRange(next)
    setPreview(false)
    setPage(1)
  }

  if (request.status === 'loading') return <LoadingState message={'Đang tải nhật ký của bệnh nhân #' + patientId + '…'} />
  if (request.status === 'error') return <ErrorState error={request.error} onRetry={retry} />

  const rows = Array.isArray(request.data) ? request.data : []
  const filtered = rows.filter(row => (!range.from || row.score_date >= range.from) && (!range.to || row.score_date <= range.to))
    .sort((a, b) => b.score_date.localeCompare(a.score_date))
  const latest = [...rows].sort((a, b) => b.score_date.localeCompare(a.score_date))[0]
  const displayRows = preview ? demoRecords.map(row => ({ ...row, medical_record_id: 'demo' })).reverse() : filtered
  const safePage = Math.min(page, Math.max(1, Math.ceil(displayRows.length / PAGE_SIZE)))
  const pagedRows = displayRows.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE)

  return <div className="uas7-history">
    {recordId && <div className="uas7-cycles-actions">
      <RouteLink className="button button-secondary" to={'/medical-records/' + recordId}>Về bệnh án #{recordId}</RouteLink>
      <RouteLink className="button button-secondary" to={'/uas7/patient/' + patientId}>Toàn bộ nhật ký bệnh nhân</RouteLink>
    </div>}
    <div className="uas7-history-metrics">
      {[
        ['Bệnh nhân', patientName || '#' + patientId],
        ['Ngày đã ghi nhận', rows.length],
        ['Điểm ngày gần nhất', latest ? latest.daily_score + ' / 6' : '—'],
      ].map(([label, value]) => <Card pad="large" key={label}><span>{label}</span><strong>{value}</strong></Card>)}
    </div>
    <ClinicianCycles request={cycleRequest} recordId={recordId} onRetry={retry} onSelectRange={updateRange} />
    <Card pad="large" gap={20}>
      <div className="uas7-history-heading">
        <h2>{recordId ? 'Nhật ký bệnh án #' + recordId : 'Lịch sử chấm điểm'}</h2>
        <button className="button button-secondary" type="button" onClick={retry}>Tải lại</button>
      </div>
      <div className="uas7-range">
        <label>Từ ngày<DateInput value={range.from} onChange={event => {
          const from = event.target.value
          updateRange({ from, to: from && range.to >= from ? range.to : '' })
        }} /></label>
        <label className={!range.from ? 'is-disabled' : ''}>Đến ngày
          <DateInput value={range.to} min={range.from} disabled={!range.from}
            placeholder={range.from ? 'dd/mm/yyyy' : 'Chọn Từ ngày trước'}
            onChange={event => updateRange({ ...range, to: event.target.value })} />
        </label>
        <button type="button" onClick={() => updateRange({ from: '', to: '' })}>Xóa bộ lọc</button>
      </div>
      <Uas7Chart key={range.from + range.to + preview} records={filtered} preview={preview} />
      <div className="uas7-table-wrap">
        <table>
          <thead><tr><th>Ngày chấm</th><th>ISS7 · Ngứa</th><th>HSS7 · Sẩn phù</th><th>Tổng ngày</th><th>Bệnh án</th></tr></thead>
          <tbody>{pagedRows.map(row => <tr key={row.score_date}>
            <td>{formatScoreDate(row.score_date)}</td><td>{row.iss7}</td><td>{row.hss7}</td>
            <td><b className="uas7-score-pill">{row.daily_score} / 6</b></td>
            <td>{row.medical_record_id ? '#' + row.medical_record_id : '—'}</td>
          </tr>)}</tbody>
        </table>
      </div>
      <Pagination page={safePage} totalItems={displayRows.length} onPageChange={setPage} />
      {!filtered.length && !preview && <div className="uas7-state">
        <Icon name="department-detail" />
        <h3>{rows.length ? 'Không có nhật ký trong khoảng đã chọn' : 'Chưa có nhật ký UAS7'}</h3>
        {!recordId && <button className="button button-secondary" type="button" onClick={() => { setPreview(true); setPage(1) }}>
          Xem dữ liệu minh họa</button>}
      </div>}
      {preview && <div className="uas7-demo-banner">
        <strong>Đang xem dữ liệu minh họa</strong>
        <button type="button" onClick={() => { setPreview(false); setPage(1) }}>Quay lại dữ liệu thật</button>
      </div>}
      <small className="uas7-muted">{displayRows.length} ngày chấm điểm</small>
    </Card>
  </div>
}

export function Uas7Page({ session, sections, onSignOut, onExpired = () => {}, api = uas7Api }) {
  const route = uas7Route(usePathname())
  const canCreate = canAccess(session, 'uas7:create')
  const clinician = session.roles?.some(role => ['admin', 'doctor'].includes(role))
  const allowed = route && (
    clinician ? ['home', 'history'].includes(route.page) : route.page === 'home' ||
      (canCreate && ['create', 'create-cycle'].includes(route.page))
  )
  const patient = getRouteState()?.patient
  const patientName = String(patient?.user_id) === route?.patientId ? patient?.full_name : null
  const title = clinician ? 'Nhật ký UAS7 của bệnh nhân' : 'Theo dõi UAS7 của tôi'
  const pageLabel = { create: 'Chấm điểm', 'create-cycle': 'Thêm đợt mới', history: 'Nhật ký bệnh nhân' }[route?.page]

  return <AppShell sections={sections} activeSectionId="uas7" session={session} onSignOut={onSignOut}>
    <div className="uas7-page">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Theo dõi điều trị</span><span aria-hidden="true">›</span>
        {pageLabel ? <><RouteLink to="/uas7">Theo dõi UAS7</RouteLink><span aria-hidden="true">›</span>
          <strong>{pageLabel}</strong></> : <strong>Theo dõi UAS7</strong>}
      </nav>
      <header className="uas7-heading">
        <div><h1>{title}</h1><p>{clinician ? 'Xem điểm hằng ngày và kết quả theo đợt 7 ngày.' :
          'Ghi lại triệu chứng mỗi ngày, đồng hành cùng bác sĩ.'}</p></div>
        <span className="uas7-heading-icon"><Icon name="department-allergy" /></span>
      </header>
      {!allowed ? <Card pad="large" className="uas7-state">
        <h2>Không có quyền truy cập trang này</h2><RouteLink to="/uas7">Về theo dõi UAS7</RouteLink>
      </Card> : clinician ? (
        route.page === 'history' ? <History key={route.patientId + '/' + (route.recordId ?? '')}
          {...{ patientId: route.patientId, recordId: route.recordId, patientName, session, onExpired, api }} />
          : <PatientLookup session={session} onExpired={onExpired} />
      ) : <PatientJournal key={route.page} session={session} onExpired={onExpired} page={route.page} api={api} />}
    </div>
  </AppShell>
}
