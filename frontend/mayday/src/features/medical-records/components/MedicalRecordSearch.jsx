import { useRef, useState } from 'react'
import { navigate } from '../../../app/navigation.js'
import { patientsApi } from '../../patients/api/patients.js'
import { formatPhoneDisplay } from '../../patients/model/patients.js'
import { medicalRecordErrorMessage } from '../api/medicalRecords.js'

export function MedicalRecordSearch({ session, api, onExpired, patient, onSelect }) {
  const [mode, setMode] = useState('patient')
  const [query, setQuery] = useState('')
  const [results, setResults] = useState(null)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const requestId = useRef(0)
  async function search(event) {
    event.preventDefault()
    const text = query.trim()
    if (!text || busy) return
    const id = ++requestId.current
    setBusy(true); setError(''); setResults(null)
    try {
      const options = { accessToken: session.accessToken }
      if (mode === 'record') {
        const match = text.match(/^(?:MR\s*)?0*([1-9]\d*)$/i)
        if (!match) throw new Error('Nhập mã bệnh án, ví dụ MR001 hoặc 1.')
        await api.detail(match[1], options)
        if (id === requestId.current) navigate('/medical-records/' + match[1])
      } else {
        const data = await patientsApi.search({ keyword: text, page: 1, limit: 10 }, options)
        if (id === requestId.current) setResults(data)
      }
    } catch (failure) {
      if (id !== requestId.current) return
      if (failure.status === 401) onExpired?.(session.accessToken)
      else setError(failure.message || medicalRecordErrorMessage(failure))
    } finally { if (id === requestId.current) setBusy(false) }
  }
  return <section className="mr-card mr-record-search" aria-label="Tìm bệnh án">
    <form onSubmit={search} className="mr-record-search-form">
      <label>Tìm theo<select className="text-input" value={mode} disabled={busy} onChange={e => { setMode(e.target.value); setResults(null); setError(''); setQuery('') }}>
        <option value="patient">Bệnh nhân</option><option value="record">Mã bệnh án</option>
      </select></label>
      <label className="mr-record-search-query">{mode === 'patient' ? 'Tên hoặc số điện thoại bệnh nhân' : 'Mã bệnh án'}
        <input className="text-input" type="search" value={query} onChange={e => { requestId.current++; setBusy(false); setQuery(e.target.value); setResults(null); setError('') }} placeholder={mode === 'patient' ? 'Nhập tên có dấu, không dấu hoặc số điện thoại' : 'Ví dụ: MR001'} />
      </label>
      <button className="button button-primary" disabled={busy || !query.trim()}>{busy ? 'Đang tìm…' : mode === 'patient' ? 'Tìm bệnh nhân' : 'Mở bệnh án'}</button>
    </form>
    {error && <p role="alert" className="field-error">{error}</p>}
    {results && <div role="region" aria-label="Kết quả tìm bệnh nhân">
      <p role="status">{results.totalRecords ? `Chọn bệnh nhân để xem bệnh án${results.totalRecords > 10 ? ' (10 kết quả đầu; nhập cụ thể hơn để thu hẹp)' : ''}.` : 'Không tìm thấy bệnh nhân. Hãy thử tên hoặc số điện thoại khác.'}</p>
      <ul className="mr-picker-list">{results.items.map(item => <li key={item.user_id}>
        <div><strong>{item.full_name}</strong><span>{formatPhoneDisplay(item.phone)} · Mã bệnh nhân {item.user_id}</span></div>
        <button className="button button-secondary" type="button" onClick={() => { onSelect(item); setResults(null) }}>Xem bệnh án</button>
      </li>)}</ul>
    </div>}
    {patient && <div className="mr-search-selection"><span>Đang xem bệnh án của <strong>{patient.full_name || `Bệnh nhân #${patient.user_id}`}</strong></span>
      <button type="button" className="button button-quiet" onClick={() => { onSelect(null); setQuery(''); setResults(null) }}>Bỏ chọn bệnh nhân</button></div>}
  </section>
}
