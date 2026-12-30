import test from 'node:test'
import assert from 'node:assert/strict'
import { patientsApi, patientErrorMessage } from '../src/features/patients/api/patients.js'
import {
  buildCreatePatientPayload,
  formatPatientCode,
  formatPhoneDisplay,
  paginationBounds,
  validateCreatePatient,
} from '../src/features/patients/model/patients.js'
import { medicalRecordsApi, medicalRecordErrorMessage } from '../src/features/medical-records/api/medicalRecords.js'
import {
  buildCustomRecordPayload,
  buildTemplateQuestionMap,
  canAcceptRecord,
  canCompleteRecord,
  canCreateCustomRecord,
  canDeleteRecord,
  canEditAnswers,
  compareQuestionVersionPrefixes,
  formatQuestionLabel,
  formatRecordCode,
  groupAnswersByVersionPrefix,
  normalizeAnswersResponse,
  parseMedicalRecordRoute,
  parseQuestionVersionPrefix,
  sortAnswersByVersionPrefix,
} from '../src/features/medical-records/model/medicalRecords.js'
import {
  QUESTION_DESCRIPTIONS,
  getQuestionDescription,
} from '../src/features/medical-records/model/questionDescriptions.js'
import { sessionFromToken, getRoleLabel } from '../src/features/auth/session.js'

const token = claims => 'header.' + Buffer.from(JSON.stringify(claims)).toString('base64url') + '.signature'

// Client contract checks against Slide 5 patient & medical-record controllers/DTOs; no live API writes.
test('patient search sends accentless keywords, filters and both sort directions to the backend', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async url => {
    captured.push(new URL(url, 'http://localhost'))
    return Response.json({ code: '1000', data: [], total_records: '0' })
  }
  try {
    for (const sortBy of ['full_name', 'phone']) {
      for (const sortDir of ['asc', 'desc']) {
        await patientsApi.search({ keyword: '  nguyen van an  ', gender: 'Nam', minYear: 1980, maxYear: 2000, sortBy, sortDir, page: 2, limit: 2 })
        const request = captured.at(-1)
        assert.equal(request.pathname, '/api/v1/doctor/patients')
        assert.deepEqual(Object.fromEntries(request.searchParams), {
          keyword: 'nguyen van an', gender: 'Nam', min_year: '1980', max_year: '2000',
          sort_by: sortBy, sort_dir: sortDir, page: '2', limit: '2',
        })
      }
    }
    await patientsApi.search({ sortBy: 'full_name' })
    assert.equal(captured.at(-1).searchParams.has('keyword'), false)
    assert.equal(captured.at(-1).searchParams.get('sort_dir'), 'asc')
  } finally { globalThis.fetch = original }
})

test('docpat01 and docpat02 hit exact endpoints, read total_records, and surface 3006', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options) => {
    captured.push({ url, options })
    if (options.method === 'POST') {
      const body = JSON.parse(options.body)
      if (body.phone === '0901234567') return Response.json({ code: '3006', message: 'User phone already exists.', data: null }, { status: 201 })
      return Response.json({ code: '1001', message: 'Tạo bệnh nhân thành công', data: { user_id: 9, full_name: body.full_name, phone: body.phone } }, { status: 201 })
    }
    return Response.json({ code: '1000', data: [{ user_id: 1, full_name: 'Nguyễn Thị Mai', phone: '0901234567' }], total_records: '18' })
  }
  try {
    const search = await patientsApi.search({ keyword: 'Nguyễn', page: 2, limit: 10 }, { accessToken: 'doc-token' })
    const created = await patientsApi.create({ full_name: 'Đỗ Thu Trang', phone: '0968123456', password: 'secret123' }, { accessToken: 'doc-token' })
    assert.equal(search.totalRecords, 18)
    assert.equal(search.items.length, 1)
    assert.equal(created.user_id, 9)
    assert.deepEqual(captured.map(call => call.url), ['/api/v1/doctor/patients?keyword=Nguy%E1%BB%85n&page=2&limit=10', '/api/v1/doctor/patients'])
    assert.equal(captured[0].options.headers.Authorization, 'Bearer doc-token')
    await assert.rejects(
      patientsApi.create({ full_name: 'Lê Anh', phone: '0901234567', password: 'secret123' }, { accessToken: 'doc-token' }),
      error => error.code === '3006' && patientErrorMessage(error) === 'Số điện thoại này đã có trong hệ thống.',
    )
  } finally { globalThis.fetch = original }
})

