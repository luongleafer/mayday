import { apiRequest } from '../../../shared/api/http.js'

function buildQuery(paramsObj) {
  const params = new URLSearchParams()
  for (const [key, value] of Object.entries(paramsObj)) {
    if (value !== undefined && value !== null && String(value).trim() !== '') {
      params.set(key, String(value).trim())
    }
  }
  const qs = params.toString()
  return qs ? `?${qs}` : ''
}

export const adminUsersApi = {
  // admin02: GET /api/v1/admin/users?page=&limit=&role_id=
  list({ page = 1, limit = 10, roleId = '' } = {}, options = {}) {
    const query = buildQuery({ page, limit, role_id: roleId })
    return apiRequest(`/v1/admin/users${query}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // admin03: GET /api/v1/admin/users/:id
  detail(id, options = {}) {
    return apiRequest(`/v1/admin/users/${encodeURIComponent(id)}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // admin01: POST /api/v1/admin/users
  create(payload, options = {}) {
    return apiRequest('/v1/admin/users', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        full_name: String(payload.full_name ?? '').trim(),
        phone: String(payload.phone ?? '').trim(),
        password: String(payload.password ?? ''),
        ...(payload.gender ? { gender: String(payload.gender).trim() } : {}),
        role_id: Number(payload.role_id),
        is_active: payload.is_active === 0 || payload.is_active === '0' || payload.is_active === false ? 0 : 1,
      },
    })
  },

  // create-staff: POST /api/v1/auth/admin/create-staff
  createStaff(payload, options = {}) {
    return apiRequest('/v1/auth/admin/create-staff', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        full_name: String(payload.full_name ?? '').trim(),
        phone: String(payload.phone ?? '').trim(),
        password: String(payload.password ?? ''),
        ...(payload.gender ? { gender: String(payload.gender).trim() } : {}),
        role_id: Number(payload.role_id),
        branch_id: Number(payload.branch_id),
        department_id: Number(payload.department_id),
        ...(payload.room_id ? { room_id: Number(payload.room_id) } : {}),
      },
    })
  },

  // admin04: PUT /api/v1/admin/users/:id
  update(id, payload, options = {}) {
    const body = {}
    if (payload.full_name !== undefined) body.full_name = String(payload.full_name).trim()
    if (payload.gender !== undefined && payload.gender !== '') body.gender = String(payload.gender).trim()
    if (payload.role_id !== undefined && payload.role_id !== '') body.role_id = Number(payload.role_id)
    if (payload.is_active !== undefined) {
      body.is_active = payload.is_active === 0 || payload.is_active === '0' || payload.is_active === false ? 0 : 1
    }
    return apiRequest(`/v1/admin/users/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
      body,
    })
  },

  // admin05: DELETE /api/v1/admin/users/:id
  remove(id, options = {}) {
    return apiRequest(`/v1/admin/users/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },

  // admin06: PUT /api/v1/admin/users/:id/assign
  assign(id, payload, options = {}) {
    return apiRequest(`/v1/admin/users/${encodeURIComponent(id)}/assign`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
      body: {
        branch_id: Number(payload.branch_id),
        department_id: Number(payload.department_id),
        ...(payload.room_id ? { room_id: Number(payload.room_id) } : {}),
      },
    })
  },
}

export const rolesApi = {
  // role02: GET /api/v1/roles
  list(options = {}) {
    return apiRequest('/v1/roles', {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // role01: POST /api/v1/roles
  create(payload, options = {}) {
    return apiRequest('/v1/roles', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        name: String(payload.name ?? '').trim(),
        ...(payload.description ? { description: String(payload.description).trim() } : {}),
        ...(payload.parent_role_id ? { parent_role_id: Number(payload.parent_role_id) } : {}),
      },
    })
  },
}

export const permissionsApi = {
  // perm02: GET /api/v1/permissions
  list(options = {}) {
    return apiRequest('/v1/permissions', {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // perm01: POST /api/v1/permissions
  create(payload, options = {}) {
    return apiRequest('/v1/permissions', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        name: String(payload.name ?? '').trim(),
        ...(payload.description !== undefined ? { description: String(payload.description).trim() } : {}),
      },
    })
  },

  // perm03: PUT /api/v1/permissions/:id
  update(id, payload, options = {}) {
    return apiRequest(`/v1/permissions/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      successCodes: ['1000'],
      body: {
        name: String(payload.name ?? '').trim(),
        ...(payload.description !== undefined ? { description: String(payload.description).trim() } : {}),
      },
    })
  },

  // perm04: DELETE /api/v1/permissions/:id
  remove(id, options = {}) {
    return apiRequest(`/v1/permissions/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
      successCodes: ['1000'],
    })
  },
}

export const rolePermissionsApi = {
  // roleperm02: GET /api/v1/role_permissions/:roleId
  listByRole(roleId, options = {}) {
    return apiRequest(`/v1/role_permissions/${encodeURIComponent(roleId)}`, {
      ...options,
      method: 'GET',
      successCodes: ['1000'],
    })
  },

  // roleperm01: POST /api/v1/role_permissions
  assign({ roleId, permissions = [] } = {}, options = {}) {
    return apiRequest('/v1/role_permissions', {
      ...options,
      method: 'POST',
      successCodes: ['1000', '1001'],
      body: {
        role_id: Number(roleId),
        permissions: permissions.map((id) => Number(id)),
      },
    })
  },

  // roleperm03: DELETE /api/v1/role_permissions/:roleId/:permissionId
  revoke(roleId, permissionId, options = {}) {
    return apiRequest(
      `/v1/role_permissions/${encodeURIComponent(roleId)}/${encodeURIComponent(permissionId)}`,
      {
        ...options,
        method: 'DELETE',
        successCodes: ['1000'],
      },
    )
  },
}

export function adminErrorMessage(err, fallback = 'Không thể thực hiện thao tác quản trị.') {
  const code = String(err?.code ?? '')
  const msg = String(err?.message ?? '')

  if (code === '3006' || /phone already exists|user existed/i.test(msg)) {
    return 'Số điện thoại này đã được đăng ký trong hệ thống.'
  }
  if (code === '3007' || /user not found/i.test(msg)) {
    return 'Không tìm thấy thông tin người dùng này.'
  }
  if (code === '3102' || /admin role required/i.test(msg) || err?.status === 403) {
    return 'Bạn không có quyền Quản trị (Admin) để thực hiện thao tác này.'
  }
  if (code === '2003' || /invalid parameter value/i.test(msg)) {
    return 'Giá trị tham số không hợp lệ (kiểm tra lại phòng khám thuộc khoa hoặc dữ liệu chọn).'
  }
  if (code === '2001' || /parameter is not enough/i.test(msg)) {
    return 'Vui lòng nhập đầy đủ các thông tin bắt buộc.'
  }
  return msg || fallback
}
