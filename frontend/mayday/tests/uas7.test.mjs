import test from 'node:test'
import assert from 'node:assert/strict'
import { uas7Api, uas7Error } from '../src/features/uas7/api.js'
import { addDays, cyclePayload, scorePayload, uas7Route } from '../src/features/uas7/model.js'
import { canAccess } from '../src/app/permissions.js'
import { loadDashboardStats } from '../src/features/dashboard/api.js'

// Client contract checks against the controller/DTO at 62287f2; no live API writes.
test('UAS7 sends the DTO to the exact endpoint and accepts created code 1001', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options) => { captured.push({ url, options }); return Response.json({ code: options.method === 'POST' ? '1001' : '1000', data: options.method === 'POST' ? [{ daily_score: '3' }] : [] }, { status: options.method === 'POST' ? 201 : 200 }) }
  try {
    await uas7Api.eligibility(undefined, { accessToken: 'fixture-token' })
    await uas7Api.history('12', { accessToken: 'fixture-token' })
    const payload = scorePayload({ date: '2026-12-09', iss: '1', hss: '2' }, '48')
    const result = await uas7Api.create(payload, { accessToken: 'fixture-token' })
    assert.equal(result[0].daily_score, '3')
    assert.deepEqual(captured.map(call => call.url), ['/api/v1/uas7-scores/eligibility', '/api/v1/uas7-scores/patient/12', '/api/v1/uas7-scores'])
    assert.deepEqual(JSON.parse(captured[2].options.body), { medical_record_id: '48', score_date: '2026-12-09', iss7: '1', hss7: '2' })
    assert.equal(captured[2].options.headers.Authorization, 'Bearer fixture-token')
  } finally { globalThis.fetch = original }
})
test('a business failure in an HTTP 201 response remains a failure', async () => {
  const original = globalThis.fetch
  globalThis.fetch = async () => Response.json({ code: '5002', message: 'Score for date already submitted', data: null }, { status: 201 })
  try { await assert.rejects(uas7Api.create({}), error => error.code === '5002') } finally { globalThis.fetch = original }
})

test('PR75 keeps patient history and cycles scoped to the selected medical record', async () => {
  const original = globalThis.fetch
  const urls = []
  globalThis.fetch = async url => { urls.push(url); return Response.json({ code: '1000', data: [] }) }
  try {
    await uas7Api.history('12', {}, '48')
    await uas7Api.patientCycles('12', {}, '48')
    assert.deepEqual(urls, [
      '/api/v1/uas7-scores/patient/12?medical_record_id=48',
      '/api/v1/uas7-scores/patient/12/cycles?medical_record_id=48',
    ])
    assert.deepEqual(uas7Route('/uas7/patient/12/record/48'), { page: 'history', patientId: '12', recordId: '48' })
    assert.match(uas7Error({ code: '1010' }, 'daily-score'), /Mỗi ngày chỉ được gửi một lần/)
  } finally { globalThis.fetch = original }
})
test('daily validation preserves zero and rejects invalid dates, scores and records', () => {
  assert.equal(scorePayload({ date: '2026-12-09', iss: 0, hss: 0 }, '1').iss7, '0')
  for (const changes of [{ date: '2026-02-30' }, { date: '2026-13-01' }, { iss: '' }, { iss: 4 }, { hss: -1 }, { hss: 1.5 }]) assert.throws(() => scorePayload({ date: '2026-12-09', iss: 0, hss: 0, ...changes }, '1'))
  assert.throws(() => scorePayload({ date: '2026-12-09', iss: 0, hss: 0 }, ''))
  assert.equal(uas7Route('/uas7/patient/12').patientId, '12')
  assert.equal(uas7Route('/uas7/patient/12/extra'), null)
  assert.equal(uas7Route('/uas7/patient/abc'), null)
})
test('patient can create scores, doctor/admin only view; unknown roles are denied', () => {
  for (const role of ['patient', 'doctor', 'admin', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'uas7:create'), role === 'patient')
    assert.equal(canAccess({ roles: [role] }, 'uas7:view'), ['patient','doctor'].includes(role))
  }
})
test('dashboard uses patient pagination total and isolates partial errors without invented counts', async () => {
  const original = globalThis.fetch
  globalThis.fetch = async url => {
    if (url.includes('/patients?')) return Response.json({ code: '1000', data: [{ user_id: 1 }], total_records: '128' })
    if (url.endsWith('/rooms')) return Response.json({ code: '3103', message: 'Forbidden' }, { status: 403 })
    return Response.json({ code: '1000', data: [{ id: 1 }, { id: 2 }] })
  }
  try {
    const data = await loadDashboardStats()
    assert.equal(data.patients.count, 128)
    assert.equal(data.branches.count, 2)
    assert.equal(data.rooms.status, 'error')
    assert.equal(data.doctors.status, 'unavailable')
    assert.equal(data.records.status, 'unavailable')
  } finally { globalThis.fetch = original }
})
test('UAS7 cycles endpoints, validation, and /uas7/cycles/new route work as expected', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options) => {
    captured.push({ url, options })
    return Response.json({
      code: '1000',
      data: options?.method === 'POST'
        ? { cycle_id: '5', start_date: '2026-12-28', end_date: '2027-01-03', status: 'DANG_THEO_DOI' }
        : [{ cycle_id: '5', start_date: '2026-12-28', end_date: '2027-01-03', status: 'DANG_THEO_DOI', valid_days: 0, total_score: 0 }],
    }, { status: options?.method === 'POST' ? 201 : 200 })
  }
  try {
    const payload = cyclePayload({ startDate: '2026-12-28' })
    assert.deepEqual(payload, { start_date: '2026-12-28' })
    assert.equal(addDays('2026-12-28', 6), '2027-01-03')
    assert.throws(() => cyclePayload({ startDate: '2026-02-30' }))
    assert.deepEqual(uas7Route('/uas7/cycles/new'), { page: 'create-cycle' })

    const created = await uas7Api.createCycle(payload, { accessToken: 'fixture-token' })
    const list = await uas7Api.cycles(undefined, { accessToken: 'fixture-token' })
    const detail = await uas7Api.cycleScores('5', { accessToken: 'fixture-token' })
    assert.equal(created.end_date, '2027-01-03')
    assert.equal(list.length, 1)
    assert.equal(detail.length, 1)
    assert.deepEqual(captured.map(c => c.url), ['/api/v1/uas7-scores/cycles', '/api/v1/uas7-scores/cycles', '/api/v1/uas7-scores/cycles/5'])
    assert.match(uas7Error({ code: '1010' }), /trùng thời gian/)
  } finally { globalThis.fetch = original }
})
