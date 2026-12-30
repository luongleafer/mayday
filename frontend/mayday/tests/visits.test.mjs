import test from 'node:test'
import assert from 'node:assert/strict'
import { medicalRecordsApi } from '../src/features/medical-records/api/medicalRecords.js'
import {
  buildFinishSessionPayload,
  canFinishVisitSession,
  parseMedicalRecordRoute,
} from '../src/features/medical-records/model/medicalRecords.js'
import { canAccessRoute, getAppRoute } from '../src/app/routes.js'

test('visit APIs use session ID separately from record ID and carry auth and pagination', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => {
    calls.push({ url, options })
    return Response.json({ code: '1000', data: url.endsWith('/visits/91') ? { medical_session_id: 91 } : [] })
  }
  try {
    await medicalRecordsApi.visits(4, { page: 2, limit: 20 }, { accessToken: 'test' })
    await medicalRecordsApi.visitDetail(91, { accessToken: 'test' })
    assert.equal(calls[0].url, '/api/v1/medical_records/patients/4/visits?page=2&limit=20')
    assert.equal(calls[1].url, '/api/v1/medical_records/visits/91')
    assert.ok(calls.every(c => c.options.headers.Authorization === 'Bearer test'))
  } finally { globalThis.fetch = original }
})

test('malformed response is an error rather than an empty history', async () => {
  const original = globalThis.fetch
  globalThis.fetch = async () => Response.json({ code: '1000', data: null })
  try {
    await assert.rejects(medicalRecordsApi.visits(4), /định dạng/)
    await assert.rejects(medicalRecordsApi.visitDetail(91), /phiên khám/)
  } finally { globalThis.fetch = original }
})

test('visit URLs resolve without confusing session and medical record details', () => {
  assert.deepEqual(parseMedicalRecordRoute('/medical-history/visits/91'), { view: 'visit-detail', scope: 'staff', sessionId: '91' })
  assert.deepEqual(parseMedicalRecordRoute('/my-history/visits/91'), { view: 'visit-detail', scope: 'patient', sessionId: '91' })
  assert.equal(parseMedicalRecordRoute('/my-history/visits/0'), null)
  assert.equal(canAccessRoute({ roles: ['doctor'] }, getAppRoute('/medical-history/visits/91')), true)
  assert.equal(canAccessRoute({ roles: ['patient'] }, getAppRoute('/my-history/visits/91')), true)
  assert.equal(canAccessRoute({ roles: ['patient'] }, getAppRoute('/medical-history/visits/91')), false)
  assert.equal(canAccessRoute({ roles: ['admin'] }, getAppRoute('/medical-history/visits/91')), false)
  assert.equal(canAccessRoute({ roles: ['receptionist'] }, getAppRoute('/medical-history/visits/91')), false)
})

test('visit creation uses the exact official main endpoint without a fabricated v1 alias', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => {
    calls.push({ url, options })
    return Response.json({ code: '1000', data: { session_id: 51 } })
  }
  try {
    const created = await medicalRecordsApi.createSession(3, { template_id: 2, date: '2026-12-28' }, { accessToken: 'test' })
    assert.equal(calls[0].url, '/api/medical-records/3/session')
    assert.equal(calls[0].options.method, 'POST')
    assert.deepEqual(JSON.parse(calls[0].options.body), { template_id: 2, date: '2026-12-28' })
    assert.equal(created.session_id, 51)
  } finally { globalThis.fetch = original }
})

test('finishSession posts optional visit details to /api/sessions/{id}/finish', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options = {}) => {
    calls.push({ url, method: options.method, headers: options.headers, body: options.body ? JSON.parse(options.body) : null })
    return Response.json({ code: '1000', data: { session_id: 91, status: 'completed' } })
  }
  try {
    const fullPayload = buildFinishSessionPayload({
      nextDate: '2027-01-15',
      summary: '  Tổn thương giảm rõ  ',
      planned: 'Kiểm tra lại công thức máu',
      instruction: 'Uống thuốc đúng giờ',
    })
    assert.deepEqual(fullPayload, {
      next_date: '2027-01-15',
      summary: 'Tổn thương giảm rõ',
      planned: 'Kiểm tra lại công thức máu',
      instruction: 'Uống thuốc đúng giờ',
    })
    assert.deepEqual(buildFinishSessionPayload({ nextDate: '', summary: '   ', planned: '', instruction: '' }), {})
    assert.throws(() => buildFinishSessionPayload({ nextDate: '15/01/2027' }), /Ngày hẹn tái khám/)

    await medicalRecordsApi.finishSession(91, fullPayload, { accessToken: 'doc-token' })
    await medicalRecordsApi.finishSession(91, {}, { accessToken: 'doc-token' })

    assert.equal(calls[0].method, 'POST')
    assert.equal(calls[0].url, '/api/sessions/91/finish')
    assert.equal(calls[0].headers.Authorization, 'Bearer doc-token')
    assert.equal(calls[0].headers['Content-Type'], 'application/json')
    assert.deepEqual(calls[0].body, fullPayload)
    assert.deepEqual(calls[1].body, {})
  } finally { globalThis.fetch = original }
})

test('only doctors on non-finished staff visit details without finish fields can finish a visit session', () => {
  const doctor = { roles: ['doctor'] }
  const patient = { roles: ['patient'] }
  const admin = { roles: ['admin'] }

  const emptyDetail = {
    medical_session_id: 91,
    next_date: null,
    follow_up_date: null,
    summary: null,
    planned: null,
    instruction: null,
    instructions: null,
  }

  assert.equal(canFinishVisitSession(doctor, { medical_session_id: 91 }, false), true)
  assert.equal(canFinishVisitSession(doctor, emptyDetail, false), true)
  assert.equal(canFinishVisitSession(doctor, { ...emptyDetail, status: 'in_progress' }, false), true)
  assert.equal(canFinishVisitSession(doctor, { ...emptyDetail, status: 'completed' }, false), false)
  assert.equal(canFinishVisitSession(doctor, { ...emptyDetail, status: 'finished' }, false), false)

  for (const [field, value] of [
    ['next_date', '2027-01-15'],
    ['follow_up_date', '2027-01-15'],
    ['summary', 'Ổn định'],
    ['planned', 'Tái khám sau 2 tuần'],
    ['instruction', 'Uống thuốc đầy đủ'],
    ['instructions', 'Uống thuốc đầy đủ'],
  ]) {
    assert.equal(canFinishVisitSession(doctor, { ...emptyDetail, [field]: value }, false), false)
  }

  assert.equal(canFinishVisitSession(doctor, emptyDetail, true), false)
  assert.equal(canFinishVisitSession(patient, emptyDetail, true), false)
  assert.equal(canFinishVisitSession(admin, emptyDetail, false), false)
  assert.equal(canFinishVisitSession(doctor, null, false), false)
})
