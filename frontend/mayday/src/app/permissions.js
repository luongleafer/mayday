// One policy feeds the sidebar, dashboard cards, and direct-route guards.
const grants = {
  admin: [
    'dashboard:view', 'branches:view', 'departments:view', 'rooms:view',
    'patients:view', 'medical-records:view', 'medical-history:view',
    'uas7:view', 'prescriptions:view', 'lab-requests:view', 'lab-results:view',
    'templates:view', 'notifications:view',
    'users:view', 'roles:view', 'permissions:view', 'roles-permissions:view', 'media:view',
  ],
  doctor: [
    'dashboard:view', 'patients:view', 'medical-records:view', 'medical-history:view',
    'uas7:view', 'prescriptions:view', 'lab-requests:view', 'lab-results:view',
    'templates:view', 'notifications:view', 'media:view',
  ],
  receptionist: [
    'dashboard:view', 'patients:view', 'medical-records:view', 'medical-history:view',
    'notifications:view',
  ],
  patient: [
    'dashboard:view', 'my-medical-record:view', 'my-history:view',
    'uas7:view', 'uas7:create', 'lab-results:view', 'notifications:view', 'media:view', 'lesions:view',
  ],
}

export function canAccess(session, permission) {
  if (permission === 'staff-visits:view') return (session.roles ?? []).includes('doctor')
  if (permission === 'patient-visits:view') return (session.roles ?? []).includes('patient')
  if (permission === 'visits:view') return (session.roles ?? []).some((role) => ['doctor', 'patient'].includes(role))
  if (permission === 'account-password:view') return Boolean(session.accessToken)
  if (permission === 'account-profile:view') return (session.roles ?? []).includes('patient')
  return (session.roles ?? []).some((role) => grants[role]?.includes(permission))
}

export const dashboardLink = {
  id: 'dashboard', path: '/dashboard', label: 'Tổng quan', icon: 'dashboard',
}

export const templatesLink = {
  id: 'templates', path: '/templates', label: 'Mẫu phiếu khám', icon: 'nav-records',
}

export const notificationsLink = {
  id: 'notifications', path: '/notifications', label: 'Thông báo', icon: 'nav-bell',
}

export const resourceGroups = [
  {
    id: 'patients-records',
    label: 'Bệnh nhân & bệnh án',
    icon: 'nav-patients',
    items: [
      { id: 'patients', path: '/patients', label: 'Bệnh nhân', icon: 'nav-patient' },
      { id: 'medical-records', path: '/medical-records', label: 'Hồ sơ bệnh án', icon: 'nav-records' },
      { id: 'medical-history', path: '/medical-history', label: 'Lịch sử khám', icon: 'nav-history' },
      { id: 'my-medical-record', path: '/my-medical-record', label: 'Bệnh án của tôi', icon: 'nav-records' },
      { id: 'my-history', path: '/my-history', label: 'Lịch sử của tôi', icon: 'nav-history' },
      { id: 'media', path: '/media', label: 'Kho ảnh', icon: 'card-photo' },
    ],
  },
  {
    id: 'facilities',
    label: 'Cơ sở vật chất',
    icon: 'nav-facilities',
    facility: true,
    items: [],
  },
  {
    id: 'treatment',
    label: 'Theo dõi điều trị',
    icon: 'nav-treatment',
    items: [
      { id: 'uas7', path: '/uas7', label: 'Theo dõi UAS7', icon: 'card-status' },
      { id: 'lesions', path: '/lesions', label: 'Tổn thương da', icon: 'department-allergy' },
    ],
  },
  {
    id: 'prescription-lab',
    label: 'Đơn thuốc & xét nghiệm',
    icon: 'nav-lab',
    items: [
      { id: 'prescriptions', path: '/prescriptions', label: 'Đơn thuốc', icon: 'save' },
      { id: 'lab-requests', path: '/lab-requests', label: 'Yêu cầu xét nghiệm', icon: 'room-lab' },
      { id: 'lab-results', path: '/lab-results', label: 'Kết quả xét nghiệm', icon: 'badge-info' },
    ],
  },
  {
    id: 'system',
    label: 'Người dùng & quyền',
    icon: 'nav-patients',
    items: [
      { id: 'users', path: '/users', label: 'Quản lý người dùng', icon: 'account' },
      { id: 'roles', path: '/roles', label: 'Quản lý vai trò', icon: 'nav-system' },
      { id: 'permissions', path: '/permissions', label: 'Quản lý quyền hạn', icon: 'lock' },
    ],
  },
]

export function getResourceItems(sections = []) {
  return [
    ...resourceGroups.flatMap((group) => group.facility ? sections : group.items),
    templatesLink,
    notificationsLink,
  ]
}

export function getVisibleResourceGroups(session, sections = []) {
  const patientOnly = (session.roles ?? []).includes('patient') && !(session.roles ?? []).some((r) => ['admin', 'doctor', 'receptionist'].includes(r))
  return resourceGroups.map((group) => ({
    ...group,
    label: group.id === 'patients-records' && patientOnly ? 'Hồ sơ của tôi' : group.label,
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
