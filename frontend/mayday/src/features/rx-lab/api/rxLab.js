import { apiRequest } from '../../../shared/api/http.js'

function cleanText(value) {
  return typeof value === 'string' ? value.trim() : ''
}

export const rxLabApi = {
  // rx01: POST /api/v1/prescriptions
  createPrescription(accessToken, { medicalRecordId, note, items }, signal) {
    return apiRequest('/v1/prescriptions', {
      method: 'POST',
      accessToken,
      signal,
      successCodes: ['1000', '1001'],
      body: {
        medical_record_id: String(medicalRecordId ?? '').trim(),
        note: cleanText(note),
        items: (Array.isArray(items) ? items : []).map((item) => ({
          medicine_name: cleanText(item?.medicineName ?? item?.medicine_name),
          dosage: cleanText(item?.dosage),
          frequency: cleanText(item?.frequency),
          duration: cleanText(item?.duration),
          instruction: cleanText(item?.instruction),
        })),
      },
    })
  },

  // lab01: POST /api/v1/lab-requests
  createLabRequest(accessToken, { medicalRecordId, note, items }, signal) {
    return apiRequest('/v1/lab-requests', {
      method: 'POST',
      accessToken,
      signal,
      successCodes: ['1000', '1001'],
      body: {
        medical_record_id: String(medicalRecordId ?? '').trim(),
        note: cleanText(note),
        items: (Array.isArray(items) ? items : []).map((item) => ({
          test_name: cleanText(item?.testName ?? item?.test_name),
          test_code: cleanText(item?.testCode ?? item?.test_code),
          description: cleanText(item?.description),
        })),
      },
    })
  },

  getMedicineCatalog(_id, options) {
    return apiRequest('/v1/medicines', options)
  },

  getLabCatalog(_id, options) {
    return apiRequest('/v1/labs', options)
  },

  // lab02: GET /api/v1/lab-results/:recordId
  getLabResults(accessToken, recordId, signal) {
    const cleanId = encodeURIComponent(String(recordId ?? '').trim())
    return apiRequest(`/v1/lab-results/${cleanId}`, {
      method: 'GET',
      accessToken,
      signal,
      successCodes: ['1000'],
    })
  },
}

export function rxLabErrorMessage(err, fallback = 'Không thể thực hiện thao tác. Vui lòng thử lại.') {
  const code = String(err?.code ?? '')
  const msg = String(err?.message ?? '')

  if (code === '1002' && /medicines list cannot be empty/i.test(msg)) {
    return 'Vui lòng chọn ít nhất một thuốc trong đơn.'
  }
  if (code === '1002' && /medicine name is required/i.test(msg)) {
    return 'Vui lòng nhập tên thuốc.'
  }
  if (code === '1002' && /lab tests list cannot be empty/i.test(msg)) {
    return 'Vui lòng chọn ít nhất một xét nghiệm.'
  }
  if (code === '1002' && /test name required/i.test(msg)) {
    return 'Vui lòng nhập tên xét nghiệm.'
  }
  if (code === '1002' && /medical record id is required/i.test(msg)) {
    return 'Vui lòng chọn hoặc nhập mã bệnh án hợp lệ.'
  }
  if (code === '9992' || /medical record not found/i.test(msg)) {
    return 'Không tìm thấy bệnh án.'
  }
  if (code === '1003') {
    return 'Mã hồ sơ bệnh án không hợp lệ.'
  }
  if (/medicine not found:\s*(.+)/i.test(msg)) {
    const match = msg.match(/medicine not found:\s*(.+)/i)
    return `Không tìm thấy thuốc "${match[1].trim()}" trong danh mục hệ thống.`
  }
  if (code === '1004' && /in progress/i.test(msg)) {
    return 'Chỉ có thể kê đơn thuốc hoặc tạo yêu cầu xét nghiệm cho hồ sơ đang khám.'
  }
  // Legacy codes kept harmless for older responses; current backend uses 1009.
  if (code === '3105') {
    return 'Bạn không được phân công cho bệnh án này.'
  }
  if (code === '3106') {
    return 'Bạn không có quyền truy cập dữ liệu này.'
  }
  if (code === '1009' || /doctor not assigned|cannot access another/i.test(msg) || err?.status === 403) {
    return 'Bạn không có quyền thực hiện thao tác này.'
  }
  if (code === '1004') {
    return msg ? `Dữ liệu đầu vào chưa hợp lệ. ${msg}` : 'Dữ liệu đầu vào chưa hợp lệ.'
  }
  if (code === '8001') return 'Vui lòng chọn ít nhất một thuốc trong đơn.'
  if (code === '8002') return 'Vui lòng nhập tên thuốc.'
  if (code === '8101') return 'Vui lòng chọn ít nhất một xét nghiệm.'
  if (code === '8102') return 'Vui lòng chọn xét nghiệm.'
  if (code === '4001' || code === '2004') return 'Không tìm thấy bệnh án.'
  if (code === '3101') return 'Bạn không có quyền thực hiện thao tác này.'
  if (code === '2001' || code === '2002' || code === '2003') {
    return msg || 'Dữ liệu đầu vào chưa hợp lệ.'
  }
  return msg || fallback
}
