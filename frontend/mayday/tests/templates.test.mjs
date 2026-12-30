import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { templateErrorMessage, templatesApi } from '../src/features/templates/api/templates.js'
import {
  canManageTemplate,
  formatDisplayCondition,
  isSystemSharedTemplate,
  isTemplateActive,
  isTemplateDraft,
  templateShareScope,
  templateShareScopeLabel,
  templateShareScopeTone,
  templateStatus,
  parseDisplayCondition,
  parseTemplatesRoute,
  shouldShowQuestion,
  validateQuestionForm,
  validateSectionForm,
  validateTemplateForm,
  templateEditChanges,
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
    await templatesApi.update('1', { isActive: 'NGUNG_DUNG', version: 2 }, opts)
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
      is_active: '1',
    })
    assert.equal(captured[3].body.is_active, '0')
    assert.deepEqual(captured[5].body, {
      title: 'Triệu chứng',
      order: '1',
      is_required: '1',
      filled_by: 'patdoc',
    })
    assert.equal(captured[8].body.order, '1')
    assert.equal(captured[8].body.is_required, '1')
    assert.equal(captured[8].body.parent_question_id, 5)
    assert.deepEqual(captured[8].body.show_if_answer, { gia_tri: 'YES' })
    assert.equal(captured[8].body.options[0].option_value, 'YES')
    assert.equal(captured[8].body.options[0].order, 1)
    assert.equal(captured[8].body.options[0].trigger_image_upload, false)
  } finally { globalThis.fetch = original }
})

test('template writes map draft/stopped to string flags while list filtering keeps enum names', async () => {
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => { calls.push({ url, body: options.body && JSON.parse(options.body) }); return Response.json({ code: '1000', data: {} }) }
  try {
    await templatesApi.create({ codeTemplate: 'A', name: 'A' })
    await templatesApi.create({ codeTemplate: 'B', name: 'B', isActive: 'NGUNG_DUNG' })
    await templatesApi.create({ codeTemplate: 'C', name: 'C', isActive: '0' })
    await templatesApi.update(1, { isActive: 'NHAP' })
    await templatesApi.update(1, { name: 'Tên mới' })
    await templatesApi.update(1, { codeTemplate: 'new_code_1', name: 'Tên v1' })
    await templatesApi.nextVersionInfo(12)
    await templatesApi.listAll({ isActive: 'DANG_DUNG' })
    await templatesApi.listAll({ isActive: 'DANG_DUNG', phamViChiaSe: 'CONG_KHAI' })
    assert.deepEqual(calls.slice(0, 4).map(call => call.body.is_active), ['1', '0', '0', '1'])
    assert.equal(Object.hasOwn(calls[4].body, 'is_active'), false)
    assert.equal(calls[5].body.code_template, 'NEW_CODE_1')
    assert.equal(calls[5].body.name, 'Tên v1')
    assert.equal(calls[6].url, '/api/v1/templates/12/next-version')
    assert.ok(calls[7].url.includes('is_active=DANG_DUNG'))
    assert.ok(calls[8].url.includes('pham_vi_chia_se=CONG_KHAI'))
    const count = calls.length
    assert.throws(() => templatesApi.create({ isActive: 'DANG_DUNG' }), /phát hành/)
    assert.throws(() => templatesApi.update(1, { isActive: 'DANG_DUNG' }), /phát hành/)
    assert.equal(calls.length, count)
    const initial = { codeTemplate: 'A', name: 'A', description: '', version: '1', isActive: 'DANG_DUNG' }
    assert.deepEqual(templateEditChanges({ ...initial, isActive: 'NGUNG_DUNG' }, initial), { isActive: 'NGUNG_DUNG' })
    assert.deepEqual(templateEditChanges({ ...initial, codeTemplate: 'A_NEW', name: 'A mới' }, initial), { codeTemplate: 'A_NEW', name: 'A mới' })
  } finally { globalThis.fetch = original }
})

test('PR77 status distinguishes drafts from published flags and publish uses its own endpoint', async () => {
  assert.equal(isTemplateDraft({ is_active: '1', status: 'NHAP' }), true)
  assert.equal(isTemplateActive({ is_active: '1', status: 'NHAP' }), false)
  assert.equal(isTemplateDraft({ is_active: '1', status: 'DANG_DUNG' }), false)
  assert.equal(isTemplateActive({ is_active: '1', status: 'DANG_DUNG' }), true)
  assert.equal(templateStatus({ is_active: '0', status: 'NGUNG_DUNG' }), 'NGUNG_DUNG')
  assert.equal(isTemplateDraft({ is_active: 'NHAP' }), true)
  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => {
    calls.push({ url, method: options.method, body: options.body })
    return Response.json({ code: '1000', data: null })
  }
  try {
    await templatesApi.publish(77)
    assert.equal(calls[0].url, '/api/v1/templates/77/publish')
    assert.equal(calls[0].method, 'POST')
    assert.equal(calls[0].body, undefined)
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
  assert.equal(validateTemplateForm({ codeTemplate: 'test', name: 'Test' }).valid, false)
  assert.equal(validateTemplateForm({ codeTemplate: 'TEST_1', name: 'Test' }).valid, true)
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
  assert.equal(
    templateErrorMessage({ code: '1004', message: 'Mẫu phiếu cần có ít nhất một câu hỏi trước khi phát hành.' }),
    'Mẫu phiếu cần có ít nhất một câu hỏi trước khi phát hành.',
  )
  assert.equal(
    templateErrorMessage({ code: '1009', message: 'Chỉ bác sĩ tác giả của mẫu phiếu mới có quyền phát hành.' }),
    'Chỉ bác sĩ tác giả của mẫu phiếu mới có quyền phát hành.',
  )

  for (const role of ['admin', 'doctor', 'patient', 'receptionist', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'templates:view'), role === 'admin' || role === 'doctor')
  }

  assert.equal(canManageTemplate({ loai_mau: 'BENH_AN', ma_nguoi_tao: 10 }, { userId: 10, roles: ['doctor'] }), true)
  assert.equal(canManageTemplate({ loai_mau: 'BENH_AN', ma_nguoi_tao: 11 }, { userId: 10, roles: ['doctor'] }), false)
  assert.equal(canManageTemplate({ loai_mau: 'BENH_AN', ma_nguoi_tao: 11 }, { userId: 1, roles: ['admin'] }), false)
  assert.equal(canManageTemplate({ loai_mau: 'BENH_AN', ma_nguoi_tao: 1 }, { userId: 1, roles: ['admin'] }), true)
  assert.equal(canManageTemplate({ loai_mau: 'PHAN_LOAI', ma_nguoi_tao: null }, { userId: 10, roles: ['doctor'] }), false)
  assert.equal(canManageTemplate({ loai_mau: 'PHAN_LOAI', ma_nguoi_tao: null }, { userId: 1, roles: ['admin'] }), true)
})

