import { useEffect, useId, useRef, useState } from 'react'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { templatesApi } from '../../templates/api/templates.js'

export function CreateVisitModal({ recordId, session, api, onExpired, onDismiss, onCreated }) {
  const formId = useId()
  const lock = useRef(false)
  const [templates, setTemplates] = useState([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState('')
  const [version, setVersion] = useState(0)
  const [page, setPage] = useState(1)
  const [hasMore, setHasMore] = useState(false)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const now = new Date()
  const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
  useEffect(() => {
    const controller = new AbortController()
    templatesApi.listAll({ page, limit: 100, isActive: 'DANG_DUNG', usableOnly: true }, { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true })
      .then(envelope => {
        const rawItems = Array.isArray(envelope.data) ? envelope.data : envelope.data?.items
        if (controller.signal.aborted) return
        if (!Array.isArray(rawItems)) throw new Error('Invalid template response')
        const items = rawItems.filter(item => {
          if (item?.loai_mau && item.loai_mau !== 'BENH_AN') return false
          if (item?.pham_vi_chia_se === 'RIENG_TU' && item?.ma_nguoi_tao != null) {
            return String(item.ma_nguoi_tao) === String(session?.userId)
          }
          return true
        })
        setTemplates(current => page === 1 ? items : [...current, ...items]); setHasMore(rawItems.length === 100); setLoading(false)
      }).catch(failure => {
        if (controller.signal.aborted) return
        if (failure.status === 401) onExpired(session.accessToken)
        else { setLoadError('Không tải được mẫu khám. Vui lòng thử lại.'); setLoading(false) }
      })
    return () => controller.abort()
  }, [recordId, api, session.accessToken, session?.userId, onExpired, page, version])
  async function submit(event) {
    event.preventDefault()
    if (lock.current) return
    const values = new FormData(event.currentTarget)
    const templateId = Number(values.get('template_id'))
    if (!Number.isSafeInteger(templateId) || templateId <= 0) { setError('Vui lòng chọn mẫu khám.'); return }
    lock.current = true; setSaving(true); setError('')
    try {
      const created = await api.createSession(recordId, { template_id: templateId, date: values.get('date') || undefined }, { accessToken: session.accessToken })
      if (!created?.session_id) throw new Error('Missing session ID')
      onCreated(created)
    } catch (failure) {
      if (failure.status === 401) onExpired(session.accessToken)
      else setError(failure.status === 409 ? 'Trạng thái bệnh án đã thay đổi. Đóng cửa sổ và tải lại hồ sơ.' : failure.status === 403 ? 'Bạn không có quyền dùng mẫu khám hoặc tạo phiên này.' : 'Chưa xác nhận tạo phiên thành công. Hãy kiểm tra lịch sử khám trước khi thử lại để tránh tạo trùng.')
    } finally { lock.current = false; setSaving(false) }
  }
  return <Modal title="Tạo phiên khám mới" busy={saving} onDismiss={onDismiss} footer={(close, closing) => <>
    <button type="button" className="button button-secondary" onClick={close} disabled={saving || closing}>Hủy</button>
    <button type="submit" form={formId} className="button button-primary" disabled={saving || loading || !templates.length || closing}>{saving ? 'Đang tạo…' : 'Tạo phiên khám'}</button>
  </>}>
    <p>Bác sĩ khám là tài khoản đang đăng nhập. Chọn mẫu phiếu khám phù hợp đã được cơ sở phát hành.</p>
    {loadError && <p role="alert">{loadError} <button type="button" className="button button-quiet" onClick={() => { setLoadError(''); setLoading(true); setVersion(v => v + 1) }}>Tải lại mẫu</button></p>}
    {loading && <p role="status">Đang tải mẫu khám…</p>}
    {!loading && !loadError && !templates.length && <p role="status">Chưa có mẫu khám đã phát hành. Vui lòng kiểm tra tại trang Mẫu phiếu khám.</p>}
    <form id={formId} onSubmit={submit}><fieldset className="create-visit-fields" disabled={saving}>
      <label>Mẫu khám<select className="text-input" name="template_id" required defaultValue=""><option value="">Chọn mẫu khám đã phát hành</option>{templates.map(item => <option key={item.id} value={item.id}>{item.name} · phiên bản {item.version}{item.pham_vi_chia_se ? ` (${item.pham_vi_chia_se === 'CONG_KHAI' ? 'Công khai' : 'Riêng tư'})` : ''}</option>)}</select></label>
      {hasMore && <button type="button" className="button button-quiet" disabled={loading} onClick={() => { setLoading(true); setPage(p => p + 1) }}>Tải thêm mẫu khám</button>}
      <label>Ngày khám<input className="text-input" type="date" name="date" defaultValue={today} required /></label>
    </fieldset></form>
    {error && <p className="field-error" role="alert">{error}</p>}
  </Modal>
}