export const answered = value => value !== null && value !== undefined && value !== '' && (!Array.isArray(value) || value.length > 0)

export function missingRequiredQuestions(questions, answers) {
  return visibleQuestions(questions, answers).filter(q => q.is_required && !answered(answers[q.question_id])).map(q => q.question_id)
}

export function visibleQuestions(questions, answers) {
  const byId = new Map(questions.map(q => [String(q.question_id), q]))
  function visible(q, path = new Set()) {
    if (!q.parent_question_id) return true
    if (path.has(String(q.question_id))) return false
    const parent = byId.get(String(q.parent_question_id))
    const next = new Set(path).add(String(q.question_id))
    if (!parent || !visible(parent, next)) return false
    const value = answers[parent.question_id]
    if (!answered(value)) return false
    let rule = q.show_if_answer
    if (typeof rule === 'string') { try { rule = JSON.parse(rule) } catch { return false } }
    if (!rule) return true
    const values = Array.isArray(value) ? value : [value]
    if (rule.gia_tri != null && !values.some(v => String(v) === String(rule.gia_tri))) return false
    if (Array.isArray(rule.thuoc_tap_gia_tri) && !values.some(v => rule.thuoc_tap_gia_tri.some(r => String(r) === String(v)))) return false
    if (rule.gia_tri_nho_nhat != null && (!Number.isFinite(Number(value)) || Number(value) < Number(rule.gia_tri_nho_nhat))) return false
    if (rule.gia_tri_lon_nhat != null && (!Number.isFinite(Number(value)) || Number(value) > Number(rule.gia_tri_lon_nhat))) return false
    return true
  }
  return questions.filter(q => visible(q))
}

export function classificationPayload(questions, answers, templateId, patientId) {
  if (!templateId) throw new Error('Thiếu mã mẫu phân loại. Vui lòng tải lại câu hỏi.')
  const result = []
  for (const q of visibleQuestions(questions, answers)) {
    const value = answers[q.question_id]
    if (!answered(value)) {
      if (q.is_required) throw new Error(`Vui lòng trả lời: ${q.question_text}`)
      continue
    }
    let typed
    if (q.type_question === 'number') {
      typed = Number(value)
      if (!Number.isFinite(typed) || (q.min_value != null && typed < Number(q.min_value)) || (q.max_value != null && typed > Number(q.max_value))) throw new Error(`Giá trị ngoài giới hạn: ${q.question_text}`)
    } else if (q.type_question === 'yesno') {
      if (![true, false, 'true', 'false'].includes(value)) throw new Error(`Vui lòng chọn Có hoặc Không: ${q.question_text}`)
      typed = value === true || value === 'true'
    } else if (q.type_question === 'checkbox') typed = Array.isArray(value) ? value : [value]
    else typed = String(value).trim()
    result.push({ question_id: q.question_id, option_value: typed })
  }
  return { classification_template_id: templateId, answers: result, ...(patientId ? { patient_id: patientId } : {}) }
}
