import test from 'node:test'
import assert from 'node:assert/strict'
import { canAccess } from '../src/app/permissions.js'
import { rxLabApi, rxLabErrorMessage } from '../src/features/rx-lab/api/rxLab.js'
import {
  evaluateRecordWriteEligibility,
  formatLabStatusLabel,
  formatRecordPickerOptionLabel,
  parseRecordIdInput,
  parseRxLabRoute,
  validateLabRequestForm,
  validatePrescriptionForm,
} from '../src/features/rx-lab/model/rxLab.js'

// Client contract checks against origin/feature/rx-lab controllers & Slide 7 DTOs; no live API writes.
test('rx01, lab01 and lab02 hit the exact endpoints, send DTOs, and accept 1000/1001', async () => {
  const original = globalThis.fetch
  const captured = []
  globalThis.fetch = async (url, options) => {
    captured.push({ url, options })
    if (url.endsWith('/prescriptions')) {
      return Response.json({ code: '1001', data: { prescription_id: '10', medical_record_id: '3' } }, { status: 201 })
    }
    if (url.endsWith('/lab-requests')) {
      return Response.json({ code: '1000', data: { lab_request_id: '7', medical_record_id: '2' } }, { status: 201 })
    }
    return Response.json({ code: '1000', data: [{ id: '7', items: [{ id: '1', test_name: 'IgE', result_value: '180' }] }] })
  }
  try {
    const rx = await rxLabApi.createPrescription('tok-rx', {
      medicalRecordId: '3',
      note: 'Uống sau ăn',
      items: [{ medicineName: 'Cetirizine 10mg', dosage: '1 viên', frequency: '1 lần/ngày', duration: '7 ngày', instruction: 'Tối' }],
    })
    const lab = await rxLabApi.createLabRequest('tok-lab', {
      medicalRecordId: '2',
      note: 'Đánh giá bạch cầu',
      items: [{ testCode: 'CBC', testName: 'Công thức máu toàn phần (CBC)', description: 'Lấy máu sáng' }],
    })
    const results = await rxLabApi.getLabResults('tok-pat', '2')

    assert.equal(rx.prescription_id, '10')
    assert.equal(lab.lab_request_id, '7')
    assert.equal(results[0].items[0].result_value, '180')
    assert.deepEqual(captured.map(call => call.url), ['/api/v1/prescriptions', '/api/v1/lab-requests', '/api/v1/lab-results/2'])
    assert.deepEqual(JSON.parse(captured[0].options.body), {
      medical_record_id: '3',
      note: 'Uống sau ăn',
      items: [{ medicine_name: 'Cetirizine 10mg', dosage: '1 viên', frequency: '1 lần/ngày', duration: '7 ngày', instruction: 'Tối' }],
    })
    assert.deepEqual(JSON.parse(captured[1].options.body), {
      medical_record_id: '2',
      note: 'Đánh giá bạch cầu',
      items: [{ test_name: 'Công thức máu toàn phần (CBC)', test_code: 'CBC', description: 'Lấy máu sáng' }],
    })
    assert.ok(!('medical_session_id' in JSON.parse(captured[0].options.body)))
    assert.ok(!('medical_session_id' in JSON.parse(captured[1].options.body)))
    assert.equal(captured[0].options.headers.Authorization, 'Bearer tok-rx')
  } finally { globalThis.fetch = original }
})

test('a business failure in an HTTP 201 rx-lab response remains a failure', async () => {
  const original = globalThis.fetch
  globalThis.fetch = async () => Response.json({ code: '3105', message: 'Doctor not assigned', data: null }, { status: 201 })
  try {
    await assert.rejects(
      rxLabApi.createPrescription('tok', { medicalRecordId: '1', note: '', items: [{ medicineName: 'A' }] }),
      error => error.code === '3105',
    )
  } finally { globalThis.fetch = original }
})

