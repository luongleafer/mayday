import { useEffect, useRef, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { navigate, usePathname } from '../../app/navigation.js'
import { canAccess } from '../../app/permissions.js'
import { Icon } from '../../shared/ui/Icon.jsx'
import { Card } from '../../shared/stageshow/parts/Card'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { uas7Api, uas7Error } from './api.js'
import { formatScoreDate, localToday, scorePayload, uas7Route } from './model.js'
import './uas7.css'
import { Uas7Chart } from './Uas7Chart.jsx'

function LoadingState({ message }) {
  return <Card pad="large" className="uas7-loading" role="status" aria-label={message}><span className="uas7-loading-icon" aria-hidden="true"><Icon name="department-allergy" /></span><span className="uas7-loading-copy">{message}</span><span className="uas7-loading-lines" aria-hidden="true"><i /><i /><i /></span></Card>
}

function ErrorState({ error, onRetry }) {
  return <div className="uas7-state" role="alert"><Icon name="info" /><h2>Không thể tải dữ liệu</h2><p>{uas7Error(error)}</p><button className="button button-secondary" type="button" onClick={onRetry}>Thử lại</button></div>
}

function PatientJournal({ session, onExpired, create, api }) {
  const [version, setVersion] = useState(0)
  const request = useFacilityRequest(api.eligibility, { version, accessToken: session.accessToken, onExpired })
  if (request.status === 'loading') return <LoadingState message="Đang kiểm tra điều kiện chấm điểm…" />
  if (request.status === 'error') return <ErrorState error={request.error} onRetry={() => setVersion(v => v + 1)} />
  const eligible = request.data?.eligible === 'true' || request.data?.eligible === true
  if (!eligible) return <Card pad="large" className="uas7-state"><Icon name="lock" /><h2>Chưa thể ghi nhật ký</h2><p>Bạn cần có hồ sơ bệnh án đang hoạt động để chấm điểm. Vui lòng liên hệ cơ sở khám để được hỗ trợ.</p><button className="button button-secondary" type="button" onClick={() => setVersion(v => v + 1)}>Kiểm tra lại</button></Card>
  if (create) return <DailyScoreForm key={request.data.medical_record_id} medicalRecordId={request.data.medical_record_id} session={session} onExpired={onExpired} api={api} />
  return <div className="uas7-patient-grid"><Card pad="large" className="uas7-start"><span className="uas7-ready">Đủ điều kiện chấm điểm</span><h2>Ghi lại tình trạng của bạn hôm nay</h2><p>Nhập hai điểm ngứa và sẩn phù theo hướng dẫn của bác sĩ. Điểm hằng ngày giúp bác sĩ theo dõi quá trình điều trị.</p><div className="uas7-record-ref">Hồ sơ bệnh án <b>#{request.data.medical_record_id}</b></div><RouteLink className="button button-primary" to="/uas7/new">Chấm điểm hằng ngày <span aria-hidden="true">→</span></RouteLink></Card><Card pad="large" className="uas7-help"><Icon name="department-allergy" /><h2>Hai chỉ số, một nhật ký</h2><p>ISS7 · Điểm ngứa, từ 0 đến 3.</p><p>HSS7 · Điểm sẩn phù, từ 0 đến 3.</p><small>Điểm trong ngày là tổng hai chỉ số, tối đa 6 điểm. Chọn điểm theo hướng dẫn của bác sĩ.</small></Card></div>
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
      else setError(uas7Error(e))
    } finally { locked.current = false; if (alive.current) setBusy(false) }
  }
  if (result) return <Card pad="large" className="uas7-state uas7-success" role="status"><span className="uas7-success-mark">✓</span><h2>Đã ghi nhận điểm hôm nay</h2><p>Ngày {formatScoreDate(result.score_date)} · Bệnh án #{result.medical_record_id}</p><strong className="uas7-total">{result.daily_score}<small> / 6 điểm trong ngày</small></strong><p>ISS7: {result.iss7} · HSS7: {result.hss7}</p><RouteLink className="button button-primary" to="/uas7">Về theo dõi UAS7</RouteLink></Card>
  return <form className="uas7-score-layout" onSubmit={submit}><Card pad="large" className="uas7-form" gap={24}><div><p className="uas7-eyebrow">NHẬT KÝ HẰNG NGÀY</p><h2>Chấm điểm triệu chứng</h2><p className="uas7-muted">Chọn điểm theo hướng dẫn của bác sĩ.</p></div><label className="uas7-date">Ngày chấm điểm<input type="date" required value={values.date} disabled={busy} onChange={e => setValues({ ...values, date: e.target.value })} /></label>{[{ key: 'iss', title: 'Điểm ngứa', code: 'ISS7' }, { key: 'hss', title: 'Điểm sẩn phù', code: 'HSS7' }].map(field => <fieldset disabled={busy} key={field.key}><legend>{field.title} <span>{field.code}</span></legend><div className="uas7-score-options">{[0, 1, 2, 3].map(value => <label key={value}><input type="radio" name={field.key} value={value} required checked={values[field.key] === String(value)} onChange={e => setValues({ ...values, [field.key]: e.target.value })} /><span>{value}<small>điểm</small></span></label>)}</div></fieldset>)}{error && <p className="uas7-error" role="alert">{error}</p>}<div className="uas7-form-actions"><RouteLink to="/uas7">Quay lại</RouteLink><button className={"button button-primary" + (busy ? " uas7-submit-busy" : "")} type="submit" disabled={busy} aria-busy={busy}>{busy ? 'Đang gửi…' : 'Gửi điểm hôm nay'}</button></div></Card><Card pad="large" className="uas7-summary"><p className="uas7-eyebrow">TỔNG ĐIỂM TRONG NGÀY</p><strong className="uas7-total">{values.iss !== '' && values.hss !== '' ? Number(values.iss) + Number(values.hss) : '—'}<small> / 6</small></strong><p>ISS7 + HSS7</p><div className="uas7-record-ref">Bệnh án <b>#{medicalRecordId}</b></div><small>Mỗi ngày chỉ gửi một lần. Kiểm tra ngày và hai chỉ số trước khi gửi.</small></Card></form>
}

