import { useEffect, useId, useRef, useState } from 'react'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { RequiredMark } from '../../../shared/ui/RequiredMark.jsx'
import { formatPatientCode, formatPhoneDisplay } from '../../patients/model/patients.js'
import { templatesApi } from '../../templates/api/templates.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from '../api/medicalRecords.js'
import { buildCustomRecordPayload } from '../model/medicalRecords.js'

function getNumericTemplateId(item) {
  const id = Number(item?.id ?? item?.template_id)
  return Number.isSafeInteger(id) && id > 0 ? id : null
}

function customRecordErrorMessage(error) {
  if (!error) return 'Không thể tạo bệnh án tùy chỉnh. Vui lòng thử lại.'
  const code = String(error.code ?? '')
  if (code === '4101') return 'Mẫu phiếu đã chọn không còn khả dụng. Vui lòng chọn mẫu khác.'
  if (error.status === 403) return 'Bạn không có quyền tạo bệnh án tùy chỉnh hoặc sử dụng mẫu phiếu này.'
  if (error.status === 404) return error.message || 'Không tìm thấy mẫu phiếu hoặc bệnh nhân.'
  return error.message || medicalRecordErrorMessage(error)
}

export function CreateCustomRecordModal({
  patient,
  session,
  api = medicalRecordsApi,
  templateApi = templatesApi,
  onExpired,
  onDismiss,
  onCreated,
}) {
  const formId = useId()
  const lock = useRef(false)
  const [templates, setTemplates] = useState([])
  const [selectedTemplateId, setSelectedTemplateId] = useState('')
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [version, setVersion] = useState(0)
  const [page, setPage] = useState(1)
  const [hasMore, setHasMore] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    templateApi
      .listAll(
        { page, limit: 100, isActive: 'DANG_DUNG' },
        { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true },
      )
      .then((envelope) => {
        if (controller.signal.aborted) return
        const raw = envelope?.data
        const items = Array.isArray(raw) ? raw : raw?.items
        if (!Array.isArray(items)) throw new Error('Invalid template response')
        const validItems = items.filter((item) => getNumericTemplateId(item) !== null)
        setTemplates((current) => (page === 1 ? validItems : [...current, ...validItems]))
        setHasMore(items.length === 100)
        setLoading(false)
      })
      .catch((failure) => {
        if (controller.signal.aborted) return
        if (failure?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setLoadError('Không tải được danh sách mẫu phiếu. Vui lòng thử lại.')
        setLoading(false)
      })
    return () => controller.abort()
  }, [templateApi, session.accessToken, onExpired, page, version])

  const selectedTemplate = templates.find(
    (item) => String(getNumericTemplateId(item)) === String(selectedTemplateId),
  )

  const patientName = patient?.full_name || (patient?.user_id ? `Bệnh nhân #${patient.user_id}` : '')

  async function handleSubmit(event) {
    event.preventDefault()
    if (lock.current) return

    let payload
    try {
      payload = buildCustomRecordPayload({
        templateId: selectedTemplateId,
        patientId: patient?.user_id,
      })
    } catch (validationError) {
      setError(validationError.message)
      return
    }

    lock.current = true
    setSaving(true)
    setError('')
    try {
      const created = await api.createCustom(payload, { accessToken: session.accessToken })
      const newId = created?.medical_record_id ?? created?.id
      if (!newId) {
        throw new Error('Phản hồi thiếu mã bệnh án. Vui lòng kiểm tra danh sách bệnh án trước khi thử lại.')
      }
      onCreated(created)
    } catch (failure) {
      if (failure?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setError(customRecordErrorMessage(failure))
    } finally {
      lock.current = false
      setSaving(false)
    }
  }

  return (
    <Modal
      title="Tạo bệnh án tùy chỉnh"
      subtitle="Chọn mẫu phiếu khám đã phát hành để tạo bệnh án không cần phân loại."
      busy={saving}
      onDismiss={onDismiss}
      footer={(close, closing) => (
        <>
          <button
            type="button"
            className="button button-secondary"
            onClick={close}
            disabled={saving || closing}
          >
            Hủy
          </button>
          <button
            type="submit"
            form={formId}
            className="button button-primary"
            disabled={saving || loading || !templates.length || !selectedTemplateId || closing}
          >
            {saving ? 'Đang tạo…' : 'Tạo bệnh án'}
          </button>
        </>
      )}
    >
      <div className="mr-modal-info-box">
        <strong>{patientName}</strong>
        <span>
          Mã bệnh nhân: {formatPatientCode(patient?.user_id)}
          {patient?.phone ? ` • Số điện thoại: ${formatPhoneDisplay(patient.phone)}` : ''}
        </span>
      </div>

      {loadError && (
        <p className="field-error" role="alert">
          {loadError}{' '}
          <button
            type="button"
            className="button button-quiet"
            onClick={() => {
              setLoadError('')
              setLoading(true)
              setVersion((v) => v + 1)
            }}
          >
            Tải lại mẫu
          </button>
        </p>
      )}

      {loading && <p className="mr-muted" role="status">Đang tải danh sách mẫu phiếu…</p>}

      {!loading && !loadError && templates.length === 0 && (
        <p className="mr-muted" role="status">
          Chưa có mẫu phiếu đã phát hành. Vui lòng kiểm tra tại trang Mẫu phiếu khám.
        </p>
      )}

      <form id={formId} onSubmit={handleSubmit} noValidate>
        <fieldset className="mr-custom-record-fields" disabled={saving || loading}>
          <label>
            <span>
              Mẫu phiếu khám <RequiredMark />
            </span>
            <select
              className="text-input"
              name="template_id"
              data-initial-focus
              required
              value={selectedTemplateId}
              onChange={(event) => {
                setSelectedTemplateId(event.target.value)
                setError('')
              }}
            >
              <option value="">Chọn mẫu phiếu đã phát hành</option>
              {templates.map((item) => {
                const numericId = getNumericTemplateId(item)
                const codeLabel = item.code_template ? ` (${item.code_template})` : ''
                return (
                  <option key={numericId} value={String(numericId)}>
                    {item.name}{codeLabel} · phiên bản {item.version || 1}
                  </option>
                )
              })}
            </select>
          </label>

          {selectedTemplate?.description && (
            <p className="mr-template-desc">{selectedTemplate.description}</p>
          )}

          {hasMore && (
            <button
              type="button"
              className="button button-quiet"
              disabled={loading || saving}
              onClick={() => {
                setLoading(true)
                setPage((p) => p + 1)
              }}
            >
              Tải thêm mẫu phiếu
            </button>
          )}
        </fieldset>
      </form>

      {error && (
        <p className="field-error" role="alert">
          {error}
        </p>
      )}
    </Modal>
  )
}
