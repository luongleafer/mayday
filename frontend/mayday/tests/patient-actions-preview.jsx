import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { PatientsPage } from '../src/features/patients/PatientsPage.jsx'
import { facilitySections } from '../src/features/facilities/model/sections.js'
import '../src/fonts.css'
import '../src/index.css'
import '../src/App.css'

// Visual interaction fixture only. No real API, credentials or stored session.
if (!import.meta.env.DEV) throw new Error('This preview is only available in development.')
window.fetch = async () => Response.json({ code: '1000', data: [] })
const names = ['Nguyễn Văn An', 'Trần Thị Bình', 'Lê Minh Châu', 'Phạm Ngọc Diệp', 'Đỗ Hoàng Giang',
  'Vũ Thanh Hà', 'Hoàng Đức Huy', 'Nguyễn Thị Minh Khánh', 'Bùi Quỳnh Lan', 'Trần Quốc Minh',
  'Ngô Hải Nam', 'Đặng Mai Phương', 'Nguyễn Thu Trang']
const rows = names.map((full_name, index) => ({ user_id: 101 + index, full_name,
  phone: `090123${String(4500 + index).padStart(4, '0')}`, gender: index % 2 ? 'Nu' : 'Nam', year_of_birth: 1985 + index }))
const session = { roles: ['admin'], accessToken: 'visual-preview-only', user: { full_name: 'Dữ liệu mẫu' } }
const collator = new Intl.Collator('vi')
const api = {
  async search({ keyword = '', sortBy, sortDir, gender, minYear, maxYear, page = 1, limit = 10 }) {
    const fold = value => value.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replaceAll('đ', 'd')
    const items = rows.filter(row => (!keyword || fold(row.full_name + ' ' + row.phone).includes(fold(keyword))) &&
      (!gender || row.gender === gender) && (!minYear || row.year_of_birth >= Number(minYear)) &&
      (!maxYear || row.year_of_birth <= Number(maxYear)))
    if (sortBy) items.sort((a, b) => (sortDir === 'desc' ? -1 : 1) * collator.compare(a[sortBy], b[sortBy]))
    return { items: items.slice((page - 1) * limit, page * limit), totalRecords: items.length }
  },
  async create() { throw new Error('Bản xem thử chỉ dùng dữ liệu mẫu.') },
}

createRoot(document.getElementById('root')).render(<StrictMode>
  <PatientsPage session={session} sections={facilitySections} api={api} onSignOut={() => window.location.reload()} />
</StrictMode>)