test('template share scope maps RIENG_TU and CONG_KHAI and forwards changes cleanly', async () => {
  assert.equal(templateShareScope({ pham_vi_chia_se: 'RIENG_TU' }), 'RIENG_TU')
  assert.equal(templateShareScope({ pham_vi_chia_se: 'CONG_KHAI' }), 'CONG_KHAI')
  assert.equal(templateShareScope({ pham_vi_chia_se: null }), '')
  assert.equal(isSystemSharedTemplate({ loai_mau: 'PHAN_LOAI' }), true)
  assert.equal(isSystemSharedTemplate({ loai_mau: 'TU_KHAI_TRUOC_KHAM' }), true)
  assert.equal(isSystemSharedTemplate({ loai_mau: 'BENH_AN' }), false)
  assert.equal(templateShareScope({ loai_mau: 'PHAN_LOAI', pham_vi_chia_se: null }), 'CONG_KHAI')
  assert.equal(templateShareScopeLabel({ loai_mau: 'TU_KHAI_TRUOC_KHAM', pham_vi_chia_se: null }), 'Công khai')
  assert.equal(templateShareScopeLabel({ pham_vi_chia_se: 'RIENG_TU' }), 'Riêng tư')
  assert.equal(templateShareScopeLabel({ pham_vi_chia_se: 'CONG_KHAI' }), 'Công khai')
  assert.equal(templateShareScopeLabel({}), '—')
  assert.equal(templateShareScopeTone({ pham_vi_chia_se: 'CONG_KHAI' }), 'info')
  assert.equal(templateShareScopeTone({ pham_vi_chia_se: 'RIENG_TU' }), 'muted')

  const initial = { codeTemplate: 'A', name: 'A', description: '', version: '1', isActive: 'NHAP', phamViChiaSe: 'RIENG_TU' }
  assert.deepEqual(templateEditChanges({ ...initial, phamViChiaSe: 'CONG_KHAI' }, initial), { phamViChiaSe: 'CONG_KHAI' })

  const original = globalThis.fetch
  const calls = []
  globalThis.fetch = async (url, options) => {
    calls.push({ url, body: options.body && JSON.parse(options.body) })
    return Response.json({ code: '1000', data: {} })
  }
  try {
    await templatesApi.create({ codeTemplate: 'TMPL_A', name: 'Mẫu A', phamViChiaSe: 'RIENG_TU' })
    await templatesApi.update(1, { phamViChiaSe: 'CONG_KHAI' })
    await templatesApi.listAll({ isActive: 'DANG_DUNG', usableOnly: true })
    await templatesApi.createNewVersion(10, { description: 'Phiên bản 2', version: '2', phamViChiaSe: 'CONG_KHAI' })
    await templatesApi.updateQuestion('55', {
      typeQuestion: 'number',
      unit: 'điểm',
      minValue: '0',
      maxValue: '10',
      parentQuestionId: '',
      showIfAnswer: '',
    })
    assert.equal(calls[0].body.pham_vi_chia_se, 'RIENG_TU')
    assert.equal(calls[1].body.pham_vi_chia_se, 'CONG_KHAI')
    assert.ok(calls[2].url.includes('usable_only=true'))
    assert.equal(calls[3].url, '/api/v1/templates/10/new-version')
    assert.deepEqual(calls[3].body, { description: 'Phiên bản 2', version: '2', pham_vi_chia_se: 'CONG_KHAI' })
    assert.equal(calls[4].body.unit, 'điểm')
    assert.equal(calls[4].body.min_value, 0)
    assert.equal(calls[4].body.max_value, 10)
    assert.equal(calls[4].body.clear_parent, true)
    assert.equal(calls[4].body.clear_show_if_answer, true)
    assert.equal(validateQuestionForm({
      questionId: 'Q_NUM',
      questionText: 'Điểm ngứa',
      typeQuestion: 'number',
      minValue: '10',
      maxValue: '2',
    }).valid, false)
    assert.equal(validateQuestionForm({
      questionId: 'Q_NUM',
      questionText: 'Điểm ngứa',
      typeQuestion: 'number',
      minValue: '0',
      maxValue: '10',
    }).valid, true)
  } finally { globalThis.fetch = original }
})