test('rx-lab validation, MR code parsing, route matching, and error mapping', () => {
  assert.equal(parseRecordIdInput('MR001'), '1')
  assert.equal(parseRecordIdInput('mr 042'), '42')
  assert.equal(parseRecordIdInput('15'), '15')
  assert.equal(parseRecordIdInput('abc'), '')

  assert.deepEqual(parseRxLabRoute('/prescriptions'), { view: 'prescriptions', recordId: null })
  assert.deepEqual(parseRxLabRoute('/prescriptions/12/'), { view: 'prescriptions', recordId: '12' })
  assert.deepEqual(parseRxLabRoute('/lab-requests/5'), { view: 'lab-requests', recordId: '5' })
  assert.deepEqual(parseRxLabRoute('/lab-results/99'), { view: 'lab-results', recordId: '99' })
  assert.equal(parseRxLabRoute('/patients'), null)

  assert.equal(validatePrescriptionForm({ recordId: 'MR001', items: [] }).valid, false)
  assert.equal(validatePrescriptionForm({ recordId: '1', items: [{ medicineName: '  ' }] }).errors.rowErrors[0], 'Vui lòng nhập tên thuốc.')
  assert.equal(validatePrescriptionForm({ recordId: 'MR005', items: [{ medicineName: 'Cetirizine 10mg' }] }).parsedRecordId, '5')

  assert.equal(validateLabRequestForm({ recordId: '1', items: [] }).valid, false)
  assert.equal(validateLabRequestForm({ recordId: '1', items: [{ testCode: '', testName: '' }] }).errors.rowErrors[0], 'Vui lòng chọn xét nghiệm.')
  assert.equal(validateLabRequestForm({ recordId: '1', items: [{ testCode: '', testName: 'Công thức máu' }] }).valid, true)
  assert.equal(validateLabRequestForm({ recordId: '1', items: [{ testCode: 'CBC', testName: '' }] }).valid, true)
  assert.equal(rxLabErrorMessage({ code: '1002', message: 'Medicines list cannot be empty' }), 'Vui lòng chọn ít nhất một thuốc trong đơn.')
  assert.equal(rxLabErrorMessage({ code: '1002', message: 'Medicine name is required' }), 'Vui lòng nhập tên thuốc.')
  assert.equal(rxLabErrorMessage({ code: '1002', message: 'Lab tests list cannot be empty' }), 'Vui lòng chọn ít nhất một xét nghiệm.')
  assert.equal(rxLabErrorMessage({ code: '1002', message: 'Test name required' }), 'Vui lòng nhập tên xét nghiệm.')
  assert.equal(rxLabErrorMessage({ code: '1002', message: 'Medical record id is required' }), 'Vui lòng chọn hoặc nhập mã bệnh án hợp lệ.')
  assert.equal(rxLabErrorMessage({ code: '9992', message: 'Medical record not found' }), 'Không tìm thấy bệnh án.')
  assert.equal(rxLabErrorMessage({ code: '1003', message: 'Medical record id must be a number' }), 'Mã hồ sơ bệnh án không hợp lệ.')
  assert.equal(rxLabErrorMessage({ code: '1009', message: 'Doctor not assigned' }), 'Bạn không có quyền thực hiện thao tác này.')
  assert.equal(rxLabErrorMessage({ code: '1004', message: 'Something else' }), 'Dữ liệu đầu vào chưa hợp lệ. Something else')

  for (const [code, expected] of [
    ['8001', 'Vui lòng chọn ít nhất một thuốc trong đơn.'],
    ['8002', 'Vui lòng nhập tên thuốc.'],
    ['8101', 'Vui lòng chọn ít nhất một xét nghiệm.'],
    ['8102', 'Vui lòng chọn xét nghiệm.'],
    ['3105', 'Bạn không được phân công cho bệnh án này.'],
    ['3106', 'Bạn không có quyền truy cập dữ liệu này.'],
    ['4001', 'Không tìm thấy bệnh án.'],
  ]) {
    assert.equal(rxLabErrorMessage({ code }), expected)
  }
  assert.equal(
    rxLabErrorMessage({ code: '2003', message: 'Medicine not found: Aspirin' }),
    'Không tìm thấy thuốc "Aspirin" trong danh mục hệ thống.',
  )
  assert.equal(formatLabStatusLabel('completed').label, 'Đã có kết quả')
  assert.equal(formatLabStatusLabel('HOAN_THANH').label, 'Đã có kết quả')
  assert.equal(formatLabStatusLabel('DANG_XU_LY').label, 'Đang thực hiện')
  assert.deepEqual(formatLabStatusLabel('cancelled'), { label: 'Đã hủy', tone: 'neutral', cancelled: true })
  assert.deepEqual(formatLabStatusLabel('HUY'), { label: 'Đã hủy', tone: 'neutral', cancelled: true })
})

