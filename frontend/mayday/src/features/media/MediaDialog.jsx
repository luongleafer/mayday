import { useId, useRef, useState } from 'react'
import { Modal } from '../../shared/ui/Modal.jsx'
import { mediaApi, mediaError } from './api.js'
import { LucianUpload } from './LucianUpload.jsx'

const labels = {
  upload: ['Tải ảnh lên kho', 'Tải ảnh lên', 'Đã tải ảnh lên kho.'],
  link: ['Gắn ảnh vào câu trả lời', 'Gắn ảnh', 'Đã gắn ảnh vào câu trả lời.'],
  remove: ['Xóa ảnh khỏi kho?', 'Xóa ảnh', 'Đã xóa ảnh khỏi kho.'],
  unlink: ['Gỡ ảnh khỏi câu trả lời?', 'Gỡ liên kết', 'Đã gỡ liên kết ảnh.'],
  void: ['Hủy ảnh lâm sàng?', 'Void ảnh', 'Đã hủy ảnh.'],
}

export function MediaDialog({ action, session, answerId, onExpired, onDismiss, onSaved }) {
  const { mode, item } = action
  const [title, submitLabel, success] = labels[mode]
  const formId = useId()
  const lock = useRef(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const destructive = mode === 'remove' || mode === 'unlink' || mode === 'void'

  async function submit(event) {
    event.preventDefault()
    if (lock.current) return
    const data = new FormData(event.currentTarget)
    const options = { accessToken: session.accessToken }
    const text = (key) => String(data.get(key) ?? '').trim()
    lock.current = true
    setBusy(true)
    setError('')
    try {
      if (mode === 'upload') {
        const file = data.get('file')
        if (!file?.name || !file.type.startsWith('image/')) throw new Error('Vui lòng chọn một tệp ảnh.')
        if (file.size > 10 * 1024 * 1024) throw new Error('Vui lòng chọn ảnh có dung lượng tối đa 10 MB.')
        for (const key of ['medical_record_id', 'question_id', 'category', 'description']) {
          if (text(key)) data.set(key, text(key))
          else data.delete(key)
        }
        data.set('media_type', 'image')
        const uploaded = await mediaApi.upload(data, options)
        onSaved(success, uploaded?.user_id ?? session.userId ?? session.user?.id ?? session.user?.user_id)
        return
      } else if (mode === 'link') {
        const target = text('answer_id')
        const attachment = text('attachment_id')
        if (!target || !attachment) throw new Error('Vui lòng nhập mã câu trả lời và mã ảnh.')
        if (![target, attachment].every(value => /^[1-9]\d*$/.test(value) && Number.isSafeInteger(Number(value)))) throw new Error('Mã câu trả lời và mã ảnh phải là số nguyên dương hợp lệ.')
        const option = text('option_value')
        await mediaApi.link({ answer_id: Number(target), attachment_id: Number(attachment), ...(option && { option_value: option }) }, options)
      } else if (mode === 'void') {
        const reason = text('reason')
        if (!reason) throw new Error('Vui lòng nhập lý do hủy ảnh.')
        if (reason.length > 500) throw new Error('Lý do hủy không được vượt quá 500 ký tự.')
        await mediaApi.void(item.attachment_id ?? item.id, reason, options)
      } else {
        await mediaApi[mode](item.id, options)
      }
      onSaved(success)
    } catch (failure) {
      if (failure.status === 401) onExpired(session.accessToken)
      else setError(mediaError(failure))
    } finally {
      lock.current = false
      setBusy(false)
    }
  }

  return <Modal title={title} busy={busy} onDismiss={onDismiss} compact danger={destructive} className="media-dialog"
    footer={(close, closing) => <>
      <button className="button button-quiet" disabled={busy || closing} onClick={close}>Hủy</button>
      <button form={formId} type="submit" className={'button ' + (destructive ? 'button-danger' : 'button-primary')}
        disabled={busy || closing}>{busy ? 'Đang xử lý…' : submitLabel}</button>
    </>}>
    <form id={formId} onSubmit={submit}>
      <fieldset className="media-fields" disabled={busy}>
        {mode === 'upload' && <>
          <LucianUpload busy={busy} error={error} onSelect={() => setError('')} />
          <details><summary>Thông tin bổ sung</summary><div className="media-fields">
            <label>Mã hồ sơ bệnh án<input className="text-input" name="medical_record_id" /></label>
            <label>Mã câu hỏi<input className="text-input" name="question_id" /></label>
            <label>Phân loại<input className="text-input" name="category" /></label>
            <label>Mô tả<textarea className="text-input" name="description" rows="2" /></label>
          </div></details>
        </>}
        {mode === 'link' && <>
          <label>Mã câu trả lời<input className="text-input" name="answer_id" defaultValue={answerId} readOnly={Boolean(answerId)} required /></label>
          <label>Mã ảnh trong kho<input className="text-input" name="attachment_id" defaultValue={item?.id} readOnly={Boolean(item)} required /></label>
          <label>Giá trị lựa chọn (nếu có)<input className="text-input" name="option_value" placeholder="Ví dụ: front_view" /></label>
        </>}
        {mode === 'void' && <>
          <p>Hủy ảnh <strong>{item.file_name || item.attachment_id || item.id}</strong>? Ảnh sẽ bị ẩn; tải ảnh mới thay thế nếu cần.</p>
          <label>Lý do hủy (bắt buộc)<textarea className="text-input" name="reason" rows="3" maxLength={500} required placeholder="Nhập lý do hủy ảnh" /></label>
        </>}
        {mode === 'remove' && <p>Ảnh <strong>{item.file_name || item.id}</strong> sẽ bị xóa vĩnh viễn khỏi kho.</p>}
        {mode === 'unlink' && <p>Gỡ <strong>{item.attachment?.file_name || 'ảnh đã chọn'}</strong> khỏi câu trả lời {answerId}. Ảnh gốc vẫn nằm trong kho.</p>}
        {error && <p className="notice notice-error" role="alert">{error}</p>}
      </fieldset>
    </form>
  </Modal>
}