test('patient form validation, payload normalization, and pagination bounds', () => {
  assert.equal(Object.keys(validateCreatePatient({ fullName: '', phone: '123', password: '123' })).length, 3)
  assert.deepEqual(validateCreatePatient({ fullName: 'Đỗ Thu Trang', phone: '0968 123 456', password: 'password123' }), {})
  assert.deepEqual(
    buildCreatePatientPayload({ fullName: '  Đỗ Thu Trang ', phone: '0968 123 456', password: 'password123', gender: 'Nu', province: 'Hà Nội', ward: '' }),
    { full_name: 'Đỗ Thu Trang', phone: '0968123456', password: 'password123', gender: 'Nu', province: 'Hà Nội' },
  )
  assert.equal(formatPatientCode(9), 'P009')
  assert.equal(formatPhoneDisplay('0901234567'), '0901 234 567')
  assert.deepEqual(paginationBounds(1, 4, 18, 4), { start: 1, end: 4, total: 18, totalPages: 5 })
  assert.deepEqual(paginationBounds(5, 4, 18, 2), { start: 17, end: 18, total: 18, totalPages: 5 })
})

test('all medrec01..14 APIs call exact Slide 5 routes and methods', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options = {}) => {
    captured.push({ url, method: options.method || 'GET', body: options.body ? JSON.parse(options.body) : null })
    const code = '1000'
    return Response.json({ code, message: 'OK', data: {} })
  }
  try {
    const opts = { accessToken: 'tok' }
    await medicalRecordsApi.getClassifyQuestions(opts)
    await medicalRecordsApi.classify({ classification_template_id: 12, answers: [{ question_id: 'duration_weeks', option_value: 5 }] }, opts)
    await medicalRecordsApi.create({ patient_id: 1, classification_form_id: 25 }, opts)
    await medicalRecordsApi.listAll({ status: 'pending', page: 1, limit: 20 }, opts)
    await medicalRecordsApi.detail(10, opts)
    await medicalRecordsApi.summary(10, opts)
    await medicalRecordsApi.accept(10, opts)
    await medicalRecordsApi.getAnswers(10, opts)
    await medicalRecordsApi.updateAnswers(10, [{ question_id: 'q1', answer_text: 'test' }], opts)
    await medicalRecordsApi.complete(10, { status: 'completed', instructions: 'Tái khám' }, opts)
    await medicalRecordsApi.history(1, { page: 1, limit: 50 }, opts)
    await medicalRecordsApi.remove(10, opts)

    assert.deepEqual(captured.map(call => `${call.method} ${call.url}`), [
      'GET /api/v1/medical_records/classify-questions',
      'POST /api/v1/medical_records/classify',
      'POST /api/v1/medical_records',
      'GET /api/v1/medical_records/all?status=pending&page=1&limit=20',
      'GET /api/v1/medical_records/10',
      'GET /api/v1/medical_records/10/summary',
      'POST /api/v1/medical_records/10/accept',
      'GET /api/v1/medical_records/10/answers',
      'PUT /api/v1/medical_records/10/answers',
      'PUT /api/v1/medical_records/10',
      'GET /api/v1/medical_records/patients/1/history?page=1&limit=50',
      'DELETE /api/v1/medical_records/10',
    ])
    assert.deepEqual(captured[9].body, { status: 'completed', instructions: 'Tái khám' })
  } finally { globalThis.fetch = original }
})

test('Slide 5 business error codes map to exact user-facing messages', () => {
  for (const [code, expected, ctx] of [
    ['4006', 'Vui lòng trả lời đầy đủ các câu hỏi.'],
    ['4101', 'Mẫu phiếu đã chọn không còn khả dụng. Vui lòng phân loại lại.'],
    ['4001', 'Không tìm thấy bệnh án này.'],
    ['3106', 'Bạn chỉ có thể xem hồ sơ của mình.'],
    ['4005', 'Bệnh án đã được bác sĩ khác tiếp nhận.'],
    ['4004', 'Bệnh án không còn ở trạng thái chờ tiếp nhận.'],
    ['3105', 'Chỉ bác sĩ phụ trách mới có thể chốt bệnh án này. Nội dung chỉ dẫn đang nhập được giữ nguyên.'],
    ['4003', 'Bệnh án đã chốt. Phiếu trả lời ở chế độ chỉ đọc và không thể chỉnh sửa.'],
    ['3102', 'Chỉ quản trị viên mới có quyền xóa bệnh án. Bệnh án MR001 vẫn được giữ nguyên.', { recordCode: 'MR001' }],
  ]) {
    assert.equal(medicalRecordErrorMessage({ code }, ctx), expected)
  }
})

