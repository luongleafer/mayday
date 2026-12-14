export function localToday() {
  const parts = new Intl.DateTimeFormat('en', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(new Date())
  const values = Object.fromEntries(parts.map(part => [part.type, part.value]))
  return `${values.year}-${values.month}-${values.day}`
}

export function scorePayload({ date, iss, hss }, medicalRecordId) {
  const parsedDate = new Date(date + 'T00:00:00Z')
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date) || !Number.isFinite(parsedDate.getTime()) || parsedDate.toISOString().slice(0, 10) !== date) throw new Error('Chọn ngày chấm điểm hợp lệ.')
  if (![iss, hss].every(value => /^[0-3]$/.test(String(value)))) throw new Error('Chọn đủ hai điểm ISS7 và HSS7, mỗi điểm từ 0 đến 3.')
  if (!/^[1-9]\d*$/.test(String(medicalRecordId))) throw new Error('Chưa có bệnh án đủ điều kiện để gửi điểm.')
  return { medical_record_id: String(medicalRecordId), score_date: date, iss7: String(iss), hss7: String(hss) }
}

export function uas7Route(pathname) {
  if (pathname === '/uas7' || pathname === '/uas7/') return { page: 'home' }
  if (pathname === '/uas7/new') return { page: 'create' }
  const match = pathname.match(/^\/uas7\/patient\/([1-9]\d*)\/?$/)
  return match ? { page: 'history', patientId: match[1] } : null
}

export function formatScoreDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value ?? '')) return '—'
  return value.split('-').reverse().join('/')
}
