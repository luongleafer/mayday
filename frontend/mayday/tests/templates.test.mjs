import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { templateErrorMessage, templatesApi } from '../src/features/templates/api/templates.js'
import {
  isTemplateActive,
  parseTemplatesRoute,
  shouldShowQuestion,
  validateQuestionForm,
  validateSectionForm,
  validateTemplateForm,
} from '../src/features/templates/model/templates.js'

// Client contract checks against Slide 11 (Dynamic Form Builder) endpoints & DTOs; no live API writes.
test('tmpl01..05, sec01..03, and ques01..03 hit exact endpoints and send DTOs', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options = {}) => {
    captured.push({ url, method: options.method || 'GET', body: options.body ? JSON.parse(options.body) : null })
    const code = (options.method === 'POST') ? '1001' : '1000'
    return Response.json({ code, data: {} }, { status: options.method === 'POST' ? 201 : 200 })
  }
  try {
    const opts = { accessToken: 'admin-tok' }
    await templatesApi.listAll({ page: 1, limit: 20 }, opts)
    await templatesApi.create({ codeTemplate: 'TMPL_URT', name: 'Mẫu mề đay', version: '1.0', isActive: '1' }, opts)
    await templatesApi.detail('TMPL_URT', opts)
    await templatesApi.update('TMPL_URT', { isActive: '0' }, opts)
    await templatesApi.remove('TMPL_URT', opts)
    await templatesApi.createSection('TMPL_URT', { title: 'Triệu chứng', order: '1', isRequired: '1', filledBy: 'patient' }, opts)
    await templatesApi.updateSection('10', { title: 'Triệu chứng chính', order: '2' }, opts)
    await templatesApi.removeSection('10', opts)
    await templatesApi.createQuestion('10', {
      questionId: 'Q_RASH',
      questionText: 'Bạn có nổi mẩn?',
      typeQuestion: 'radio',
      order: '1',
      options: [{ optionText: 'Có', optionValue: 'YES' }],
    }, opts)
    await templatesApi.updateQuestion('Q_RASH', { questionText: 'Nổi mẩn?', showIfAnswer: 'YES' }, opts)
    await templatesApi.removeQuestion('Q_RASH', opts)

    assert.deepEqual(captured.map((c) => `${c.method} ${c.url}`), [
      'GET /api/v1/templates/all?page=1&limit=20',
      'POST /api/v1/templates',
      'GET /api/v1/templates/TMPL_URT',
      'PUT /api/v1/templates/TMPL_URT',
      'DELETE /api/v1/templates/TMPL_URT',
      'POST /api/v1/templates/TMPL_URT/sections',
      'PUT /api/v1/templates/sections/10',
      'DELETE /api/v1/templates/sections/10',
      'POST /api/v1/templates/sections/10/questions',
      'PUT /api/v1/templates/questions/Q_RASH',
      'DELETE /api/v1/templates/questions/Q_RASH',
    ])
    assert.deepEqual(captured[1].body, {
      code_template: 'TMPL_URT',
      name: 'Mẫu mề đay',
      description: '',
      version: '1.0',
      is_active: '1',
    })
    assert.equal(captured[8].body.options[0].option_value, 'YES')
  } finally { globalThis.fetch = original }
})

test('conditional branching, template validators, error codes, routes, and permissions', () => {
  assert.deepEqual(parseTemplatesRoute('/templates'), { view: 'list', templateId: null })
  assert.deepEqual(parseTemplatesRoute('/templates/TMPL_URT'), { view: 'detail', templateId: 'TMPL_URT' })
  assert.equal(parseTemplatesRoute('/templates/TMPL_URT/extra'), null)

  assert.equal(isTemplateActive({ is_active: '1' }), true)
  assert.equal(isTemplateActive({ is_active: '0' }), false)

  const branchQuestion = { question_id: 'Q_AREA', parent_question_id: 'Q_RASH', show_if_answer: 'YES' }
  assert.equal(shouldShowQuestion(branchQuestion, {}), false)
  assert.equal(shouldShowQuestion(branchQuestion, { Q_RASH: 'NO' }), false)
  assert.equal(shouldShowQuestion(branchQuestion, { Q_RASH: 'YES' }), true)
  assert.equal(shouldShowQuestion({ question_id: 'Q_RASH' }, {}), true)

  assert.equal(validateTemplateForm({ codeTemplate: '', name: '' }).valid, false)
  assert.equal(validateSectionForm({ title: '' }).valid, false)
  assert.equal(validateQuestionForm({ questionId: 'Q1', questionText: 'Test', typeQuestion: 'radio', options: [] }).valid, false)
  assert.equal(validateQuestionForm({ questionId: 'Q1', questionText: 'Test', typeQuestion: 'text', options: [] }).valid, true)

  for (const [code, expected] of [
    ['4101', 'Không tìm thấy mẫu phiếu khám.'],
    ['4102', 'Mã mẫu phiếu đã tồn tại trong hệ thống.'],
    ['4103', 'Không tìm thấy phần nội dung (section).'],
    ['4104', 'Không tìm thấy câu hỏi.'],
    ['4105', 'Mẫu phiếu đang được liên kết với bệnh án nên không thể xóa.'],
  ]) {
    assert.equal(templateErrorMessage({ code }), expected)
  }

  for (const role of ['admin', 'doctor', 'patient', 'receptionist', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'templates:view'), role === 'admin' || role === 'doctor')
  }
})