test('medical record routes, role permissions, session identity, and answer normalization', () => {
  assert.deepEqual(parseMedicalRecordRoute('/medical-records'), { view: 'list', scope: 'staff' })
  assert.deepEqual(parseMedicalRecordRoute('/patients/7/medical-records/new'), { view: 'create', scope: 'staff', patientId: '7' })
  assert.deepEqual(parseMedicalRecordRoute('/medical-records/12/complete'), { view: 'complete', scope: 'staff', recordId: '12' })
  assert.deepEqual(parseMedicalRecordRoute('/medical-records/12/answers'), { view: 'answers', scope: 'staff', recordId: '12' })
  assert.deepEqual(parseMedicalRecordRoute('/medical-history/7'), { view: 'history', scope: 'staff', patientId: '7' })
  assert.deepEqual(parseMedicalRecordRoute('/my-medical-record'), { view: 'my-records', scope: 'patient' })
  assert.deepEqual(parseMedicalRecordRoute('/my-medical-record/12/answers'), { view: 'answers', scope: 'patient', recordId: '12' })
  assert.deepEqual(parseMedicalRecordRoute('/my-history'), { view: 'my-history', scope: 'patient' })
  assert.equal(parseMedicalRecordRoute('/medical-records/abc'), null)
  assert.equal(formatRecordCode(1), 'MR001')
  assert.equal(formatRecordCode(1234), 'MR1234')

  const doctor = sessionFromToken(token({ sub: '3', roles: ['ROLE_DOCTOR'] }), { full_name: 'Bác sĩ Minh' })
  const patient = sessionFromToken(token({ sub: '1', roles: ['ROLE_PATIENT'] }), { user_id: 1, full_name: 'Nguyễn Thị Mai' })
  const admin = sessionFromToken(token({ sub: '99', roles: ['ROLE_ADMIN'] }), { full_name: 'Admin' })

  assert.equal(doctor.userId, '3')
  assert.equal(patient.userId, '1')
  assert.equal(getRoleLabel(doctor), 'Bác sĩ')
  assert.equal(getRoleLabel(patient), 'Bệnh nhân')
  assert.equal(getRoleLabel(admin), 'Quản trị viên')

  assert.equal(canAcceptRecord(doctor, 'pending'), true)
  assert.equal(canAcceptRecord(patient, 'pending'), false)
  assert.equal(canCompleteRecord(doctor, 'in_progress'), true)
  assert.equal(canCompleteRecord(doctor, 'pending'), false)
  assert.equal(canCreateCustomRecord(doctor), true)
  assert.equal(canCreateCustomRecord(patient), false)
  assert.equal(canCreateCustomRecord(admin), false)
  assert.equal(canCreateCustomRecord({ roles: ['receptionist'] }), false)
  assert.equal(canDeleteRecord(admin), true)
  assert.equal(canDeleteRecord(patient), false)

  assert.deepEqual(buildCustomRecordPayload({ templateId: '15', patientId: '7' }), { template_id: 15, patient_id: 7 })
  assert.deepEqual(buildCustomRecordPayload({ templateId: 4, patientId: 9 }), { template_id: 4, patient_id: 9 })
  assert.throws(() => buildCustomRecordPayload({ templateId: '', patientId: 7 }), /mẫu phiếu/)
  assert.throws(() => buildCustomRecordPayload({ templateId: 'TMPL_URT', patientId: 7 }), /mẫu phiếu/)
  assert.throws(() => buildCustomRecordPayload({ templateId: 0, patientId: 7 }), /mẫu phiếu/)
  assert.throws(() => buildCustomRecordPayload({ templateId: 4, patientId: null }), /bệnh nhân/)
  assert.throws(() => buildCustomRecordPayload({ templateId: 4, patientId: -1 }), /bệnh nhân/)

  for (const [status, patientCan, doctorCan] of [['pending', true, false], ['in_progress', false, true], ['completed', false, false]]) {
    assert.equal(canEditAnswers(patient, status), patientCan)
    assert.equal(canEditAnswers(doctor, status), doctorCan)
  }

  const fromArray = normalizeAnswersResponse([{ id: 1, question_id: 'q1', answer_text: 'Ngứa buổi tối', updated_at: '2026-11-15T08:35:00Z' }])
  assert.equal(fromArray.items[0].answer_text, 'Ngứa buổi tối')

  const fromObject = normalizeAnswersResponse({ maHoSo: 10, loaiBenhAn: 'CAP', thoiGianKhoiPhatTuan: 3, lichSuPhienKham: [{ danDo: 'Tái khám sau 7 ngày' }] })
  assert.equal(fromObject.items.length, 2)
  assert.equal(fromObject.rawInstructions, 'Tái khám sau 7 ngày')

  const fromPr70 = normalizeAnswersResponse({
    template_id: 12,
    form_id: 25,
    editable: true,
    answers: [{ question_id: 31, question_text: 'Thời gian khởi phát', answer_value: 4 }],
    pre_visit_form: { template_id: 12, form_id: 25, editable: true, answers: [] },
  })
  assert.equal(fromPr70.templateId, 12)
  assert.equal(fromPr70.formId, 25)
  assert.equal(fromPr70.editable, true)
  assert.equal(fromPr70.items[0].answer_text, '4')
  assert.deepEqual(fromPr70.preVisitForm.answers, [])
})

