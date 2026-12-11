import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { Uas7Page } from '../features/uas7/Uas7Page.jsx'
import { facilitySections } from '../features/facilities/model/sections.js'
import { ApiError } from '../shared/api/http.js'
import { localToday } from '../features/uas7/model.js'
import '../fonts.css'
import '../index.css'
import '../App.css'
import '../features/facilities/facilities.css'

// Development-only design fixtures. No credentials, HTTP calls or real clinical data.
const role = new URLSearchParams(location.search).get('role') === 'patient' ? 'patient' : 'doctor'
const scenario = new URLSearchParams(location.search).get('scenario')
const previewTheme = new URLSearchParams(location.search).get('theme')
if (['light', 'dark'].includes(previewTheme)) document.documentElement.dataset.theme = previewTheme
const session = { roles: [role], isAdmin: false, user: { full_name: role === 'patient' ? 'Ngọc Anh' : 'Minh Anh' } }
const rows = [
  { patient_id: '12', medical_record_id: '48', score_date: '2026-12-08', iss7: '2', hss7: '1', daily_score: '3' },
  { patient_id: '12', medical_record_id: '48', score_date: '2026-12-07', iss7: '1', hss7: '1', daily_score: '2' },
]
const api = {
  eligibility: async () => ({ eligible: scenario === 'ineligible' ? 'false' : 'true', medical_record_id: '48' }),
  history: async id => { if (scenario === 'error' || id === '999') throw new ApiError('User not found', { code: '3007' }); return scenario === 'empty' ? [] : rows.filter(row => row.patient_id === id) },
  create: async payload => { if (rows.some(row => row.score_date === payload.score_date)) throw new ApiError('Score for date already submitted', { code: '5002' }); const row = { ...payload, patient_id: '12', daily_score: String(Number(payload.iss7) + Number(payload.hss7)) }; rows.push(row); return [row] },
}
if (location.pathname.endsWith('uas7-preview.html')) history.replaceState(null, '', role === 'patient' ? '/uas7' : '/uas7/patient/12')
const noop = () => {}
createRoot(document.getElementById('root')).render(<StrictMode><div className="uas7-preview-banner" style={{ padding: '8px 20px', background: '#fff4d9', color: '#725c25', fontSize: 12 }}>Bản xem trước · Dữ liệu minh họa · Vai trò: {role === 'patient' ? 'Bệnh nhân' : 'Bác sĩ'} · {localToday()}</div><Uas7Page sections={facilitySections} session={session} api={api} onExpired={noop} onSignOut={noop} /></StrictMode>)
