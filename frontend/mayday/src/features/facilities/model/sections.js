import { branchesApi, departmentsApi, roomsApi } from '../api/index.js'

export const facilitySections = [
  {
    id: 'branches',
    path: '/branches',
    label: 'Chi nhánh',
    icon: 'branch-detail',
    emptyIcon: 'empty-branch',
    emptyDescription: 'Hãy thêm chi nhánh đầu tiên để thiết lập cơ sở y tế trong hệ thống.',
    description: 'Quản lý các cơ sở y tế trong hệ thống',
    searchPlaceholder: 'Tìm tên hoặc địa chỉ chi nhánh',
    columns: [
      { key: 'name', label: 'Tên chi nhánh' },
      { key: 'address', label: 'Địa chỉ' },
    ],
    api: branchesApi,
  },
  {
    id: 'departments',
    path: '/departments',
    label: 'Khoa',
    icon: 'department-detail',
    emptyIcon: 'empty-department',
    emptyDescription: 'Thêm khoa và liên kết với chi nhánh để phân bổ phòng khám.',
    description: 'Quản lý các khoa theo chi nhánh',
    searchPlaceholder: 'Tìm khoa hoặc chi nhánh',
    columns: [
      { key: 'name', label: 'Tên khoa' },
      { key: 'branch', label: 'Chi nhánh' },
    ],
    api: departmentsApi,
  },
  {
    id: 'rooms',
    path: '/rooms',
    label: 'Phòng',
    icon: 'room-detail',
    emptyIcon: 'empty-room',
    emptyDescription: 'Thêm phòng khám hoặc phòng chức năng và gán vào khoa tương ứng.',
    description: 'Quản lý phòng khám và phòng chức năng',
    searchPlaceholder: 'Tìm phòng, khoa hoặc chi nhánh',
    columns: [
      { key: 'name', label: 'Tên phòng' },
      { key: 'department', label: 'Khoa' },
    ],
    api: roomsApi,
  },
]

export function getFacilityRoute(pathname) {
  if (pathname === '/') return { section: facilitySections[0] }

  const [, slug, recordId, extra] = pathname.replace(/\/$/, '').split('/')
  const aliases = { 'chi-nhanh': 'branches', khoa: 'departments', phong: 'rooms' }
  const section = facilitySections.find(({ path }) => path === '/' + (aliases[slug] ?? slug))
  if (!section || extra !== undefined || (recordId !== undefined && !/^[1-9][0-9]*$/.test(recordId))) {
    return null
  }

  return { section, recordId }
}

export function recordPath(section, id) {
  return section.path + '/' + encodeURIComponent(id)
}
