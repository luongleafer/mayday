import test from 'node:test'
import assert from 'node:assert/strict'
import { classificationPayload, visibleQuestions, missingRequiredQuestions } from '../src/features/medical-records/model/classification.js'
import { medicalRecordsApi } from '../src/features/medical-records/api/medicalRecords.js'

test('classification preserves JSON types including false and zero and excludes hidden stale answers', () => {
  const questions = [
    { question_id: 'n', type_question: 'number', is_required: true, min_value: 0 },
    { question_id: 'b', type_question: 'yesno', is_required: true },
    { question_id: 'c', type_question: 'checkbox' },
    { question_id: 'd', type_question: 'date' },
    { question_id: 'r', type_question: 'radio' },
    { question_id: 'hidden', type_question: 'text', is_required: true, parent_question_id: 'b', show_if_answer: { gia_tri: true } },
  ]
  const body = classificationPayload(questions, { n: '0', b: false, c: ['A'], d: '2026-12-28', r: 'X', hidden: 'stale' }, 12, 7)
  assert.deepEqual(missingRequiredQuestions(questions, { n: 0, b: false }), [])
  assert.deepEqual(body, { classification_template_id: 12, patient_id: 7, answers: [
    { question_id: 'n', option_value: 0 }, { question_id: 'b', option_value: false },
    { question_id: 'c', option_value: ['A'] }, { question_id: 'd', option_value: '2026-12-28' }, { question_id: 'r', option_value: 'X' },
  ] })
  assert.throws(() => classificationPayload(questions, { n: -1, b: false }, 12), /giới hạn/)
  assert.throws(() => classificationPayload(questions, {}, 12), /trả lời/)
})

test('visibility follows nested dependencies, numeric ranges and checkbox membership', () => {
  const q = [ { question_id: 'a' }, { question_id: 'b', parent_question_id: 'a', show_if_answer: { gia_tri_nho_nhat: 2, gia_tri_lon_nhat: 4 } },
    { question_id: 'c', parent_question_id: 'b', show_if_answer: { thuoc_tap_gia_tri: ['X'] } } ]
  assert.deepEqual(visibleQuestions(q, { a: 3, b: ['X'] }).map(q => q.question_id), ['a', 'b', 'c'])
  assert.deepEqual(visibleQuestions(q, { a: 5, b: ['X'] }).map(q => q.question_id), ['a'])
})

test('medrec retains envelope metadata and never treats database error 1001 as created', async () => {
  const original = globalThis.fetch
  globalThis.fetch = async () => Response.json({ code: '1000', classification_template_id: 12, data: [] })
  try {
    assert.equal((await medicalRecordsApi.getClassifyQuestions()).classification_template_id, 12)
    globalThis.fetch = async () => Response.json({ code: '1001', message: 'Database error' })
    await assert.rejects(medicalRecordsApi.create({ classification_form_id: 25 }), e => e.code === '1001')
    await assert.rejects(medicalRecordsApi.createCustom({ template_id: 12, patient_id: 7 }), e => e.code === '1001')
  } finally { globalThis.fetch = original }
})

test('createCustom posts numerical template_id and patient_id to /api/v1/medical_records/custom', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options = {}) => {
    calls.push({ url, method: options.method, headers: options.headers, body: options.body ? JSON.parse(options.body) : null })
    return Response.json({ code: '1000', data: { medical_record_id: 88, assigned_doctor_id: 3 } })
  }
  try {
    const created = await medicalRecordsApi.createCustom({ template_id: 12, patient_id: 7 }, { accessToken: 'doc-tok' })
    assert.equal(created.medical_record_id, 88)
    assert.equal(calls.length, 1)
    assert.equal(calls[0].method, 'POST')
    assert.equal(calls[0].url, '/api/v1/medical_records/custom')
    assert.equal(calls[0].headers.Authorization, 'Bearer doc-tok')
    assert.equal(calls[0].headers['Content-Type'], 'application/json')
    assert.deepEqual(calls[0].body, { template_id: 12, patient_id: 7 })
  } finally { globalThis.fetch = original }
})
