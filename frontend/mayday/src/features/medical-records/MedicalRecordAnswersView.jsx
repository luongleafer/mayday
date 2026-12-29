import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { EntityStatus } from '../../shared/ui/EntityStatus.jsx'
import { InlineNotice } from '../../shared/ui/InlineNotice.jsx'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import {
  buildTemplateQuestionMap,
  canEditAnswers,
  formatQuestionLabel,
  formatRecordCode,
  getStatusMeta,
  getTemplateDisplayName,
  groupAnswersByVersionPrefix,
  isPatientOnly,
  normalizeAnswersResponse,
  sortAnswersByVersionPrefix,
} from './model/medicalRecords.js'
import { QUESTION_DESCRIPTIONS } from './model/questionDescriptions.js'

export function MedicalRecordAnswersView({
  session,
  recordId,
  scope,
  onExpired,
  api = medicalRecordsApi,
  questionDescriptions = QUESTION_DESCRIPTIONS,
}) {
  const patientSelf = scope === 'patient' || isPatientOnly(session)
  const [version, setVersion] = useState(0)
  const [state, setState] = useState({
    status: 'loading',
    record: null,
    summary: null,
    rows: [],
    error: null,
  })
  const [draftValues, setDraftValues] = useState({})
  const [initialDraftValues, setInitialDraftValues] = useState({})
  const [fillingEmpty, setFillingEmpty] = useState(false)
  const [newQuestionId, setNewQuestionId] = useState('')
  const [newAnswerText, setNewAnswerText] = useState('')
  const [saving, setSaving] = useState(false)
  const [banner, setBanner] = useState(null)
  const [lockedByServer, setLockedByServer] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    Promise.all([
      api.detail(recordId, { accessToken: session.accessToken, signal: controller.signal }),
      api.summary(recordId, { accessToken: session.accessToken, signal: controller.signal }).catch(() => null),
      api.getAnswers(recordId, { accessToken: session.accessToken, signal: controller.signal }),
    ])
      .then(async ([record, summary, recordAnswers]) => {
        if (!active) return
        const sessionId = patientSelf ? null : recordAnswers?.session_id
        const rawAnswers = sessionId
          ? await api.getSessionAnswers(sessionId, { accessToken: session.accessToken, signal: controller.signal })
          : recordAnswers
        if (!active) return
        const normalized = normalizeAnswersResponse(rawAnswers, questionDescriptions)
        const questionMetadata = new Map((rawAnswers?.answers ?? []).map((row) => [row.question_id, row]))

        let templateMap = new Map()
        if (patientSelf && record?.template_id) {
          try {
            const tpl = await api.getTemplateDetail(record.template_id, {
              accessToken: session.accessToken,
              signal: controller.signal,
            })
            templateMap = buildTemplateQuestionMap(tpl, questionDescriptions)
          } catch {
            // Template detail endpoint is optional; continue with answers returned by medrec08.
          }
        }
        if (!active) return

        const existingByQid = new Map(normalized.items.map((item) => [item.question_id, item]))
        const mergedRows = []

        // First include template questions (if template metadata is available)
        for (const [qid, tplQ] of templateMap.entries()) {
          const existing = existingByQid.get(qid)
          mergedRows.push({
            question_id: qid,
            question_text: tplQ.question_text,
            question_option_id: existing?.question_option_id ?? null,
            options: tplQ.options,
            answer_text: existing?.answer_text ?? '',
          })
          existingByQid.delete(qid)
        }

        // Then include any remaining existing answers returned by medrec08
        for (const item of existingByQid.values()) {
          mergedRows.push({
            question_id: item.question_id,
            question_text: item.question_text,
            question_option_id: item.question_option_id ?? null,
            options: questionMetadata.get(item.question_id)?.options ?? [],
            type: questionMetadata.get(item.question_id)?.type_question,
            answer_text: item.answer_text ?? '',
          })
        }

        const sortedRows = sortAnswersByVersionPrefix(mergedRows)

        const initialDraft = {}
        for (const row of sortedRows) {
          initialDraft[row.question_id] = row.answer_text
        }

        setDraftValues(initialDraft)
        setInitialDraftValues(initialDraft)
        setState({
          status: 'success',
          record,
          summary,
          rows: sortedRows,
          sessionId,
          serverEditable: rawAnswers?.editable,
          hasSavedAnswers: normalized.items.length > 0,
          error: null,
        })
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setState({ status: 'error', record: null, summary: null, rows: [], error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [recordId, version, session.accessToken, onExpired, api, questionDescriptions, patientSelf])

  const recordCode = formatRecordCode(recordId)
  const listPath = patientSelf ? '/my-medical-record' : '/medical-records'
  const detailPath = patientSelf ? `/my-medical-record/${recordId}` : `/medical-records/${recordId}`

  function handleAddQuestionRow() {
    const qid = newQuestionId.trim()
    if (!qid) return
    if (state.rows.some((r) => r.question_id === qid)) {
      setDraftValues((current) => ({ ...current, [qid]: newAnswerText }))
      setNewQuestionId('')
      setNewAnswerText('')
      return
    }
    const nextRow = {
      question_id: qid,
      question_text: formatQuestionLabel(qid, '', questionDescriptions),
      question_option_id: null,
      options: [],
      answer_text: newAnswerText,
    }
    setState((current) => ({
      ...current,
      rows: sortAnswersByVersionPrefix([...current.rows, nextRow]),
    }))
    setDraftValues((current) => ({ ...current, [qid]: newAnswerText }))
    setNewQuestionId('')
    setNewAnswerText('')
  }

  async function handleSave(event) {
    event.preventDefault()
    if (saving) return

    const payload = state.rows
      .filter((row) => patientSelf || draftValues[row.question_id] !== initialDraftValues[row.question_id])
      .map((row) => {
        const text = String(draftValues[row.question_id] ?? '').trim()
        const matchedOption = (row.options ?? []).find(
          (opt) => String(opt.option_value) === text || String(opt.option_text) === text,
        )
        return {
          question_id: row.question_id,
          question_option_id: matchedOption?.id ?? row.question_option_id ?? null,
          answer_text: text,
          answer_value: null,
        }
      })
      .filter((item) => item.question_id)

    if (payload.length === 0) {
      setBanner({ tone: 'error', text: 'Vui lòng nhập ít nhất một câu trả lời trước khi lưu.' })
      return
    }

    setSaving(true)
    setBanner(null)
    try {
      if (patientSelf) {
        await api.updateAnswers(recordId, payload, { accessToken: session.accessToken })
      } else {
        await api.updateSessionAnswers(state.sessionId, payload, { accessToken: session.accessToken })
      }
      setFillingEmpty(false)
      setBanner({
        tone: 'success',
        text: 'Đã lưu câu trả lời. Mỗi câu hỏi đang hiển thị một câu trả lời hiện tại.',
      })
      setInitialDraftValues({ ...draftValues })
      setVersion((v) => v + 1)
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      if (String(error.code) === '4003' || error.status === 409 && String(error.code) === '1010') {
        setLockedByServer(true)
      }
      setBanner({ tone: 'error', text: medicalRecordErrorMessage(error, { recordCode }) })
    } finally {
      setSaving(false)
    }
  }

  if (state.status === 'loading') {
    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="status">
          <p>Đang tải phiếu trả lời cho bệnh án {recordCode}…</p>
        </section>
      </div>
    )
  }

  if (state.status === 'error') {
    const code = String(state.error?.code ?? '')
    const isForbidden = code === '3106' || state.error?.status === 403
    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="alert">
          <h2>{isForbidden ? 'Bạn chỉ có thể xem hồ sơ của mình' : 'Không thể tải phiếu trả lời'}</h2>
          <p>{medicalRecordErrorMessage(state.error, { recordCode })}</p>
          <RouteLink className="button button-primary" to={listPath}>
            {patientSelf ? 'Về bệnh án của tôi' : 'Về danh sách'}
          </RouteLink>
        </section>
      </div>
    )
  }

  const { record, summary, rows, hasSavedAnswers } = state
  const status = String(record?.status ?? summary?.status ?? '').toLowerCase()
  const statusMeta = getStatusMeta(status)
  const patientName = summary?.patient_name
    || record?.patient_name
    || (record?.patient_id ? `Bệnh nhân #${record.patient_id}` : 'Bệnh nhân')
  const doctorName = record?.assigned_doctor_name
    || (record?.assigned_doctor_id ? `Bác sĩ #${record.assigned_doctor_id}` : '')

  const editable = !lockedByServer && canEditAnswers(session, status) && state.serverEditable !== false
    && (patientSelf || Boolean(state.sessionId))
  const isCompleted = lockedByServer || status === 'completed'
  const changed = JSON.stringify(draftValues) !== JSON.stringify(initialDraftValues)
  const filled = rows.filter((row) => String(draftValues[row.question_id] ?? '').trim()).length

  let infoNotice = 'Phiếu trả lời đang ở chế độ chỉ đọc.'
  if (isCompleted) {
    infoNotice = 'Bệnh án đã chốt. Phiếu trả lời ở chế độ chỉ đọc.'
  } else if (patientSelf && editable) {
    infoNotice = 'Bạn có thể cập nhật phiếu của mình trước khi bác sĩ tiếp nhận.'
  } else if (!patientSelf && editable) {
    infoNotice = 'Bác sĩ phụ trách có thể cập nhật phiếu trong khi khám.'
  } else if (!patientSelf && status === 'pending') {
    infoNotice = 'Bệnh án đang chờ tiếp nhận. Tiếp nhận bệnh án để chỉnh sửa phiếu trong khi khám.'
  }

  const showEmptyPrompt = !hasSavedAnswers && !fillingEmpty && rows.length === 0
  const answerGroups = groupAnswersByVersionPrefix(rows)
  const hasPrefixedGroups = answerGroups.some((group) => group.prefix !== '')

  function renderAnswerField(row, index) {
    return (
      <div key={row.question_id} className="mr-answer-field">
        <label htmlFor={`answer-${row.question_id}`}>
          {index + 1}. {formatQuestionLabel(row.question_id, row.question_text, questionDescriptions)}
        </label>
        {editable ? (
          row.options?.length > 0 && row.type !== 'checkbox' ? (
            <select
              id={`answer-${row.question_id}`}
              className="text-input"
              value={draftValues[row.question_id] ?? ''}
              disabled={saving}
              onChange={(event) =>
                setDraftValues((current) => ({ ...current, [row.question_id]: event.target.value }))
              }
            >
              <option value="">Chọn câu trả lời</option>
              {row.options.map((opt) => (
                <option key={opt.id ?? opt.option_value} value={opt.option_value}>
                  {opt.option_text}
                </option>
              ))}
            </select>
          ) : (
            <input
              id={`answer-${row.question_id}`}
              className="text-input"
              type="text"
              placeholder={row.type === 'checkbox' ? row.options.map((opt) => opt.option_value).join(', ') : 'Nhập câu trả lời…'}
              value={draftValues[row.question_id] ?? ''}
              disabled={saving}
              onChange={(event) =>
                setDraftValues((current) => ({ ...current, [row.question_id]: event.target.value }))
              }
            />
          )
        ) : (
          <div className="mr-answer-box">
            {draftValues[row.question_id] || '—'}
          </div>
        )}
      </div>
    )
  }

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>{patientSelf ? 'Hồ sơ của tôi' : 'Bệnh nhân & bệnh án'}</span>
        <span aria-hidden="true">›</span>
        <RouteLink to={listPath}>{patientSelf ? 'Bệnh án của tôi' : 'Bệnh án'}</RouteLink>
        <span aria-hidden="true">›</span>
        <strong>Phiếu trả lời</strong>
      </nav>

      <header className="mr-heading">
        <div>
          <h1>Phiếu trả lời</h1>
          <p>
            {[patientName, recordCode, statusMeta.label, status === 'in_progress' ? doctorName : '']
              .filter(Boolean)
              .join(' • ')}
          </p>
        </div>
      </header>

      <div className="entity-state-summary" aria-live="polite">
        <div className="entity-state-row">
          <EntityStatus tone={editable ? 'info' : 'neutral'}>{editable ? 'Có thể chỉnh sửa' : 'Chỉ đọc'}</EntityStatus>
          <EntityStatus tone={saving ? 'info' : changed ? 'warning' : hasSavedAnswers ? 'success' : 'neutral'}>
            {saving ? 'Đang lưu' : changed ? 'Có thay đổi chưa lưu' : hasSavedAnswers ? 'Đã lưu trên hệ thống' : 'Chưa có câu trả lời đã lưu'}
          </EntityStatus>
        </div>
        <small>{filled}/{rows.length} mục có câu trả lời</small>
      </div>
      <InlineNotice title={isCompleted ? 'Phiếu trả lời đã khóa' : 'Quyền cập nhật phiếu'}
        tone={isCompleted ? 'warning' : 'info'}>{infoNotice}</InlineNotice>
      {banner && <InlineNotice title={banner.tone === 'error' ? 'Chưa lưu được thay đổi' : 'Kết quả lưu phiếu'}
        tone={banner.tone || 'info'} onDismiss={() => setBanner(null)}>{banner.text}</InlineNotice>}

      {showEmptyPrompt ? (
        <section className="mr-card mr-state-card">
          <h2>Chưa có câu trả lời</h2>
          <p>Bạn chưa điền phiếu của bệnh án {recordCode}.</p>
          <div className="mr-empty-actions">
            {editable && (
              <button
                className="button button-primary"
                type="button"
                onClick={() => setFillingEmpty(true)}
              >
                Điền phiếu
              </button>
            )}
            <RouteLink className="button button-secondary" to={detailPath}>
              Về chi tiết
            </RouteLink>
          </div>
        </section>
      ) : (
        <form onSubmit={handleSave}>
          <section className="mr-card mr-answers-card">
            <h2>{getTemplateDisplayName(record?.template_id)}</h2>

            {rows.length > 0 ? (
              hasPrefixedGroups ? (
                <div className="mr-answer-groups">
                  {answerGroups.map((group) => (
                    <section key={group.key} className="mr-answer-group">
                      <header className="mr-answer-group-header">
                        <h3>{group.title}</h3>
                        <span className="mr-answer-group-count">{group.items.length} mục</span>
                      </header>
                      <div className="mr-answers-list">
                        {group.items.map((row, index) => renderAnswerField(row, index))}
                      </div>
                    </section>
                  ))}
                </div>
              ) : (
                <div className="mr-answers-list">
                  {rows.map((row, index) => renderAnswerField(row, index))}
                </div>
              )
            ) : (
              <p className="mr-muted">Chưa có câu hỏi nào trong phiếu. Bạn có thể thêm câu trả lời theo mã câu hỏi bên dưới.</p>
            )}

            {editable && (
              <div className="mr-add-answer-row">
                <input
                  className="text-input"
                  type="text"
                  placeholder="Mã câu hỏi (VD: duration_weeks)"
                  value={newQuestionId}
                  disabled={saving}
                  onChange={(event) => setNewQuestionId(event.target.value)}
                />
                <input
                  className="text-input"
                  type="text"
                  placeholder="Nội dung câu trả lời"
                  value={newAnswerText}
                  disabled={saving}
                  onChange={(event) => setNewAnswerText(event.target.value)}
                />
                <button
                  className="button button-secondary"
                  type="button"
                  disabled={saving || !newQuestionId.trim()}
                  onClick={handleAddQuestionRow}
                >
                  Thêm mục
                </button>
              </div>
            )}
          </section>

          <div className="mr-form-actions">
            <RouteLink className="button button-secondary" to={detailPath}>
              Về chi tiết
            </RouteLink>
            {editable && (() => {
              const isUnchanged = !changed
              return (
                <button
                  className={`button ${isUnchanged ? 'button-secondary' : 'button-primary'}`}
                  type="submit"
                  disabled={saving || isUnchanged}
                >
                  {saving ? 'Đang lưu…' : 'Lưu câu trả lời'}
                </button>
              )
            })()}
          </div>
        </form>
      )}
    </div>
  )
}
