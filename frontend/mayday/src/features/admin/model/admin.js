export function parseAdminRoute(pathname) {
  const clean = (pathname || '').replace(/\/+$/, '') || '/'
  if (clean === '/users') return { section: 'users', view: 'list' }
  if (clean === '/users/new') return { section: 'users', view: 'create' }

  const assignMatch = clean.match(/^\/users\/([^/]+)\/assign$/)
  if (assignMatch) {
    return { section: 'users', view: 'assign', userId: decodeURIComponent(assignMatch[1]) }
  }

  const editMatch = clean.match(/^\/users\/([^/]+)\/edit$/)
  if (editMatch) {
    return { section: 'users', view: 'edit', userId: decodeURIComponent(editMatch[1]) }
  }

  const detailMatch = clean.match(/^\/users\/([^/]+)$/)
  if (detailMatch) {
    return { section: 'users', view: 'detail', userId: decodeURIComponent(detailMatch[1]) }
  }

  if (clean === '/roles') {
    return { section: 'roles', view: 'main' }
  }

  if (clean === '/permissions') {
    return { section: 'permissions', view: 'main' }
  }

  if (clean === '/roles-permissions') {
    return { section: 'roles-permissions', view: 'main' }
  }

  return null
}

export function formatUserCode(userId) {
  const num = Number(userId)
  if (!Number.isFinite(num) || num <= 0) return `U-${userId ?? '—'}`
  return `U-${String(num).padStart(3, '0')}`
}

export function isUserActive(user) {
  const raw = user?.is_active
  if (raw === undefined || raw === null) return true
  return raw === true || raw === 1 || raw === '1' || raw === 'true'
}

export function getGenderLabel(gender) {
  const key = String(gender ?? '').trim().toLowerCase()
  if (key === 'male' || key === 'nam') return 'Nam'
  if (key === 'female' || key === 'nữ' || key === 'nu') return 'Nữ'
  if (key === 'other' || key === 'khác') return 'Khác'
  return '—'
}

const ROLE_NAME_LABELS = {
  admin: 'Quản trị viên',
  doctor: 'Bác sĩ',
  receptionist: 'Lễ tân',
  nurse: 'Điều dưỡng',
  patient: 'Bệnh nhân',
}

export function formatRoleLabel(roleNameOrId, roles = []) {
  if (typeof roleNameOrId === 'string' && Number.isNaN(Number(roleNameOrId))) {
    const key = roleNameOrId.trim().toLowerCase()
    return ROLE_NAME_LABELS[key] || roleNameOrId
  }
  const match = roles.find((r) => String(r.id) === String(roleNameOrId))
  if (match) {
    const key = String(match.name ?? '').trim().toLowerCase()
    return ROLE_NAME_LABELS[key] || match.name
  }
  return roleNameOrId ? `Vai trò #${roleNameOrId}` : '—'
}

export function isStaffRole(roleId, roles = []) {
  const match = roles.find((r) => String(r.id) === String(roleId))
  const name = String(match?.name ?? '').trim().toLowerCase()
  if (name === 'patient') return false
  if (name) return true
  return Number(roleId) !== 4
}

export function buildRoleTree(roles = []) {
  const list = Array.isArray(roles) ? roles : []
  const byParent = new Map()
  const ids = new Set(list.map((r) => String(r.id)))

  for (const role of list) {
    const parentKey = role.parent_role_id && ids.has(String(role.parent_role_id))
      ? String(role.parent_role_id)
      : '__root__'
    if (!byParent.has(parentKey)) byParent.set(parentKey, [])
    byParent.get(parentKey).push(role)
  }

  const ordered = []
  const visited = new Set()

  function walk(parentKey, depth) {
    const children = [...(byParent.get(parentKey) ?? [])].sort((a, b) => {
      const aId = Number(a?.id)
      const bId = Number(b?.id)
      if (Number.isFinite(aId) && Number.isFinite(bId) && aId !== bId) {
        return bId - aId
      }
      return 0
    })
    for (const child of children) {
      if (visited.has(String(child.id))) continue
      visited.add(String(child.id))
      ordered.push({ ...child, depth })
      walk(String(child.id), depth + 1)
    }
  }

  walk('__root__', 0)
  for (const role of list) {
    if (!visited.has(String(role.id))) {
      ordered.push({ ...role, depth: 0 })
    }
  }
  return ordered
}

export function filterPermissionsByQuery(permissions = [], query = '') {
  const q = String(query ?? '').trim().toLowerCase()
  if (!q) return permissions
  return permissions.filter((item) => {
    const name = String(item?.name ?? '').toLowerCase()
    const desc = String(item?.description ?? '').toLowerCase()
    return name.includes(q) || desc.includes(q)
  })
}

export function validateUserForm(form, { requirePassword = false } = {}) {
  const fullName = String(form?.full_name ?? '').trim()
  const phone = String(form?.phone ?? '').trim()
  const password = String(form?.password ?? '')
  const roleId = form?.role_id

  if (!fullName) return 'Vui lòng nhập họ và tên.'
  if (requirePassword) {
    if (!phone) return 'Vui lòng nhập số điện thoại.'
    if (!/^(0|\+84)[0-9]{8,10}$/.test(phone.replace(/\s+/g, ''))) {
      return 'Số điện thoại không đúng định dạng Việt Nam.'
    }
    if (password.length < 6) return 'Mật khẩu khởi tạo phải có tối thiểu 6 ký tự.'
  }
  if (!roleId) return 'Vui lòng chọn vai trò.'
  return ''
}
