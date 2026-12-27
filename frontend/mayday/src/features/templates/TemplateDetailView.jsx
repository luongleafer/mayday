import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { Modal } from '../../shared/ui/Modal.jsx'
import { templateErrorMessage, templatesApi } from './api/templates.js'
import {
  FILLED_BY_LABELS,
  formatShowIfAnswer,
  isFlagTrue,
  normalizeTemplateStatus,
  parseDisplayCondition,
  QUESTION_TYPE_LABELS,
  shouldShowQuestion,
  TEMPLATE_STATUS_LABELS,
  templateStatusPillClass,
  validateQuestionForm,
  validateSectionForm,
  validateTemplateForm,
} from './model/templates.js'

function conditionToFormFields(raw) {
  const cond = parseDisplayCondition(raw)
  if (!cond) {
    return { conditionType: 'exact', showIfAnswer: '', showIfMin: '', showIfMax: '' }
  }
  if (cond.gia_tri_nho_nhat !== undefined || cond.gia_tri_lon_nhat !== undefined) {
    return {
      conditionType: 'range',
      showIfAnswer: '',
      showIfMin: cond.gia_tri_nho_nhat !== undefined ? String(cond.gia_tri_nho_nhat) : '',
      showIfMax: cond.gia_tri_lon_nhat !== undefined ? String(cond.gia_tri_lon_nhat) : '',
    }
  }
  if (cond.thuoc_tap_gia_tri) {
    return {
      conditionType: 'in',
      showIfAnswer: cond.thuoc_tap_gia_tri.join(', '),
      showIfMin: '',
      showIfMax: '',
    }
  }
  return {
    conditionType: 'exact',
    showIfAnswer: cond.gia_tri ?? '',
    showIfMin: '',
    showIfMax: '',
  }
}

function buildDisplayConditionFromForm(form) {
  if (!form.parentQuestionId) return undefined
  if (form.conditionType === 'range') {
    const cond = {}
    if (String(form.showIfMin ?? '').trim() !== '' && Number.isFinite(Number(form.showIfMin))) {
      cond.gia_tri_nho_nhat = Number(form.showIfMin)
    }
    if (String(form.showIfMax ?? '').trim() !== '' && Number.isFinite(Number(form.showIfMax))) {
      cond.gia_tri_lon_nhat = Number(form.showIfMax)
    }
    return Object.keys(cond).length > 0 ? cond : undefined
  }
  if (form.conditionType === 'in') {
    const list = String(form.showIfAnswer ?? '')
      .split(',')
      .map((s) => s.trim())
      .filter(Boolean)
    return list.length > 0 ? { thuoc_tap_gia_tri: list } : undefined
  }
  const exact = String(form.showIfAnswer ?? '').trim()
  return exact ? { gia_tri: exact } : undefined
}