test('question description lookup table resolves descriptions and falls back cleanly', () => {
  assert.ok(Object.keys(QUESTION_DESCRIPTIONS).length >= 117)
  assert.equal(getQuestionDescription('1.hanh-chinh_chanDoanTuyenTruoc'), 'Chẩn đoán tuyến trước')
  assert.equal(getQuestionDescription('2.0.benh-an-cap_cdMayDayCapNang'), 'CĐ mày đay cấp nặng')
  assert.equal(getQuestionDescription('2.0.benh-an-cap_thoiGianKeoDaiTb'), 'Thời gian kéo dài TB')
  assert.equal(getQuestionDescription('2.0.benh-an-man_phanNhomCsu'), 'Phân nhóm CSU')
  assert.equal(getQuestionDescription('2.0.benh-an-man_diemAas7'), 'Điểm AAS7')
  assert.equal(getQuestionDescription('2.2.1.ton-thuong-cap-tinh'), 'Tổn thương cấp tính')
  assert.equal(getQuestionDescription('2.2.2.ton-thuong-san-phu'), 'Tổn thương sẩn phù')
  assert.equal(getQuestionDescription('3.1.benh-su_daTungNhapVien'), 'Đã từng nhập viện')
  assert.equal(getQuestionDescription('3.2.nhiem-trung_tietNieuTieuBuot'), 'Nhiễm trùng tiết niệu - Tiểu buốt')
  assert.equal(getQuestionDescription('q_unknown'), null)
  assert.equal(getQuestionDescription('toString'), null)

  const table = {
    Q_ONSET_01: 'Thời gian khởi phát triệu chứng',
    '102': 'Tần suất xuất hiện ban sẩn',
    Q_BLANK: '   ',
  }

  assert.equal(getQuestionDescription('Q_ONSET_01', table), 'Thời gian khởi phát triệu chứng')
  assert.equal(getQuestionDescription(102, table), 'Tần suất xuất hiện ban sẩn')
  assert.equal(getQuestionDescription('Q_BLANK', table), null)

  // Lookup table takes precedence over raw question_id or echoed text, with fallback when missing
  assert.equal(formatQuestionLabel('Q_ONSET_01', '', table), 'Thời gian khởi phát triệu chứng')
  assert.equal(formatQuestionLabel('Q_ONSET_01', 'Q_ONSET_01', table), 'Thời gian khởi phát triệu chứng')
  assert.equal(formatQuestionLabel('Q_UNMAPPED', 'Explicit question text', table), 'Explicit question text')
  assert.equal(formatQuestionLabel('Q_UNMAPPED', '', table), 'Q UNMAPPED')

  const normalized = normalizeAnswersResponse(
    [
      { id: 1, question_id: 'Q_ONSET_01', answer_text: '3 tuần' },
      { id: 2, question_id: 102, answer_text: 'Hàng ngày' },
      { id: 3, question_id: 'Q_UNMAPPED', answer_text: 'Khác' },
    ],
    table,
  )
  assert.deepEqual(
    normalized.items.map((item) => item.question_text),
    ['Thời gian khởi phát triệu chứng', 'Tần suất xuất hiện ban sẩn', 'Q UNMAPPED'],
  )

  const tplMap = buildTemplateQuestionMap(
    {
      sections: [
        {
          title: 'Thông tin chung',
          questions: [
            { question_id: 'Q_ONSET_01', question_text: 'Q_ONSET_01' },
            { question_id: 'Q_TEMPLATE_ONLY', question_text: 'Ghi chú thêm' },
          ],
        },
      ],
    },
    table,
  )
  assert.equal(tplMap.get('Q_ONSET_01').question_text, 'Thời gian khởi phát triệu chứng')
  assert.equal(tplMap.get('Q_TEMPLATE_ONLY').question_text, 'Ghi chú thêm')
})

