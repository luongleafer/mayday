import { useId, useRef, useState } from 'react'
import { Modal } from '../../shared/ui/Modal.jsx'
import { mediaApi } from '../media/api.js'
import { LucianUpload } from '../media/LucianUpload.jsx'
import { SymptomSlider } from './SymptomSlider.jsx'
import { lesionError, lesionsApi, milestones, tags } from './api.js'

const symptoms = { itch_score: 'Ngứa', pain_score: 'Đau', burn_score: 'Rát' }
function Input({ label, name, record, type = 'text', required = false, ...props }) {
  const value = record?.[name] ?? ''
  return <label>{label}{required && ' *'}<input className="text-input" name={name} type={type}
    defaultValue={type === 'datetime-local' ? value.replace(' ', 'T').slice(0, 16) : value} required={required} {...props} /></label>
}

function ContextFields({ record }) {
  return <details className="lesion-context" open={Boolean(record)}>
    <summary>Bối cảnh &amp; thuốc đã dùng</summary>
    <div className="lesion-form-grid">
      <label>Bối cảnh (mỗi dòng một mục)<textarea className="text-input" name="context_tags" rows={3}
        defaultValue={tags(record?.context_tags).join('\n')} placeholder={'Sau ăn\nSau vận động'} /></label>
      <Input label="Bối cảnh khác" name="context_other" record={record} />
      <Input label="Tên thuốc" name="medication_name" record={record} />
      <Input label="Đã dùng trước đó" name="medication_taken_ago" record={record} type="number" min="0" step="any" />
      <label>Đơn vị thời gian<select className="text-input" name="medication_unit" defaultValue={record?.medication_unit ?? ''}>
        <option value="">Chọn đơn vị</option><option value="hour">Giờ</option><option value="day">Ngày</option>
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
  const [source, setSource] = useState('existing')
  const [uploaded, setUploaded] = useState(null)
  const label = { Episode: 'đợt tổn thương', Location: 'vị trí tổn thương', Photo: 'ảnh tiến triển' }[kind]
  const edit = Boolean(record)

  async function submit(event) {
    event.preventDefault()
    if (lock.current) return
    const data = new FormData(event.currentTarget)
    const read = (key) => String(data.get(key) ?? '').trim()
    const options = { accessToken: session.accessToken }
    lock.current = true
    setBusy(true)
    setError('')
    try {
      const entityId = record?.[{ Episode: 'episode_id', Location: 'lesion_location_id', Photo: 'photo_id' }[kind]] ?? record?.id
      if (remove) await lesionsApi['delete' + kind](entityId, options)
      else {
        const body = {}
        const keys = kind === 'Photo'
          ? ['milestone', 'itch_score', 'pain_score', 'burn_score', 'hives_count', 'local_auas', 'annotated_url']
          : [kind === 'Episode' ? 'name' : 'body_part', 'occurred_at', 'context_other', 'medication_name', 'medication_taken_ago', 'medication_unit']
        if (kind === 'Episode') keys.push('description')
        if (kind === 'Photo' && !edit) keys.push('taken_at')
        for (const key of keys) {
          const value = read(key)
          if (value || edit && record[key] != null) body[key] = key.endsWith('_at') && value ? value.replace('T', ' ') + ':00' : value
        }
        if (kind !== 'Photo' && !read(kind === 'Episode' ? 'name' : 'body_part')) throw new Error('Vui lòng nhập tên hợp lệ.')
        if (kind === 'Episode' && !edit && !read('medical_record_id')) throw new Error('Vui lòng nhập mã hồ sơ bệnh án.')
        if (kind !== 'Photo') body.context_tags = JSON.stringify(read('context_tags').split('\n').map((value) => value.trim()).filter(Boolean))
        if (kind === 'Photo') {
          for (const key of Object.keys(symptoms)) {
            if (Number(body[key]) < 0 || Number(body[key]) > 10) throw new Error('Điểm triệu chứng phải từ 0 đến 10.')
          }
          if (!Object.hasOwn(milestones, body.milestone)) throw new Error('Vui lòng chọn mốc tiến triển.')
          if (!edit) {
            let attachmentId = read('attachment_id')
            if (source === 'upload') {
              attachmentId = uploaded?.id ?? uploaded?.attachment_id
              if (!attachmentId) {
                const file = data.get('file')
                if (!file?.name || !file.type.startsWith('image/')) throw new Error('Vui lòng chọn tệp ảnh hợp lệ.')
                if (file.size > 10 * 1024 * 1024) throw new Error('Ảnh phải có dung lượng tối đa 10 MB.')
                const upload = new FormData()
                upload.set('file', file)
                upload.set('media_type', 'image')
                const result = await mediaApi.upload(upload, options)
                setUploaded(result)
                attachmentId = result?.id ?? result?.attachment_id
              }
            }
            if (!attachmentId) throw new Error('Vui lòng chọn ảnh từ kho hoặc tải ảnh mới.')
            body.attachment_id = String(attachmentId)
            body.episode_id = episodeId
            if (locationId) body.location_id = locationId
          }
        } else if (!edit) {
          if (kind === 'Episode') body.medical_record_id = read('medical_record_id')
          else body.episode_id = episodeId
        }
        if (edit) await lesionsApi['update' + kind](entityId, body, options)
        else await lesionsApi['create' + kind](body, options)
      }
      onSaved(remove ? 'Đã xóa ' + label + '.' : 'Đã lưu ' + label + '.')
    } catch (failure) {
      if (failure.status === 401) onExpired(session.accessToken)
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
        disabled={busy || closing}>{busy ? 'Đang lưu…' : remove ? 'Xác nhận xóa' : 'Lưu thông tin'}</button>
    </>}>
    <form id={formId} onSubmit={submit}><fieldset className="lesion-fields" disabled={busy}>
      {remove ? <p>{kind === 'Episode' ? 'Đợt tổn thương và dữ liệu vị trí, ảnh liên quan có thể bị xóa. Thao tác này không thể hoàn tác.'
        : kind === 'Location' ? 'Xóa vị trí này và xử lý các ảnh liên quan theo quy định của hệ thống. Thao tác này không thể hoàn tác.'
          : 'Xóa ảnh khỏi quá trình theo dõi. Ảnh gốc vẫn có trong kho ảnh.'}</p>
        : kind === 'Photo' ? <>
          {!edit && <>
            <div className="lesion-source"><button type="button" aria-pressed={source === 'existing'} onClick={() => setSource('existing')}>Dùng ảnh trong kho</button>
              <button type="button" aria-pressed={source === 'upload'} onClick={() => setSource('upload')}>Tải ảnh mới</button></div>
            {source === 'existing' ? <Input label="Mã ảnh trong kho" name="attachment_id" required /> : uploaded
              ? <p role="status">Ảnh đã tải lên kho. Bạn có thể thử lưu lại thông tin tiến triển.</p> : <LucianUpload busy={busy} />}
            <Input label="Thời điểm chụp" name="taken_at" type="datetime-local" />
          </>}
          <label>Mốc tiến triển<select className="text-input" name="milestone" defaultValue={record?.milestone ?? 'start'} required>
            {Object.entries(milestones).map(([key, value]) => <option key={key} value={key}>{value}</option>)}
          </select></label>
          <div className="lesion-sliders">{Object.entries(symptoms).map(([key, value]) =>
            <SymptomSlider key={key} name={key} label={value} initialValue={record?.[key]} />)}</div>
          <div className="lesion-form-grid">
            <Input label="Số nốt sẩn" name="hives_count" type="number" min="0" step="1" record={record} />
            <Input label="Chỉ số AUAS cục bộ" name="local_auas" type="number" min="0" step="any" record={record} />
          </div>
          <Input label="URL ảnh chú thích (nếu có)" name="annotated_url" type="url" record={record} />
        </> : <>
          {kind === 'Episode' && !edit && <Input label="Mã hồ sơ bệnh án" name="medical_record_id" required />}
          <Input label={kind === 'Episode' ? 'Tên đợt tổn thương' : 'Vị trí cơ thể'} name={kind === 'Episode' ? 'name' : 'body_part'} record={record} required />
          <Input label="Thời điểm xuất hiện" name="occurred_at" type="datetime-local" record={record} />
          {kind === 'Episode' && <label>Mô tả<textarea className="text-input" name="description" rows={3} defaultValue={record?.description} /></label>}
          <ContextFields record={record} />
        </>}
      {error && <p className="notice notice-error" role="alert">{error}</p>}
    </fieldset></form>
  </Modal>
}
