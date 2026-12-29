import test from 'node:test'
import assert from 'node:assert/strict'
import { getAppRoute, canAccessRoute } from '../src/app/routes.js'
import { accountApi } from '../src/features/auth/accountApi.js'

test('patient profile is restricted while password settings cover authenticated roles', () => {
  for (const role of ['patient', 'admin', 'doctor', 'receptionist']) {
    const session = { roles: [role], accessToken: 'test-token' }
    assert.equal(canAccessRoute(session, getAppRoute('/account/profile')), role === 'patient')
    assert.equal(canAccessRoute(session, getAppRoute('/account/password')), true)
  }
  assert.equal(canAccessRoute({ roles: [] }, getAppRoute('/account/password')), false)
})

test('account calls carry authorization and exact backend request fields', async () => {
  const originalFetch = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, init) => {
    calls.push({ url, ...init })
    return { ok: true, json: async () => ({ code: '1000', data: null }) }
  }
  try {
    const options = { accessToken: 'test-token' }
    await accountApi.profile(options)
    await accountApi.saveProfile({ year_of_birth: 1990 }, options)
    await accountApi.changePassword({ old_password: 'old', new_password: 'new', confirm_password: 'new' }, options)
    await accountApi.logout(options)
    assert.deepEqual(calls.map(c => [c.url, c.method]), [
      ['/api/v1/profile', 'GET'], ['/api/v1/profile', 'PUT'],
      ['/api/v1/auth/change-password', 'POST'], ['/api/v1/auth/logout', 'POST'],
    ])
    assert.ok(calls.every(c => c.headers.Authorization === 'Bearer test-token'))
    assert.equal(JSON.parse(calls[1].body).year_of_birth, 1990)
    assert.equal(JSON.parse(calls[2].body).confirm_password, 'new')
  } finally { globalThis.fetch = originalFetch }
})
