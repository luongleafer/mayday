import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getRouteState, navigate } from '../../app/navigation.js'
import { patientsApi, patientErrorMessage } from '../patients/api/patients.js'
import { MatchText } from '../../shared/ui/MatchText.jsx'
import { formatPatientCode, formatPhoneDisplay } from '../patients/model/patients.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import {
  extractTemplatePreviewItems,
  extractUnansweredQuestionIds,
  formatRecordCode,
  getTemplateDisplayName,
  isPatientOnly,
} from './model/medicalRecords.js'

export function CreateMedicalRecordView({
  session,
  patientId: routePatientId,
  scope,
  onExpired,
  api = medicalRecordsApi,
  patientApi = patientsApi,
}) {
  const patientSelf = scope === 'patient' || isPatientOnly(session)
  const routeState = getRouteState()
  const initialPatient = patientSelf
    ? {
        user_id: session.userId,
        full_name: session.user?.full_name || 'Bệnh nhân',
        phone: session.user?.phone || '',
      }
    : routeState?.patient && String(routeState.patient.user_id) === String(routePatientId)
      ? routeState.patient
      : routePatientId
        ? { user_id: routePatientId, full_name: '', phone: '' }
        : null

  const [selectedPatient, setSelectedPatient] = useState(initialPatient)
  const [patientSearch, setPatientSearch] = useState('')
  const [patientResults, setPatientResults] = useState([])
  const [patientSearchStatus, setPatientSearchStatus] = useState('idle')
  const [patientSearchError, setPatientSearchError] = useState('')

  const [step, setStep] = useState(1)
  const [questionsState, setQuestionsState] = useState({ status: 'loading', items: [], error: null })
  const [selectedAnswers, setSelectedAnswers] = useState({})
  const [missingIds, setMissingIds] = useState([])
  const [stepError, setStepError] = useState('')
  const [classifying, setClassifying] = useState(false)
  const [classifyResult, setClassifyResult] = useState(null)
  const [templateUnavailable, setTemplateUnavailable] = useState(false)
  const [creating, setCreating] = useState(false)

  // Fetch patient info if staff navigated directly via URL without history state
  useEffect(() => {
    if (patientSelf || !routePatientId || selectedPatient?.full_name) return
    const controller = new AbortController()
    patientApi.search({ page: 1, limit: 50 }, { accessToken: session.accessToken, signal: controller.signal })
      .then(({ items }) => {
        const match = items.find((item) => String(item.user_id) === String(routePatientId))
        if (match) setSelectedPatient(match)
      })
      .catch(() => {})
    return () => controller.abort()
  }, [patientSelf, routePatientId, selectedPatient?.full_name, session.accessToken, patientApi])

  // Load classification questions (medrec01)
  useEffect(() => {
    const controller = new AbortController()
    let active = true
    api.getClassifyQuestions({ accessToken: session.accessToken, signal: controller.signal })
      .then((data) => {
        if (!active) return
        setQuestionsState({ status: 'success', items: Array.isArray(data) ? data : [], error: null })
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setQuestionsState({ status: 'error', items: [], error })
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [session.accessToken, onExpired, api])

  const [resultQuery, setResultQuery] = useState('')

  async function handlePatientLookup(event) {
    event.preventDefault()
    setPatientSearchStatus('loading')
    setPatientSearchError('')
    try {
      const { items } = await patientApi.search(
        { keyword: patientSearch, page: 1, limit: 10 },
        { accessToken: session.accessToken },
      )
      setPatientResults(items)
      setResultQuery(patientSearch)
      setPatientSearchStatus('success')
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setPatientSearchError(patientErrorMessage(error))
      setPatientSearchStatus('error')
    }
  }

  function handleSelectOption(questionId, optionValue) {
    setSelectedAnswers((current) => ({ ...current, [questionId]: optionValue }))
    setMissingIds((current) => current.filter((id) => id !== questionId))
    setStepError('')
  }

  function handleToggleOption(questionId, optionValue) {
    setSelectedAnswers((current) => {
      const selected = Array.isArray(current[questionId]) ? current[questionId] : []
      const next = selected.includes(optionValue)
        ? selected.filter((value) => value !== optionValue)
        : [...selected, optionValue]
      return { ...current, [questionId]: next }
    })
    setMissingIds((current) => current.filter((id) => id !== questionId))
    setStepError('')
  }

  async function handleClassifySubmit(event) {
    event.preventDefault()
    if (classifying) return
    const questions = questionsState.items
    const missing = extractUnansweredQuestionIds(questions, selectedAnswers)
    if (missing.length > 0) {
      setMissingIds(missing)
      setStepError('Vui lòng trả lời đầy đủ các câu hỏi.')
      return
    }

    setClassifying(true)
    setStepError('')
    setTemplateUnavailable(false)

    try {
      const answersPayload = questions
        .filter((q) => selectedAnswers[q.question_id] !== undefined
          && selectedAnswers[q.question_id] !== null
          && (Array.isArray(selectedAnswers[q.question_id])
            ? selectedAnswers[q.question_id].length > 0
            : String(selectedAnswers[q.question_id]).trim() !== ''))
        .map((q) => q.type_question === 'checkbox'
          ? { question_id: q.question_id, answer_value: selectedAnswers[q.question_id] }
          : q.options?.length
            ? { question_id: q.question_id, option_value: String(selectedAnswers[q.question_id]) }
            : { question_id: q.question_id, answer_value: selectedAnswers[q.question_id] })
      const data = await api.classify(answersPayload, {
        accessToken: session.accessToken,
        patientId: selectedPatient?.user_id,
      })
      setClassifyResult(data)
      setStep(2)
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setStepError(medicalRecordErrorMessage(error))
      if (String(error.code) === '4006') {
        setMissingIds(extractUnansweredQuestionIds(questions, selectedAnswers))
      }
    } finally {
      setClassifying(false)
    }
  }

  async function handleCreateRecord() {
    if (creating || !classifyResult?.template_id) return
    setCreating(true)
    setStepError('')
    setTemplateUnavailable(false)

    try {
      const questions = questionsState.items
      const initialAnswers = questions
        .filter((q) => selectedAnswers[q.question_id] !== undefined
          && selectedAnswers[q.question_id] !== null
          && (Array.isArray(selectedAnswers[q.question_id])
            ? selectedAnswers[q.question_id].length > 0
            : String(selectedAnswers[q.question_id]).trim() !== ''))
        .map((q) => {
          const chosenValue = selectedAnswers[q.question_id]
          const chosenOption = (q.options ?? []).find((opt) => String(opt.option_value) === String(chosenValue))
          return {
            question_id: q.question_id,
            question_option_id: chosenOption?.id ?? null,
            answer_text: Array.isArray(chosenValue) ? null : String(chosenValue),
            answer_value: chosenValue,
          }
        })

      const numericPatientId = Number(selectedPatient?.user_id)
      const payload = {
        template_id: classifyResult.template_id,
        classification_id: classifyResult.classification_id,
        answers: initialAnswers,
        ...(Number.isInteger(numericPatientId) && numericPatientId > 0
          ? { patient_id: numericPatientId }
          : {}),
      }

      const created = await api.create(payload, { accessToken: session.accessToken })
      const newId = created?.medical_record_id
      const code = formatRecordCode(newId)
      const flashText = patientSelf
        ? `Đã tạo bệnh án ${code}. Hồ sơ đang chờ tiếp nhận.`
        : created?.assigned_doctor_id
          ? `Đã tạo bệnh án ${code}. Bác sĩ phụ trách: ${session.user?.full_name || `Bác sĩ #${created.assigned_doctor_id}`}.`
          : `Đã tạo bệnh án ${code}. Hồ sơ đã được khởi tạo thành công.`

      const target = patientSelf ? `/my-medical-record/${newId}` : `/medical-records/${newId}`
      navigate(target, { flash: { tone: 'success', text: flashText } })
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      if (String(error.code) === '4101') {
        setTemplateUnavailable(true)
        setStepError('Mẫu phiếu đã chọn không còn khả dụng. Vui lòng phân loại lại.')
      } else {
        setStepError(medicalRecordErrorMessage(error))
      }
    } finally {
      setCreating(false)
    }
  }

  const backPath = patientSelf ? '/my-medical-record' : '/patients'
  const backLabel = patientSelf ? 'Quay lại bệnh án của tôi' : 'Quay lại bệnh nhân'
  const patientName = selectedPatient?.full_name || (selectedPatient?.user_id ? `Bệnh nhân #${selectedPatient.user_id}` : '')
  const previewSections = extractTemplatePreviewItems(classifyResult)

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        {patientSelf ? (
          <>
            <span>Hồ sơ của tôi</span>
            <span aria-hidden="true">›</span>
            <RouteLink to="/my-medical-record">Bệnh án của tôi</RouteLink>
            <span aria-hidden="true">›</span>
            <strong>Tạo bệnh án</strong>
          </>
        ) : (
          <>
            <span>Bệnh nhân &amp; bệnh án</span>
            <span aria-hidden="true">›</span>
            <RouteLink to="/medical-records">Bệnh án</RouteLink>
            {patientName && (
              <>
                <span aria-hidden="true">›</span>
                <span>{patientName}</span>
              </>
            )}
            <span aria-hidden="true">›</span>
            <strong>Tạo bệnh án</strong>
          </>
        )}
      </nav>

      <header className="mr-heading">
        <div>
          <h1>{step === 1 ? 'Tạo bệnh án' : 'Xác nhận mẫu phiếu'}</h1>
          <p>
            {step === 1
              ? 'Phân loại để chọn mẫu phiếu phù hợp cho bệnh nhân.'
              : 'Kiểm tra mẫu được chọn trước khi tạo bệnh án.'}
          </p>
        </div>
      </header>

      {stepError && (
        <div className="mr-banner mr-banner-error" role="alert">
          {stepError}
        </div>
      )}

      <div className="mr-stepper" aria-label="Tiến trình tạo bệnh án">
        <span className={step === 1 ? 'is-active' : 'is-done'}>
          {step === 1 ? '1 Phân loại' : '1 Phân loại — Đã hoàn tất'}
        </span>
        <span className={step === 2 ? 'is-active' : ''}>
          2 Xác nhận mẫu phiếu
        </span>
      </div>

      {/* Patient picker if clinician entered /medical-records/new directly */}
      {!patientSelf && !selectedPatient?.user_id && (
        <section className="mr-card mr-patient-picker">
          <h2>Chọn bệnh nhân để tạo bệnh án</h2>
          <form className="mr-inline-search" onSubmit={handlePatientLookup}>
            <input
              className="text-input"
              type="search"
              placeholder="Tìm theo tên hoặc số điện thoại bệnh nhân"
              value={patientSearch}
              onChange={(event) => setPatientSearch(event.target.value)}
            />
            <button className="button button-primary" type="submit" disabled={patientSearchStatus === 'loading'}>
              {patientSearchStatus === 'loading' ? 'Đang tìm…' : 'Tìm bệnh nhân'}
            </button>
          </form>
          {patientSearchError && <p className="field-error">{patientSearchError}</p>}
          {patientResults.length > 0 && (
            <ul className="mr-picker-list">
              {patientResults.map((p) => (
                <li key={p.user_id}>
                  <div>
                    <strong><MatchText query={resultQuery}>{p.full_name}</MatchText></strong>
                    <span>{formatPatientCode(p.user_id)} • <MatchText query={resultQuery}>{formatPhoneDisplay(p.phone)}</MatchText></span>
                  </div>
                  <button
                    className="button button-secondary"
                    type="button"
                    onClick={() => setSelectedPatient(p)}
                  >
                    Chọn
                  </button>
                </li>
              ))}
            </ul>
          )}
          {patientSearchStatus === 'success' && patientResults.length === 0 && (
            <p className="mr-muted">Không tìm thấy bệnh nhân phù hợp. Bạn có thể thêm bệnh nhân tại trang Bệnh nhân.</p>
          )}
        </section>
      )}

      {selectedPatient?.user_id && (
        <section className="mr-card mr-patient-banner">
          <div>
            <h2>{patientName}</h2>
            <p>
              Mã bệnh nhân: {formatPatientCode(selectedPatient.user_id)}
              {selectedPatient.phone ? ` • Số điện thoại: ${formatPhoneDisplay(selectedPatient.phone)}` : ''}
            </p>
          </div>
          {!patientSelf && !routePatientId && step === 1 && (
            <button
              className="button button-secondary"
              type="button"
              onClick={() => setSelectedPatient(null)}
            >
              Đổi bệnh nhân
            </button>
          )}
        </section>
      )}

      {selectedPatient?.user_id && step === 1 && (
        <>
          {questionsState.status === 'loading' && (
            <section className="mr-card mr-state-card" role="status">
              <p>Đang tải câu hỏi phân loại…</p>
            </section>
          )}

          {questionsState.status === 'error' && (
            <section className="mr-card mr-state-card" role="alert">
              <h2>Không thể tải câu hỏi phân loại</h2>
              <p>{medicalRecordErrorMessage(questionsState.error)}</p>
              <RouteLink className="button button-secondary" to={backPath}>{backLabel}</RouteLink>
            </section>
          )}

          {questionsState.status === 'success' && (
            <form onSubmit={handleClassifySubmit} noValidate>
              <section className="mr-card mr-classify-card">
                <h2>Thông tin phân loại</h2>
                <div className="mr-question-list">
                  {questionsState.items.map((question, index) => {
                    const isMissing = missingIds.includes(question.question_id)
                    const currentValue = selectedAnswers[question.question_id] ?? ''
                    return (
                      <fieldset key={question.question_id} className="mr-question-block">
                        <legend>
                          {index + 1}. {question.question_text}
                        </legend>
                        {(question.options ?? []).length > 0 ? (
                          <div className="mr-option-grid">
                            {(question.options ?? []).map((option) => {
                              const checked = question.type_question === 'checkbox'
                                ? Array.isArray(currentValue) && currentValue.includes(option.option_value)
                                : String(currentValue) === String(option.option_value)
                              return (
                                <label
                                  key={option.id ?? option.option_value}
                                  className={
                                    'mr-option-pill'
                                    + (checked ? ' is-selected' : '')
                                    + (isMissing ? ' is-invalid' : '')
                                  }
                                >
                                  <input
                                    type={question.type_question === 'checkbox' ? 'checkbox' : 'radio'}
                                    name={`classify-${question.question_id}`}
                                    value={option.option_value}
                                    checked={checked}
                                    disabled={classifying}
                                    onChange={() => question.type_question === 'checkbox'
                                      ? handleToggleOption(question.question_id, option.option_value)
                                      : handleSelectOption(question.question_id, option.option_value)}
                                  />
                                  <span>{option.option_text}</span>
                                </label>
                              )
                            })}
                          </div>
                        ) : question.type_question === 'text' ? (
                          <textarea
                            value={currentValue}
                            disabled={classifying}
                            onChange={(event) => handleSelectOption(question.question_id, event.target.value)}
                          />
                        ) : ['number', 'date'].includes(question.type_question) ? (
                          <input
                            type={question.type_question}
                            value={currentValue}
                            disabled={classifying}
                            min={question.minimum_value ?? undefined}
                            max={question.maximum_value ?? undefined}
                            onChange={(event) => handleSelectOption(question.question_id, event.target.value)}
                          />
                        ) : question.type_question === 'yesno' ? (
                          <select
                            value={currentValue}
                            disabled={classifying}
                            onChange={(event) => handleSelectOption(question.question_id, event.target.value)}
                          >
                            <option value="">Chọn câu trả lời</option>
                            <option value="true">Có</option>
                            <option value="false">Không</option>
                          </select>
                        ) : null}
                        {isMissing && (
                          <p className="field-error">Vui lòng trả lời câu hỏi số {index + 1}.</p>
                        )}
                      </fieldset>
                    )
                  })}
                </div>
              </section>

              <div className="mr-form-actions">
                <RouteLink className="button button-secondary" to={backPath}>
                  {backLabel}
                </RouteLink>
                <button className="button button-primary" type="submit" disabled={classifying}>
                  {classifying ? 'Đang phân loại…' : 'Tiếp tục'}
                </button>
              </div>
            </form>
          )}
        </>
      )}

      {selectedPatient?.user_id && step === 2 && classifyResult && (
        <>
          <section className="mr-card mr-template-preview">
            <h2>{getTemplateDisplayName(classifyResult.template_id, classifyResult.template_name)}</h2>
            <p className="mr-muted">Mẫu phiếu được đề xuất dựa trên câu trả lời phân loại.</p>

            <div className="mr-answer-recap">
              {questionsState.items.map((q) => {
                const chosenValue = String(selectedAnswers[q.question_id] ?? '')
                const chosenOption = (q.options ?? []).find((opt) => String(opt.option_value) === chosenValue)
                return (
                  <p key={q.question_id}>
                    <span>{q.question_text}:</span>{' '}
                    <strong>{chosenOption?.option_text || chosenValue}</strong>
                  </p>
                )
              })}
            </div>

            {previewSections.length > 0 && (
              <div className="mr-template-sections">
                <h3>Nội dung phiếu</h3>
                <ol>
                  {previewSections.map((section) => (
                    <li key={section.id}>
                      <span>{section.title}</span>
                    </li>
                  ))}
                </ol>
              </div>
            )}
          </section>

          <div className="mr-banner mr-banner-warning">
            {patientSelf
              ? 'Bệnh án mới sẽ ở trạng thái Chờ tiếp nhận và chưa có bác sĩ phụ trách.'
              : `Người tạo hồ sơ: ${session.user?.full_name || 'Bác sĩ'}.`}
          </div>

          <div className="mr-form-actions">
            <button
              className="button button-secondary"
              type="button"
              disabled={creating}
              onClick={() => {
                setStep(1)
                setStepError('')
                setTemplateUnavailable(false)
              }}
            >
              Quay lại
            </button>
            {templateUnavailable ? (
              <button
                className="button button-primary"
                type="button"
                onClick={() => {
                  setStep(1)
                  setStepError('')
                  setTemplateUnavailable(false)
                }}
              >
                Phân loại lại
              </button>
            ) : (
              <button
                className="button button-primary"
                type="button"
                disabled={creating}
                onClick={handleCreateRecord}
              >
                {creating ? 'Đang tạo bệnh án…' : 'Tạo bệnh án'}
              </button>
            )}
          </div>
        </>
      )}
    </div>
  )
}
