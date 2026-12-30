import { ClassificationQuestion } from './components/ClassificationQuestion.jsx'
import { CreateCustomRecordModal } from './components/CreateCustomRecordModal.jsx'
import { missingRequiredQuestions, visibleQuestions, classificationPayload } from './model/classification.js'
import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getRouteState, navigate } from '../../app/navigation.js'
import { patientsApi, patientErrorMessage } from '../patients/api/patients.js'
import { templatesApi } from '../templates/api/templates.js'
import { MatchText } from '../../shared/ui/MatchText.jsx'
import { formatPatientCode, formatPhoneDisplay } from '../patients/model/patients.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import {
  canCreateCustomRecord,
  extractTemplatePreviewItems,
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
  templateApi = templatesApi,
}) {
  const patientSelf = scope === 'patient' || isPatientOnly(session)
  const canCreateCustom = !patientSelf && canCreateCustomRecord(session)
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

  const [reload, setReload] = useState(0)
  const [step, setStep] = useState(1)
  const [questionsState, setQuestionsState] = useState({ status: 'loading', items: [], error: null })
  const [selectedAnswers, setSelectedAnswers] = useState({})
  const [missingIds, setMissingIds] = useState([])
  const [stepError, setStepError] = useState('')
  const [classifying, setClassifying] = useState(false)
  const [classifyResult, setClassifyResult] = useState(null)
  const [templateUnavailable, setTemplateUnavailable] = useState(false)
  const [creating, setCreating] = useState(false)
  const [customModalOpen, setCustomModalOpen] = useState(false)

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
        if (!data.classification_template_id) throw new Error('Backend chưa cung cấp mã mẫu phân loại. Cần chạy phiên bản API theo MEDREC_FE_HANDOFF.')
        setQuestionsState({ status: 'success', items: Array.isArray(data.data) ? data.data : [], templateId: data.classification_template_id, error: null })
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
  }, [session.accessToken, onExpired, api, reload])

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

  async function handleClassifySubmit(event) {
    event.preventDefault()
    if (classifying) return
    const questions = visibleQuestions(questionsState.items, selectedAnswers)
    const missing = missingRequiredQuestions(questions, selectedAnswers)
    if (missing.length > 0) {
      setMissingIds(missing)
      setStepError('Vui lòng trả lời đầy đủ các câu hỏi.')
      return
    }

    setClassifying(true)
    setStepError('')
    setTemplateUnavailable(false)

    try {
      const payload = classificationPayload(questionsState.items, selectedAnswers, questionsState.templateId, patientSelf ? null : Number(selectedPatient?.user_id))
      const data = await api.classify(payload, { accessToken: session.accessToken })
      if (!data?.classification_form_id) throw new Error('Phản hồi thiếu mã phiếu phân loại. Vui lòng thử lại.')
      setClassifyResult(data)
      setStep(2)
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setStepError(error.message || medicalRecordErrorMessage(error))
      if (error.status === 409) setTemplateUnavailable(true)
      if (String(error.code) === '4006') {
        setMissingIds(missingRequiredQuestions(questions, selectedAnswers))
      }
    } finally {
      setClassifying(false)
    }
  }

  async function handleCreateRecord() {
    if (creating || !classifyResult?.classification_form_id) return
    setCreating(true)
    setStepError('')
    setTemplateUnavailable(false)

    try {
      const payload = {
        classification_form_id: classifyResult.classification_form_id,
        ...(!patientSelf ? { patient_id: Number(selectedPatient.user_id) } : {}),
      }

      const created = await api.create(payload, { accessToken: session.accessToken })
      const newId = created?.medical_record_id
      if (!newId) throw new Error('Phản hồi thiếu mã bệnh án. Vui lòng thử tạo lại bằng cùng phiếu.')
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
              ? canCreateCustom
                ? 'Phân loại để chọn mẫu phiếu phù hợp hoặc tạo bệnh án tùy chỉnh cho bệnh nhân.'
                : 'Phân loại để chọn mẫu phiếu phù hợp cho bệnh nhân.'
              : 'Kiểm tra mẫu được chọn trước khi tạo bệnh án.'}
          </p>
        </div>
        {canCreateCustom && step === 1 && (
          <button
            className="button button-secondary"
            type="button"
            disabled={!selectedPatient?.user_id || classifying}
            title={!selectedPatient?.user_id ? 'Chọn bệnh nhân trước khi tạo bệnh án tùy chỉnh' : undefined}
            onClick={() => setCustomModalOpen(true)}
          >
            Tạo bệnh án tùy chỉnh
          </button>
        )}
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
              <h2>{questionsState.error?.status === 404 ? 'Chưa có mẫu phân loại được phát hành' : 'Không thể tải câu hỏi phân loại'}</h2>
              <p>{questionsState.error?.message || medicalRecordErrorMessage(questionsState.error)}</p>
              <button className="button button-secondary" onClick={() => setReload(v => v + 1)}>Tải lại câu hỏi</button>
              <RouteLink className="button button-secondary" to={backPath}>{backLabel}</RouteLink>
            </section>
          )}

          {questionsState.status === 'success' && (
            <form onSubmit={handleClassifySubmit} noValidate>
              <section className="mr-card mr-classify-card">
                <h2>Thông tin phân loại</h2>
                <div className="mr-question-list">
                  {visibleQuestions(questionsState.items, selectedAnswers).map(question => <ClassificationQuestion
                    key={question.question_id} question={question} value={selectedAnswers[question.question_id]}
                    onChange={value => handleSelectOption(question.question_id, value)} disabled={classifying}
                    invalid={missingIds.includes(question.question_id)} />)}

                </div>
              </section>

              <div className="mr-form-actions">
                <RouteLink className="button button-secondary" to={backPath}>
                  {backLabel}
                </RouteLink>
                <button className="button button-primary" type="submit" disabled={classifying || templateUnavailable}>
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
            <p>Phân loại: {classifyResult.suggested_type === 'CAP' ? 'Cấp tính' : classifyResult.suggested_type === 'MAN' ? 'Mạn tính' : classifyResult.suggested_type}</p>
            <p className="mr-muted">Mẫu phiếu được đề xuất dựa trên câu trả lời phân loại.</p>

            <div className="mr-answer-recap">
              {visibleQuestions(questionsState.items, selectedAnswers).map((q) => {
                const chosenValue = String(selectedAnswers[q.question_id] ?? '')
                const chosenOption = (q.options ?? []).find((opt) => String(opt.option_value) === chosenValue)
                return (
                  <p key={q.question_id}>
                    <span>{q.question_text}:</span>{' '}
                    <strong>{chosenOption?.option_text || (q.type_question === 'yesno' ? selectedAnswers[q.question_id] ? 'Có' : 'Không' : chosenValue)}</strong>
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

          {patientSelf && (
            <div className="mr-banner mr-banner-warning">
              Bệnh án mới sẽ ở trạng thái Chờ tiếp nhận và chưa có bác sĩ phụ trách.
            </div>
          )}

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

      {customModalOpen && selectedPatient?.user_id && (
        <CreateCustomRecordModal
          patient={selectedPatient}
          session={session}
          api={api}
          templateApi={templateApi}
          onExpired={onExpired}
          onDismiss={() => setCustomModalOpen(false)}
          onCreated={(created) => {
            setCustomModalOpen(false)
            const newId = created?.medical_record_id ?? created?.id
            const code = formatRecordCode(newId)
            const flashText = created?.assigned_doctor_id
              ? `Đã tạo bệnh án ${code}. Bác sĩ phụ trách: ${session.user?.full_name || `Bác sĩ #${created.assigned_doctor_id}`}.`
              : `Đã tạo bệnh án ${code}. Hồ sơ đã được khởi tạo thành công.`
            navigate(`/medical-records/${newId}`, { flash: { tone: 'success', text: flashText } })
          }}
        />
      )}
    </div>
  )
}
