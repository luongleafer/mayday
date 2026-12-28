import { apiRequest, ApiError } from '../../shared/api/http.js'

export const dashboardStats = [
  { id: 'patients', label: 'Bệnh nhân', icon: 'account', path: '/patients', color: 'blue' },
  { id: 'records', label: 'Hồ sơ bệnh án', icon: 'department-detail', path: '/medical-records', color: 'indigo' },
  { id: 'doctors', label: 'Bác sĩ', icon: 'account', color: 'green' },
  { id: 'branches', label: 'Chi nhánh', icon: 'branch-detail', path: '/branches', color: 'blue' },
  { id: 'departments', label: 'Khoa', icon: 'department-detail', path: '/departments', color: 'indigo' },
  { id: 'rooms', label: 'Phòng', icon: 'room-detail', path: '/rooms', color: 'amber' },
]

async function countPatients(options) {
  const result = await apiRequest('/v1/doctor/patients?page=1&limit=1', { ...options, returnEnvelope: true })
  const count = Number(result.total_records)
  if (result.total_records == null || !Number.isSafeInteger(count) || count < 0) throw new ApiError('Chưa có số lượng bệnh nhân hợp lệ.')
  return count
}
async function countList(path, options) {
  const data = await apiRequest(path, options)
  if (!Array.isArray(data)) throw new ApiError('Dữ liệu thống kê không hợp lệ.')
  return data.length
}

export async function loadDashboardStats(_id, options) {
  const loaders = {
    patients: () => countPatients(options),
    branches: () => countList('/v1/branches', options),
    departments: () => countList('/v1/departments', options),
    rooms: () => countList('/v1/rooms', options),
  }
  const results = await Promise.all(dashboardStats.map(async item => {
    if (!loaders[item.id]) return [item.id, { status: 'unavailable' }]
    try { return [item.id, { status: 'success', count: await loaders[item.id]() }] }
    catch (error) {
      if (error.status === 401 || error.name === 'AbortError') throw error
      return [item.id, { status: 'error' }]
    }
  }))
  return Object.fromEntries(results)
}
