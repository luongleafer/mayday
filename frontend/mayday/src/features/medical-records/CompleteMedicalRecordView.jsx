import { useEffect, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { navigate } from '../../app/navigation.js'
import { medicalRecordErrorMessage, medicalRecordsApi } from './api/medicalRecords.js'
import { CompleteRecordModal } from './components/CompleteRecordModal.jsx'
import { RecordHeaderCard } from './components/RecordHeaderCard.jsx'
import { formatRecordCode } from './model/medicalRecords.js'

export function CompleteMedicalRecordView({
  session,
  recordId,
  onExpired,
  api = medicalRecordsApi,
}) {
  const [state, setState] = useState({ status: 'loading', record: null, summary: null, error: null })
  const [instructions, setInstructions] = useState('')
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [busy, setBusy] = useState(false)
  const [errorBanner, setErrorBanner] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    Promise.all([
      api.detail(recordId, { accessToken: session.accessToken, signal: controller.signal }),
      api.summary(recordId, { accessToken: session.accessToken, signal: controller.signal }).catch(() => null),
    ])
      .then(([record, summary]) => {
        if (!active) return
        setState({ status: 'success', record, summary, error: null })
        if (record?.instructions) {
          setInstructions(record.instructions)
        }
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setState({ status: 'error', record: null, summary: null, error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [recordId, session.accessToken, onExpired, api])

  const recordCode = formatRecordCode(recordId)
  const detailPath = `/medical-records/${recordId}`

  async function handleConfirmComplete() {
    if (busy) return
    setBusy(true)
    setErrorBanner('')
    try {
      await api.complete(
        recordId,
        { status: 'completed', instructions: instructions.trim() },
        { accessToken: session.accessToken },
      )
      setConfirmOpen(false)
      navigate(detailPath, {
        flash: {
          tone: 'success',
          text: `Đã chốt bệnh án ${recordCode}. Chỉ dẫn đã lưu và phiếu trả lời chuyển sang chỉ đọc.`,
        },
      })
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setConfirmOpen(false)
      // Preserve user's typed instructions when error occurs (e.g. 3105 Doctor not assigned)
      setErrorBanner(medicalRecordErrorMessage(error, { recordCode }))
    } finally {
      setBusy(false)
    }
  }

  if (state.status === 'loading') {
    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="status">
          <p>Đang tải hồ sơ bệnh án {recordCode}…</p>
        </section>
      </div>
    )
  }

  if (state.status === 'error') {
    return (
      <div className="mr-page page-motion">
        <section className="mr-card mr-state-card" role="alert">
          <h2>Không thể tải bệnh án</h2>
          <p>{medicalRecordErrorMessage(state.error, { recordCode })}</p>
          <RouteLink className="button button-primary" to="/medical-records">
            Về danh sách
          </RouteLink>
        </section>
      </div>
    )
  }

  const { record, summary } = state
  const patientName = summary?.patient_name
    || record?.patient_name
    || (record?.patient_id ? `Bệnh nhân #${record.patient_id}` : 'Bệnh nhân')

  return (
    <div className="mr-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Bệnh nhân &amp; bệnh án</span>
        <span aria-hidden="true">›</span>
        <RouteLink to="/medical-records">Bệnh án</RouteLink>
        <span aria-hidden="true">›</span>
        <strong>Chốt bệnh án {recordCode}</strong>
      </nav>

      <header className="mr-heading">
        <div>
          <h1>Chốt bệnh án {recordCode}</h1>
          <p>Kiểm tra hồ sơ và nhập chỉ dẫn trước khi chốt.</p>
        </div>
      </header>

      {errorBanner && (
        <div className="mr-banner mr-banner-error" role="alert">
          <span>{errorBanner}</span>
          <button
            className="mr-banner-close"
            type="button"
            aria-label="Đóng thông báo"
            onClick={() => setErrorBanner('')}
          >
            ×
          </button>
        </div>
      )}

      <RecordHeaderCard record={record} summary={summary} />

      <section className="mr-card">
        <div className="field">
          <label htmlFor="complete-instructions">Chỉ dẫn sau khám</label>
          <p className="mr-muted mr-field-hint">
            Nội dung sẽ được lưu vào bệnh án và hiển thị cho bệnh nhân.
          </p>
          <textarea
            id="complete-instructions"
            className="text-input mr-instructions-textarea"
            rows={5}
            placeholder="Nhập chỉ dẫn theo dõi triệu chứng, dặn dò và lịch tái khám…"
            value={instructions}
            disabled={busy}
            onChange={(event) => setInstructions(event.target.value)}
          />
        </div>
      </section>

      <div className="mr-banner mr-banner-warning">
        Sau khi chốt, phiếu trả lời sẽ chuyển sang chế độ chỉ đọc.
      </div>

      <div className="mr-form-actions">
        <RouteLink className="button button-secondary" to={detailPath}>
          Quay lại
        </RouteLink>
        <button
          className="button button-primary"
          type="button"
          disabled={busy}
          onClick={() => setConfirmOpen(true)}
        >
          Chốt bệnh án
        </button>
      </div>

      {confirmOpen && (
        <CompleteRecordModal
          recordId={recordId}
          patientName={patientName}
          busy={busy}
          onConfirm={handleConfirmComplete}
          onDismiss={() => setConfirmOpen(false)}
        />
      )}
    </div>
  )
}