export function TemplateDetailView({ session, templateId, onExpired }) {
  const [template, setTemplate] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [version, setVersion] = useState(0)
  const [selectedSectionId, setSelectedSectionId] = useState('')
  const [banner, setBanner] = useState(null)

  const [editTmplOpen, setEditTmplOpen] = useState(false)
  const [tmplForm, setTmplForm] = useState({ codeTemplate: '', name: '', description: '', version: '1', isActive: 'NHAP' })
  const [tmplInitialForm, setTmplInitialForm] = useState(null)
  const [tmplErrors, setTmplErrors] = useState({})

  const [sectionModal, setSectionModal] = useState(null) // { mode: 'create' | 'edit', section? }
  const [sectionForm, setSectionForm] = useState({ title: '', order: '1', isRequired: '0', filledBy: 'patient' })
  const [sectionErrors, setSectionErrors] = useState({})

  const [questionModal, setQuestionModal] = useState(null) // { mode: 'create' | 'edit', question? }
  const [questionForm, setQuestionForm] = useState({
    questionId: '',
    questionText: '',
    typeQuestion: 'text',
    placeholder: '',
    order: '1',
    isRequired: '0',
    parentQuestionId: '',
    conditionType: 'exact',
    showIfAnswer: '',
    showIfMin: '',
    showIfMax: '',
    helpText: '',
    allowImage: '0',
    options: [],
  })
  const [questionErrors, setQuestionErrors] = useState({})

  const [deleteConfirm, setDeleteConfirm] = useState(null) // { kind: 'section' | 'question', id, label }
  const [modalError, setModalError] = useState('')
  const [busy, setBusy] = useState(false)

  const [previewOpen, setPreviewOpen] = useState(false)
  const [previewAnswers, setPreviewAnswers] = useState({})

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    async function loadDetail() {
      setLoading(true)
      setError('')
      try {
        const data = await templatesApi.detail(templateId, {
          accessToken: session.accessToken,
          signal: controller.signal,
        })
        if (!active) return
        setTemplate(data)
        const sections = Array.isArray(data?.sections) ? data.sections : []
        setSelectedSectionId((prev) => {
          if (prev && sections.some((s) => String(s.section_id) === String(prev))) return prev
          return sections[0]?.section_id ? String(sections[0].section_id) : ''
        })
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.()
          return
        }
        setTemplate(null)
        setError(templateErrorMessage(err, 'Không thể tải cấu trúc mẫu phiếu.'))
      } finally {
        if (active) setLoading(false)
      }
    }

    loadDetail()
    return () => {
      active = false
      controller.abort()
    }
  }, [templateId, version, session.accessToken, onExpired])

  const sections = Array.isArray(template?.sections) ? template.sections : []
  const activeSection =
    sections.find((s) => String(s.section_id) === String(selectedSectionId)) || sections[0] || null
  const activeQuestions = Array.isArray(activeSection?.questions) ? activeSection.questions : []
  const allQuestions = sections.flatMap((s) => (Array.isArray(s.questions) ? s.questions : []))

  function openEditTemplate() {
    if (!template) return
    const initial = {
      codeTemplate: template.code_template || templateId,
      name: template.name || '',
      description: template.description || '',
      version: String(template.version ?? '1'),
      isActive: normalizeTemplateStatus(template.is_active),
    }
    setTmplForm(initial)
    setTmplInitialForm(initial)
    setTmplErrors({})
    setModalError('')
    setEditTmplOpen(true)
  }

  async function handleSaveTemplate(event) {
    event.preventDefault()
    setModalError('')
    const check = validateTemplateForm(tmplForm)
    if (!check.valid) {
      setTmplErrors(check.errors)
      return
    }
    setBusy(true)
    try {
      await templatesApi.update(
        template.code_template || templateId,
        {
          name: tmplForm.name,
          description: tmplForm.description,
          version: tmplForm.version,
          isActive: tmplForm.isActive,
        },
        { accessToken: session.accessToken },
      )
      setEditTmplOpen(false)
      setBanner({ tone: 'success', text: 'Đã cập nhật thông tin mẫu phiếu.' })
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setModalError(templateErrorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  function openSectionModal(mode, section = null) {
    const initial = {
      title: section?.title || '',
      order: String(section?.order ?? sections.length + 1),
      isRequired: String(section?.is_required ?? '0'),
      filledBy: section?.filled_by || 'patient',
    }
    setSectionForm(initial)
    setSectionErrors({})
    setModalError('')
    setSectionModal({ mode, section, initial })
  }

  async function handleSaveSection(event) {
    event.preventDefault()
    setModalError('')
    const check = validateSectionForm(sectionForm)
    if (!check.valid) {
      setSectionErrors(check.errors)
      return
    }
    setBusy(true)
    try {
      if (sectionModal.mode === 'create') {
        const created = await templatesApi.createSection(
          template.code_template || templateId,
          sectionForm,
          { accessToken: session.accessToken },
        )
        if (created?.section_id) setSelectedSectionId(String(created.section_id))
        setBanner({ tone: 'success', text: 'Đã thêm nội dung mới.' })
      } else {
        await templatesApi.updateSection(
          sectionModal.section.section_id,
          sectionForm,
          { accessToken: session.accessToken },
        )
        setBanner({ tone: 'success', text: 'Đã cập nhật nội dung.' })
      }
      setSectionModal(null)
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setModalError(templateErrorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  function openQuestionModal(mode, question = null) {
    const initial = {
      questionId: question?.question_id || '',
      questionText: question?.question_text || '',
      typeQuestion: question?.type_question || 'text',
      placeholder: question?.placeholder || '',
      order: String(question?.order ?? activeQuestions.length + 1),
      isRequired: isFlagTrue(question?.is_required) ? '1' : '0',
      parentQuestionId: question?.parent_question_id ? String(question.parent_question_id) : '',
      ...conditionToFormFields(question?.show_if_answer),
      helpText: question?.help_text || '',
      allowImage: isFlagTrue(question?.allow_image) ? '1' : '0',
      options: Array.isArray(question?.options)
        ? question.options.map((o, idx) => ({
            optionText: o.option_text || '',
            optionValue: o.option_value || '',
            order: String(o.order ?? idx + 1),
            triggerImageUpload: String(o.trigger_image_upload ?? '0'),
          }))
        : [],
    }
    setQuestionForm(initial)
    setQuestionErrors({})
    setModalError('')
    setQuestionModal({ mode, question, initial })
  }

  const isTmplUnchanged = Boolean(tmplInitialForm && JSON.stringify(tmplForm) === JSON.stringify(tmplInitialForm))
  const isSectionUnchanged = sectionModal?.mode === 'edit' && JSON.stringify(sectionForm) === JSON.stringify(sectionModal.initial)
  const isQuestionUnchanged = questionModal?.mode === 'edit' && JSON.stringify(questionForm) === JSON.stringify(questionModal.initial)

  async function handleSaveQuestion(event) {
    event.preventDefault()
    setModalError('')
    const check = validateQuestionForm(questionForm)
    if (!check.valid) {
      setQuestionErrors(check.errors)
      return
    }
    setBusy(true)
    const payload = {
      ...questionForm,
      showIfAnswer: buildDisplayConditionFromForm(questionForm),
    }
    try {
      if (questionModal.mode === 'create') {
        await templatesApi.createQuestion(activeSection.section_id, payload, {
          accessToken: session.accessToken,
        })
        setBanner({ tone: 'success', text: 'Đã thêm câu hỏi mới.' })
      } else {
        await templatesApi.updateQuestion(questionModal.question.question_id, payload, {
          accessToken: session.accessToken,
        })
        setBanner({ tone: 'success', text: 'Đã cập nhật câu hỏi.' })
      }
      setQuestionModal(null)
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setModalError(templateErrorMessage(err))
    } finally {
      setBusy(false)
    }
  }

  async function handleConfirmDelete() {
    if (!deleteConfirm || busy) return
    setBusy(true)
    setBanner(null)
    try {
      if (deleteConfirm.kind === 'section') {
        await templatesApi.removeSection(deleteConfirm.id, { accessToken: session.accessToken })
        setSelectedSectionId('')
        setBanner({ tone: 'success', text: 'Đã xóa nội dung.' })
      } else {
        await templatesApi.removeQuestion(deleteConfirm.id, { accessToken: session.accessToken })
        setBanner({ tone: 'success', text: 'Đã xóa câu hỏi.' })
      }
      setDeleteConfirm(null)
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setDeleteConfirm(null)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="tmpl-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <RouteLink to="/templates">Mẫu phiếu khám</RouteLink>
        <span aria-hidden="true">›</span>
        <strong>{template?.name || templateId}</strong>
      </nav>

      {loading && (
        <div className="tmpl-card">
          <p className="tmpl-muted">Đang tải cấu trúc mẫu phiếu...</p>
        </div>
      )}

      {!loading && error && (
        <div className="tmpl-card" role="alert">
          <h2>Không tìm thấy mẫu phiếu</h2>
          <p className="tmpl-muted">{error}</p>
          <div>
            <RouteLink className="button button-secondary" to="/templates">
              Quay lại danh sách mẫu
            </RouteLink>
          </div>
        </div>
      )}

      {!loading && template && (
        <>
          <header className="tmpl-heading">
            <div>
              <h1>{template.name}</h1>
              <p>Quản lý nội dung và câu hỏi thuộc mẫu phiếu.</p>
            </div>
            <div className="tmpl-row-actions">
              <button type="button" className="button button-secondary" onClick={openEditTemplate}>
                Sửa thông tin mẫu
              </button>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => {
                  setPreviewAnswers({})
                  setPreviewOpen(true)
                }}
              >
                Xem trước
              </button>
            </div>
          </header>

          {banner && (
            <div className={`tmpl-banner tmpl-banner-${banner.tone}`} role={banner.tone === 'error' ? 'alert' : 'status'}>
              <span>{banner.text}</span>
            </div>
          )}

          <div className="tmpl-summary-bar">
            <span>
              <strong>{template.code_template}</strong> &nbsp;•&nbsp; Phiên bản {template.version || '1'}
            </span>
            <span className={`tmpl-pill ${templateStatusPillClass(template.is_active)}`}>
              {TEMPLATE_STATUS_LABELS[normalizeTemplateStatus(template.is_active)] || 'Nháp'}
            </span>
          </div>

          <div className="tmpl-builder-grid">
            <aside className="tmpl-card tmpl-sections-panel">
              <div>
                <h2>Nội dung</h2>
                <p className="tmpl-card-sub">{sections.length} nội dung trong mẫu</p>
              </div>

              <div className="tmpl-sections-list">
                {sections.map((sec, idx) => {
                  const isSel = String(sec.section_id) === String(activeSection?.section_id)
                  const qCount = Array.isArray(sec.questions) ? sec.questions.length : 0
                  return (
                    <button
                      key={sec.section_id}
                      type="button"
                      className={`tmpl-section-tab ${isSel ? 'is-active' : ''}`}
                      onClick={() => setSelectedSectionId(String(sec.section_id))}
                    >
                      <div>
                        <strong>
                          {String(sec.order ?? idx + 1).padStart(2, '0')} {sec.title}
                        </strong>
                        <small>
                          {FILLED_BY_LABELS[sec.filled_by] || sec.filled_by || 'Bệnh nhân'} • {qCount} câu hỏi
                        </small>
                      </div>
                      <span aria-hidden="true">›</span>
                    </button>
                  )
                })}
              </div>

              <button type="button" className="tmpl-btn-sm" onClick={() => openSectionModal('create')}>
                Thêm nội dung
              </button>
            </aside>

            <section className="tmpl-card tmpl-questions-panel">
              {!activeSection ? (
                <div className="tmpl-empty">
                  <strong>Chưa có nội dung nào</strong>
                  <p>Hãy thêm nội dung đầu tiên để bắt đầu tạo câu hỏi.</p>
                </div>
              ) : (
                <>
                  <div className="tmpl-card-head">
                    <div>
                      <h2>{activeSection.title}</h2>
                      <p className="tmpl-card-sub">
                        Người điền: {FILLED_BY_LABELS[activeSection.filled_by] || activeSection.filled_by || 'Bệnh nhân'}
                        {activeSection.is_required === '1' || activeSection.is_required === true ? ' • Bắt buộc' : ''}
                      </p>
                    </div>
                    <div className="tmpl-row-actions">
                      <button
                        type="button"
                        className="tmpl-btn-sm"
                        onClick={() => openSectionModal('edit', activeSection)}
                      >
                        Sửa nội dung
                      </button>
                      <button
                        type="button"
                        className="tmpl-btn-sm tmpl-btn-danger"
                        onClick={() =>
                          setDeleteConfirm({
                            kind: 'section',
                            id: activeSection.section_id,
                            label: activeSection.title,
                          })
                        }
                      >
                        Xóa nội dung
                      </button>
                    </div>
                  </div>

                  {activeQuestions.length === 0 ? (
                    <div className="tmpl-empty">
                      <strong>Chưa có câu hỏi nào trong nội dung này</strong>
                      <p>Nhấn &ldquo;Thêm câu hỏi&rdquo; để thêm câu hỏi mới.</p>
                    </div>
                  ) : (
                    <div className="tmpl-questions-list">
                      {activeQuestions.map((q, idx) => (
                        <div key={q.question_id} className="tmpl-question-card">
                          <div className="tmpl-question-main">
                            <strong>
                              {String(q.order ?? idx + 1).padStart(2, '0')} {q.question_text}
                            </strong>
                            <span className="tmpl-question-meta">
                              {q.question_id}
                              {Array.isArray(q.options) && q.options.length > 0
                                ? ` • ${q.options.map((o) => o.option_text).join(' · ')}`
                                : ''}
                            </span>
                            {q.parent_question_id && (
                              <span className="tmpl-branch-tag">
                                Hiện khi {q.parent_question_id} = {formatShowIfAnswer(q.show_if_answer)}
                              </span>
                            )}
                          </div>

                          <div className="tmpl-row-actions">
                            <span className="tmpl-pill tmpl-pill-muted">
                              {QUESTION_TYPE_LABELS[q.type_question] || q.type_question}
                            </span>
                            <button
                              type="button"
                              className="tmpl-btn-sm"
                              onClick={() => openQuestionModal('edit', q)}
                            >
                              Sửa
                            </button>
                            <button
                              type="button"
                              className="tmpl-btn-sm tmpl-btn-danger"
                              onClick={() =>
                                setDeleteConfirm({
                                  kind: 'question',
                                  id: q.question_id,
                                  label: q.question_text,
                                })
                              }
                            >
                              Xóa
                            </button>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  <div>
                    <button
                      type="button"
                      className="button button-primary"
                      onClick={() => openQuestionModal('create')}
                    >
                      Thêm câu hỏi
                    </button>
                  </div>
                </>
              )}
            </section>
          </div>
        </>
      )}

      {editTmplOpen && (
        <Modal className="modal-tight" title="Sửa thông tin mẫu phiếu" onDismiss={() => !busy && setEditTmplOpen(false)}>
          <form className="tmpl-modal-form" onSubmit={handleSaveTemplate} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}
            <label className="tmpl-field">
              <span>Tên mẫu phiếu *</span>
              <input
                className="tmpl-input"
                type="text"
                value={tmplForm.name}
                onChange={(e) => setTmplForm((v) => ({ ...v, name: e.target.value }))}
              />
              {tmplErrors.name && <small className="tmpl-field-err">{tmplErrors.name}</small>}
            </label>
            <label className="tmpl-field">
              <span>Mô tả</span>
              <textarea
                className="tmpl-textarea"
                rows={2}
                value={tmplForm.description}
                onChange={(e) => setTmplForm((v) => ({ ...v, description: e.target.value }))}
              />
            </label>
            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Phiên bản</span>
                <input
                  className="tmpl-input"
                  type="number"
                  min="1"
                  step="1"
                  value={tmplForm.version}
                  onChange={(e) => setTmplForm((v) => ({ ...v, version: e.target.value }))}
                />
              </label>
              <label className="tmpl-field">
                <span>Trạng thái</span>
                <select
                  className="tmpl-select"
                  value={tmplForm.isActive}
                  onChange={(e) => setTmplForm((v) => ({ ...v, isActive: e.target.value }))}
                >
                  <option value="NHAP">Nháp</option>
                  <option value="DANG_DUNG">Đang dùng</option>
                  <option value="NGUNG_DUNG">Ngừng dùng</option>
                </select>
              </label>
            </div>
            <div className="tmpl-modal-actions">
              <button type="button" className="button button-secondary" onClick={() => setEditTmplOpen(false)}>
                Hủy
              </button>
              <button
                type="submit"
                className={`button ${isTmplUnchanged ? 'button-secondary' : 'button-primary'}`}
                disabled={busy || isTmplUnchanged}
              >
                {busy ? 'Đang lưu...' : 'Lưu thay đổi'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {sectionModal && (
        <Modal
          className="modal-tight"
          title={sectionModal.mode === 'create' ? 'Thêm nội dung' : 'Sửa thông tin nội dung'}
          onDismiss={() => !busy && setSectionModal(null)}
        >
          <form className="tmpl-modal-form" onSubmit={handleSaveSection} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}
            <label className="tmpl-field">
              <span>Tiêu đề nội dung *</span>
              <input
                className="tmpl-input"
                type="text"
                value={sectionForm.title}
                onChange={(e) => setSectionForm((v) => ({ ...v, title: e.target.value }))}
                placeholder="VD: Triệu chứng"
              />
              {sectionErrors.title && <small className="tmpl-field-err">{sectionErrors.title}</small>}
            </label>
            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Thứ tự</span>
                <input
                  className="tmpl-input"
                  type="number"
                  min="1"
                  value={sectionForm.order}
                  onChange={(e) => setSectionForm((v) => ({ ...v, order: e.target.value }))}
                />
              </label>
              <label className="tmpl-field">
                <span>Đối tượng điền</span>
                <select
                  className="tmpl-select"
                  value={sectionForm.filledBy}
                  onChange={(e) => setSectionForm((v) => ({ ...v, filledBy: e.target.value }))}
                >
                  <option value="patient">Bệnh nhân</option>
                  <option value="doctor">Bác sĩ</option>
                  <option value="docpat">Bệnh nhân &amp; Bác sĩ</option>
                </select>
              </label>
            </div>
            <label className="tmpl-check-row">
              <input
                type="checkbox"
                checked={sectionForm.isRequired === '1'}
                onChange={(e) => setSectionForm((v) => ({ ...v, isRequired: e.target.checked ? '1' : '0' }))}
              />
              <span>Bắt buộc hoàn thành nội dung này</span>
            </label>
            <div className="tmpl-modal-actions">
              <button type="button" className="button button-secondary" onClick={() => setSectionModal(null)}>
                Hủy
              </button>
              <button
                type="submit"
                className={`button ${isSectionUnchanged ? 'button-secondary' : 'button-primary'}`}
                disabled={busy || isSectionUnchanged}
              >
                {busy ? 'Đang lưu...' : 'Lưu nội dung'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {questionModal && (
        <Modal
          className="modal-tight"
          title={questionModal.mode === 'create' ? 'Thêm câu hỏi mới' : 'Chỉnh sửa câu hỏi'}
          onDismiss={() => !busy && setQuestionModal(null)}
        >
          <form className="tmpl-modal-form" onSubmit={handleSaveQuestion} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}

            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Mã câu hỏi *</span>
                <input
                  className="tmpl-input"
                  type="text"
                  disabled={questionModal.mode === 'edit'}
                  value={questionForm.questionId}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, questionId: e.target.value }))}
                  placeholder="VD: Q_ITCH"
                />
                {questionErrors.questionId && <small className="tmpl-field-err">{questionErrors.questionId}</small>}
              </label>

              <label className="tmpl-field">
                <span>Kiểu câu hỏi</span>
                <select
                  className="tmpl-select"
                  value={questionForm.typeQuestion}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, typeQuestion: e.target.value }))}
                >
                  <option value="text">Văn bản (text)</option>
                  <option value="number">Số (number)</option>
                  <option value="date">Ngày (date)</option>
                  <option value="yesno">Có / Không (yesno)</option>
                  <option value="radio">Chọn một (radio)</option>
                  <option value="checkbox">Chọn nhiều (checkbox)</option>
                </select>
              </label>
            </div>

            <label className="tmpl-field">
              <span>Nội dung câu hỏi *</span>
              <input
                className="tmpl-input"
                type="text"
                value={questionForm.questionText}
                onChange={(e) => setQuestionForm((v) => ({ ...v, questionText: e.target.value }))}
                placeholder="VD: Bạn có nổi mẩn không?"
              />
              {questionErrors.questionText && <small className="tmpl-field-err">{questionErrors.questionText}</small>}
            </label>

            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Gợi ý nhập liệu (placeholder)</span>
                <input
                  className="tmpl-input"
                  type="text"
                  value={questionForm.placeholder}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, placeholder: e.target.value }))}
                />
              </label>
              <label className="tmpl-field">
                <span>Thứ tự</span>
                <input
                  className="tmpl-input"
                  type="number"
                  min="1"
                  value={questionForm.order}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, order: e.target.value }))}
                />
              </label>
            </div>

            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Câu hỏi cha (rẽ nhánh)</span>
                <select
                  className="tmpl-select"
                  value={questionForm.parentQuestionId}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, parentQuestionId: e.target.value }))}
                >
                  <option value="">-- Không phụ thuộc --</option>
                  {allQuestions
                    .filter((q) => q.question_id !== questionForm.questionId)
                    .map((q) => (
                      <option key={q.question_id} value={q.question_id}>
                        {q.question_id} — {q.question_text}
                      </option>
                    ))}
                </select>
              </label>
              <label className="tmpl-field">
                <span>Kiểu điều kiện hiển thị</span>
                <select
                  className="tmpl-select"
                  value={questionForm.conditionType}
                  disabled={!questionForm.parentQuestionId}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, conditionType: e.target.value }))}
                >
                  <option value="exact">Bằng giá trị (gia_tri)</option>
                  <option value="in">Thuộc tập giá trị (thuoc_tap_gia_tri)</option>
                  <option value="range">Khoảng số (gia_tri_nho_nhat – gia_tri_lon_nhat)</option>
                </select>
              </label>
            </div>

            {questionForm.parentQuestionId && (
              questionForm.conditionType === 'range' ? (
                <div className="tmpl-form-grid">
                  <label className="tmpl-field">
                    <span>Giá trị nhỏ nhất</span>
                    <input
                      className="tmpl-input"
                      type="number"
                      step="any"
                      value={questionForm.showIfMin}
                      onChange={(e) => setQuestionForm((v) => ({ ...v, showIfMin: e.target.value }))}
                      placeholder="VD: 1"
                    />
                  </label>
                  <label className="tmpl-field">
                    <span>Giá trị lớn nhất</span>
                    <input
                      className="tmpl-input"
                      type="number"
                      step="any"
                      value={questionForm.showIfMax}
                      onChange={(e) => setQuestionForm((v) => ({ ...v, showIfMax: e.target.value }))}
                      placeholder="VD: 10"
                    />
                  </label>
                </div>
              ) : (
                <label className="tmpl-field">
                  <span>
                    {questionForm.conditionType === 'in'
                      ? 'Thuộc tập giá trị (phân tách bằng dấu phẩy)'
                      : 'Hiện khi đáp án là'}
                  </span>
                  <input
                    className="tmpl-input"
                    type="text"
                    value={questionForm.showIfAnswer}
                    onChange={(e) => setQuestionForm((v) => ({ ...v, showIfAnswer: e.target.value }))}
                    placeholder={questionForm.conditionType === 'in' ? 'VD: YES, MAYBE' : 'VD: YES'}
                  />
                </label>
              )
            )}

            {(questionForm.typeQuestion === 'radio' || questionForm.typeQuestion === 'checkbox') && (
              <div className="tmpl-options-box">
                <div className="tmpl-card-head">
                  <strong>Danh sách lựa chọn</strong>
                  <button
                    type="button"
                    className="tmpl-btn-sm"
                    onClick={() =>
                      setQuestionForm((v) => ({
                        ...v,
                        options: [...v.options, { optionText: '', optionValue: '' }],
                      }))
                    }
                  >
                    Thêm lựa chọn
                  </button>
                </div>
                {questionErrors.options && <small className="tmpl-field-err">{questionErrors.options}</small>}
                {questionForm.options.map((opt, idx) => (
                  <div key={idx} className="tmpl-opt-row">
                    <input
                      className="tmpl-input"
                      type="text"
                      placeholder="Tên hiển thị (VD: Có)"
                      value={opt.optionText}
                      onChange={(e) =>
                        setQuestionForm((v) => ({
                          ...v,
                          options: v.options.map((o, i) => (i === idx ? { ...o, optionText: e.target.value } : o)),
                        }))
                      }
                    />
                    <input
                      className="tmpl-input"
                      type="text"
                      placeholder="Giá trị (VD: YES)"
                      value={opt.optionValue}
                      onChange={(e) =>
                        setQuestionForm((v) => ({
                          ...v,
                          options: v.options.map((o, i) => (i === idx ? { ...o, optionValue: e.target.value } : o)),
                        }))
                      }
                    />
                    <button
                      type="button"
                      className="tmpl-btn-sm tmpl-btn-danger"
                      onClick={() =>
                        setQuestionForm((v) => ({
                          ...v,
                          options: v.options.filter((_, i) => i !== idx),
                        }))
                      }
                    >
                      ×
                    </button>
                  </div>
                ))}
              </div>
            )}

            <div className="tmpl-modal-actions">
              <button type="button" className="button button-secondary" onClick={() => setQuestionModal(null)}>
                Hủy
              </button>
              <button
                type="submit"
                className={`button ${isQuestionUnchanged ? 'button-secondary' : 'button-primary'}`}
                disabled={busy || isQuestionUnchanged}
              >
                {busy ? 'Đang lưu...' : 'Lưu câu hỏi'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {deleteConfirm && (
        <Modal
          className="modal-tight"
          title={deleteConfirm.kind === 'section' ? 'Xác nhận xóa nội dung' : 'Xác nhận xóa câu hỏi'}
          onDismiss={() => !busy && setDeleteConfirm(null)}
        >
          <div className="tmpl-modal-form">
            <p>
              Bạn có chắc muốn xóa &ldquo;{deleteConfirm.label}&rdquo;?
              {deleteConfirm.kind === 'section' ? ' Toàn bộ câu hỏi trong nội dung này cũng sẽ bị xóa.' : ''}
            </p>
            <div className="tmpl-modal-actions">
              <button type="button" className="button button-secondary" onClick={() => setDeleteConfirm(null)}>
                Hủy
              </button>
              <button type="button" className="button button-danger" disabled={busy} onClick={handleConfirmDelete}>
                {busy ? 'Đang xóa...' : 'Xác nhận xóa'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {previewOpen && (
        <Modal className="modal-tight" title={`Xem trước: ${template.name}`} onDismiss={() => setPreviewOpen(false)}>
          <div className="tmpl-preview-body">
            {sections.map((sec) => {
              const visibleQuestions = (sec.questions || []).filter((q) => shouldShowQuestion(q, previewAnswers))
              return (
                <div key={sec.section_id} className="tmpl-preview-section">
                  <h3>{sec.title}</h3>
                  {visibleQuestions.map((q) => (
                    <div key={q.question_id} className="tmpl-preview-q">
                      <label>{q.question_text}</label>
                      {q.type_question === 'radio' && Array.isArray(q.options) ? (
                        <div className="tmpl-preview-opts">
                          {q.options.map((opt) => (
                            <label key={opt.id || opt.option_value} className="tmpl-check-row">
                              <input
                                type="radio"
                                name={`prev-${q.question_id}`}
                                checked={previewAnswers[q.question_id] === opt.option_value}
                                onChange={() =>
                                  setPreviewAnswers((prev) => ({ ...prev, [q.question_id]: opt.option_value }))
                                }
                              />
                              <span>{opt.option_text}</span>
                            </label>
                          ))}
                        </div>
                      ) : q.type_question === 'checkbox' && Array.isArray(q.options) ? (
                        <div className="tmpl-preview-opts">
                          {q.options.map((opt) => {
                            const curr = Array.isArray(previewAnswers[q.question_id])
                              ? previewAnswers[q.question_id]
                              : []
                            const checked = curr.includes(opt.option_value)
                            return (
                              <label key={opt.id || opt.option_value} className="tmpl-check-row">
                                <input
                                  type="checkbox"
                                  checked={checked}
                                  onChange={(e) => {
                                    const next = e.target.checked
                                      ? [...curr, opt.option_value]
                                      : curr.filter((v) => v !== opt.option_value)
                                    setPreviewAnswers((prev) => ({ ...prev, [q.question_id]: next }))
                                  }}
                                />
                                <span>{opt.option_text}</span>
                              </label>
                            )
                          })}
                        </div>
                      ) : q.type_question === 'yesno' ? (
                        <div className="tmpl-preview-opts">
                          {[
                            { value: 'YES', label: 'Có' },
                            { value: 'NO', label: 'Không' },
                          ].map((opt) => (
                            <label key={opt.value} className="tmpl-check-row">
                              <input
                                type="radio"
                                name={`prev-${q.question_id}`}
                                checked={previewAnswers[q.question_id] === opt.value}
                                onChange={() =>
                                  setPreviewAnswers((prev) => ({ ...prev, [q.question_id]: opt.value }))
                                }
                              />
                              <span>{opt.label}</span>
                            </label>
                          ))}
                        </div>
                      ) : (
                        <input
                          className="tmpl-input"
                          type={q.type_question === 'number' ? 'number' : q.type_question === 'date' ? 'date' : 'text'}
                          placeholder={q.placeholder || 'Nhập câu trả lời...'}
                          value={previewAnswers[q.question_id] || ''}
                          onChange={(e) =>
                            setPreviewAnswers((prev) => ({ ...prev, [q.question_id]: e.target.value }))
                          }
                        />
                      )}
                    </div>
                  ))}
                </div>
              )
            })}
            <div className="tmpl-modal-actions">
              <button type="button" className="button button-primary" onClick={() => setPreviewOpen(false)}>
                Đóng xem trước
              </button>
            </div>
          </div>
        </Modal>
      )}
    </div>
  )
}
