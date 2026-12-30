import { useId, useRef, useState } from 'react'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { medicalRecordErrorMessage, medicalRecordsApi } from '../api/medicalRecords.js'
import { buildFinishSessionPayload } from '../model/medicalRecords.js'

function toDateInputValue(value) {
  if (!value) return ''
  const raw = String(value).trim()
  if (/^\d{4}-\d{2}-\d{2}/.test(raw)) return raw.slice(0, 10)
  const parsed = new Date(raw)
  if (Number.isNaN(parsed.getTime())) return ''
  const year = parsed.getFullYear()
  const month = String(parsed.getMonth() + 1).padStart(2, '0')
  const day = String(parsed.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

function finishVisitErrorMessage(error) {
  if (!error) return 'Không thể kết thúc phiên khám. Vui lòng thử lại.'
  if (error.status === 403) return 'Bạn không có quyền kết thúc phiên khám này.'
  if (error.status === 404) return error.message || 'Không tìm thấy phiên khám.'
  if (error.status === 409) {
    return error.message || 'Trạng thái phiên khám đã thay đổi. Đóng cửa sổ và tải lại trang.'
  }
  return error.message || medicalRecordErrorMessage(error)
}

export function FinishVisitModal({
  sessionId,
  detail,
  session,
  api = medicalRecordsApi,
  onExpired,
  onDismiss,
  onFinished,
}) {
  const formId = useId()
  const lock = useRef(false)
  const [nextDate, setNextDate] = useState(() => toDateInputValue(detail?.follow_up_date || detail?.next_date))
  const [summary, setSummary] = useState(() => String(detail?.summary ?? ''))
  const [planned, setPlanned] = useState(() => String(detail?.planned ?? ''))
  const [instruction, setInstruction] = useState(() => String(detail?.instruction ?? detail?.instructions ?? ''))
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')

  async function handleSubmit(event) {
    event.preventDefault()
    if (lock.current) return

    let payload
    try {
      payload = buildFinishSessionPayload({ nextDate, summary, planned, instruction })
    } catch (validationError) {
      setError(validationError.message)
      return
    }

    lock.current = true
    setSaving(true)
    setError('')
    try {
      const result = await api.finishSession(sessionId, payload, { accessToken: session.accessToken })
      onFinished(result)
    } catch (failure) {
      if (failure?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setError(finishVisitErrorMessage(failure))
    } finally {
      lock.current = false
      setSaving(false)
    }
  }

  return (
    <Modal
      title={`Kết thúc phiên khám #${sessionId}`}
      subtitle="Điền các thông tin bổ sung (không bắt buộc) để hoàn tất buổi khám."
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
            disabled={saving || closing}
          >
            {saving ? 'Đang lưu…' : 'Kết thúc phiên khám'}
          </button>
        </>
      )}
    >
      <form id={formId} onSubmit={handleSubmit} noValidate>
        <fieldset className="mr-finish-visit-fields" disabled={saving}>
          <label>
            <span>Ngày hẹn tái khám</span>
            <input
              className="text-input"
              type="date"
              name="next_date"
              data-initial-focus
              value={nextDate}
              onChange={(event) => {
                setNextDate(event.target.value)
                setError('')
              }}
            />
          </label>

          <label>
            <span>Tóm tắt buổi khám</span>
            <textarea
              className="text-input"
              name="summary"
              rows={3}
              placeholder="Ghi nhận diễn biến và kết quả chính của buổi khám…"
              value={summary}
              onChange={(event) => setSummary(event.target.value)}
            />
          </label>

          <label>
            <span>Hướng xử trí lần sau</span>
            <textarea
              className="text-input"
              name="planned"
              rows={3}
              placeholder="Dự kiến theo dõi, xét nghiệm hoặc điều chỉnh điều trị cho lần khám tiếp theo…"
              value={planned}
              onChange={(event) => setPlanned(event.target.value)}
            />
          </label>

          <label>
            <span>Dặn dò</span>
            <textarea
              className="text-input"
              name="instruction"
              rows={3}
              placeholder="Lời dặn cho bệnh nhân về dùng thuốc, chăm sóc và dấu hiệu cần tái khám sớm…"
              value={instruction}
              onChange={(event) => setInstruction(event.target.value)}
            />
          </label>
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
