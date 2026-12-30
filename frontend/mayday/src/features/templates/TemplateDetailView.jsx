import { RequiredMark } from '../../shared/ui/RequiredMark.jsx'
import { NumberInput } from '../../shared/ui/NumberInput.jsx'
import { useEffect, useState } from 'react'
import { getRouteState, navigate } from '../../app/navigation.js'
import { RouteLink } from '../../app/RouteLink.jsx'
import { Modal } from '../../shared/ui/Modal.jsx'
import { templateErrorMessage, templatesApi } from './api/templates.js'
import {
  canManageTemplate,
  FILLED_BY_LABELS,
  formatDisplayCondition,
  isSystemSharedTemplate,
  isTemplateActive,
  isTemplateDraft,
  templateShareScope,
  templateShareScopeLabel,
  templateShareScopeTone,
  templateStatus,
  QUESTION_TYPE_LABELS,
  shouldShowQuestion,
  templateStatusLabel,
  templateStatusTone,
  validateQuestionForm,
  validateSectionForm,
  validateTemplateForm,
  templateEditChanges,
} from './model/templates.js'

export function TemplateDetailView({ session, templateId, onExpired }) {
  const [template, setTemplate] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [version, setVersion] = useState(0)
  const [selectedSectionId, setSelectedSectionId] = useState('')
  const [banner, setBanner] = useState(() => getRouteState()?.flash || null)

  const [editTmplOpen, setEditTmplOpen] = useState(false)
  const [tmplForm, setTmplForm] = useState({ codeTemplate: '', name: '', description: '', version: '1', isActive: 'NHAP', phamViChiaSe: '' })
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
    order: '1',
    isRequired: '0',
    parentQuestionId: '',
    showIfAnswer: '',
    unit: '',
    minValue: '',
    maxValue: '',
    helpText: '',
    allowImage: '0',
    options: [],
  })
  const [questionErrors, setQuestionErrors] = useState({})

  const [deleteConfirm, setDeleteConfirm] = useState(null) // { kind: 'section' | 'question', id, label, childCount? }
  const [modalError, setModalError] = useState('')
  const [busy, setBusy] = useState(false)

  const [previewOpen, setPreviewOpen] = useState(false)
  const [previewAnswers, setPreviewAnswers] = useState({})
  const [publishConfirmOpen, setPublishConfirmOpen] = useState(false)
  const [stopConfirmOpen, setStopConfirmOpen] = useState(false)
  const [shareConfirmOpen, setShareConfirmOpen] = useState(false)
  const [deleteTemplateConfirmOpen, setDeleteTemplateConfirmOpen] = useState(false)
  const [newVersionModal, setNewVersionModal] = useState(null)
  const [newVersionConfirm, setNewVersionConfirm] = useState(null)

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
  const canManage = canManageTemplate(template, session)
  const isDraft = isTemplateDraft(template)
  const canEditSections = canManage && isDraft
  const activeSection =
    sections.find((s) => String(s.section_id) === String(selectedSectionId)) || sections[0] || null
  const activeQuestions = Array.isArray(activeSection?.questions) ? activeSection.questions : []
  const allQuestions = sections.flatMap((s) => (Array.isArray(s.questions) ? s.questions : []))

  function openEditTemplate() {
    if (!template || !canEditSections) return
    const initial = {
      codeTemplate: template.code_template || templateId,
      name: template.name || '',
      description: template.description || '',
      version: String(template.version || '1'),
      isActive: templateStatus(template) || 'NHAP',
      phamViChiaSe: templateShareScope(template),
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
    const normalizedForm = {
      ...tmplForm,
      codeTemplate: String(tmplForm.codeTemplate ?? '').trim().toUpperCase(),
    }
    const check = validateTemplateForm(normalizedForm)
    if (!check.valid) {
      setTmplErrors(check.errors)
      return
    }
    setBusy(true)
    try {
      await templatesApi.update(
        template.id ?? templateId,
        templateEditChanges(normalizedForm, tmplInitialForm),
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
    if (!canEditSections) {
      setBanner({
        tone: 'error',
        text: 'Chỉ tác giả mới được thêm, sửa hoặc xóa nội dung khi mẫu phiếu đang ở trạng thái Bản nháp.',
      })
      return
    }
    const isReq = section?.is_required === true || section?.is_required === '1' || section?.is_required === 1
    const initial = {
      title: section?.title || '',
      order: String(section?.order ?? sections.length + 1),
      isRequired: isReq ? '1' : '0',
      filledBy: section?.filled_by === 'patdoc' ? 'docpat' : section?.filled_by || 'patient',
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
          template.id ?? templateId,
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
    if (!canEditSections) {
      setBanner({
        tone: 'error',
        text: 'Chỉ tác giả mới được thêm hoặc sửa câu hỏi khi mẫu phiếu đang ở trạng thái Bản nháp.',
      })
      return
    }
    const isReq = question?.is_required === true || question?.is_required === '1' || question?.is_required === 1
    const initial = {
      questionId: question?.question_code || (question?.question_id !== undefined ? String(question.question_id) : ''),
      questionText: question?.question_text || '',
      typeQuestion: question?.type_question || 'text',
      order: String(question?.order ?? activeQuestions.length + 1),
      isRequired: isReq ? '1' : '0',
      parentQuestionId: question?.parent_question_id !== undefined && question?.parent_question_id !== null
        ? String(question.parent_question_id)
        : '',
      showIfAnswer: formatDisplayCondition(question?.show_if_answer),
      unit: question?.unit || '',
      minValue: question?.min_value !== undefined && question?.min_value !== null ? String(question.min_value) : '',
      maxValue: question?.max_value !== undefined && question?.max_value !== null ? String(question.max_value) : '',
      helpText: question?.help_text || '',
      allowImage: String(question?.allow_image ?? '0'),
      options: Array.isArray(question?.options)
        ? question.options.map((o) => ({
          id: o.id,
          optionText: o.option_text || '',
          optionValue: o.option_value || '',
        }))
        : [],
    }
    setQuestionForm(initial)
    setQuestionErrors({})
    setModalError('')
    setQuestionModal({ mode, question, initial })
  }

  const isAdmin = (session?.roles ?? []).includes('admin')
  const isSystemTemplate = isSystemSharedTemplate(template)
  const isTmplUnchanged = Boolean(tmplInitialForm && JSON.stringify(tmplForm) === JSON.stringify(tmplInitialForm))
  const canEditIdentity = canEditSections && Number(tmplInitialForm?.version || 1) === 1
  const canEditShareScope = canEditSections && Boolean(tmplInitialForm?.phamViChiaSe) && (!isSystemTemplate || isAdmin)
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
    try {
      if (questionModal.mode === 'create') {
        await templatesApi.createQuestion(activeSection.section_id, questionForm, {
          accessToken: session.accessToken,
        })
        setBanner({ tone: 'success', text: 'Đã thêm câu hỏi mới.' })
      } else {
        await templatesApi.updateQuestion(questionModal.question.question_id, questionForm, {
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

  async function handlePublishTemplate() {
    if (!template || busy) return
    setBusy(true)
    setBanner(null)
    try {
      await templatesApi.publish(template.id ?? templateId, { accessToken: session.accessToken })
      setPublishConfirmOpen(false)
      setBanner({ tone: 'success', text: 'Đã phát hành mẫu phiếu.' })
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setPublishConfirmOpen(false)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  async function handleStopTemplate() {
    if (!template || busy) return
    setBusy(true)
    setBanner(null)
    try {
      await templatesApi.update(template.id ?? templateId, { isActive: 'NGUNG_DUNG' }, { accessToken: session.accessToken })
      setStopConfirmOpen(false)
      setBanner({ tone: 'success', text: 'Đã ngừng dùng mẫu phiếu.' })
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setStopConfirmOpen(false)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  async function handleToggleShareScope() {
    if (!template || busy) return
    const currentScope = templateShareScope(template) || 'RIENG_TU'
    const nextScope = currentScope === 'CONG_KHAI' ? 'RIENG_TU' : 'CONG_KHAI'
    setBusy(true)
    setBanner(null)
    try {
      await templatesApi.update(
        template.id ?? templateId,
        { phamViChiaSe: nextScope },
        { accessToken: session.accessToken },
      )
      setShareConfirmOpen(false)
      setBanner({
        tone: 'success',
        text: nextScope === 'CONG_KHAI'
          ? 'Đã chuyển mẫu phiếu sang chế độ Công khai.'
          : 'Đã chuyển mẫu phiếu về chế độ Riêng tư.',
      })
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setShareConfirmOpen(false)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  async function handleOpenNewVersion() {
    if (!template || busy) return
    setBusy(true)
    setBanner(null)
    try {
      const info = await templatesApi.nextVersionInfo(template.id ?? templateId, {
        accessToken: session.accessToken,
      })
      const sourceVersion = Number(info?.source_version ?? template.version ?? 1)
      const targetVersion = Number(info?.target_version ?? sourceVersion + 1)
      const latestVersion = Number(info?.latest_version ?? sourceVersion)
      const nextVersion = Number(info?.next_version ?? latestVersion + 1)
      if (info?.target_version_exists) {
        setNewVersionConfirm({
          sourceVersion,
          targetVersion,
          latestVersion,
          nextVersion,
        })
        return
      }
      setModalError('')
      setNewVersionModal({
        version: String(targetVersion),
        description: template.description || '',
        phamViChiaSe: templateShareScope(template) || 'RIENG_TU',
      })
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  async function handleCreateNewVersionFromModal(event) {
    event.preventDefault()
    if (!template || !newVersionModal || busy) return
    setModalError('')
    setBusy(true)
    try {
      const created = await templatesApi.createNewVersion(
        template.id ?? templateId,
        {
          description: newVersionModal.description,
          version: newVersionModal.version,
          phamViChiaSe: newVersionModal.phamViChiaSe,
        },
        { accessToken: session.accessToken },
      )
      setNewVersionModal(null)
      const successText = `Đã tạo phiên bản ${newVersionModal.version} của mẫu phiếu ${template.name}.`
      setBanner({ tone: 'success', text: successText })
      if (created?.id) {
        navigate(`/templates/${encodeURIComponent(created.id)}`, {
          flash: { tone: 'success', text: successText },
        })
      } else {
        setVersion((v) => v + 1)
      }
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

  async function handleConfirmNextVersion() {
    if (!template || !newVersionConfirm || busy) return
    setBusy(true)
    setBanner(null)
    try {
      const created = await templatesApi.createNewVersion(
        template.id ?? templateId,
        {
          description: template.description || '',
          version: String(newVersionConfirm.nextVersion),
          phamViChiaSe: templateShareScope(template) || 'RIENG_TU',
        },
        { accessToken: session.accessToken },
      )
      setNewVersionConfirm(null)
      const successText = `Đã tạo phiên bản ${newVersionConfirm.nextVersion} của mẫu phiếu ${template.name}.`
      setBanner({ tone: 'success', text: successText })
      if (created?.id) {
        navigate(`/templates/${encodeURIComponent(created.id)}`, {
          flash: { tone: 'success', text: successText },
        })
      } else {
        setVersion((v) => v + 1)
      }
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setNewVersionConfirm(null)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setBusy(false)
    }
  }

  async function handleDeleteTemplate() {
    if (!template || busy) return
    setBusy(true)
    setBanner(null)
    try {
      await templatesApi.remove(template.id ?? templateId, { accessToken: session.accessToken })
      setDeleteTemplateConfirmOpen(false)
      navigate('/templates')
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setDeleteTemplateConfirmOpen(false)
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
              Quay lại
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
              <RouteLink className="button button-secondary" to="/templates">
                Quay lại
              </RouteLink>
              {canEditSections && (
                <>
                  <button type="button" className="button button-primary" onClick={() => setPublishConfirmOpen(true)}>
                    Phát hành
                  </button>
                  <button type="button" className="button button-secondary" onClick={openEditTemplate}>
                    Sửa thông tin mẫu
                  </button>
                  <button type="button" className="button button-danger" onClick={() => setDeleteTemplateConfirmOpen(true)}>
                    Xóa mẫu
                  </button>
                </>
              )}
              {canManage && !isDraft && isTemplateActive(template) && (!isSystemTemplate || isAdmin) && (
                <button type="button" className="button button-secondary" disabled={busy} onClick={() => setShareConfirmOpen(true)}>
                  {templateShareScope(template) === 'CONG_KHAI' ? 'Chuyển về Riêng tư' : 'Chuyển sang Công khai'}
                </button>
              )}
              {canManage && !isDraft && isTemplateActive(template) && (
                <button type="button" className="button button-secondary" disabled={busy} onClick={() => setStopConfirmOpen(true)}>
                  Ngừng dùng
                </button>
              )}
              {canManage && !isDraft && !isSystemTemplate && (isTemplateActive(template) || templateStatus(template) === 'NGUNG_DUNG') && (
                <button type="button" className="button button-primary" disabled={busy} onClick={handleOpenNewVersion}>
                  Tạo phiên bản mới
                </button>
              )}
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
            <div className="tmpl-row-actions">
              {!canManage && (
                <span className="tmpl-pill tmpl-pill-muted">Chỉ xem</span>
              )}
              {templateShareScope(template) && (
                <span className={`tmpl-pill tmpl-pill-${templateShareScopeTone(template)}`}>
                  {templateShareScopeLabel(template)}
                </span>
              )}
              <span className={`tmpl-pill tmpl-pill-${templateStatusTone(template)}`}>
                {templateStatusLabel(template)}
              </span>
            </div>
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

              {canManage && (
                <button
                  type="button"
                  className="tmpl-btn-sm"
                  disabled={!canEditSections}
                  title={
                    !canEditSections
                      ? 'Chỉ được thêm nội dung khi mẫu phiếu đang ở trạng thái Bản nháp'
                      : undefined
                  }
                  onClick={() => openSectionModal('create')}
                >
                  Thêm nội dung
                </button>
              )}
            </aside>

            <section className="tmpl-card tmpl-questions-panel">
              {!activeSection ? (
                <div className="tmpl-empty">
                  <strong>Chưa có nội dung nào</strong>
                  <p>
                    {canEditSections
                      ? 'Hãy thêm nội dung đầu tiên để bắt đầu tạo câu hỏi.'
                      : 'Mẫu phiếu này chưa có nội dung.'}
                  </p>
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
                    {canManage && (
                      <div className="tmpl-row-actions">
                        <button
                          type="button"
                          className="tmpl-btn-sm"
                          disabled={!canEditSections}
                          title={
                            !canEditSections
                              ? 'Chỉ được sửa hoặc xóa nội dung khi mẫu phiếu đang ở trạng thái Bản nháp'
                              : undefined
                          }
                          onClick={() => openSectionModal('edit', activeSection)}
                        >
                          Sửa nội dung
                        </button>
                        <button
                          type="button"
                          className="tmpl-btn-sm tmpl-btn-danger"
                          disabled={!canEditSections}
                          title={
                            !canEditSections
                              ? 'Chỉ được sửa hoặc xóa nội dung khi mẫu phiếu đang ở trạng thái Bản nháp'
                              : undefined
                          }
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
                    )}
                  </div>

                  {activeQuestions.length === 0 ? (
                    <div className="tmpl-empty">
                      <strong>Chưa có câu hỏi nào trong nội dung này</strong>
                      <p>
                        {canEditSections
                          ? 'Nhấn "Thêm câu hỏi" để thêm câu hỏi mới.'
                          : 'Nội dung này chưa có câu hỏi.'}
                      </p>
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
                              {q.question_code || q.question_id}
                              {q.type_question === 'number' && (q.unit || q.min_value != null || q.max_value != null)
                                ? ` • ${[
                                  q.unit ? `Đơn vị: ${q.unit}` : '',
                                  q.min_value != null || q.max_value != null
                                    ? `Khoảng: ${q.min_value ?? '…'}–${q.max_value ?? '…'}`
                                    : '',
                                ].filter(Boolean).join(' · ')}`
                                : ''}
                              {Array.isArray(q.options) && q.options.length > 0
                                ? ` • ${q.options.map((o) => o.option_text).join(' · ')}`
                                : ''}
                            </span>
                            {q.parent_question_id && (
                              <span className="tmpl-branch-tag">
                                Hiện khi #{q.parent_question_id} = {formatDisplayCondition(q.show_if_answer) || 'được trả lời'}
                              </span>
                            )}
                          </div>

                          <div className="tmpl-row-actions">
                            <span className="tmpl-pill tmpl-pill-muted">
                              {QUESTION_TYPE_LABELS[q.type_question] || q.type_question}
                            </span>
                            {canManage && (
                              <>
                                <button
                                  type="button"
                                  className="tmpl-icon-btn"
                                  aria-label={`Sửa ${q.question_text}`}
                                  disabled={!canEditSections}
                                  title={
                                    !canEditSections
                                      ? 'Chỉ được sửa câu hỏi khi mẫu phiếu đang ở trạng thái Bản nháp'
                                      : 'Sửa'
                                  }
                                  onClick={() => openQuestionModal('edit', q)}
                                >
                                  <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                                    <path d="M12 20h9" />
                                    <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
                                  </svg>
                                </button>
                                <button
                                  type="button"
                                  className="tmpl-icon-btn tmpl-icon-btn-danger"
                                  aria-label={`Xóa ${q.question_text}`}
                                  disabled={!canEditSections}
                                  title={
                                    !canEditSections
                                      ? 'Chỉ được xóa câu hỏi khi mẫu phiếu đang ở trạng thái Bản nháp'
                                      : 'Xóa'
                                  }
                                  onClick={() => {
                                    const childCount = allQuestions.filter(
                                      (item) => String(item.parent_question_id) === String(q.question_id),
                                    ).length
                                    setDeleteConfirm({
                                      kind: 'question',
                                      id: q.question_id,
                                      label: q.question_text,
                                      childCount,
                                    })
                                  }}
                                >
                                  <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                                    <path d="M3 6h18" />
                                    <path d="M8 6V4h8v2" />
                                    <path d="M19 6l-1 14H6L5 6" />
                                  </svg>
                                </button>
                              </>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  {canManage && (
                    <div>
                      <button
                        type="button"
                        className="button button-primary"
                        disabled={!canEditSections}
                        title={
                          !canEditSections
                            ? 'Chỉ được thêm câu hỏi khi mẫu phiếu đang ở trạng thái Bản nháp'
                            : undefined
                        }
                        onClick={() => openQuestionModal('create')}
                      >
                        Thêm câu hỏi
                      </button>
                    </div>
                  )}
                </>
              )}
            </section>
          </div>
        </>
      )}

      {editTmplOpen && (
        <Modal className="tmpl-modal" title="Sửa thông tin mẫu phiếu" onDismiss={() => !busy && setEditTmplOpen(false)}>
          <form className="tmpl-modal-form" onSubmit={handleSaveTemplate} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}
            <label className="tmpl-field">
              <span>Mã định danh mẫu <RequiredMark /></span>
              <input
                className="tmpl-input"
                type="text"
                value={tmplForm.codeTemplate}
                disabled={!canEditIdentity || busy}
                onChange={(e) => setTmplForm((v) => ({ ...v, codeTemplate: e.target.value.toUpperCase() }))}
              />
              {tmplErrors.codeTemplate && <small className="tmpl-field-err">{tmplErrors.codeTemplate}</small>}
            </label>
            <label className="tmpl-field">
              <span>Tên mẫu phiếu <RequiredMark /></span>
              <input
                className="tmpl-input"
                type="text"
                value={tmplForm.name}
                disabled={!canEditIdentity || busy}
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
                disabled={!canEditSections || busy}
                onChange={(e) => setTmplForm((v) => ({ ...v, description: e.target.value }))}
              />
            </label>
            <div className={tmplInitialForm?.phamViChiaSe ? 'tmpl-two-cols' : undefined}>
              <label className="tmpl-field">
                <span>Phiên bản</span>
                <NumberInput
                  className="tmpl-input"
                  type="number"
                  min="1"
                  value={tmplForm.version}
                  disabled
                  onChange={(e) => setTmplForm((v) => ({ ...v, version: e.target.value }))}
                />
              </label>
              {Boolean(tmplInitialForm?.phamViChiaSe) && (
                <label className="tmpl-field">
                  <span>Chế độ</span>
                  <select
                    className="tmpl-select"
                    value={tmplForm.phamViChiaSe || 'RIENG_TU'}
                    disabled={!canEditShareScope || busy}
                    onChange={(e) => setTmplForm((v) => ({ ...v, phamViChiaSe: e.target.value }))}
                  >
                    <option value="RIENG_TU">Riêng tư</option>
                    <option value="CONG_KHAI">Công khai</option>
                  </select>
                </label>
              )}
            </div>
            {isSystemTemplate && !isAdmin && canEditSections && (
              <small className="tmpl-form-hint">
                Mẫu dùng chung của hệ thống mặc định là Công khai; chỉ quản trị viên mới có quyền đổi về Riêng tư.
              </small>
            )}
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
          className="tmpl-modal"
          title={sectionModal.mode === 'create' ? 'Thêm nội dung' : 'Sửa thông tin nội dung'}
          onDismiss={() => !busy && setSectionModal(null)}
        >
          <form className="tmpl-modal-form" onSubmit={handleSaveSection} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}
            <label className="tmpl-field">
              <span>Tiêu đề nội dung <RequiredMark /></span>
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
                <NumberInput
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
          className="tmpl-modal"
          title={questionModal.mode === 'create' ? 'Thêm câu hỏi mới' : 'Chỉnh sửa câu hỏi'}
          onDismiss={() => !busy && setQuestionModal(null)}
        >
          <form className="tmpl-modal-form" onSubmit={handleSaveQuestion} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}

            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Mã câu hỏi <RequiredMark /></span>
                <input
                  className="tmpl-input"
                  type="text"
                  disabled={questionModal.mode === 'edit'}
                  value={questionForm.questionId}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, questionId: e.target.value.toUpperCase() }))}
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
                  <option value="date">Ngày tháng (date)</option>
                  <option value="yesno">Có / Không (yesno)</option>
                  <option value="radio">Chọn một (radio)</option>
                  <option value="checkbox">Chọn nhiều (checkbox)</option>
                </select>
              </label>
            </div>

            <label className="tmpl-field">
              <span>Nội dung câu hỏi <RequiredMark /></span>
              <input
                className="tmpl-input"
                type="text"
                value={questionForm.questionText}
                onChange={(e) => setQuestionForm((v) => ({ ...v, questionText: e.target.value }))}
                placeholder="VD: Bạn có nổi mẩn không?"
              />
              {questionErrors.questionText && <small className="tmpl-field-err">{questionErrors.questionText}</small>}
            </label>

            <div className={questionForm.typeQuestion === 'number' ? 'tmpl-two-cols' : undefined}>
              <label className="tmpl-field">
                <span>Thứ tự</span>
                <NumberInput
                  className="tmpl-input"
                  type="number"
                  min="1"
                  value={questionForm.order}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, order: e.target.value }))}
                />
              </label>
              {questionForm.typeQuestion === 'number' && (
                <label className="tmpl-field">
                  <span>Đơn vị</span>
                  <input
                    className="tmpl-input"
                    type="text"
                    value={questionForm.unit}
                    onChange={(e) => setQuestionForm((v) => ({ ...v, unit: e.target.value }))}
                    placeholder="VD: điểm, ngày, mmHg"
                  />
                </label>
              )}
            </div>

            {questionForm.typeQuestion === 'number' && (
              <div className="tmpl-two-cols">
                <label className="tmpl-field">
                  <span>Giá trị nhỏ nhất</span>
                  <NumberInput
                    className="tmpl-input"
                    type="number"
                    step="any"
                    value={questionForm.minValue}
                    onChange={(e) => setQuestionForm((v) => ({ ...v, minValue: e.target.value }))}
                    placeholder="VD: 0"
                  />
                  {questionErrors.minValue && <small className="tmpl-field-err">{questionErrors.minValue}</small>}
                </label>
                <label className="tmpl-field">
                  <span>Giá trị lớn nhất</span>
                  <NumberInput
                    className="tmpl-input"
                    type="number"
                    step="any"
                    value={questionForm.maxValue}
                    onChange={(e) => setQuestionForm((v) => ({ ...v, maxValue: e.target.value }))}
                    placeholder="VD: 10"
                  />
                  {questionErrors.maxValue && <small className="tmpl-field-err">{questionErrors.maxValue}</small>}
                </label>
              </div>
            )}

            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Câu hỏi cha (rẽ nhánh)</span>
                <select
                  className="tmpl-select"
                  value={questionForm.parentQuestionId}
                  onChange={(e) => {
                    const nextParent = e.target.value
                    setQuestionForm((v) => ({
                      ...v,
                      parentQuestionId: nextParent,
                      showIfAnswer: nextParent ? v.showIfAnswer : '',
                    }))
                  }}
                >
                  <option value="">-- Không phụ thuộc --</option>
                  {allQuestions
                    .filter((q) => String(q.question_id) !== String(questionModal?.question?.question_id ?? ''))
                    .map((q) => (
                      <option key={q.question_id} value={String(q.question_id)}>
                        {q.question_code || q.question_id} — {q.question_text}
                      </option>
                    ))}
                </select>
              </label>
              <label className="tmpl-field">
                <span>Hiện khi đáp án là</span>
                <input
                  className="tmpl-input"
                  type="text"
                  disabled={!questionForm.parentQuestionId}
                  value={questionForm.showIfAnswer}
                  onChange={(e) => setQuestionForm((v) => ({ ...v, showIfAnswer: e.target.value }))}
                  placeholder={questionForm.parentQuestionId ? 'VD: YES' : 'Chọn câu hỏi cha trước'}
                />
              </label>
            </div>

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
          className="tmpl-modal"
          title={deleteConfirm.kind === 'section' ? 'Xác nhận xóa nội dung' : 'Xác nhận xóa câu hỏi'}
          onDismiss={() => !busy && setDeleteConfirm(null)}
        >
          <div className="tmpl-modal-form">
            <p>
              Bạn có chắc muốn xóa &ldquo;{deleteConfirm.label}&rdquo;?
              {deleteConfirm.kind === 'section'
                ? ' Toàn bộ câu hỏi trong nội dung này cũng sẽ bị xóa.'
                : deleteConfirm.childCount > 0
                  ? ` Lưu ý: Câu hỏi này đang có ${deleteConfirm.childCount} câu hỏi phụ thuộc (rẽ nhánh) cũng sẽ bị xóa theo.`
                  : ''}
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

      {publishConfirmOpen && (
        <Modal className="tmpl-modal" title="Phát hành mẫu phiếu" onDismiss={() => !busy && setPublishConfirmOpen(false)}>
          <div className="tmpl-modal-form">
            <p>Sau khi phát hành, nội dung mẫu sẽ được khóa. Mẫu cần có câu hỏi trước khi phát hành.</p>
            <strong>{template.name}</strong>
            <div className="tmpl-modal-actions">
              <button className="button button-secondary" type="button" disabled={busy} onClick={() => setPublishConfirmOpen(false)}>
                Hủy
              </button>
              <button className="button button-primary" type="button" disabled={busy} onClick={handlePublishTemplate}>
                {busy ? 'Đang xử lý…' : 'Xác nhận'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {stopConfirmOpen && (
        <Modal className="tmpl-modal" title="Ngừng dùng mẫu phiếu" onDismiss={() => !busy && setStopConfirmOpen(false)}>
          <div className="tmpl-modal-form">
            <p>Mẫu sẽ không được dùng cho hồ sơ mới. Dữ liệu đã ghi nhận vẫn được giữ lại.</p>
            <strong>{template.name}</strong>
            <div className="tmpl-modal-actions">
              <button className="button button-secondary" type="button" disabled={busy} onClick={() => setStopConfirmOpen(false)}>
                Hủy
              </button>
              <button className="button button-primary" type="button" disabled={busy} onClick={handleStopTemplate}>
                {busy ? 'Đang xử lý…' : 'Xác nhận'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {shareConfirmOpen && (
        <Modal className="tmpl-modal" title="Đổi chế độ chia sẻ mẫu phiếu" onDismiss={() => !busy && setShareConfirmOpen(false)}>
          <div className="tmpl-modal-form">
            <p>
              {templateShareScope(template) === 'CONG_KHAI'
                ? 'Chuyển về Riêng tư chỉ cho phép tác giả sử dụng mẫu này cho hồ sơ mới; các hồ sơ đã tạo trước đó vẫn giữ nguyên.'
                : 'Chuyển sang Công khai cho phép các bác sĩ khác sử dụng mẫu này khi tạo phiên khám.'}
            </p>
            <strong>{template.name}</strong>
            <div className="tmpl-modal-actions">
              <button className="button button-secondary" type="button" disabled={busy} onClick={() => setShareConfirmOpen(false)}>
                Hủy
              </button>
              <button className="button button-primary" type="button" disabled={busy} onClick={handleToggleShareScope}>
                {busy ? 'Đang xử lý…' : 'Xác nhận'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {newVersionModal && (
        <Modal className="tmpl-modal" title="Tạo mẫu phiếu khám mới" onDismiss={() => !busy && setNewVersionModal(null)}>
          <form className="tmpl-modal-form" onSubmit={handleCreateNewVersionFromModal} noValidate>
            {modalError && <div className="tmpl-banner tmpl-banner-error">{modalError}</div>}
            <label className="tmpl-field">
              <span>Mã định danh mẫu <RequiredMark /></span>
              <input className="tmpl-input" type="text" value={template.code_template} disabled />
            </label>
            <label className="tmpl-field">
              <span>Tên mẫu phiếu <RequiredMark /></span>
              <input className="tmpl-input" type="text" value={template.name} disabled />
            </label>
            <label className="tmpl-field">
              <span>Mô tả</span>
              <textarea
                className="tmpl-textarea"
                rows={2}
                value={newVersionModal.description}
                disabled={busy}
                onChange={(e) => setNewVersionModal((v) => ({ ...v, description: e.target.value }))}
                placeholder="Mô tả mục đích sử dụng mẫu phiếu"
              />
            </label>
            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Phiên bản</span>
                <NumberInput className="tmpl-input" type="number" min="1" value={newVersionModal.version} disabled />
              </label>
              <label className="tmpl-field">
                <span>Chế độ</span>
                <select
                  className="tmpl-select"
                  value={newVersionModal.phamViChiaSe || 'RIENG_TU'}
                  disabled={busy}
                  onChange={(e) => setNewVersionModal((v) => ({ ...v, phamViChiaSe: e.target.value }))}
                >
                  <option value="RIENG_TU">Riêng tư</option>
                  <option value="CONG_KHAI">Công khai</option>
                </select>
              </label>
            </div>
            <small className="tmpl-form-hint">
              Phiên bản mới sẽ sao chép toàn bộ nội dung và câu hỏi từ phiên bản nguồn ở trạng thái Bản nháp.
            </small>
            <div className="tmpl-modal-actions">
              <button type="button" className="button button-secondary" disabled={busy} onClick={() => setNewVersionModal(null)}>
                Hủy
              </button>
              <button type="submit" className="button button-primary" disabled={busy}>
                {busy ? 'Đang tạo...' : 'Tạo mẫu phiếu'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {newVersionConfirm && (
        <Modal className="tmpl-modal" title="Xác nhận tạo phiên bản mới" onDismiss={() => !busy && setNewVersionConfirm(null)}>
          <div className="tmpl-modal-form">
            <p>
              Phiên bản {newVersionConfirm.targetVersion} của mẫu{' '}
              <strong>{template.code_template}</strong> đã tồn tại trước đó. Phiên bản mới nhất hiện đang tồn tại của mẫu này là phiên bản{' '}
              <strong>{newVersionConfirm.latestVersion}</strong>.
            </p>
            <p>
              Bạn có muốn tạo mẫu phiên bản <strong>{newVersionConfirm.nextVersion}</strong> (số kế tiếp của phiên mới nhất) không?
            </p>
            <div className="tmpl-modal-actions">
              <button type="button" className="button button-secondary" disabled={busy} onClick={() => setNewVersionConfirm(null)}>
                Hủy
              </button>
              <button type="button" className="button button-primary" disabled={busy} onClick={handleConfirmNextVersion}>
                {busy ? 'Đang tạo...' : 'Tạo mẫu phiếu'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {deleteTemplateConfirmOpen && (
        <Modal className="tmpl-modal" title="Xác nhận xóa mẫu phiếu" onDismiss={() => !busy && setDeleteTemplateConfirmOpen(false)}>
          <div className="tmpl-modal-form">
            <p>
              Bạn có chắc muốn xóa mẫu phiếu <strong>{template.name}</strong> ({template.code_template})?
              Toàn bộ nội dung và câu hỏi bên trong sẽ bị xóa.
            </p>
            <div className="tmpl-modal-actions">
              <button className="button button-secondary" type="button" disabled={busy} onClick={() => setDeleteTemplateConfirmOpen(false)}>
                Hủy
              </button>
              <button className="button button-danger" type="button" disabled={busy} onClick={handleDeleteTemplate}>
                {busy ? 'Đang xóa...' : 'Xóa mẫu phiếu'}
              </button>
            </div>
          </div>
        </Modal>
      )}

      {previewOpen && (
        <Modal className="tmpl-modal" title={`Xem trước: ${template.name}`} onDismiss={() => setPreviewOpen(false)}>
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
                          {['YES', 'NO'].map((val) => (
                            <label key={val} className="tmpl-check-row">
                              <input
                                type="radio"
                                name={`prev-${q.question_id}`}
                                checked={previewAnswers[q.question_id] === val}
                                onChange={() =>
                                  setPreviewAnswers((prev) => ({ ...prev, [q.question_id]: val }))
                                }
                              />
                              <span>{val === 'YES' ? 'Có' : 'Không'}</span>
                            </label>
                          ))}
                        </div>
                      ) : (
                        <NumberInput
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
