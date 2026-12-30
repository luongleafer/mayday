import { useState } from 'react'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { navigate } from '../../app/navigation.js'
import { formatDateTime, formatRecordCode } from '../medical-records/model/medicalRecords.js'
import { rxLabApi, rxLabErrorMessage } from './api/rxLab.js'
import { createEmptyMedicineRow, validatePrescriptionForm } from './model/rxLab.js'
import { eligibleSessions, evaluateRecordWriteEligibility, resolveSessionId } from './model/rxLab.js'
import { MedicalSessionPicker } from './MedicalSessionPicker.jsx'
import { RxLabRecordPicker } from './RxLabRecordPicker.jsx'

export function PrescriptionsView({ session, routeRecordId, onExpired }) {
  const [selectedRecordId, setSelectedRecordId] = useState(routeRecordId || '')
  const [recordDetail, setRecordDetail] = useState(null)
  const [sessionChoice, setSessionChoice] = useState('')
  const sessions = eligibleSessions(recordDetail, selectedRecordId)
  const medicalSessionId = resolveSessionId(sessions, sessionChoice)
  const eligibility = evaluateRecordWriteEligibility(recordDetail, session)
  const canSubmitForRecord = eligibility.eligible
  const [catalogVersion, setCatalogVersion] = useState(0)
  const catalog = useFacilityRequest(rxLabApi.getMedicineCatalog, {
    accessToken: session.accessToken, version: catalogVersion, onExpired,
  })
  const catalogItems = Array.isArray(catalog.data) ? catalog.data : catalog.data?.items
  const medicines = Array.isArray(catalogItems) ? catalogItems.filter(med => med?.medicine_name) : []
  const [note, setNote] = useState('')
  const [items, setItems] = useState(() => [createEmptyMedicineRow(1)])
  const [rowCounter, setRowCounter] = useState(2)
  const [validationErrors, setValidationErrors] = useState({})
  const [submitError, setSubmitError] = useState(null)
  const [submitting, setSubmitting] = useState(false)
  const [createdPrescription, setCreatedPrescription] = useState(null)
  const [showCreatedDetail, setShowCreatedDetail] = useState(true)

  function handleAddRow() {
    setItems((prev) => [...prev, createEmptyMedicineRow(rowCounter)])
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
    if (field === 'medicineName' && value.trim()) {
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

    const check = validatePrescriptionForm({ recordId: selectedRecordId, items })
    if (!canSubmitForRecord || !medicalSessionId || !check.valid) {
      setValidationErrors(check.errors)
      return
    }
    setValidationErrors({})
    setSubmitting(true)

    try {
      const created = await rxLabApi.createPrescription(session.accessToken, {
        medicalRecordId: check.parsedRecordId,
        medicalSessionId,
        note,
        items,
      })
      setCreatedPrescription(created)
      setShowCreatedDetail(true)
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
    setCreatedPrescription(null)
    setNote('')
    setItems([createEmptyMedicineRow(rowCounter)])
    setRowCounter((c) => c + 1)
    setValidationErrors({})
    setSubmitError(null)
  }

  const backRecordId =
    createdPrescription?.medical_record_id ||
    selectedRecordId ||
    routeRecordId

  return (
    <div className="rxlab-page-body page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Đơn thuốc &amp; xét nghiệm</span>
        <span aria-hidden="true">›</span>
        <strong>Đơn thuốc</strong>
      </nav>

      <header className="rxlab-heading">
        <div>
          <h1>Đơn thuốc</h1>
          <p>Tạo đơn thuốc mới cho bệnh nhân trong phiên khám hiện tại.</p>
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
          setCreatedPrescription(null)
          setSubmitError(null)
          setValidationErrors((prev) => ({ ...prev, recordId: undefined }))
        }}
        recordDetail={recordDetail}
        onRecordLoaded={setRecordDetail}
        onExpired={onExpired}
        onlyAssignedInProgress
      />

      {createdPrescription ? (
        <div className="rxlab-success-stack">
          <div className="rxlab-banner rxlab-banner-success" role="status">
            <strong>Đơn thuốc mới đã được lưu.</strong>
            <span>
              Đơn thuốc đã được liên kết với bệnh án{' '}
              {formatRecordCode(createdPrescription.medical_record_id || selectedRecordId)}.
            </span>
          </div>

          <div className="rxlab-card rxlab-result-card">
            <div className="rxlab-card-head">
              <h2 className="rxlab-card-title">Thông tin đơn thuốc</h2>
              <span className="rxlab-status-pill rxlab-status-ok">Đã tạo</span>
            </div>

            <div className="rxlab-meta-grid">
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Mã đơn thuốc</span>
                <strong className="rxlab-meta-val">
                  RX{String(createdPrescription.prescription_id ?? '').padStart(3, '0')}
                </strong>
              </div>
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Số loại thuốc</span>
                <strong className="rxlab-meta-val">
                  {createdPrescription.total_medicines ?? createdPrescription.items?.length ?? items.length} loại
                </strong>
              </div>
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Mã bệnh án</span>
                <strong className="rxlab-meta-val">
                  {formatRecordCode(createdPrescription.medical_record_id || selectedRecordId)}
                </strong>
              </div>
              <div className="rxlab-meta-item">
                <span className="rxlab-meta-label">Thời điểm tạo</span>
                <strong className="rxlab-meta-val">
                  {formatDateTime(createdPrescription.created_at)}
                </strong>
              </div>
            </div>

            {showCreatedDetail && Array.isArray(createdPrescription.items) && createdPrescription.items.length > 0 && (
              <div className="rxlab-result-rows">
                <div className="rxlab-col-headers rxlab-col-grid-rx-view">
                  <span>Thuốc</span>
                  <span>Liều dùng</span>
                  <span>Tần suất</span>
                  <span>Thời gian</span>
                  <span>Hướng dẫn</span>
                </div>
                {createdPrescription.items.map((med, idx) => (
                  <div key={med.prescription_item_id || idx} className="rxlab-result-row rxlab-col-grid-rx-view">
                    <strong>{med.medicine_name}</strong>
                    <span>{med.dosage || '—'}</span>
                    <span>{med.frequency || '—'}</span>
                    <span>{med.duration || '—'}</span>
                    <span>{med.instruction || '—'}</span>
                  </div>
                ))}
              </div>
            )}

            <div className="rxlab-actions-row">
              <button
                type="button"
                className="rxlab-btn-outline"
                onClick={() => setShowCreatedDetail((v) => !v)}
              >
                {showCreatedDetail ? 'Ẩn chi tiết đơn' : 'Xem đơn thuốc'}
              </button>
              <button
                type="button"
                className="rxlab-btn-outline"
                onClick={handleResetForNew}
              >
                Kê đơn mới
              </button>
              {backRecordId && (
                <button
                  type="button"
                  className="rxlab-btn-primary"
                  onClick={() => navigate(`/medical-records/${backRecordId}`)}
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
              <h2 className="rxlab-card-title">Đơn thuốc</h2>
              <p className="rxlab-card-sub">Nhập danh sách thuốc được kê cho bệnh nhân.</p>
            </div>

            <MedicalSessionPicker sessions={sessions} value={medicalSessionId}
              onChange={setSessionChoice} recordDetail={recordDetail}
              hasSessionList={Array.isArray(recordDetail?.sessions)} />

            {recordDetail && !canSubmitForRecord && (
              <div className="rxlab-banner rxlab-banner-error" role="alert">
                <div>
                  <strong>Không thể kê đơn cho bệnh án này</strong>
                  <p>{eligibility.reason}</p>
                </div>
              </div>
            )}

            {submitError && (
              <div className="rxlab-banner rxlab-banner-error" role="alert">
                <div>
                  <strong>
                    {submitError.code === '3105'
                      ? 'Không thể kê đơn cho bệnh án này'
                      : 'Không thể lưu đơn thuốc'}
                  </strong>
                  <p>{submitError.message}</p>
                  {submitError.code === '3105' && (
                    <p className="rxlab-banner-sub">Dữ liệu đơn thuốc chưa được lưu trên hệ thống.</p>
                  )}
                </div>
              </div>
            )}

            {validationErrors.recordId && (
              <div className="rxlab-inline-error">{validationErrors.recordId}</div>
            )}

            <label className="rxlab-field">
              <span className="rxlab-field-label">Chẩn đoán</span>
              <input
                className="rxlab-input-sm"
                type="text"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Ví dụ: Mề đay — tái khám"
              />
            </label>

            <div className="rxlab-list-section">
              <h3 className="rxlab-section-title">
                Danh sách thuốc &nbsp;•&nbsp; {items.length} loại
              </h3>

              {!medicines.length && <div className="rxlab-empty-box" role="status">
                {catalog.status === 'loading' ? 'Đang tải danh mục thuốc…'
                  : catalog.status === 'error' ? 'Không tải được danh mục thuốc.' : 'Danh mục thuốc trống.'}
                {catalog.status !== 'loading' && <button type="button" className="rxlab-btn-outline"
                  onClick={() => setCatalogVersion(v => v + 1)}>Tải lại danh mục</button>}
              </div>}

              {validationErrors.itemsEmpty ? (
                <div className="rxlab-empty-box" role="alert">
                  <strong>{validationErrors.itemsEmpty}</strong>
                  <p>Chưa có thuốc nào trong đơn. Vui lòng thêm ít nhất một thuốc trước khi lưu.</p>
                  <div className="rxlab-actions-row">
                    <button type="button" className="rxlab-btn-primary" onClick={handleAddRow}>
                      Thử lại
                    </button>
                    {backRecordId && (
                      <button
                        type="button"
                        className="rxlab-btn-outline"
                        onClick={() => navigate(`/medical-records/${backRecordId}`)}
                      >
                        Quay lại bệnh án
                      </button>
                    )}
                  </div>
                </div>
              ) : (
                <>
                  <div className="rxlab-col-headers rxlab-col-grid-rx">
                    <span>Thuốc</span>
                    <span>Liều dùng</span>
                    <span>Tần suất</span>
                    <span>Thời gian</span>
                    <span>Ghi chú</span>
                    <span className="sr-only">Thao tác</span>
                  </div>

                  <div className="rxlab-rows-list">
                    {items.map((item, index) => {
                      const rowErr = validationErrors.rowErrors?.[index]
                      return (
                        <div
                          key={item.rowKey}
                          className={`rxlab-item-row rxlab-col-grid-rx ${rowErr ? 'rxlab-item-row-error' : ''}`}
                        >
                          <div className="rxlab-cell-wrap">
                            <select
                              className={`rxlab-cell-input ${rowErr ? 'rxlab-input-error' : ''}`}
                              aria-label={`Thuốc dòng ${index + 1}`}
                              value={item.medicineName}
                              disabled={!medicines.length}
                              onChange={(e) => handleItemChange(index, 'medicineName', e.target.value)}
                            >
                              <option value="">Chọn thuốc</option>
                              {medicines.map((med) => (
                                <option
                                  key={med.medicine_code || med.medicine_name}
                                  value={med.medicine_name}
                                  disabled={items.some((row, i) => i !== index && row.medicineName === med.medicine_name)}
                                >
                                  {med.medicine_name}
                                  {med.active_ingredient ? ` (${med.active_ingredient})` : ''}
                                </option>
                              ))}
                            </select>
                            {rowErr && <span className="rxlab-field-error">{rowErr}</span>}
                          </div>

                          <input
                            className="rxlab-cell-input"
                            type="text"
                            aria-label={`Liều dùng dòng ${index + 1}`}
                            value={item.dosage}
                            onChange={(e) => handleItemChange(index, 'dosage', e.target.value)}
                            placeholder="1 viên"
                          />

                          <input
                            className="rxlab-cell-input"
                            type="text"
                            aria-label={`Tần suất dòng ${index + 1}`}
                            value={item.frequency}
                            onChange={(e) => handleItemChange(index, 'frequency', e.target.value)}
                            placeholder="2 lần/ngày"
                          />

                          <input
                            className="rxlab-cell-input"
                            type="text"
                            aria-label={`Thời gian dòng ${index + 1}`}
                            value={item.duration}
                            onChange={(e) => handleItemChange(index, 'duration', e.target.value)}
                            placeholder="5 ngày"
                          />

                          <input
                            className="rxlab-cell-input"
                            type="text"
                            aria-label={`Ghi chú dòng ${index + 1}`}
                            value={item.instruction}
                            onChange={(e) => handleItemChange(index, 'instruction', e.target.value)}
                            placeholder="Sau ăn"
                          />

                          <button
                            type="button"
                            className="rxlab-row-remove"
                            onClick={() => handleRemoveRow(index)}
                            aria-label={`Xóa thuốc dòng ${index + 1}`}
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
                ＋ &nbsp;Thêm thuốc
              </button>
            </div>
          </div>

          <div className="rxlab-submit-block">
            <p className="rxlab-footer-note">
              {selectedRecordId
                ? `Thông tin thuốc sẽ được lưu cùng bệnh án ${formatRecordCode(selectedRecordId)}.`
                : 'Chọn hồ sơ bệnh án để lưu đơn thuốc.'}
            </p>
            <div className="rxlab-actions-row">
              <button type="submit" className="rxlab-btn-primary" disabled={submitting || !medicalSessionId || !canSubmitForRecord}>
                {submitting ? 'Đang lưu đơn thuốc...' : 'Kê đơn thuốc mới'}
              </button>
              {backRecordId && (
                <button
                  type="button"
                  className="rxlab-btn-outline"
                  onClick={() => navigate(`/medical-records/${backRecordId}`)}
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