test('answers sort and group by version-number-like question_id prefix', () => {
  assert.deepEqual(parseQuestionVersionPrefix('1.hanh-chinh_chanDoanTuyenTruoc'), {
    prefix: '1',
    segments: [1],
    sectionKey: '1.hanh-chinh',
    sectionSlug: 'hanh-chinh',
  })
  assert.deepEqual(parseQuestionVersionPrefix('2.2.1.ton-thuong-cap-tinh'), {
    prefix: '2.2.1',
    segments: [2, 2, 1],
    sectionKey: '2.2.1.ton-thuong-cap-tinh',
    sectionSlug: 'ton-thuong-cap-tinh',
  })
  assert.deepEqual(parseQuestionVersionPrefix('102'), {
    prefix: '',
    segments: [],
    sectionKey: '',
    sectionSlug: '',
  })

  // Numeric version ordering: 1 < 2.0 < 2.1 < 2.2 < 2.2.1 < 2.2.2 < 3.1 < 3.2 < 10.1 < unprefixed
  assert.ok(compareQuestionVersionPrefixes('2.0.benh-an-cap_nhapVien', '2.1.dau-hieu-sinh-ton') < 0)
  assert.ok(compareQuestionVersionPrefixes('2.2.trieu-chung-lam-sang_coSanPhu', '2.2.1.ton-thuong-cap-tinh') < 0)
  assert.ok(compareQuestionVersionPrefixes('3.2.nhiem-trung_hoHapHo', '10.1.khac_field') < 0)
  assert.ok(compareQuestionVersionPrefixes('3.2.nhiem-trung_hoHapHo', 'custom_field') < 0)

  // Chronic sample order has 2.1 before 2.0, and 3.1 splitting 2.0.benh-an-man into two batches
  const outOfOrder = [
    { question_id: '1.hanh-chinh_tienSuGiaDinh', answer_text: 'Khong' },
    { question_id: '2.1.dau-hieu-sinh-ton', answer_text: [] },
    { question_id: '2.0.benh-an-man_mayDayDoLanh', answer_text: 'true' },
    { question_id: '3.1.benh-su_daTungNhapVien', answer_text: 'false' },
    { question_id: '2.0.benh-an-man_diemAas7', answer_text: '12' },
    { question_id: '2.2.2.ton-thuong-san-phu', answer_text: [] },
    { question_id: 'unprefixed_note', answer_text: 'Ghi chú' },
  ]

  const sorted = sortAnswersByVersionPrefix(outOfOrder)
  assert.deepEqual(
    sorted.map((item) => item.question_id),
    [
      '1.hanh-chinh_tienSuGiaDinh',
      '2.0.benh-an-man_mayDayDoLanh',
      '2.0.benh-an-man_diemAas7',
      '2.1.dau-hieu-sinh-ton',
      '2.2.2.ton-thuong-san-phu',
      '3.1.benh-su_daTungNhapVien',
      'unprefixed_note',
    ],
  )

  const normalized = normalizeAnswersResponse({ answers: outOfOrder })
  assert.deepEqual(
    normalized.items.map((item) => item.question_id),
    sorted.map((item) => item.question_id),
  )

  const groups = groupAnswersByVersionPrefix(normalized.items)
  assert.deepEqual(
    groups.map((g) => ({ prefix: g.prefix, title: g.title, count: g.items.length })),
    [
      { prefix: '1', title: '1. Hành chính', count: 1 },
      { prefix: '2.0', title: '2.0. Bệnh án mạn', count: 2 },
      { prefix: '2.1', title: '2.1. Dấu hiệu sinh tồn', count: 1 },
      { prefix: '2.2.2', title: '2.2.2. Tổn thương sẩn phù', count: 1 },
      { prefix: '3.1', title: '3.1. Bệnh sử', count: 1 },
      { prefix: '', title: 'Thông tin khác', count: 1 },
    ],
  )
})
