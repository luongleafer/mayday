import test from 'node:test'
import assert from 'node:assert/strict'

import {
  adminErrorMessage,
  adminUsersApi,
  permissionsApi,
  rolePermissionsApi,
  rolesApi,
} from '../src/features/admin/api/admin.js'
import {
  buildRoleTree,
  filterPermissionsByQuery,
  formatRoleLabel,
  formatUserCode,
  isUserActive,
  parseAdminRoute,
  validateUserForm,
} from '../src/features/admin/model/admin.js'

function mockFetch(routes, calls) {
  const original = globalThis.fetch
  globalThis.fetch = async (url, init = {}) => {
    const method = (init.method || 'GET').toUpperCase()
    const path = String(url).replace(/^\/api/, '')
    const body = init.body ? JSON.parse(init.body) : undefined
    calls.push({ method, path, body, auth: init.headers?.Authorization })

    for (const route of routes) {
      if (route.method === method && route.match.test(path)) {
        const resBody = typeof route.response === 'function' ? route.response(path, body) : route.response
        return {
          ok: (route.status || 200) < 400,
          status: route.status || 200,
          headers: new Headers({ 'content-type': 'application/json' }),
          json: async () => resBody,
          text: async () => JSON.stringify(resBody),
        }
      }
    }
    throw new Error(`Unexpected fetch: ${method} ${path}`)
  }
  return () => {
    globalThis.fetch = original
  }
}

test('admin01..06 hit exact Slide 3 endpoints and send DTOs', async () => {
  const calls = []
  const restore = mockFetch([
    {
      method: 'GET',
      match: /^\/v1\/admin\/users\?page=1&limit=10&role_id=2$/,
      response: { code: '1000', message: 'OK', data: [{ user_id: 21, full_name: 'Trần Quốc Minh' }], total: 1 },
    },
    {
      method: 'GET',
      match: /^\/v1\/admin\/users\/21$/,
      response: { code: '1000', message: 'OK', data: { user_id: 21, full_name: 'Trần Quốc Minh' } },
    },
    {
      method: 'POST',
      match: /^\/v1\/admin\/users$/,
      status: 201,
      response: { code: '1001', message: 'Created successfully', data: { user_id: 52 } },
    },
    {
      method: 'POST',
      match: /^\/v1\/auth\/admin\/create-staff$/,
      status: 200,
      response: { code: '1000', message: 'OK', data: { user_id: 53, role_id: 2, branch_id: 1, department_id: 4 } },
    },
    {
      method: 'PUT',
      match: /^\/v1\/admin\/users\/21$/,
      response: { code: '1000', message: 'OK', data: { user_id: 21, is_active: 0 } },
    },
    {
      method: 'PUT',
      match: /^\/v1\/admin\/users\/21\/assign$/,
      response: { code: '1000', message: 'OK', data: { user_id: 21, branch_id: 1, department_id: 2, room_id: 3 } },
    },
    {
      method: 'DELETE',
      match: /^\/v1\/admin\/users\/21$/,
      response: { code: '1000', message: 'OK', data: null },
    },
  ], calls)

  try {
    const env = await adminUsersApi.list({ page: 1, limit: 10, roleId: 2 }, { accessToken: 'tok', returnEnvelope: true })
    assert.equal(env.total, 1)
    assert.equal(env.data[0].user_id, 21)

    const detail = await adminUsersApi.detail(21, { accessToken: 'tok' })
    assert.equal(detail.full_name, 'Trần Quốc Minh')

    const created = await adminUsersApi.create(
      { full_name: 'Phạm Ngọc Anh', phone: '0900000052', password: 'secret', gender: 'female', role_id: 4, is_active: 1 },
      { accessToken: 'tok' },
    )
    assert.equal(created.user_id, 52)

    await adminUsersApi.update(21, { full_name: 'Trần Quốc Minh', role_id: 2, is_active: 0 }, { accessToken: 'tok' })
    await adminUsersApi.assign(21, { branch_id: 1, department_id: 2, room_id: 3 }, { accessToken: 'tok' })
    await adminUsersApi.remove(21, { accessToken: 'tok' })

    assert.equal(calls.length, 6)
    assert.deepEqual(calls[2].body, {
      full_name: 'Phạm Ngọc Anh',
      phone: '0900000052',
      password: 'secret',
      gender: 'female',
      role_id: 4,
      is_active: 1,
    })
    assert.deepEqual(calls[4].body, { branch_id: 1, department_id: 2, room_id: 3 })
    const staff = await adminUsersApi.createStaff({
      full_name: 'BS. Lê Minh',
      phone: '0900000099',
      password: 'secret123',
      gender: 'male',
      role_id: 2,
      branch_id: 1,
      department_id: 4,
    }, { accessToken: 'tok' })
    assert.equal(staff.user_id, 53)
    assert.equal(calls[6].path, '/v1/auth/admin/create-staff')
    assert.deepEqual(calls[6].body, {
      full_name: 'BS. Lê Minh',
      phone: '0900000099',
      password: 'secret123',
      gender: 'male',
      role_id: 2,
      branch_id: 1,
      department_id: 4,
    })
  } finally {
    restore()
  }
})

