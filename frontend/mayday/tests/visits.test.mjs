import test from 'node:test'
import assert from 'node:assert/strict'
import { medicalRecordsApi } from '../src/features/medical-records/api/medicalRecords.js'
import { parseMedicalRecordRoute } from '../src/features/medical-records/model/medicalRecords.js'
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

test('visit creation and template picker use the same v1 medical-record contract', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => {
    calls.push({ url, options })
    return Response.json({ code: '1000', data: { session_id: 51 } })
  }
  try {
    await medicalRecordsApi.sessionTemplates(3, { page: 2, limit: 100 }, { accessToken: 'test' })
    const created = await medicalRecordsApi.createSession(3, { template_id: 2, date: '2026-12-28' }, { accessToken: 'test' })
    assert.equal(calls[0].url, '/api/v1/medical_records/3/session-templates?page=2&limit=100')
    assert.equal(calls[1].url, '/api/v1/medical_records/3/sessions')
    assert.equal(calls[1].options.method, 'POST')
    assert.deepEqual(JSON.parse(calls[1].options.body), { template_id: 2, date: '2026-12-28' })
    assert.equal(created.session_id, 51)
  } finally { globalThis.fetch = original }
})