function History({ patientId, session, onExpired, api }) {
  const [version, setVersion] = useState(0)
  const [range, setRange] = useState({ from: '', to: '' })
  const request = useFacilityRequest(api.history, { id: patientId, version, accessToken: session.accessToken, onExpired })
  if (request.status === 'loading') return <LoadingState message={`Đang tải nhật ký của bệnh nhân #${patientId}…`} />
  if (request.status === 'error') return <ErrorState error={request.error} onRetry={() => setVersion(v => v + 1)} />
  const rows = Array.isArray(request.data) ? request.data : []
  const filtered = rows.filter(row => (!range.from || row.score_date >= range.from) && (!range.to || row.score_date <= range.to)).sort((a, b) => b.score_date.localeCompare(a.score_date))
  const latest = [...rows].sort((a, b) => b.score_date.localeCompare(a.score_date))[0]
  return <div className="uas7-history"><div className="uas7-history-metrics">{[['Bệnh nhân', '#' + patientId], ['Ngày đã ghi nhận', rows.length], ['Điểm ngày gần nhất', latest ? `${latest.daily_score} / 6` : '—']].map(([label, value]) => <Card pad="large" key={label}><span>{label}</span><strong>{value}</strong></Card>)}</div><Card pad="large" gap={20}><div className="uas7-history-heading"><div><p className="uas7-eyebrow">NHẬT KÝ ĐIỂM</p><h2>Lịch sử chấm điểm</h2></div><button className="button button-secondary" type="button" onClick={() => setVersion(v => v + 1)}>Tải lại</button></div><div className="uas7-range"><label>Từ ngày<input type="date" value={range.from} onChange={e => setRange({ ...range, from: e.target.value })} /></label><label>Đến ngày<input type="date" value={range.to} onChange={e => setRange({ ...range, to: e.target.value })} /></label><button type="button" onClick={() => setRange({ from: '', to: '' })}>Xóa bộ lọc</button></div>{range.from && range.to && range.from > range.to ? <p className="uas7-error" role="alert">Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.</p> : <><Uas7Chart key={range.from + range.to} records={filtered} /><div className="uas7-table-wrap"><table><thead><tr><th>Ngày chấm</th><th>ISS7 · Ngứa</th><th>HSS7 · Sẩn phù</th><th>Tổng ngày</th><th>Bệnh án</th></tr></thead><tbody>{filtered.map(row => <tr key={`${row.patient_id}-${row.score_date}`}><td>{formatScoreDate(row.score_date)}</td><td>{row.iss7}</td><td>{row.hss7}</td><td><b className="uas7-score-pill">{row.daily_score} / 6</b></td><td>{row.medical_record_id ? '#' + row.medical_record_id : '—'}</td></tr>)}</tbody></table></div>{filtered.length === 0 && <div className="uas7-state"><Icon name="department-detail" /><h3>{rows.length ? 'Không có nhật ký trong khoảng đã chọn' : 'Bệnh nhân chưa có nhật ký UAS7'}</h3><p>Các điểm đã gửi sẽ xuất hiện tại đây.</p></div>}<small className="uas7-muted">{filtered.length} ngày chấm điểm · Tổng ngày là ISS7 + HSS7, không phải tổng UAS7 trong tuần.</small></>}</Card></div>
}

