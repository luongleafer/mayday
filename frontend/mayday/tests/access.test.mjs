import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { signIn, signUp } from '../src/features/auth/api.js'
import { restoreSession, saveSession, sessionFromToken } from '../src/features/auth/session.js'
import { getFacilityRoute } from '../src/features/facilities/model/sections.js'

const token = (claims) => 'header.' + Buffer.from(JSON.stringify(claims)).toString('base64url') + '.signature'

test('admin, doctor and patient receive only their resource grants', () => {
  for (const role of ['admin', 'doctor', 'patient', 'unknown']) {
    const session = sessionFromToken(token({ roles: ['ROLE_' + role.toUpperCase()] }))
    assert.equal(canAccess(session, 'branches:view'), role === 'admin')
    assert.equal(canAccess(session, 'medical-records:view'), role === 'doctor')
    assert.equal(canAccess(session, 'my-medical-record:view'), role === 'patient')
  }
  const receptionist = { roles: ['receptionist'] }
  assert.equal(canAccess(receptionist, 'dashboard:view'), true)
  assert.equal(canAccess(receptionist, 'notifications:view'), true)
  assert.equal(canAccess(receptionist, 'patients:view'), false)
  assert.equal(canAccess(receptionist, 'medical-records:view'), false)
  assert.equal(canAccess(receptionist, 'medical-history:view'), false)
  const adminSession = { roles: ['admin'] }
  for (const perm of ['patients:view', 'medical-records:view', 'medical-history:view', 'uas7:view', 'templates:view']) assert.equal(canAccess(adminSession, perm), false, perm)
  for (const perm of ['dashboard:view', 'branches:view', 'departments:view', 'rooms:view', 'users:view', 'roles:view', 'permissions:view', 'roles-permissions:view', 'notifications:view']) assert.equal(canAccess(adminSession, perm), true, perm)
  assert.equal(canAccess(sessionFromToken(token({ scope: 'admin' })), 'users:view'), true)
  assert.equal(canAccess(sessionFromToken('malformed'), 'branches:view'), false)
})

test('restore non-admin sessions and discard expired tokens', () => {
  const values = new Map()
  globalThis.localStorage = {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, value),
    removeItem: (key) => values.delete(key),
  }
  for (const scope of ['doctor', 'patient']) {
    saveSession(sessionFromToken(token({ scope, exp: Date.now() / 1000 + 3600 }), { full_name: scope }))
    assert.deepEqual(restoreSession().roles, [scope])
  }
  saveSession(sessionFromToken(token({ scope: 'admin', exp: 1 })))
  assert.equal(restoreSession(), null)
  assert.equal(values.size, 0)
  delete globalThis.localStorage
})

test('resource URLs retain old bookmarks and reject malformed routes', () => {
  assert.equal(getFacilityRoute('/branches/12').recordId, '12')
  assert.equal(getFacilityRoute('/chi-nhanh/12').section.id, 'branches')
  assert.equal(getFacilityRoute('/departments').section.id, 'departments')
  assert.equal(getFacilityRoute('/rooms').section.id, 'rooms')
  assert.equal(getFacilityRoute('/branches/12/edit'), null)
})
