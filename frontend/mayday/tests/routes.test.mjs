import test from 'node:test'
import assert from 'node:assert/strict'
import { getAppRoute, canAccessRoute } from '../src/app/routes.js'
import { getResourceItems, canAccess } from '../src/app/permissions.js'
import { facilitySections } from '../src/features/facilities/model/sections.js'

test('every visible navigation entry resolves to an accessible implemented page', () => {
  for (const role of ['admin', 'doctor', 'receptionist', 'patient']) {
    const session = { roles: [role] }
    for (const link of getResourceItems(facilitySections)) {
      if (!canAccess(session, link.id + ':view')) continue
      const route = getAppRoute(link.path)
      assert.ok(route, `${role}: missing ${link.path}`)
      assert.ok(canAccessRoute(session, route), `${role}: blocked ${link.path}`)
    }
  }
})

test('existing detail, create, history and legacy URLs reach their feature', () => {
  const cases = {
    dashboard: ['/', '/dashboard'],
    facilities: ['/branches', '/branches/12', '/chi-nhanh/12', '/departments', '/khoa/2', '/rooms', '/phong/3'],
    patients: ['/patients', '/patients/'],
    'medical-records': ['/medical-records', '/medical-records/new', '/patients/12/medical-records/new', '/medical-records/7', '/medical-records/7/answers', '/medical-records/7/complete', '/medical-history', '/medical-history/12', '/my-medical-record', '/my-medical-record/new', '/my-medical-record/7', '/my-medical-record/7/answers', '/my-history'],
    uas7: ['/uas7', '/uas7/new', '/uas7/patient/12'],
    lesions: ['/lesions', '/lesions/12', '/lesions/12/3'],
    media: ['/media', '/media/answer-images'],
    'rx-lab': ['/prescriptions', '/prescriptions/7', '/lab-requests', '/lab-requests/7', '/lab-results', '/lab-results/7'],
    notifications: ['/notifications', '/notifications/'],
    templates: ['/templates', '/templates/TMPL_URT_ACUTE'],
    users: ['/users', '/users/new', '/users/7', '/users/7/edit', '/users/7/assign'],
    'roles-permissions': ['/roles', '/permissions', '/roles-permissions'],
  }
  for (const [page, paths] of Object.entries(cases)) {
    for (const path of paths) assert.equal(getAppRoute(path)?.page, page, path)
  }
  assert.equal(getAppRoute('/chi-nhanh/12').props.route.recordId, '12')
  assert.equal(getAppRoute('/users/7/edit').props.route.view, 'edit')
  assert.equal(getAppRoute('/permissions').props.initialTab, 'permissions')
  assert.equal(getAppRoute('/roles-permissions').props.showTabs, true)
  assert.equal(getAppRoute('/media/answer-images').props.answers, true)
})

test('direct URLs preserve role restrictions including nested pages', () => {
  const staff = { roles: ['doctor'] }, patient = { roles: ['patient'] }, admin = { roles: ['admin'] }
  for (const path of ['/branches/12', '/users/new', '/roles', '/permissions', '/roles-permissions']) {
    assert.equal(canAccessRoute(staff, getAppRoute(path)), false, path)
    assert.equal(canAccessRoute(patient, getAppRoute(path)), false, path)
    assert.equal(canAccessRoute(admin, getAppRoute(path)), true, path)
  }
  for (const path of ['/medical-records/7', '/patients/12/medical-records/new', '/medical-history/12', '/prescriptions/7', '/lab-requests/7']) {
    assert.equal(canAccessRoute(patient, getAppRoute(path)), false, path)
    assert.equal(canAccessRoute(staff, getAppRoute(path)), true, path)
  }
  for (const path of ['/my-medical-record/7/answers', '/my-history', '/lab-results/7']) {
    assert.equal(canAccessRoute(patient, getAppRoute(path)), true, path)
  }
  assert.equal(canAccessRoute(admin, getAppRoute('/prescriptions')), false)
  assert.equal(canAccessRoute(admin, getAppRoute('/lab-requests')), false)
  assert.equal(canAccessRoute(admin, getAppRoute('/lab-results')), false)
  assert.equal(canAccessRoute(staff, getAppRoute('/prescriptions')), true)
  // doctor /media+/lesions allowed, admin denied
  for (const path of ['/media', '/media/answer-images', '/lesions', '/lesions/7', '/lesions/7/8']) {
    assert.equal(canAccessRoute(staff, getAppRoute(path)), true, path)
    assert.equal(canAccessRoute(admin, getAppRoute(path)), false, path)
    assert.equal(canAccessRoute(patient, getAppRoute(path)), true, path)
  }
  const receptionist = { roles: ['receptionist'] }
  assert.equal(canAccessRoute(receptionist, getAppRoute('/dashboard')), true)
  assert.equal(canAccessRoute(receptionist, getAppRoute('/notifications')), true)
  for (const path of ['/patients', '/medical-records', '/medical-history']) assert.equal(canAccessRoute(receptionist, getAppRoute(path)), false, path)
  for (const path of ['/patients', '/medical-records', '/medical-history', '/uas7', '/templates']) assert.equal(canAccessRoute(admin, getAppRoute(path)), false, path)
  assert.equal(canAccessRoute({ roles: [] }, getAppRoute('/dashboard')), false)
})

test('unknown and malformed URLs are safely rejected', () => {
  for (const path of ['/missing', '/patients/12', '/branches/0', '/branches/12/edit', '/uas7/unknown', '/templates/%ZZ', '/users/%ZZ/edit', '/lesions/%ZZ']) {
    assert.equal(getAppRoute(path), null, path)
  }
  assert.equal(canAccessRoute({ roles: ['admin'] }, null), false)
})
