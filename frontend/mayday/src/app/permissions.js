// One policy feeds the sidebar, dashboard cards, and direct-route guards.
const grants = {
  admin: [
    'dashboard:view', 'branches:view', 'departments:view', 'rooms:view',
    'patients:view', 'medical-records:view', 'medical-history:view',
    'uas7:view', 'prescriptions:view', 'lab-requests:view', 'lab-results:view',
    'users:view', 'roles-permissions:view',
  ],
  doctor: [
    'dashboard:view', 'patients:view', 'medical-records:view', 'medical-history:view',
    'uas7:view', 'prescriptions:view', 'lab-requests:view', 'lab-results:view',
  ],
  patient: ['dashboard:view', 'my-medical-record:view', 'uas7:view', 'uas7:create'],
}

export function canAccess(session, permission) {
  return (session.roles ?? []).some((role) => grants[role]?.includes(permission))
}

export const dashboardLink = {
  id: 'dashboard', path: '/dashboard', label: 'Tổng quan', icon: 'dashboard',
}

export const resourceGroups = [
  {
    id: 'patients-records',
    label: 'Bệnh nhân & bệnh án',
    icon: 'account',
    items: [
      { id: 'patients', path: '/patients', label: 'Bệnh nhân', icon: 'account' },
      { id: 'medical-records', path: '/medical-records', label: 'Hồ sơ bệnh án', icon: 'department-detail' },
      { id: 'medical-history', path: '/medical-history', label: 'Lịch sử khám', icon: 'room-detail' },
      { id: 'my-medical-record', path: '/my-medical-record', label: 'Bệnh án của tôi', icon: 'department-detail' },
    ],
  },
  {
    id: 'facilities',
    label: 'Cơ sở vật chất',
    icon: 'branch-detail',
    facility: true,
    items: [],
  },
  {
    id: 'treatment',
    label: 'Theo dõi điều trị',
    icon: 'department-allergy',
    items: [
      { id: 'uas7', path: '/uas7', label: 'Theo dõi UAS7', icon: 'department-allergy' },
    ],
  },
  {
    id: 'prescription-lab',
    label: 'Đơn thuốc & xét nghiệm',
    icon: 'room-lab',
    items: [
      { id: 'prescriptions', path: '/prescriptions', label: 'Đơn thuốc', icon: 'save' },
      { id: 'lab-requests', path: '/lab-requests', label: 'Yêu cầu xét nghiệm', icon: 'room-lab' },
      { id: 'lab-results', path: '/lab-results', label: 'Kết quả xét nghiệm', icon: 'badge-info' },
    ],
  },
  {
    id: 'system',
    label: 'Người dùng & quyền',
    icon: 'account',
    items: [
      { id: 'users', path: '/users', label: 'Quản lý người dùng', icon: 'account' },
      { id: 'roles-permissions', path: '/roles-permissions', label: 'Vai trò & quyền hạn', icon: 'lock' },
    ],
  },
]

export function getResourceItems(sections = []) {
  return resourceGroups.flatMap((group) => group.facility ? sections : group.items)
}

export function getVisibleResourceGroups(session, sections = []) {
  return resourceGroups.map((group) => ({
    ...group,
    items: (group.facility ? sections : group.items)
      .filter((item) => canAccess(session, item.id + ':view')),
  })).filter((group) => group.items.length > 0)
}

export function getResourceLink(pathname, sections = []) {
  return getResourceItems(sections).find((item) => item.path === pathname)
}

export function getHomePath(session, sections = []) {
  if (canAccess(session, 'dashboard:view')) return dashboardLink.path
  return getResourceItems(sections).find((item) => canAccess(session, item.id + ':view'))?.path
}