export function Uas7Page({ session, sections, onSignOut, onExpired = () => {}, api = uas7Api }) {
  const pathname = usePathname()
  const route = uas7Route(pathname)
  const [patientId, setPatientId] = useState(() => route?.patientId ?? '')
  const canCreate = canAccess(session, 'uas7:create')
  const clinician = session.roles?.some(role => ['admin', 'doctor'].includes(role))
  return <AppShell sections={sections} activeSectionId="uas7" session={session} onSignOut={onSignOut}><div className="uas7-page"><nav className="breadcrumb" aria-label="Đường dẫn"><span>Theo dõi điều trị</span><span aria-hidden="true">›</span>{route?.page === 'home' ? <strong>Theo dõi UAS7</strong> : <><RouteLink to="/uas7">Theo dõi UAS7</RouteLink><span aria-hidden="true">›</span><strong>{route?.page === 'create' ? 'Chấm điểm' : 'Nhật ký bệnh nhân'}</strong></>}</nav><header className="uas7-heading"><div><h1>{clinician ? 'Nhật ký UAS7 của bệnh nhân' : 'Theo dõi UAS7 của tôi'}</h1><p>{clinician ? 'Tra cứu điểm triệu chứng hằng ngày để theo dõi quá trình điều trị.' : 'Ghi lại triệu chứng mỗi ngày, đồng hành cùng bác sĩ.'}</p></div><span className="uas7-heading-icon"><Icon name="department-allergy" /></span></header>{!route || (route.page === 'create' && !canCreate) || (route.page === 'history' && !clinician) ? <Card pad="large" className="uas7-state"><h2>Không có quyền truy cập trang này</h2><RouteLink to="/uas7">Về theo dõi UAS7</RouteLink></Card> : clinician ? <><Card pad="large" className="uas7-lookup"><form onSubmit={e => { e.preventDefault(); if (/^[1-9]\d*$/.test(patientId)) navigate('/uas7/patient/' + patientId) }}><label htmlFor="uas7-patient-id">Mã bệnh nhân</label><div><input id="uas7-patient-id" required inputMode="numeric" pattern="[1-9][0-9]*" value={patientId} placeholder="Nhập mã bệnh nhân, ví dụ 12" onChange={e => setPatientId(e.target.value)} /><button className="button button-primary" type="submit">Xem nhật ký</button></div></form></Card>{route.page === 'history' ? <History key={route.patientId} patientId={route.patientId} session={session} onExpired={onExpired} api={api} /> : <Card pad="large" className="uas7-state"><Icon name="search-blue" /><h2>Bắt đầu với một bệnh nhân</h2><p>Nhập mã bệnh nhân để xem nhật ký chấm điểm UAS7.</p></Card>}</> : <PatientJournal key={route.page} session={session} onExpired={onExpired} create={route.page === 'create'} api={api} />}</div></AppShell>
}
