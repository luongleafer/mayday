import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { templateErrorMessage, templatesApi } from '../src/features/templates/api/templates.js'
import {
  formatDisplayCondition,
  isTemplateActive,
  parseDisplayCondition,
  parseTemplatesRoute,
  shouldShowQuestion,
  validateQuestionForm,
  validateSectionForm,
  validateTemplateForm,
} from '../src/features/templates/model/templates.js'

// Client contract checks aligned with backend (keeping /api/v1 prefix); no live API writes.
test('tmpl01..05, sec01..03, and ques01..03 hit exact endpoints and send backend-aligned DTOs', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options = {}) => {
    captured.push({ url, method: options.method || 'GET', body: options.body ? JSON.parse(options.body) : null })
    const code = '1000'
    return Response.json({ code, data: {} }, { status: options.method === 'POST' ? 201 : 200 })
  }
  try {
    const opts = { accessToken: 'admin-tok' }
    await templatesApi.listAll({ page: 1, limit: 20 }, opts)
    await templatesApi.create({ codeTemplate: 'TMPL_URT', name: 'Mẫu mề đay', version: '1', isActive: 'NHAP' }, opts)
    await templatesApi.detail('1', opts)
    await templatesApi.update('1', { isActive: 'DANG_DUNG', version: 2 }, opts)
    await templatesApi.remove('1', opts)
    await templatesApi.createSection('1', { title: 'Triệu chứng', order: '1', isRequired: '1', filledBy: 'docpat' }, opts)
    await templatesApi.updateSection('10', { title: 'Triệu chứng chính', order: '2', isRequired: true, filledBy: 'doctor' }, opts)
    await templatesApi.removeSection('10', opts)
    await templatesApi.createQuestion('10', {
      questionId: 'Q_RASH',
      questionText: 'Bạn có nổi mẩn?',
      typeQuestion: 'radio',
      order: '1',
      isRequired: '1',
      parentQuestionId: '5',
      showIfAnswer: 'YES',
      options: [{ optionText: 'Có', optionValue: 'YES' }],
    }, opts)
    await templatesApi.updateQuestion('99', { questionText: 'Nổi mẩn?', showIfAnswer: 'YES' }, opts)
    await templatesApi.removeQuestion('99', opts)

    assert.deepEqual(captured.map((c) => `${c.method} ${c.url}`), [
      'GET /api/v1/templates/all?page=0&limit=20',
      'POST /api/v1/templates',
      'GET /api/v1/templates/1',
      'PUT /api/v1/templates/1',
      'DELETE /api/v1/templates/1',
      'POST /api/v1/templates/1/sections',
      'PUT /api/v1/templates/sections/10',
      'DELETE /api/v1/templates/sections/10',
      'POST /api/v1/templates/sections/10/questions',
      'PUT /api/v1/templates/questions/99',
      'DELETE /api/v1/templates/questions/99',
    ])
    assert.deepEqual(captured[1].body, {
      code_template: 'TMPL_URT',
      name: 'Mẫu mề đay',
      description: '',
      version: '1',
      is_active: 'NHAP',
    })
    assert.deepEqual(captured[5].body, {
      title: 'Triệu chứng',
      order: 1,
      is_required: true,
      filled_by: 'docpat',
    })
    assert.equal(captured[8].body.order, 1)
    assert.equal(captured[8].body.is_required, true)
    assert.equal(captured[8].body.parent_question_id, 5)
    assert.deepEqual(captured[8].body.show_if_answer, { gia_tri: 'YES' })
    assert.equal(captured[8].body.options[0].option_value, 'YES')
    assert.equal(captured[8].body.options[0].order, 1)
    assert.equal(captured[8].body.options[0].trigger_image_upload, false)
  } finally { globalThis.fetch = original }
})

test('conditional branching, template validators, error codes, routes, and permissions', () => {
  assert.deepEqual(parseTemplatesRoute('/templates'), { view: 'list', templateId: null })
  assert.deepEqual(parseTemplatesRoute('/templates/12'), { view: 'detail', templateId: '12' })
  assert.equal(parseTemplatesRoute('/templates/12/extra'), null)

  assert.equal(isTemplateActive({ is_active: 'DANG_DUNG' }), true)
  assert.equal(isTemplateActive({ is_active: 'NHAP' }), false)
  assert.equal(isTemplateActive({ is_active: 'NGUNG_DUNG' }), false)

  assert.deepEqual(parseDisplayCondition('YES'), { gia_tri: 'YES' })
  assert.equal(formatDisplayCondition({ gia_tri: 'YES' }), 'YES')

  const branchQuestion = { question_id: 2, parent_question_id: 1, show_if_answer: { gia_tri: 'YES' } }
  assert.equal(shouldShowQuestion(branchQuestion, {}), false)
  assert.equal(shouldShowQuestion(branchQuestion, { 1: 'NO' }), false)
  assert.equal(shouldShowQuestion(branchQuestion, { 1: 'YES' }), true)
  assert.equal(shouldShowQuestion({ question_id: 1 }, {}), true)

  assert.equal(validateTemplateForm({ codeTemplate: '', name: '' }).valid, false)
  assert.equal(validateSectionForm({ title: '' }).valid, false)
  assert.equal(validateQuestionForm({ questionId: 'Q1', questionText: 'Test', typeQuestion: 'radio', options: [] }).valid, false)
  assert.equal(validateQuestionForm({ questionId: 'Q1', questionText: 'Test', typeQuestion: 'text', options: [] }).valid, true)

  for (const [code, expected] of [
    ['4101', 'Không tìm thấy mẫu phiếu khám.'],
    ['9996', 'Mã mẫu phiếu đã tồn tại trong hệ thống.'],
    ['9992', 'Không tìm thấy dữ liệu mẫu phiếu.'],
    ['1004', 'Giá trị tham số không hợp lệ.'],
    ['1009', 'Bạn không có quyền quản lý mẫu phiếu khám.'],
  ]) {
    assert.equal(templateErrorMessage({ code }), expected)
  }

  for (const role of ['admin', 'doctor', 'patient', 'receptionist', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'templates:view'), role === 'admin' || role === 'doctor')
  }
})
