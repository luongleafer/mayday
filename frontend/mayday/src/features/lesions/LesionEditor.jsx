import { useId, useRef, useState } from 'react'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { formatDateOnly, formatRecordCode, getStatusMeta } from '../medical-records/model/medicalRecords.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { SymptomSlider } from './SymptomSlider.jsx'
import { lesionError, lesionsApi, milestones, tags } from './api.js'
import { lesionPayload, symptomFields as symptoms, toLocalDateTime } from './model.js'
function Input({ label, name, record, type = 'text', required = false, ...props }) {
  const value = record?.[name] ?? ''
  return <label>{label}{required && ' *'}<input className="text-input" name={name} type={type}
    defaultValue={type === 'datetime-local' ? toLocalDateTime(value) : value} step={type === 'datetime-local' ? '1' : undefined} required={required} {...props} /></label>
}

function ContextFields({ record }) {
  const initialTags = tags(record?.context_tags)
  const initialOther = initialTags.length === 1 && initialTags[0].toLowerCase() === 'khac'
  const [other, setOther] = useState(initialOther)
  const [contextTags, setContextTags] = useState(() => initialOther ? '' : initialTags.join('\n'))
  const [contextOther, setContextOther] = useState(record?.context_other ?? '')
  const unit = record?.medication_unit ?? ''
  return <details className="lesion-context" open={Boolean(record)}>
    <summary>Bối cảnh &amp; thuốc đã dùng</summary>
    <div className="lesion-form-grid">
      <label>Bối cảnh<select className="text-input" name="context_mode" value={other ? 'other' : 'tags'} onChange={event => setOther(event.target.value === 'other')}>
        <option value="tags">Các bối cảnh đã ghi nhận</option><option value="other">Khác</option>
      </select></label>
      {other ? <label>Mô tả bối cảnh khác *<input className="text-input" name="context_other" value={contextOther} onChange={event => setContextOther(event.target.value)} required /></label> :
        <label>Bối cảnh (mỗi dòng một mục)<textarea className="text-input" name="context_tags" rows={3}
          value={contextTags} onChange={event => setContextTags(event.target.value)} placeholder={'Sau ăn\nSau vận động'} /></label>}
      <Input label="Tên thuốc" name="medication_name" maxLength={255} record={record} />
      <Input label="Đã dùng trước đó" name="medication_taken_ago" maxLength={100} record={record} />
      <label>Đơn vị thời gian<select className="text-input" name="medication_unit" defaultValue={unit}>
        <option value="">Chọn đơn vị</option><option value="hour">Giờ</option><option value="day">Ngày</option>
        {unit && !['hour', 'day'].includes(unit) && <option value={unit}>{unit}</option>}
      </select></label>
    </div>
  </details>
}

