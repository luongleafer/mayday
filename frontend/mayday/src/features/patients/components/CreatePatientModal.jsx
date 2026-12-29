import { useState } from 'react'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { WheelDateInput } from '../../../shared/ui/WheelDateInput.jsx'
import { patientErrorMessage, patientsApi } from '../api/patients.js'
import {
  buildCreatePatientPayload,
  formatPatientCode,
  formatPhoneDisplay,
  normalizePhone,
  validateCreatePatient,
} from '../model/patients.js'

const initialForm = {
  fullName: '',
  phone: '',
  password: '',
  gender: '',
  dateOfBirth: '',
  province: '',
  ward: '',
  addressDetail: '',
  hisCode: '',
  occupation: '',
  ethnic: '',
  insuranceCardNumber: '',
  insuranceExpireDate: '',
  guardianInfo: '',
  guardianPhone: '',
}

export function CreatePatientModal({
  accessToken,
  onExpired,
  onDismiss,
  onCreated,
  onLookupExisting,
  onStartMedicalRecord,
  api = patientsApi,
}) {
  const [values, setValues] = useState(initialForm)
  const [fieldErrors, setFieldErrors] = useState({})
  const [duplicatePhone, setDuplicatePhone] = useState('')
  const [submitError, setSubmitError] = useState('')
  const [showExtra, setShowExtra] = useState(false)
  const [busy, setBusy] = useState(false)
  const [createdPatient, setCreatedPatient] = useState(null)

  function updateField(field, value) {
    setValues((current) => ({ ...current, [field]: value }))
    setFieldErrors((current) => (current[field] ? { ...current, [field]: '' } : current))
    if (field === 'phone') setDuplicatePhone('')
    if (submitError) setSubmitError('')
  }

  async function handleSubmit(event) {
    event.preventDefault()
    if (busy) return
    const errors = validateCreatePatient(values)
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors)
      return
    }

    setBusy(true)
    setSubmitError('')
    setDuplicatePhone('')

    try {
      const payload = buildCreatePatientPayload(values)
      const data = await api.create(payload, { accessToken })
      const createdPatient = {
        user_id: data?.user_id,
        full_name: data?.full_name || payload.full_name,
        phone: data?.phone || payload.phone,
        gender: data?.gender,
      }
      setCreatedPatient(createdPatient)
      onCreated?.(createdPatient)
    } catch (error) {
      if (error.status === 401) {
        onExpired?.(accessToken)
        return
      }
      if (String(error.code) === '3006') {
        const normalized = normalizePhone(values.phone)
        setFieldErrors((current) => ({
          ...current,
          phone: 'Số điện thoại này đã có trong hệ thống.',
        }))
        setDuplicatePhone(normalized)
      } else {
        setSubmitError(patientErrorMessage(error))
      }
    } finally {
      setBusy(false)
    }
  }

  if (createdPatient) {
    return (
      <Modal
        title="Đã tạo bệnh nhân"
        subtitle="Bệnh nhân mới đã được thêm vào hệ thống."
        compact
        onDismiss={onDismiss}
      >
        <div className="patient-created-box" role="status">
          <strong>{createdPatient.full_name}</strong>
          <span>
            {formatPatientCode(createdPatient.user_id)} • {formatPhoneDisplay(createdPatient.phone)}
          </span>
        </div>
        <div className="patient-created-actions">
          <button
            className="button button-primary"
            type="button"
            data-initial-focus
            onClick={() => onStartMedicalRecord(createdPatient)}
          >
            Tạo bệnh án
          </button>
          <button
            className="button button-secondary"
            type="button"
            onClick={onDismiss}
          >
            Về danh sách bệnh nhân
          </button>
        </div>
      </Modal>
    )
  }

  return (
    <Modal
      title="Thêm bệnh nhân"
      subtitle="Nhập thông tin nhận diện của bệnh nhân."
      busy={busy}
      onDismiss={onDismiss}
      footer={(close) => (
        <>
          <button className="button button-secondary" type="button" onClick={close} disabled={busy}>
            Hủy
          </button>
          <button className="button button-primary" type="submit" form="create-patient-form" disabled={busy}>
            {busy ? 'Đang tạo…' : 'Tạo bệnh nhân'}
          </button>
        </>
      )}
    >
      <form id="create-patient-form" className="patient-form" onSubmit={handleSubmit} noValidate>
        {submitError && (
          <div className="notice notice-error" role="alert">
            <p>{submitError}</p>
          </div>
        )}

        <div className="field">
          <label htmlFor="patient-full-name">Họ tên</label>
          <input
            id="patient-full-name"
            className="text-input"
            type="text"
            data-initial-focus
            placeholder="Ví dụ: Đỗ Thu Trang"
            value={values.fullName}
            disabled={busy}
            aria-invalid={Boolean(fieldErrors.fullName) || undefined}
            onChange={(event) => updateField('fullName', event.target.value)}
          />
          {fieldErrors.fullName && <p className="field-error">{fieldErrors.fullName}</p>}
        </div>

        <div className="field">
          <label htmlFor="patient-phone">Số điện thoại</label>
          <input
            id="patient-phone"
            className="text-input"
            type="tel"
            inputMode="tel"
            placeholder="Ví dụ: 0968 123 456"
            value={values.phone}
            disabled={busy}
            aria-invalid={Boolean(fieldErrors.phone) || undefined}
            onChange={(event) => updateField('phone', event.target.value)}
          />
          {fieldErrors.phone && <p className="field-error">{fieldErrors.phone}</p>}
          {duplicatePhone && (
            <button
              className="patient-inline-link"
              type="button"
              onClick={() => onLookupExisting(duplicatePhone)}
            >
              Tra cứu bản ghi hiện có
            </button>
          )}
        </div>

        <div className="field">
          <label htmlFor="patient-password">Mật khẩu khởi tạo</label>
          <input
            id="patient-password"
            className="text-input"
            type="password"
            placeholder="Tối thiểu 6 ký tự (dùng cho tài khoản bệnh nhân)"
            value={values.password}
            disabled={busy}
            aria-invalid={Boolean(fieldErrors.password) || undefined}
            onChange={(event) => updateField('password', event.target.value)}
          />
          {fieldErrors.password && <p className="field-error">{fieldErrors.password}</p>}
        </div>

        <div className="patient-extra-toggle">
          <button
            type="button"
            className="patient-inline-link"
            onClick={() => setShowExtra((open) => !open)}
          >
            {showExtra ? 'Ẩn thông tin bổ sung' : 'Thêm thông tin y tế bổ sung (không bắt buộc)'}
          </button>
        </div>

        {showExtra && (
          <div className="patient-extra-grid">
            <div className="field">
              <label htmlFor="patient-gender">Giới tính</label>
              <select
                id="patient-gender"
                className="text-input"
                value={values.gender}
                disabled={busy}
                onChange={(event) => updateField('gender', event.target.value)}
              >
                <option value="">Chọn giới tính</option>
                <option value="Nam">Nam</option>
                <option value="Nu">Nữ</option>
                <option value="Khac">Khác</option>
              </select>
            </div>

            <div className="field">
              <label htmlFor="patient-dob">Ngày sinh</label>
              <WheelDateInput
                id="patient-dob"
                value={values.dateOfBirth}
                max={undefined}
                disabled={busy}
                onChange={(event) => updateField('dateOfBirth', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-province">Tỉnh/Thành phố</label>
              <input
                id="patient-province"
                className="text-input"
                type="text"
                value={values.province}
                disabled={busy}
                onChange={(event) => updateField('province', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-ward">Xã/Phường</label>
              <input
                id="patient-ward"
                className="text-input"
                type="text"
                value={values.ward}
                disabled={busy}
                onChange={(event) => updateField('ward', event.target.value)}
              />
            </div>

            <div className="field patient-extra-full">
              <label htmlFor="patient-address">Địa chỉ chi tiết</label>
              <input
                id="patient-address"
                className="text-input"
                type="text"
                value={values.addressDetail}
                disabled={busy}
                onChange={(event) => updateField('addressDetail', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-occupation">Nghề nghiệp</label>
              <input
                id="patient-occupation"
                className="text-input"
                type="text"
                value={values.occupation}
                disabled={busy}
                onChange={(event) => updateField('occupation', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-ethnic">Dân tộc</label>
              <input
                id="patient-ethnic"
                className="text-input"
                type="text"
                value={values.ethnic}
                disabled={busy}
                onChange={(event) => updateField('ethnic', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-insurance">Số thẻ BHYT</label>
              <input
                id="patient-insurance"
                className="text-input"
                type="text"
                value={values.insuranceCardNumber}
                disabled={busy}
                onChange={(event) => updateField('insuranceCardNumber', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-insurance-exp">Ngày hết hạn BHYT</label>
              <WheelDateInput
                id="patient-insurance-exp"
                value={values.insuranceExpireDate}
                max={null}
                disabled={busy}
                onChange={(event) => updateField('insuranceExpireDate', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-guardian">Người nhà liên hệ</label>
              <input
                id="patient-guardian"
                className="text-input"
                type="text"
                value={values.guardianInfo}
                disabled={busy}
                onChange={(event) => updateField('guardianInfo', event.target.value)}
              />
            </div>

            <div className="field">
              <label htmlFor="patient-guardian-phone">SĐT người nhà</label>
              <input
                id="patient-guardian-phone"
                className="text-input"
                type="tel"
                value={values.guardianPhone}
                disabled={busy}
                onChange={(event) => updateField('guardianPhone', event.target.value)}
              />
            </div>
          </div>
        )}
      </form>
    </Modal>
  )
}
