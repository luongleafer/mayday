import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { InlineNotice } from '../../shared/ui/InlineNotice.jsx'
import { canAccess } from '../../app/permissions.js'
import { getRouteState, navigate } from '../../app/navigation.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import { DeleteRecordModal } from './components/DeleteRecordModal.jsx'
import { RecordHeaderCard } from './components/RecordHeaderCard.jsx'
import { CreateVisitModal } from './components/CreateVisitModal.jsx'
import { evaluateRecordWriteEligibility } from '../rx-lab/model/rxLab.js'
import {
  canAcceptRecord,
  canCompleteRecord,
  canDeleteRecord,
  canEditAnswers,
  formatDateTime,
  formatQuestionLabel,
  formatRecordCode,
  formatTimeAndDate,
  getTemplateDisplayName,
  groupAnswersByVersionPrefix,
  isPatientOnly,
  normalizeAnswersResponse,
} from './model/medicalRecords.js'
import { QUESTION_DESCRIPTIONS } from './model/questionDescriptions.js'

export function MedicalRecordDetailView({
  session,
  recordId,
  scope,
  onExpired,
  api = medicalRecordsApi,
  questionDescriptions = QUESTION_DESCRIPTIONS,
}) {
  const patientSelf = scope === 'patient' || isPatientOnly(session)
  const initialFlash = getRouteState()?.flash || null

  const [tab, setTab] = useState('overview')
  const [createVisitOpen, setCreateVisitOpen] = useState(false)
  const [version, setVersion] = useState(0)
  const [banner, setBanner] = useState(initialFlash)
  const [staleAccept, setStaleAccept] = useState(false)
  const [accepting, setAccepting] = useState(false)
  const [deleteOpen, setDeleteOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)
  const [state, setState] = useState({
    status: 'loading',
    record: null,
    summary: null,
    answers: null,
    error: null,
  })

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    Promise.all([
      api.detail(recordId, { accessToken: session.accessToken, signal: controller.signal }),
      api.summary(recordId, { accessToken: session.accessToken, signal: controller.signal }).catch(() => null),
      api.getAnswers(recordId, { accessToken: session.accessToken, signal: controller.signal }).catch(error => ({ loadError: error })),
    ])
      .then(([record, summary, rawAnswers]) => {
        if (!active) return
        setState({
          status: 'success',
          record,
          summary,
          answers: normalizeAnswersResponse(rawAnswers, questionDescriptions),
          answersError: rawAnswers?.loadError || null,
          error: null,
        })
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setState({ status: 'error', record: null, summary: null, answers: null, error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [recordId, version, session.accessToken, onExpired, api, questionDescriptions])

  const recordCode = formatRecordCode(recordId)
  const listPath = patientSelf ? '/my-medical-record' : '/medical-records'
  const answersPath = patientSelf
    ? `/my-medical-record/${recordId}/answers`
    : `/medical-records/${recordId}/answers`

  function reloadRecord() {
    setStaleAccept(false)
    setBanner(null)
    setState((current) => ({ ...current, status: 'loading', error: null }))
    setVersion((v) => v + 1)
  }

  async function handleAccept() {
    if (accepting) return
    setAccepting(true)
    setBanner(null)
    try {
      await api.accept(recordId, { accessToken: session.accessToken })
      setStaleAccept(false)
      setBanner({
        tone: 'success',
        text: `Đã tiếp nhận bệnh án ${recordCode}. Bác sĩ phụ trách: ${session.user?.full_name || 'Bác sĩ'}.`,
      })
      setVersion((v) => v + 1)
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      const code = String(error.code ?? '')
      if (code === '4005' || code === '4004') {
        setStaleAccept(true)
      }
      setBanner({ tone: 'error', text: medicalRecordErrorMessage(error, { recordCode }) })
    } finally {
      setAccepting(false)
    }
  }

  async function handleDelete() {
    if (deleting) return
    setDeleting(true)
    try {
      await api.remove(recordId, { accessToken: session.accessToken })
      setDeleteOpen(false)
      navigate('/medical-records', {
        flash: { tone: 'success', text: `Đã xóa bệnh án ${recordCode}.` },
      })
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setDeleteOpen(false)
      setBanner({ tone: 'error', text: medicalRecordErrorMessage(error, { recordCode }) })
    } finally {
      setDeleting(false)
    }
  }

  if (state.status === 'loading') {
    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="status">
          <p>Đang tải chi tiết bệnh án {recordCode}…</p>
        </section>
      </div>
    )
  }

  if (state.status === 'error') {
    const code = String(state.error?.code ?? '')
    const isNotFound = code === '4001' || state.error?.status === 404
    const isForbidden = code === '3106' || state.error?.status === 403

    if (isForbidden) {
      return (
        <div className="mr-page page-motion">
          <nav className="breadcrumb" aria-label="Đường dẫn">
            <span>{patientSelf ? 'Hồ sơ của tôi' : 'Bệnh nhân & bệnh án'}</span>
            <span aria-hidden="true">›</span>
            <strong>{patientSelf ? 'Bệnh án của tôi' : 'Bệnh án'}</strong>
          </nav>
          <header className="mr-heading">
            <div>
              <h1>Không có quyền truy cập</h1>
              <p>Thông tin hồ sơ không được hiển thị.</p>
            </div>
          </header>
          <section className="mr-card mr-state-card" role="alert">
            <h2>Bạn chỉ có thể xem hồ sơ của mình</h2>
            <p>Vui lòng quay về bệnh án của bạn để tiếp tục.</p>
            <RouteLink className="button button-primary" to={listPath}>
              {patientSelf ? 'Về bệnh án của tôi' : 'Về danh sách'}
            </RouteLink>
          </section>
        </div>
      )
    }

    if (isNotFound) {
      return (
        <div className="mr-page page-motion">
          <nav className="breadcrumb" aria-label="Đường dẫn">
            <span>{patientSelf ? 'Hồ sơ của tôi' : 'Bệnh nhân & bệnh án'}</span>
            <span aria-hidden="true">›</span>
            <RouteLink to={listPath}>{patientSelf ? 'Bệnh án của tôi' : 'Bệnh án'}</RouteLink>
            <span aria-hidden="true">›</span>
            <strong>Không tìm thấy</strong>
          </nav>
          <header className="mr-heading">
            <div>
              <h1>Không tìm thấy bệnh án</h1>
              <p>Kiểm tra lại đường dẫn hoặc quay về danh sách.</p>
            </div>
          </header>
          <section className="mr-card mr-state-card" role="alert">
            <h2>Không tìm thấy bệnh án này</h2>
            <p>Hồ sơ có thể đã được xóa.</p>
            <RouteLink className="button button-primary" to={listPath}>
              Về danh sách
            </RouteLink>
          </section>
        </div>
      )
    }

    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="alert">
          <h2>Không thể tải chi tiết bệnh án</h2>
          <p>{medicalRecordErrorMessage(state.error, { recordCode })}</p>
          <div className="mr-empty-actions">
            <button className="button button-secondary" type="button" onClick={reloadRecord}>Thử lại</button>
            <RouteLink className="button button-primary" to={listPath}>Về danh sách</RouteLink>
          </div>
        </section>
      </div>
    )
  }

  const { record, summary, answers } = state
  const status = String(record?.status ?? summary?.status ?? '').toLowerCase()
  const patientName = summary?.patient_name
    || record?.patient_name
    || (record?.patient_id ? `Bệnh nhân #${record.patient_id}` : 'Bệnh nhân')
  const historyPath = patientSelf
    ? '/my-history'
    : record?.patient_id
      ? `/medical-history/${record.patient_id}`
      : '/medical-history'

  const instructionsText = record?.instructions || answers?.rawInstructions || ''
  const answerItems = answers?.items ?? []
  const answerGroups = groupAnswersByVersionPrefix(answerItems)
  const hasPrefixedGroups = answerGroups.some((group) => group.prefix !== '')
  const isCompleted = status === 'completed'
  const showAccept = canAcceptRecord(session, status)
  const showEditAnswers = !state.answersError && answers?.editable === true && canEditAnswers(session, status)
  const showComplete = canCompleteRecord(session, status)
  const showDelete = !patientSelf && canDeleteRecord(session)
  const canPrescribeOrOrderLab = evaluateRecordWriteEligibility(record, session).eligible

  const doctorName = record?.assigned_doctor_name
    || (record?.assigned_doctor_id ? `Bác sĩ #${record.assigned_doctor_id}` : '')

  let examStatusCopy = 'Chưa có mô tả cho trạng thái hồ sơ này.'
  if (staleAccept) {
    examStatusCopy = 'Dữ liệu trên màn hình là bản đã tải trước đó. Tải lại để xem trạng thái mới nhất.'
  } else if (status === 'in_progress') {
    examStatusCopy = doctorName
      ? `${doctorName} đang phụ trách khám${record?.updated_at ? ` (cập nhật lúc ${formatTimeAndDate(record.updated_at)})` : ''}.`
      : 'Bệnh án đang trong quá trình khám.'
  } else if (isCompleted) {
    examStatusCopy = record?.completed_at
      ? `Bệnh án đã chốt lúc ${formatTimeAndDate(record.completed_at)}. Phiếu trả lời chỉ đọc.`
      : 'Bệnh án đã chốt. Phiếu trả lời chỉ đọc.'
  } else if (status === 'draft') {
    examStatusCopy = 'Hồ sơ đang ở trạng thái bản nháp.'
  } else if (status === 'pending') {
    examStatusCopy = 'Hồ sơ đang chờ bác sĩ tiếp nhận.'
  }

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>{patientSelf ? 'Hồ sơ của tôi' : session.isAdmin ? 'Quản lý bệnh án' : 'Bệnh nhân & bệnh án'}</span>
        <span aria-hidden="true">›</span>
        <RouteLink to={listPath}>{patientSelf ? 'Bệnh án của tôi' : 'Bệnh án'}</RouteLink>
        <span aria-hidden="true">›</span>
        <strong>Chi tiết bệnh án {recordCode}</strong>
      </nav>

      <header className="mr-heading">
        <div>
          <h1>Chi tiết bệnh án {recordCode}</h1>
          <p>Thông tin hồ sơ, phiếu trả lời và quá trình khám.</p>
        </div>
      </header>

      {banner && (
        <div className={`mr-banner mr-banner-${banner.tone || 'info'}`} role={banner.tone === 'error' ? 'alert' : 'status'}>
          <span>{banner.text}</span>
          <button
            className="mr-banner-close"
            type="button"
            aria-label="Đóng thông báo"
            onClick={() => setBanner(null)}
          >
            ×
          </button>
        </div>
      )}

      <RecordHeaderCard record={record} summary={summary} />
      {state.answersError && <InlineNotice title="Chưa tải được phiếu trả lời" tone="warning">
        {state.answersError.status === 404 ? 'Hồ sơ chưa có phiên khám hoặc phiếu trả lời khả dụng. Câu trả lời phân loại vẫn được lưu riêng trong hệ thống.' : 'Không tải được phiếu trả lời. Bạn có thể tải lại; đây chưa phải xác nhận rằng phiếu trống.'}
        <button className="button button-secondary" type="button" onClick={reloadRecord}>Tải lại</button>
      </InlineNotice>}
      <InlineNotice title={staleAccept ? 'Trạng thái hồ sơ đã thay đổi' : 'Trạng thái khám'}
        tone={staleAccept ? 'warning' : isCompleted ? 'success' : 'info'}
        details={staleAccept ? 'Tải lại hồ sơ trước khi tiếp tục thao tác để nhận thông tin mới nhất từ hệ thống.' : undefined}>
        {status === 'cancelled' ? 'Bệnh án đã hủy. Kiểm tra trạng thái hồ sơ trước khi thực hiện các thao tác tiếp theo.' : examStatusCopy}
      </InlineNotice>

      <div className="mr-action-bar">
        {session.roles.includes('doctor') && status === 'in_progress' && <button className="button button-primary" type="button" onClick={() => setCreateVisitOpen(true)}>Tạo phiên khám</button>}
        <RouteLink className="button button-secondary" to={listPath}>
          Về danh sách
        </RouteLink>
        <RouteLink className="button button-secondary" to={historyPath}>
          Xem lịch sử
        </RouteLink>

        {canAccess(session, 'uas7:view') && record?.patient_id && (
          <RouteLink className="button button-secondary" to={`/uas7/patient/${record.patient_id}/record/${recordId}`}>
            Theo dõi UAS7
          </RouteLink>
        )}

        {showEditAnswers && (
          <RouteLink className="button button-secondary" to={answersPath}>
            Sửa phiếu trả lời
          </RouteLink>
        )}

        {canPrescribeOrOrderLab && canAccess(session, 'prescriptions:view') && (
          <RouteLink className="button button-secondary" to={`/prescriptions/${recordId}`}>
            Kê đơn thuốc
          </RouteLink>
        )}

        {canPrescribeOrOrderLab && canAccess(session, 'lab-requests:view') && (
          <RouteLink className="button button-secondary" to={`/lab-requests/${recordId}`}>
            Yêu cầu xét nghiệm
          </RouteLink>
        )}

        {canAccess(session, 'lab-results:view') && (
          <RouteLink className="button button-secondary" to={`/lab-results/${recordId}`}>
            Kết quả xét nghiệm
          </RouteLink>
        )}

        {staleAccept ? (
          <button className="button button-primary" type="button" onClick={reloadRecord}>
            Tải lại hồ sơ
          </button>
        ) : showAccept ? (
          <button
            className="button button-primary"
            type="button"
            disabled={accepting}
            onClick={handleAccept}
          >
            {accepting ? 'Đang tiếp nhận…' : 'Tiếp nhận bệnh án'}
          </button>
        ) : null}

        {showComplete && (
          <RouteLink className="button button-primary" to={`/medical-records/${recordId}/complete`}>
            Chốt bệnh án
          </RouteLink>
        )}

        {showDelete && (
          <button
            className="button button-danger"
            type="button"
            onClick={() => setDeleteOpen(true)}
          >
            Xóa bệnh án
          </button>
        )}
      </div>

      <div className="mr-tabs" role="tablist" aria-label="Các mục của bệnh án">
        {[
          { id: 'overview', label: 'Tổng quan' },
          { id: 'answers', label: 'Phiếu trả lời' },
          { id: 'instructions', label: 'Chỉ dẫn' },
        ].map((item) => (
          <button
            key={item.id}
            type="button"
            role="tab"
            aria-selected={tab === item.id}
            className={'mr-tab' + (tab === item.id ? ' is-active' : '')}
            onClick={() => setTab(item.id)}
          >
            {item.label}
          </button>
        ))}
      </div>

      {tab === 'overview' && (
        <div className="mr-stack">
          <section className="mr-card">
            <h3>Thông tin khám</h3>
            <p className="mr-info-strong">
              Mẫu phiếu: {getTemplateDisplayName(record?.template_id ?? answers?.templateId)}
            </p>
          </section>

          <section className="mr-card">
            <h3>Phiếu trả lời</h3>
            <p className="mr-muted">
              {answerItems.length > 0
                ? isCompleted
                  ? `${answerItems.length} câu trả lời đã lưu • Chỉ đọc`
                  : `Đã có ${answerItems.length} câu trả lời${answers?.latestUpdatedAt ? ` • Cập nhật lần cuối ${formatDateTime(answers.latestUpdatedAt)}` : ''}`
                : state.answersError ? 'Chưa xác nhận được dữ liệu phiếu trả lời.' : 'Chưa có câu trả lời nào được lưu cho bệnh án này.'}
            </p>
            <div className="mr-card-action">
              <RouteLink className="button button-secondary" to={answersPath}>
                Xem phiếu trả lời
              </RouteLink>
            </div>
          </section>

          {(isCompleted || instructionsText) && (
            <section className="mr-card">
              <h3>Chỉ dẫn sau khám</h3>
              <p className="mr-instructions-body">
                {instructionsText || 'Không có ghi chú chỉ dẫn bổ sung.'}
              </p>
              {(record?.completed_at || doctorName) && (
                <p className="mr-muted mr-small-meta">
                  {[
                    record?.completed_at ? `Đã chốt: ${formatDateTime(record.completed_at)}` : '',
                    doctorName,
                  ].filter(Boolean).join(' • ')}
                </p>
              )}
            </section>
          )}
        </div>
      )}

      {tab === 'answers' && (
        <section className="mr-card">
          <div className="mr-card-head-row">
            <div>
              <h3>Phiếu trả lời</h3>
              <p className="mr-muted">
                {isCompleted ? 'Bệnh án đã chốt. Phiếu trả lời ở chế độ chỉ đọc.' : 'Các câu trả lời đã ghi nhận cho hồ sơ này.'}
              </p>
            </div>
            <RouteLink className="button button-secondary" to={answersPath}>
              {showEditAnswers ? 'Sửa phiếu trả lời' : 'Mở trang phiếu trả lời'}
            </RouteLink>
          </div>

          {answerItems.length === 0 ? (
            <div className="mr-inline-empty">
              <p>{state.answersError ? 'Chưa tải được phiếu trả lời của bệnh án này.' : `Chưa có câu trả lời cho bệnh án ${recordCode}.`}</p>
              {showEditAnswers && (
                <RouteLink className="button button-primary" to={answersPath}>
                  Điền phiếu
                </RouteLink>
              )}
            </div>
          ) : hasPrefixedGroups ? (
            <div className="mr-answer-groups">
              {answerGroups.map((group) => (
                <section key={group.key} className="mr-answer-group">
                  <header className="mr-answer-group-header">
                    <h4>{group.title}</h4>
                    <span className="mr-answer-group-count">{group.items.length} mục</span>
                  </header>
                  <div className="mr-readonly-answers">
                    {group.items.map((item, idx) => (
                      <div key={item.key} className="mr-readonly-answer-row">
                        <span className="mr-answer-q">
                          {idx + 1}. {formatQuestionLabel(item.question_id, item.question_text, questionDescriptions)}
                        </span>
                        <div className="mr-answer-box">{item.answer_text || '—'}</div>
                      </div>
                    ))}
                  </div>
                </section>
              ))}
            </div>
          ) : (
            <div className="mr-readonly-answers">
              {answerItems.map((item, idx) => (
                <div key={item.key} className="mr-readonly-answer-row">
                  <span className="mr-answer-q">
                    {idx + 1}. {formatQuestionLabel(item.question_id, item.question_text, questionDescriptions)}
                  </span>
                  <div className="mr-answer-box">{item.answer_text || '—'}</div>
                </div>
              ))}
            </div>
          )}
        </section>
      )}

      {tab === 'instructions' && (
        <section className="mr-card">
          <h3>Chỉ dẫn sau khám</h3>
          {instructionsText ? (
            <>
              <p className="mr-instructions-body">{instructionsText}</p>
              {(record?.completed_at || doctorName) && (
                <p className="mr-muted mr-small-meta">
                  {[
                    record?.completed_at ? `Đã chốt: ${formatDateTime(record.completed_at)}` : '',
                    doctorName,
                  ].filter(Boolean).join(' • ')}
                </p>
              )}
            </>
          ) : (
            <p className="mr-muted">
              {isCompleted
                ? 'Không có chỉ dẫn nào được ghi nhận khi chốt bệnh án.'
                : 'Chỉ dẫn sau khám sẽ hiển thị sau khi bác sĩ phụ trách chốt bệnh án.'}
            </p>
          )}
        </section>
      )}

      {createVisitOpen && <CreateVisitModal recordId={recordId} session={session} api={api} onExpired={onExpired} onDismiss={() => setCreateVisitOpen(false)} onCreated={created => {
        setCreateVisitOpen(false)
        setBanner({ tone: 'success', text: `Đã tạo phiên khám #${created.session_id}.` })
        setVersion(v => v + 1)
      }} />}
      {deleteOpen && (
        <DeleteRecordModal
          recordId={recordId}
          patientName={patientName}
          busy={deleting}
          onConfirm={handleDelete}
          onDismiss={() => setDeleteOpen(false)}
        />
      )}
    </div>
  )
}
