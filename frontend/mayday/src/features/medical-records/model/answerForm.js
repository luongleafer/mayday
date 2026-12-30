import { formatQuestionLabel, formatDateOnly } from './medicalRecords.js'

export const hasAnswer = value => value !== null && value !== undefined && value !== '' && (!Array.isArray(value) || value.length > 0)

export function readAnswerForm(raw) {
  if (!raw || !Array.isArray(raw.answers)) throw new Error('Chưa đọc được cấu trúc phiếu trả lời từ máy chủ.')
  const rows = raw.answers.map(item => {
    if (item.question_id == null) throw new Error('Phiếu thiếu thông tin câu hỏi. Vui lòng tải lại.')
    const value = item.answer_value ?? item.answer_text ?? null
    return {
      ...item, key: String(item.question_id), value,
      question_text: item.question_text || formatQuestionLabel(item.question_code || item.question_id),
      type_question: item.type_question || (typeof value === 'boolean' ? 'yesno' : typeof value === 'number' ? 'number' : 'text'),
      options: item.options || [],
    }
  })
  return { templateId: raw.template_id, editable: raw.editable === true, rows, preVisit: raw.pre_visit_form ? readAnswerForm(raw.pre_visit_form) : null }
}

export function formatAnswer(row, value = row.value) {
  if (!hasAnswer(value)) return 'Chưa trả lời'
  if (typeof value === 'boolean') return value ? 'Có' : 'Không'
  if (row.type_question === 'date') return formatDateOnly(value)
  const option = code => row.options.find(item => String(item.option_value) === String(code))?.option_text || String(code)
  return Array.isArray(value) ? value.map(option).join(', ') : option(value)
}

export function answerPayload(form, values, initial) {
  const answers = []
  for (const row of form.rows) {
    const value = values[row.key]
    if (JSON.stringify(value) === JSON.stringify(initial[row.key])) continue
    let typed = value
    if (!hasAnswer(value)) typed = null
    else if (row.type_question === 'number') {
      typed = Number(value)
      if (!Number.isFinite(typed)) throw new Error(`Vui lòng nhập số hợp lệ: ${row.question_text}`)
    } else if (row.type_question === 'yesno') {
      if (![true, false, 'true', 'false'].includes(value)) throw new Error(`Vui lòng chọn Có hoặc Không: ${row.question_text}`)
      typed = value === true || value === 'true'
    } else if (row.type_question === 'checkbox') {
      if (!Array.isArray(value)) throw new Error(`Vui lòng chọn các mục: ${row.question_text}`)
    } else if (row.type_question === 'date' && !/^\d{4}-\d{2}-\d{2}$/.test(String(value))) {
      throw new Error(`Vui lòng nhập ngày hợp lệ: ${row.question_text}`)
    }
    if (JSON.stringify(typed) === JSON.stringify(initial[row.key])) continue
    answers.push({ question_id: row.question_id, answer_value: typed })
  }
  return { ...(form.templateId != null ? { template_id: form.templateId } : {}), answers }
}

export function hasDraftChanges(form, values, initial) {
  try { return answerPayload(form, values, initial).answers.length > 0 } catch { return true }
}

export function answerSaveError(error, form) {
  if (error.status === 409) return 'Phiếu đã khóa hoặc mẫu đã thay đổi. Nội dung đang nhập được giữ lại; tải lại để kiểm tra phiên bản mới.'
  if (error.status === 403) return 'Bạn không có quyền cập nhật phiếu này. Nội dung đang nhập được giữ lại.'
  const match = String(error.message || '').match(/Invalid answer for\s+([^\s]+)/i)
  const row = match && form.rows.find(item => String(item.question_code || item.question_id) === match[1])
  if (row) return `Câu “${row.question_text}” có giá trị chưa hợp lệ. Vui lòng kiểm tra lại.`
  if (String(error.code) === '1003') return 'Định dạng câu trả lời chưa hợp lệ. Vui lòng kiểm tra nội dung đã nhập.'
  return error.status ? 'Chưa lưu được phiếu. Nội dung đang nhập được giữ lại; vui lòng kiểm tra và thử lại.' : error.message || 'Không kết nối được máy chủ. Vui lòng thử lại.'
}