export function LesionEditor({ action, episodeId, locationId, session, onExpired, onDismiss, onSaved }) {
  const { kind, record, remove } = action
  const formId = useId()
  const lock = useRef(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const label = { Episode: 'đợt tổn thương', Location: 'vị trí tổn thương', Photo: 'ảnh tiến triển' }[kind]
  const edit = Boolean(record)
  const needsRecord = kind === 'Episode' && !edit && !remove
  const [selectedRecordId, setSelectedRecordId] = useState('')
  const [recordsVersion, setRecordsVersion] = useState(0)
  const recordsRequest = useFacilityRequest(needsRecord ? lesionsApi.eligibleRecords : null, {
    version: recordsVersion, accessToken: session.accessToken, onExpired,
  })
  const eligibleRecords = Array.isArray(recordsRequest.data) ? recordsRequest.data : []
  const medicalRecordId = eligibleRecords.length === 1
    ? String(eligibleRecords[0].medical_record_id)
    : eligibleRecords.some(item => String(item.medical_record_id) === selectedRecordId) ? selectedRecordId : ''
  const canSubmit = !needsRecord || Boolean(medicalRecordId)

  async function submit(event) {
    event.preventDefault()
    if (lock.current || !canSubmit) return
    const data = new FormData(event.currentTarget)
    const options = { accessToken: session.accessToken }
    lock.current = true
    setBusy(true)
    setError('')
    try {
      const entityId = record?.[{ Episode: 'episode_id', Location: 'lesion_location_id', Photo: 'photo_id' }[kind]] ?? record?.id
      if (remove) await lesionsApi['delete' + kind](entityId, options)
      else {
        const body = lesionPayload(kind, data, { record, episodeId, locationId })
        if (edit) await lesionsApi['update' + kind](entityId, body, options)
        else await lesionsApi['create' + kind](body, options)
      }
      onSaved(remove ? 'Đã xóa ' + label + '.' : 'Đã lưu ' + label + '.')
    } catch (failure) {
      if (failure.status === 401) onExpired?.(session.accessToken)
      else setError(failure.status || failure.code ? lesionError(failure) : failure.message)
    } finally {
      lock.current = false
      setBusy(false)
    }
  }
  return <Modal className="lesion-editor" title={(remove ? 'Xóa ' : edit ? 'Chỉnh sửa ' : 'Thêm ') + label}
    busy={busy} onDismiss={onDismiss} footer={(close, closing) => <>
      <button className="button button-quiet" onClick={close} disabled={busy || closing}>Hủy</button>
      <button className={'button ' + (remove ? 'button-danger' : 'button-primary')} type="submit" form={formId}
        disabled={busy || closing || !canSubmit}>{busy ? 'Đang lưu…' : remove ? 'Xác nhận xóa' : 'Lưu thông tin'}</button>
    </>}>
    <form id={formId} onSubmit={submit}><fieldset className="lesion-fields" disabled={busy}>
      {remove ? <p>{kind === 'Episode' ? 'Xác nhận xóa đợt tổn thương này. Dữ liệu vị trí và ảnh liên quan có thể ngăn thao tác xóa.'
        : kind === 'Location' ? 'Xác nhận xóa vị trí này. Ảnh liên quan có thể ngăn thao tác xóa.'
          : 'Xóa ảnh khỏi quá trình theo dõi. Ảnh gốc vẫn có trong kho ảnh.'}</p>
        : kind === 'Photo' ? <>
          {!edit && <>
            <Input label="Mã ảnh đính kèm của bệnh án" name="attachment_id" required inputMode="numeric" pattern="[1-9][0-9]*" />
            <p className="lesion-field-help">Ảnh phải được đính kèm vào cùng bệnh án của đợt tổn thương.</p>
            <Input label="Thời điểm chụp" name="taken_at" type="datetime-local" />
          </>}
          <label>Mốc tiến triển<select className="text-input" name="milestone" defaultValue={record?.milestone ?? 'start'} required>
            {Object.entries(milestones).map(([key, value]) => <option key={key} value={key}>{value}</option>)}
          </select></label>
          <div className="lesion-sliders">{Object.entries(symptoms).map(([key, value]) =>
            <SymptomSlider key={key} name={key} label={value} initialValue={record?.[key]} disabled={busy} />)}</div>
          <div className="lesion-form-grid">
            <Input label="Số nốt sẩn" name="hives_count" type="number" min="0" max="2147483647" step="1" record={record} />
            <Input label="Chỉ số AUAS cục bộ" name="local_auas" type="number" min="0" max="999.99" step="0.01" record={record} />
          </div>
          <Input label="URL ảnh chú thích (nếu có)" name="annotated_url" type="url" maxLength={500} record={record} />
        </> : <>
          {needsRecord && <>
            {recordsRequest.status === 'loading' && <p role="status">Đang tải hồ sơ bệnh án…</p>}
            {recordsRequest.status === 'error' && <div>
              <p className="notice notice-error" role="alert">{lesionError(recordsRequest.error)}</p>
              <button className="button button-secondary" type="button" onClick={() => setRecordsVersion(current => current + 1)}>Tải lại hồ sơ</button>
            </div>}
            {recordsRequest.status === 'success' && (eligibleRecords.length === 0
              ? <p role="status">Bạn chưa có hồ sơ bệnh án mạn còn mở để tạo đợt tổn thương.</p>
              : <label>Hồ sơ bệnh án *
                <select className="text-input" name="medical_record_id" required value={medicalRecordId} onChange={event => setSelectedRecordId(event.target.value)}>
                  <option value="" disabled>Chọn hồ sơ bệnh án</option>
                  {eligibleRecords.map(item => (
                    <option key={item.medical_record_id} value={item.medical_record_id}>
                      {formatRecordCode(item.medical_record_id)} · {getStatusMeta(item.status).label}
                      {item.first_visit_at && ` · Khám lần đầu ${formatDateOnly(item.first_visit_at)}`}
                    </option>
                  ))}
                </select>
              </label>)}
          </>}
          <Input label={kind === 'Episode' ? 'Tên đợt tổn thương' : 'Vị trí cơ thể'} name={kind === 'Episode' ? 'name' : 'body_part'} record={record} maxLength={255} required />
          <Input label="Thời điểm xuất hiện" name="occurred_at" type="datetime-local" record={record} />
          {kind === 'Episode' && <label>Mô tả<textarea className="text-input" name="description" rows={3} defaultValue={record?.description} /></label>}
          <ContextFields record={record} />
        </>}
      {error && <p className="notice notice-error" role="alert">{error}</p>}
    </fieldset></form>
  </Modal>
}
