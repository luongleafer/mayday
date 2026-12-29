import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { useState } from 'react'
import { navigate } from '../../app/navigation.js'
import { formatDateTime, formatRecordCode } from '../medical-records/model/medicalRecords.js'
import { rxLabApi, rxLabErrorMessage } from './api/rxLab.js'
import { createEmptyLabTestRow, validateLabRequestForm } from './model/rxLab.js'
import { eligibleSessions, evaluateRecordWriteEligibility, resolveSessionId } from './model/rxLab.js'
import { MedicalSessionPicker } from './MedicalSessionPicker.jsx'
import { RxLabRecordPicker } from './RxLabRecordPicker.jsx'

export function LabRequestsView({ session, routeRecordId, onExpired }) {
  const [selectedRecordId, setSelectedRecordId] = useState(routeRecordId || '')
  const [recordDetail, setRecordDetail] = useState(null)
  const [sessionChoice, setSessionChoice] = useState('')
  const sessions = eligibleSessions(recordDetail, selectedRecordId)
  const medicalSessionId = resolveSessionId(sessions, sessionChoice)
  const eligibility = evaluateRecordWriteEligibility(recordDetail, session)
  const canSubmitForRecord = eligibility.eligible
  const [catalogVersion, setCatalogVersion] = useState(0)
  const catalog = useFacilityRequest(rxLabApi.getLabCatalog, {
    accessToken: session.accessToken, version: catalogVersion, onExpired,
  })
  const catalogItems = Array.isArray(catalog.data) ? catalog.data : catalog.data?.items
  const labs = Array.isArray(catalogItems) ? catalogItems.filter(lab => lab?.test_code && lab.test_name) : []
  const [note, setNote] = useState('')
  const [items, setItems] = useState(() => [createEmptyLabTestRow(1)])
  const [rowCounter, setRowCounter] = useState(2)
  const [validationErrors, setValidationErrors] = useState({})
  const [submitError, setSubmitError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [createdLabRequest, setCreatedLabRequest] = useState(null)

  function handleAddRow() {
    setItems((prev) => [...prev, createEmptyLabTestRow(rowCounter)])
    setRowCounter((c) => c + 1)
    setValidationErrors((prev) => ({ ...prev, itemsEmpty: undefined }))
    setSubmitError(null)
  }

  function handleRemoveRow(index) {
    setItems((prev) => prev.filter((_, idx) => idx !== index))
    setValidationErrors((prev) => {
      if (!prev.rowErrors) return prev
      const nextRows = {}
      Object.entries(prev.rowErrors).forEach(([k, v]) => {
        const num = Number(k)
        if (num < index) nextRows[num] = v
        if (num > index) nextRows[num - 1] = v
      })
      return { ...prev, rowErrors: Object.keys(nextRows).length ? nextRows : undefined }
    })
    setSubmitError(null)
  }

  function handleItemChange(index, field, value) {
    setItems((prev) =>
      prev.map((row, idx) => (idx === index ? { ...row, [field]: value } : row)),
    )
    if (field === 'testCode' && value.trim()) {
      setValidationErrors((prev) => {
        if (!prev.rowErrors?.[index]) return prev
        const nextRows = { ...prev.rowErrors }
        delete nextRows[index]
        return { ...prev, rowErrors: Object.keys(nextRows).length ? nextRows : undefined }
      })
    }
    setSubmitError(null)
  }

  async function handleSubmit(event) {
    event.preventDefault()
    setSubmitError(null)

    const check = validateLabRequestForm({ recordId: selectedRecordId, items })
    if (!canSubmitForRecord || !medicalSessionId || !labs.length || !check.valid) {
      setValidationErrors(check.errors)
      return
    }
    setValidationErrors({})
    setSubmitting(true)

    try {
      const created = await rxLabApi.createLabRequest(session.accessToken, {
        medicalRecordId: check.parsedRecordId,
        medicalSessionId,
        note,
        items,
      })
      setCreatedLabRequest(created)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setSubmitError({
        code: String(err?.code ?? ''),
        message: rxLabErrorMessage(err),
      })
    } finally {
      setSubmitting(false)
    }
  }

  function handleResetForNew() {
    setCreatedLabRequest(null)
    setNote('')
    setItems([createEmptyLabTestRow(rowCounter)])
    setRowCounter((c) => c + 1)
    setValidationErrors({})
    setSubmitError(null)
  }

  const targetRecordId =
    createdLabRequest?.medical_record_id ||
    selectedRecordId ||
    routeRecordId

  return (
    <div className="rxlab-page-body page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Đơn thuốc &amp; xét nghiệm</span>
        <span aria-hidden="true">›</span>
        <strong>Yêu cầu xét nghiệm</strong>
      </nav>

      <header className="rxlab-heading">
        <div>
          <h1>Yêu cầu xét nghiệm</h1>
          <p>Tạo yêu cầu xét nghiệm cận lâm sàng cho bệnh nhân.</p>
        </div>
      </header>

      <RxLabRecordPicker
        session={session}
        routeRecordId={routeRecordId}
        selectedRecordId={selectedRecordId}
        onSelectRecordId={(id) => {
          if (id !== selectedRecordId) {
            setRecordDetail(null)
            setSessionChoice('')
          }
          setSelectedRecordId(id)
          setCreatedLabRequest(null)
          setSubmitError(null)
          setValidationErrors((prev) => ({ ...prev, recordId: undefined }))
        }}
        recordDetail={recordDetail}
        onRecordLoaded={setRecordDetail}
        onExpired={onExpired}
        onlyAssignedInProgress
      />

      {createdLabRequest ? (
        <div className="rxlab-success-stack">
          <div className="rxlab-banner rxlab-banner-success" role="status">
            <strong>Chỉ định thành công</strong>
            <span>
              Yêu cầu xét nghiệm đã được tạo cho bệnh án{' '}
              {formatRecordCode(createdLabRequest.medical_record_id || selectedRecordId)}.
            </span>
          </div>

          <div className="rxlab-card rxlab-result-card">
            <div className="rxlab-card-head">
              <h2 className="rxlab-card-title">Thông tin yêu cầu xét nghiệm</h2>
              <span className="rxlab-status-pill rxlab-status-ok">Đã tạo</span>
            </div>

            <div className="rxlab-meta-grid">
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Mã yêu cầu</span>
                <strong className="rxlab-meta-val">
                  LAB{String(createdLabRequest.lab_request_id ?? createdLabRequest.id ?? '').padStart(3, '0')}
                </strong>
              </div>
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Bệnh án</span>
                <strong className="rxlab-meta-val">
                  {formatRecordCode(createdLabRequest.medical_record_id || selectedRecordId)}
                </strong>
              </div>
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Số xét nghiệm</span>
                <strong className="rxlab-meta-val">
                  {createdLabRequest.items?.length ?? items.length} mục
                </strong>
              </div>
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Thời điểm tạo</span>
                <strong className="rxlab-meta-val">
                  {formatDateTime(createdLabRequest.created_at)}
                </strong>
              </div>
            </div>

            {Array.isArray(createdLabRequest.items) && createdLabRequest.items.length > 0 && (
              <div className="rxlab-result-rows">
                <div className="rxlab-col-headers rxlab-col-grid-lab-view">
                  <span>Tên xét nghiệm</span>
                  <span>Mô tả / Chỉ định</span>
                </div>
                {createdLabRequest.items.map((item, idx) => (
                  <div key={item.id || idx} className="rxlab-result-row rxlab-col-grid-lab-view">
                    <strong>{item.test_name || labs.find(lab => lab.test_code === item.test_code)?.test_name || item.test_code}</strong>
                    <span>{item.description || '—'}</span>
                  </div>
                ))}
              </div>
            )}

            <div className="rxlab-actions-row">
              {targetRecordId && (
                <button
                  type="button"
                  className="rxlab-btn-primary"
                  onClick={() => navigate(`/lab-results/${targetRecordId}`)}
                >
                  Xem yêu cầu
                </button>
              )}
              <button
                type="button"
                className="rxlab-btn-outline"
                onClick={handleResetForNew}
              >
                Tạo yêu cầu khác
              </button>
              {targetRecordId && (
                <button
                  type="button"
                  className="rxlab-btn-outline"
                  onClick={() => navigate(`/medical-records/${targetRecordId}`)}
                >
                  Về bệnh án
                </button>
              )}
            </div>
          </div>
        </div>
      ) : (
        <form className="rxlab-form-stack" onSubmit={handleSubmit} noValidate>
          <div className="rxlab-card rxlab-form-card">
            <div>
              <h2 className="rxlab-card-title">Yêu cầu xét nghiệm</h2>
              <p className="rxlab-card-sub">Chọn các xét nghiệm cần thực hiện cho bệnh án.</p>
            </div>

            <MedicalSessionPicker sessions={sessions} value={medicalSessionId}
              onChange={setSessionChoice} recordDetail={recordDetail}
              hasSessionList={Array.isArray(recordDetail?.sessions)} />

            {recordDetail && !canSubmitForRecord && (
              <div className="rxlab-banner rxlab-banner-error" role="alert">
                <div>
                  <strong>Không thể tạo yêu cầu xét nghiệm cho bệnh án này</strong>
                  <p>{eligibility.reason}</p>
                </div>
              </div>
            )}

            {submitError && (
              <div className="rxlab-banner rxlab-banner-error" role="alert">
                <div>
                  <strong>
                    {submitError.code === '4001' || /không tìm thấy bệnh án/i.test(submitError.message)
                      ? 'Không tìm thấy hồ sơ bệnh án'
                      : 'Không thể tạo yêu cầu xét nghiệm'}
                  </strong>
                  <p>{submitError.message}</p>
                </div>
              </div>
            )}

            {validationErrors.recordId && (
              <div className="rxlab-inline-error">{validationErrors.recordId}</div>
            )}

            <label className="rxlab-field">
              <span className="rxlab-field-label">Lý do chỉ định</span>
              <input
                className="rxlab-input-sm"
                type="text"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Ví dụ: Kiểm tra IgE toàn phần và công thức máu đánh giá dị ứng"
              />
            </label>

            <div className="rxlab-list-section">
              <h3 className="rxlab-section-title">
                Danh sách xét nghiệm &nbsp;•&nbsp; {items.length} mục
              </h3>

              {!labs.length && <div className="rxlab-empty-box" role="status">
                {catalog.status === 'loading' ? 'Đang tải danh mục xét nghiệm…'
                  : catalog.status === 'error' ? 'Không tải được danh mục xét nghiệm.' : 'Danh mục xét nghiệm trống.'}
                {catalog.status !== 'loading' && <button type="button" className="rxlab-btn-outline"
                  onClick={() => setCatalogVersion(v => v + 1)}>Tải lại danh mục</button>}
              </div>}
              {validationErrors.itemsEmpty ? (
                <div className="rxlab-empty-box" role="alert">
                  <strong>{validationErrors.itemsEmpty}</strong>
                  <p>Chưa có xét nghiệm nào được chọn. Vui lòng thêm ít nhất một xét nghiệm.</p>
                  <div className="rxlab-actions-row">
                    <button type="button" className="rxlab-btn-primary" onClick={handleAddRow}>
                      Thử lại
                    </button>
                    {targetRecordId && (
                      <button
                        type="button"
                        className="rxlab-btn-outline"
                        onClick={() => navigate(`/medical-records/${targetRecordId}`)}
                      >
                        Quay lại bệnh án
                      </button>
                    )}
                  </div>
                </div>
              ) : (
                <>
                  <div className="rxlab-col-headers rxlab-col-grid-lab">
                    <span>Xét nghiệm</span>
                    <span>Mô tả / Ghi chú</span>
                    <span className="sr-only">Thao tác</span>
                  </div>

                  <div className="rxlab-rows-list">
                    {items.map((item, index) => {
                      const rowErr = validationErrors.rowErrors?.[index]
                      return (
                        <div
                          key={item.rowKey}
                          className={`rxlab-item-row rxlab-col-grid-lab ${rowErr ? 'rxlab-item-row-error' : ''}`}
                        >
                          <div className="rxlab-cell-wrap">
                            <select
                              className={`rxlab-cell-input ${rowErr ? 'rxlab-input-error' : ''}`}
                              aria-label={`Xét nghiệm dòng ${index + 1}`}
                              value={item.testCode} disabled={!labs.length}
                              onChange={e => handleItemChange(index, 'testCode', e.target.value)}
                            >
                              <option value="">Chọn xét nghiệm</option>
                              {labs.map(lab => <option key={lab.test_code} value={lab.test_code}
                                disabled={items.some((row, i) => i !== index && row.testCode === lab.test_code)}>
                                {lab.test_name} ({lab.test_code})
                              </option>)}
                            </select>
                            {rowErr && <span className="rxlab-field-error">{rowErr}</span>}
                          </div>

                          <input
                            className="rxlab-cell-input"
                            type="text"
                            aria-label={`Mô tả xét nghiệm dòng ${index + 1}`}
                            value={item.description}
                            onChange={(e) => handleItemChange(index, 'description', e.target.value)}
                            placeholder="Ví dụ: Lấy máu tĩnh mạch buổi sáng"
                          />

                          <button
                            type="button"
                            className="rxlab-row-remove"
                            onClick={() => handleRemoveRow(index)}
                            aria-label={`Xóa xét nghiệm dòng ${index + 1}`}
                            title="Xóa dòng này"
                          >
                            ×
                          </button>
                        </div>
                      )
                    })}
                  </div>
                </>
              )}
            </div>

            <div>
              <button type="button" className="rxlab-btn-add" onClick={handleAddRow}>
                ＋ &nbsp;Thêm xét nghiệm
              </button>
            </div>
          </div>

          <div className="rxlab-submit-block">
            <p className="rxlab-footer-note">
              Thông tin yêu cầu và từng xét nghiệm sẽ được lưu riêng trong hồ sơ.
            </p>
            <div className="rxlab-actions-row">
              <button type="submit" className="rxlab-btn-primary" disabled={submitting || !medicalSessionId || !labs.length || !canSubmitForRecord}>
                {submitting ? 'Đang tạo yêu cầu...' : 'Tạo yêu cầu xét nghiệm'}
              </button>
              {targetRecordId && (
                <button
                  type="button"
                  className="rxlab-btn-outline"
                  onClick={() => navigate(`/medical-records/${targetRecordId}`)}
                >
                  Về bệnh án
                </button>
              )}
            </div>
          </div>
        </form>
      )}
    </div>
  )
}
