import { useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { Icon } from '../../shared/ui/Icon.jsx'
import { Modal } from '../../shared/ui/Modal.jsx'
import { EntityStatus } from '../../shared/ui/EntityStatus.jsx'
import { StatusImage } from '../../shared/ui/StatusImage.jsx'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { displayDate } from '../facilities/model/rows.js'
import { mediaApi, mediaError } from './api.js'
import { MediaDialog } from './MediaDialog.jsx'
import './media.css'

function picture(item) {
  if (!item.file_url) return null
  const expiresAt = item.file_url_expires_at ? Date.parse(item.file_url_expires_at) : NaN
  if (Number.isFinite(expiresAt) && expiresAt <= Date.now()) return null
  try {
    const url = new URL(item.file_url, window.location.origin)
    return ['http:', 'https:'].includes(url.protocol) ? url.href : null
  } catch {
    return null
  }
}

function ImageCard({ row, answers, canWrite, onAction }) {
  const item = answers ? row.attachment ?? {} : row
  const url = picture(item)
  const name = item.file_name || 'Ảnh ' + (item.attachment_id ?? item.id ?? row.id)
  return <article className="media-card">
    <button className="media-thumbnail" type="button" disabled={!url} aria-label={'Xem ' + name}
      onClick={() => onAction({ mode: 'preview', item, name })}>
      <StatusImage key={url} src={url} alt={name} />
    </button>
    <div className="media-caption">
      <div className="media-file-title"><span className="media-file-icon"><Icon name="card-photo" /></span><h3>{name}</h3></div>
      <small>{answers ? row.option_value : [item.file_type, item.created_at && displayDate(item.created_at)].filter(Boolean).join(' · ')}</small>
      {(answers || item.medical_record_id) && <div className="entity-state-row" style={{ marginTop: 8 }}>
        <EntityStatus tone="info">{answers ? 'Đã gắn vào câu trả lời' : 'Có liên kết bệnh án'}</EntityStatus>
      </div>}
      {item.description && <p>{item.description}</p>}
      {canWrite && <div className="media-actions">
        {!answers && <button className="row-action" onClick={() => onAction({ mode: 'link', item })}>Gắn vào câu trả lời</button>}
        {answers && <button className="row-action" onClick={() => onAction({ mode: 'unlink', item: row })}>Gỡ liên kết</button>}
        {!answers && <button className="row-action row-delete" onClick={() => onAction({ mode: 'remove', item })}>Xóa ảnh</button>}
        <button className="row-action row-delete" onClick={() => onAction({ mode: 'void', item })}>Void ảnh</button>
      </div>}
    </div>
  </article>
}

export function MediaPage({ session, sections, onSignOut, onExpired, answers }) {
  const ownId = String(session.userId ?? session.user?.id ?? session.user?.user_id ?? '')
  const isDoctor = (session.roles ?? []).includes('doctor')
  const canWrite = (session.roles ?? []).includes('patient')
  const [target, setTarget] = useState(answers ? '' : (isDoctor ? '' : ownId))
  const [version, setVersion] = useState(0)
  const [action, setAction] = useState(null)
  const [notice, setNotice] = useState('')
  const load = answers ? mediaApi.linked : mediaApi.library
  const request = useFacilityRequest(target ? load : null, { id: target, version, accessToken: session.accessToken, onExpired })
  const refresh = () => setVersion((value) => value + 1)
  function lookup(event) {
    event.preventDefault()
    const id = String(new FormData(event.currentTarget).get('lookup')).trim()
    if (!id) return
    setNotice('')
    setTarget(id)
    refresh()
  }
  function saved(message, userId) {
    setAction(null)
    setNotice(message)
    if (action.mode === 'upload' && userId) setTarget(String(userId))
    refresh()
  }
  const rows = request.data
  return <AppShell sections={sections} activeSectionId="media" session={session} onSignOut={onSignOut}>
    <section className="media-page">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Bệnh nhân &amp; bệnh án</span>
        <span aria-hidden="true">›</span>
        <strong>{answers ? 'Ảnh theo câu trả lời' : 'Kho ảnh'}</strong>
      </nav>
      <header className="page-heading">
        <div>
          <h1>{answers ? 'Ảnh theo câu trả lời' : 'Kho ảnh'}</h1>
          <p>{answers ? 'Tra cứu và quản lý ảnh đính kèm trên phiếu khám.' : 'Quản lý ảnh đã tải lên và đính kèm ảnh vào phiếu khám.'}</p>
        </div>
        {canWrite && (!answers ? target : (target && request.status === 'success')) && !(request.status === 'success' && Array.isArray(rows) && !rows.length) && <button className="button button-primary"
          onClick={() => setAction(answers ? { mode: 'link' } : { mode: 'upload' })}><Icon name="add" />{answers ? 'Gắn ảnh' : 'Tải ảnh lên'}</button>}
      </header>
      <nav className="media-nav" aria-label="Quản lý ảnh">
        <RouteLink to="/media" aria-current={!answers ? 'page' : undefined}><Icon name="card-photo" />Kho ảnh người dùng</RouteLink>
        <RouteLink to="/media/answer-images" aria-current={answers ? 'page' : undefined}><Icon name="department-detail" />Ảnh theo câu trả lời</RouteLink>
      </nav>
      {notice && <p className="notice" role="status">{notice}</p>}
      <div className="media-panel">
        <form key={target} className="media-lookup" onSubmit={lookup}>
          <label>{answers ? 'Mã câu trả lời' : 'Mã người dùng'}
            <input className="text-input" name="lookup" defaultValue={target} required pattern=".*\S.*" />
          </label>
          <button className="button button-secondary">Tra cứu</button>
        </form>
        {target && <div className="media-results-heading"><h2>{answers ? 'Ảnh của câu trả lời ' + target : target === ownId ? 'Ảnh của tôi' : 'Ảnh của người dùng ' + target}</h2>
          {request.status === 'success' && Array.isArray(rows) && <span>{rows.length} ảnh</span>}</div>}
        {!target && <div className="media-empty"><span className="media-empty-icon"><Icon name="search" /></span><h2>{answers ? 'Tìm ảnh trong phiếu khám' : 'Tìm kho ảnh người dùng'}</h2><p>Nhập {answers ? 'mã câu trả lời' : 'mã người dùng'} để xem ảnh.</p></div>}
        {request.status === 'loading' && <p role="status">Đang tải ảnh…</p>}
        {request.status === 'error' && <div role="alert"><p>{mediaError(request.error)}</p><button className="button button-secondary" onClick={refresh}>Thử lại</button></div>}
        {request.status === 'success' && (Array.isArray(rows) ? rows.length
          ? <div className="media-grid">{rows.map((row) => <ImageCard key={row.id} row={row} answers={answers}
            canDelete={target === ownId || !ownId} canWrite={canWrite} onAction={setAction} />)}</div>
          : <div className="media-empty"><span className="media-empty-icon"><Icon name="card-photo" /></span><h2>{answers ? 'Câu trả lời chưa có ảnh đính kèm.' : 'Kho ảnh đang trống.'}</h2><p>{answers ? 'Gắn ảnh từ kho để bổ sung thông tin cho phiếu khám.' : 'Tải ảnh đầu tiên để lưu trữ và sử dụng trong phiếu khám.'}</p>
            {canWrite && <button className="button button-primary" onClick={() => setAction(answers ? { mode: 'link' } : { mode: 'upload' })}>{answers ? 'Gắn ảnh' : 'Tải ảnh lên'}</button>}</div>
          : <p role="alert">Danh sách ảnh trả về không hợp lệ.</p>)}
      </div>
    </section>
    {action?.mode === 'preview' ? <Modal title={action.name} onDismiss={() => setAction(null)}>
      <StatusImage className="media-preview" alt={action.name} src={picture(action.item)} loading="eager" />
    </Modal> : action && <MediaDialog action={action} session={session} answerId={answers ? target : ''}
      onExpired={onExpired} onDismiss={() => setAction(null)} onSaved={saved} />}
  </AppShell>
}
