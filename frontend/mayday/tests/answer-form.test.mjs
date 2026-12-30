import test from 'node:test'
import assert from 'node:assert/strict'
import { readAnswerForm, answerPayload, formatAnswer, hasAnswer, hasDraftChanges, answerSaveError } from '../src/features/medical-records/model/answerForm.js'
import { medicalRecordsApi } from '../src/features/medical-records/api/medicalRecords.js'

test('PR72 preserves metadata, false, zero, and separates the readonly pre-visit form', () => {
  const form = readAnswerForm({ template_id: 12, editable: true, answers: [{ question_id: 1, question_text: 'Điểm', type_question: 'number', answer_value: 0 }, { question_id: 2, type_question: 'yesno', answer_value: false }], pre_visit_form: { editable: false, answers: [{ question_id: 8, question_text: 'Tự khai', answer_value: 'Ghi chú' }] } })
  assert.equal(form.rows[0].value, 0)
  assert.equal(form.rows[1].value, false)
  assert.equal(form.preVisit.editable, false)
  assert.equal(formatAnswer(form.rows[1]), 'Không')
  assert.equal(hasAnswer(false), true)
  assert.equal(hasAnswer(0), true)
})

test('equivalent numeric values are not dirty and invalid-answer messages use the real question label', () => {
  const form = readAnswerForm({ answers: [{ question_id: 6, question_code: 'SCORE', question_text: 'Mức độ ngứa', type_question: 'number', answer_value: 0 }] })
  assert.equal(hasDraftChanges(form, { '6': '0' }, { '6': 0 }), false)
  assert.equal(hasDraftChanges(form, { '6': 'abc' }, { '6': 0 }), true)
  assert.match(answerSaveError({ status: 400, code: '1004', message: 'Invalid answer for SCORE' }, form), /Mức độ ngứa/)
})

test('only changed answers are sent with original IDs and correct JSON types', () => {
  const form = readAnswerForm({ template_id: 12, editable: true, answers: [
    { question_id: 1, type_question: 'number' }, { question_id: 2, type_question: 'yesno' },
    { question_id: 3, type_question: 'checkbox' }, { question_id: 4, type_question: 'date' },
    { question_id: 5, type_question: 'text', answer_value: 'keep' },
  ] })
  const initial = { '1': null, '2': null, '3': null, '4': null, '5': 'keep' }
  assert.deepEqual(answerPayload(form, { '1': '0', '2': false, '3': ['A', 'B'], '4': '2026-12-28', '5': 'keep' }, initial), {
    template_id: 12, answers: [{ question_id: 1, answer_value: 0 }, { question_id: 2, answer_value: false }, { question_id: 3, answer_value: ['A', 'B'] }, { question_id: 4, answer_value: '2026-12-28' }],
  })
  assert.throws(() => answerPayload(form, { '1': 'abc' }, initial), /số hợp lệ/)
})

test('PR72 payload reaches existing record answers endpoint with template version identity', async () => {
  const original = globalThis.fetch
  let captured
  globalThis.fetch = async (url, options) => { captured = { url, options }; return Response.json({ code: '1000', data: 1 }) }
  try {
    const body = { template_id: 12, answers: [{ question_id: 1, answer_value: false }] }
    await medicalRecordsApi.updateAnswers(9, body, { accessToken: 'test' })
    assert.equal(captured.url, '/api/v1/medical_records/9/answers')
    assert.deepEqual(JSON.parse(captured.options.body), body)
  } finally { globalThis.fetch = original }
})

test('clinical answers use session ID and retain template identity and typed values', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => { calls.push({ url, options }); return Response.json({ code: '1000', data: 1 }) }
  try {
    const body = { template_id: 12, answers: [{ question_id: 1, answer_value: false }] }
    await medicalRecordsApi.getSessionAnswers(81, { accessToken: 'test' })
    await medicalRecordsApi.updateSessionAnswers(81, body, { accessToken: 'test' })
    assert.equal(calls[0].url, '/api/v1/sessions/81/answers')
    assert.equal(calls[1].url, '/api/v1/sessions/81/answers')
    assert.equal(calls[1].options.method, 'PUT')
    assert.deepEqual(JSON.parse(calls[1].options.body), body)
  } finally { globalThis.fetch = original }
})