test('role01..02, perm01..04, and roleperm01..03 hit exact endpoints and send DTOs', async () => {
  const calls = []
  const restore = mockFetch([
    { method: 'GET', match: /^\/v1\/roles$/, response: { code: '1000', data: [{ id: 1, name: 'admin' }] } },
    { method: 'POST', match: /^\/v1\/roles$/, status: 201, response: { code: '1001', data: { id: 5, name: 'intern' } } },
    { method: 'GET', match: /^\/v1\/permissions$/, response: { code: '1000', data: [{ id: 1, name: 'manage_users' }] } },
    { method: 'POST', match: /^\/v1\/permissions$/, status: 201, response: { code: '1001', data: { id: 2 } } },
    { method: 'PUT', match: /^\/v1\/permissions\/2$/, response: { code: '1000', data: { id: 2 } } },
    { method: 'DELETE', match: /^\/v1\/permissions\/2$/, response: { code: '1000', data: null } },
    { method: 'GET', match: /^\/v1\/role_permissions\/2$/, response: { code: '1000', data: [{ permission_id: 1 }] } },
    { method: 'POST', match: /^\/v1\/role_permissions$/, response: { code: '1000', data: null } },
    { method: 'DELETE', match: /^\/v1\/role_permissions\/2\/1$/, response: { code: '1000', data: null } },
  ], calls)

  try {
    await rolesApi.list({ accessToken: 'tok' })
    await rolesApi.create({ name: 'intern', description: 'Thực tập', parent_role_id: 2 }, { accessToken: 'tok' })
    await permissionsApi.list({ accessToken: 'tok' })
    await permissionsApi.create({ name: 'create_mr', description: 'Tạo bệnh án' }, { accessToken: 'tok' })
    await permissionsApi.update(2, { name: 'create_mr', description: 'Cập nhật' }, { accessToken: 'tok' })
    await permissionsApi.remove(2, { accessToken: 'tok' })
    await rolePermissionsApi.listByRole(2, { accessToken: 'tok' })
    await rolePermissionsApi.assign({ roleId: 2, permissions: [1, 3] }, { accessToken: 'tok' })
    await rolePermissionsApi.revoke(2, 1, { accessToken: 'tok' })

    assert.equal(calls.length, 9)
    assert.deepEqual(calls[1].body, { name: 'intern', description: 'Thực tập', parent_role_id: 2 })
    assert.deepEqual(calls[7].body, { role_id: 2, permissions: [1, 3] })
  } finally {
    restore()
  }
})

test('Slide 3 error codes, role tree, route parser, and user form validation work correctly', () => {
  assert.match(adminErrorMessage({ code: '3006' }), /đã được đăng ký/i)
  assert.match(adminErrorMessage({ code: '3007' }), /Không tìm thấy/i)
  assert.match(adminErrorMessage({ code: '3102' }), /Admin/i)
  assert.match(adminErrorMessage({ code: '2003' }), /không hợp lệ/i)

  assert.deepEqual(parseAdminRoute('/users'), { section: 'users', view: 'list' })
  assert.deepEqual(parseAdminRoute('/users/new'), { section: 'users', view: 'create' })
  assert.deepEqual(parseAdminRoute('/users/21'), { section: 'users', view: 'detail', userId: '21' })
  assert.deepEqual(parseAdminRoute('/users/21/edit'), { section: 'users', view: 'edit', userId: '21' })
  assert.deepEqual(parseAdminRoute('/users/21/assign'), { section: 'users', view: 'assign', userId: '21' })
  assert.deepEqual(parseAdminRoute('/roles'), { section: 'roles', view: 'main' })
  assert.deepEqual(parseAdminRoute('/permissions'), { section: 'permissions', view: 'main' })
  assert.deepEqual(parseAdminRoute('/roles-permissions'), { section: 'roles-permissions', view: 'main' })

  assert.equal(formatUserCode(21), 'U-021')
  assert.equal(isUserActive({ is_active: 0 }), false)
  assert.equal(isUserActive({ is_active: true }), true)
  assert.equal(formatRoleLabel(2, [{ id: 2, name: 'doctor' }]), 'Bác sĩ')

  const tree = buildRoleTree([
    { id: 1, name: 'admin' },
    { id: 2, name: 'doctor', parent_role_id: 1 },
    { id: 5, name: 'intern', parent_role_id: 2 },
    { id: 6, name: 'nurse', parent_role_id: 1 },
  ])
  assert.deepEqual(tree.map((r) => r.id), [1, 6, 2, 5])
  assert.deepEqual(tree.map((r) => r.depth), [0, 1, 1, 2])

  assert.equal(filterPermissionsByQuery([{ name: 'manage_users' }, { name: 'view_lab' }], 'manage').length, 1)
  assert.ok(validateUserForm({ full_name: '', phone: '0900000001', password: '123', role_id: 2 }, { requirePassword: true }))
  assert.equal(validateUserForm({ full_name: 'A', phone: '0900000001', password: '123456', role_id: 2 }, { requirePassword: true }), '')
})