test('doctor accesses all rx-lab views; admin denied all three; patient only lab-results; others denied', () => {
  for (const role of ['doctor', 'admin', 'patient', 'receptionist', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'prescriptions:view'), role === 'doctor')
    assert.equal(canAccess({ roles: [role] }, 'lab-requests:view'), role === 'doctor')
    assert.equal(canAccess({ roles: [role] }, 'lab-results:view'), role === 'doctor' || role === 'patient')
  }
})

test('only the currently assigned doctor on an in_progress record can prescribe or order labs', () => {
  const doctorSession = { roles: ['doctor'], userId: '12' }
  assert.deepEqual(
    evaluateRecordWriteEligibility({ status: 'in_progress', assigned_doctor_id: 12 }, doctorSession),
    { eligible: true, reason: '' },
  )
  assert.equal(
    evaluateRecordWriteEligibility({ status: 'in_progress', assigned_doctor_id: 99 }, doctorSession).eligible,
    false,
  )
  assert.equal(
    evaluateRecordWriteEligibility({ status: 'in_progress', assigned_doctor_id: null }, doctorSession).eligible,
    false,
  )
  assert.equal(
    evaluateRecordWriteEligibility({ status: 'pending', assigned_doctor_id: 12 }, doctorSession).eligible,
    false,
  )
  assert.equal(
    evaluateRecordWriteEligibility({ status: 'completed', assigned_doctor_id: 12 }, doctorSession).eligible,
    false,
  )
  assert.equal(
    evaluateRecordWriteEligibility({ status: 'in_progress', assigned_doctor_id: 12 }, { roles: ['admin'], userId: '12' }).eligible,
    false,
  )
  assert.equal(
    rxLabErrorMessage({ code: '1004', message: 'Medical record must be in progress' }),
    'Chỉ có thể kê đơn thuốc hoặc tạo yêu cầu xét nghiệm cho hồ sơ đang khám.',
  )
  assert.equal(
    rxLabErrorMessage({ code: '1009', message: 'Doctor not assigned' }),
    'Bạn không có quyền thực hiện thao tác này.',
  )
})

test('record picker formats option labels cleanly per role without MR noise', () => {
  assert.equal(
    formatRecordPickerOptionLabel({
      medical_record_id: 645,
      created_at: '2026-12-29T09:00:00+07:00',
      template_id: 'TMPL_URT_ACUTE',
      assigned_doctor_name: 'Bác sĩ 01',
      status: 'in_progress',
    }, { patientOnly: true }),
    '29/12/2026 • Mề đay Cấp tính • BS. Bác sĩ 01 • Đang khám',
  )
  assert.equal(
    formatRecordPickerOptionLabel({
      medical_record_id: 5,
      template_id: 'TMPL_URT_ACUTE',
      status: 'pending',
    }, { patientOnly: true }),
    'Mề đay Cấp tính • Chờ tiếp nhận',
  )
  assert.equal(
    formatRecordPickerOptionLabel({
      medical_record_id: 674,
      patient_name: 'Đỗ Thanh Bình 030',
      created_at: '2026-12-29T09:00:00+07:00',
      template_id: 'TMPL_URT_CHRONIC',
      status: 'in_progress',
    }, { patientOnly: false }),
    'Đỗ Thanh Bình 030 • 29/12/2026 • Mạn tính • Đang khám',
  )
})
