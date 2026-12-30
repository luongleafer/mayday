import { useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { Icon } from '../../shared/ui/Icon.jsx'
import { EntityStatus } from '../../shared/ui/EntityStatus.jsx'
import { StatusImage } from '../../shared/ui/StatusImage.jsx'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { displayDate } from '../facilities/model/rows.js'
import { LesionEditor } from './LesionEditor.jsx'
import { lesionError, lesionsApi, milestones, safeImage, tags } from './api.js'
import './lesions.css'

const path = (episode, location) => '/lesions/' + encodeURIComponent(episode) + (location ? '/' + encodeURIComponent(location) : '')
const entityId = (row, key) => String(row[key] ?? row.id)

function RequestState({ request, retry, children }) {
  if (request.status === 'loading') return <div className="lesion-empty" role="status">Đang tải dữ liệu…</div>
  if (request.status === 'error') return <div className="lesion-empty" role="alert"><p>{lesionError(request.error)}</p>
    <button className="button button-secondary" onClick={retry}>Thử lại</button></div>
  if (request.status !== 'success') return null
  return children
}

function Metadata({ record }) {
  const entries = [
    ['Xuất hiện', record.occurred_at && displayDate(record.occurred_at)],
    ['Bối cảnh', tags(record.context_tags).join(', ')],
    ['Bối cảnh khác', record.context_other],
    ['Thuốc đã dùng', record.medication_name],
    ['Dùng trước đó', record.medication_taken_ago != null && record.medication_taken_ago !== '' ? record.medication_taken_ago + ' ' + ({ hour: 'giờ', day: 'ngày' }[record.medication_unit] ?? record.medication_unit ?? '') : null],
  ]
  return <dl className="lesion-metadata">{entries.filter(([, value]) => value).map(([label, value]) =>
    <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl>
}

function Actions({ kind, record, onAction }) {
  return <div className="lesion-actions">
    <button className="row-action" onClick={() => onAction({ kind, record })}>Chỉnh sửa</button>
    <button className="row-action row-delete" onClick={() => onAction({ kind, record, remove: true })}>Xóa</button>
  </div>
}

function Photos({ locationId, episodeId, version, session, onExpired, onAction, retry, canWrite }) {
  const request = useFacilityRequest(lesionsApi.photos, { id: locationId, version, accessToken: session.accessToken, onExpired })
  const [preview, setPreview] = useState(null)
  const rows = Array.isArray(request.data) ? request.data : []
  return <section className="lesion-panel">
    <div className="lesion-section-heading"><div><h2>Ảnh tiến triển</h2><p>Ghi nhận thay đổi tại từng mốc tổn thương.</p></div>
      {canWrite && <button className="button button-primary" onClick={() => onAction({ kind: 'Photo' })}>Thêm ảnh</button>}</div>
    <RequestState request={request} retry={retry}>
      {!rows.length ? <div className="lesion-empty"><Icon name="card-photo" /><h3>Chưa có ảnh tiến triển</h3><p>Thêm ảnh tại mốc khởi phát, cao điểm hoặc trở lại bình thường.</p></div>
        : <div className="lesion-photo-grid">{rows.map((row) => {
          const url = safeImage(row.attachment?.file_url ?? row.file_url)
          return <article className="lesion-photo" key={entityId(row, 'photo_id')}>
            <button className="lesion-photo-image" disabled={!url} onClick={() => setPreview(row)} aria-label="Xem ảnh tiến triển">
              <StatusImage key={url} src={url} alt={milestones[row.milestone] ?? 'Ảnh tiến triển'} /></button>
            <div className="lesion-photo-caption"><EntityStatus tone={{ start: 'info', peak: 'warning', normal: 'success' }[row.milestone] ?? 'neutral'}>
              {milestones[row.milestone] ?? 'Mốc chưa xác định'}</EntityStatus>
              {['itch_score', 'pain_score', 'burn_score'].some((key) => row[key] == null || row[key] === '') &&
                <div className="entity-state-row" style={{ marginTop: 8 }}><EntityStatus>Chưa ghi đủ điểm triệu chứng</EntityStatus></div>}
              <p>{displayDate(row.taken_at ?? row.created_at)}</p>
              <dl className="lesion-scores">{[['Ngứa', 'itch_score'], ['Đau', 'pain_score'], ['Rát', 'burn_score']].map(([label, key]) =>
                <div key={key}><dt>{label}</dt><dd>{row[key] ?? '—'}<small>/10</small></dd></div>)}</dl>
              <p>Số sẩn <strong>{row.hives_count ?? '—'}</strong> · AUAS <strong>{row.local_auas ?? '—'}</strong></p>
              {canWrite && <div className="lesion-actions"><button className="row-action" onClick={() => onAction({ kind: 'Photo', record: row })}>Chỉnh sửa</button><button className="row-action row-delete" onClick={() => onAction({ kind: 'Photo', record: row, voidPhoto: true })}>Void ảnh</button></div>}
            </div>
          </article>
        })}</div>}
    </RequestState>
    {preview && <Modal title="Ảnh tiến triển" onDismiss={() => setPreview(null)}>
      <StatusImage className="media-preview" src={safeImage(preview.attachment?.file_url ?? preview.file_url)} alt="Ảnh tổn thương" loading="eager" />
      {safeImage(preview.annotated_url) && <><h3>Ảnh chú thích</h3><img className="media-preview" src={safeImage(preview.annotated_url)} alt="Ảnh có chú thích" /></>}
      <p>{milestones[preview.milestone]} · {displayDate(preview.taken_at)}</p>
    </Modal>}
    <span className="sr-only">Đợt {episodeId}</span>
  </section>
}

function EpisodeDetail({ episodeId, locationId, version, session, onExpired, onAction, retry, canWrite }) {
  const options = { id: episodeId, version, accessToken: session.accessToken, onExpired }
  const detail = useFacilityRequest(lesionsApi.detail, options)
  const locations = useFacilityRequest(lesionsApi.locations, options)
  const record = detail.data
  const rows = Array.isArray(locations.data) ? locations.data : []
  const selected = rows.find((row) => entityId(row, 'lesion_location_id') === locationId)
  return <RequestState request={detail} retry={retry}>{record && <>
    <section className="lesion-panel lesion-episode-header">
      <div className="lesion-section-heading"><div><span className="lesion-eyebrow">Đợt tổn thương</span><h1>{record.name}</h1>
        <p>Hồ sơ bệnh án {record.medical_record_id}</p></div>{canWrite && <Actions kind="Episode" record={record} onAction={onAction} />}</div>
      {record.description && <p className="lesion-description">{record.description}</p>}
      <Metadata record={record} />
    </section>
    <div className="lesion-detail-layout">
      <section className="lesion-panel lesion-locations">
        <div className="lesion-section-heading"><h2>Vị trí tổn thương</h2>{canWrite && <button className="row-action" onClick={() => onAction({ kind: 'Location' })}>+ Thêm vị trí</button>}</div>
        <RequestState request={locations} retry={retry}>
          {!rows.length && <div className="lesion-empty"><Icon name="room-name-input" /><p>Chưa có vị trí tổn thương.</p></div>}
          <div className="lesion-location-list">{rows.map((row) => <RouteLink key={entityId(row, 'lesion_location_id')}
            to={path(episodeId, entityId(row, 'lesion_location_id'))} aria-current={selected === row ? 'page' : undefined}>
            <span className="lesion-location-mark"><Icon name="room-name-input" /></span><span><strong>{row.body_part}</strong>
              <small>{row.occurred_at ? displayDate(row.occurred_at) : 'Chưa ghi thời điểm'}</small></span><Icon name="next" />
          </RouteLink>)}</div>
        </RequestState>
      </section>
      <div className="lesion-location-content">{selected ? <>
        <section className="lesion-panel"><div className="lesion-section-heading"><h2>{selected.body_part}</h2>{canWrite && <Actions kind="Location" record={selected} onAction={onAction} />}</div><Metadata record={selected} /></section>
        <Photos key={locationId} {...{ episodeId, locationId, version, session, onExpired, onAction, retry, canWrite }} />
      </> : <div className="lesion-panel lesion-empty"><Icon name="card-photo" /><h2>{locationId ? 'Vị trí không khả dụng' : 'Chọn vị trí để xem tiến triển'}</h2>
        <p>{locationId ? 'Vị trí có thể đã bị xóa. Hãy chọn lại từ danh sách.' : 'Mỗi vị trí có bộ ảnh và điểm triệu chứng riêng.'}</p></div>}</div>
    </div>
  </>}</RequestState>
}

function VoidPhotoDialog({ action, session, onExpired, onDismiss, onSaved }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function submit(event) {
    event.preventDefault()
    const reason = String(new FormData(event.currentTarget).get('reason') ?? '').trim()
    if (!reason) { setError('Vui lòng nhập lý do hủy ảnh.'); return }
    if (reason.length > 500) { setError('Lý do hủy không được vượt quá 500 ký tự.'); return }
    setBusy(true); setError('')
    try {
      await lesionsApi.voidPhoto(action.record.photo_id ?? action.record.id, reason, { accessToken: session.accessToken })
      onSaved('Đã hủy ảnh tổn thương.')
    } catch (failure) {
      if (failure.status === 401) onExpired?.(session.accessToken)
      else setError(lesionError(failure))
      setBusy(false)
    }
  }
  return <Modal title="Void ảnh tổn thương?" busy={busy} onDismiss={onDismiss} compact danger
    footer={(close, closing) => <>
      <button className="button button-quiet" disabled={busy || closing} onClick={close}>Hủy</button>
      <button form="void-photo-form" type="submit" className="button button-danger" disabled={busy || closing}>{busy ? 'Đang xử lý…' : 'Void ảnh'}</button>
    </>}>
    <form id="void-photo-form" onSubmit={submit}>
      <label>Lý do hủy (bắt buộc)<textarea className="text-input" name="reason" rows={3} maxLength={500} required placeholder="Nhập lý do hủy ảnh" /></label>
      {error && <p className="notice notice-error" role="alert">{error}</p>}
    </form>
  </Modal>
}

export function LesionsPage({ route, session, sections, onExpired, onSignOut }) {
  const [version, setVersion] = useState(0)
  const [filter, setFilter] = useState('')
  const [action, setAction] = useState(null)
  const [notice, setNotice] = useState('')
  const { episodeId, locationId } = route
  const patient = session.roles.includes('patient')
  const doctor = session.roles.includes('doctor')
  const canWrite = patient
  const request = useFacilityRequest(!episodeId && (patient || (doctor && filter)) ? lesionsApi.list : null, { id: filter, version, accessToken: session.accessToken, onExpired })
  const retry = () => setVersion((value) => value + 1)
  const rows = Array.isArray(request.data) ? request.data : []
  function saved(message) {
    setNotice(message)
    setAction(null)
    if (action.remove && action.kind === 'Episode') navigate('/lesions')
    if (action.remove && action.kind === 'Location') navigate(path(episodeId))
    retry()
  }
  return <AppShell sections={sections} activeSectionId="lesions" session={session} onSignOut={onSignOut}>
    <section className="lesion-page">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Theo dõi điều trị</span>
        <span aria-hidden="true">›</span>
        {episodeId ? <><RouteLink to="/lesions">Tổn thương da</RouteLink><span aria-hidden="true">›</span><strong>Chi tiết đợt</strong></> : <strong>Tổn thương da</strong>}
      </nav>
      {!episodeId && <header className="page-heading"><div><h1>Theo dõi tổn thương da</h1><p>Ghi lại đợt bùng phát và quan sát sự thay đổi theo thời gian.</p></div>
        {canWrite && <button className="button button-primary" onClick={() => setAction({ kind: 'Episode' })}><Icon name="add" />Tạo đợt tổn thương</button>}</header>}
      {episodeId && <RouteLink className="lesion-back" to="/lesions">← Danh sách đợt tổn thương</RouteLink>}
      {notice && <p className="notice" role="status">{notice}</p>}
      {episodeId ? <EpisodeDetail {...{ episodeId, locationId, version, session, onExpired, retry, canWrite }} onAction={setAction} /> : <>
        <div className="lesion-panel lesion-toolbar">
          {doctor && <form onSubmit={(event) => { event.preventDefault(); const value = String(new FormData(event.currentTarget).get('record')).trim(); if (value) { setFilter(value); retry() } }}>
            <label>Mã hồ sơ bệnh án (bắt buộc)<input className="text-input" name="record" inputMode="numeric" pattern="[1-9][0-9]*" required placeholder="Nhập mã hồ sơ" /></label><button className="button button-secondary">Tải đợt</button></form>}
          {patient && <form onSubmit={(event) => { event.preventDefault(); setFilter(String(new FormData(event.currentTarget).get('record')).trim()); retry() }}>
            <label>Lọc theo hồ sơ bệnh án<input className="text-input" name="record" inputMode="numeric" pattern="[1-9][0-9]*" placeholder="Tất cả hồ sơ" /></label><button className="button button-secondary">Lọc</button></form>}
          <form onSubmit={(event) => { event.preventDefault(); const id = String(new FormData(event.currentTarget).get('episode')).trim(); if (id) navigate(path(id)) }}>
            <label>Mở đợt theo mã<input className="text-input" name="episode" inputMode="numeric" pattern="[1-9][0-9]*" required placeholder="Nhập mã đợt" /></label><button className="button button-secondary">Mở đợt</button></form>
        </div>
        <RequestState request={request} retry={retry}>
          {!rows.length ? <div className="lesion-panel lesion-empty"><span className="lesion-empty-orb"><Icon name="department-allergy" /></span><h2>Chưa có đợt tổn thương phù hợp</h2><p>Kiểm tra hồ sơ mề đay mạn tính đang hoạt động trước khi tạo đợt tổn thương.</p></div>
            : <div className="lesion-episode-grid">{rows.map((row) => <article className="lesion-panel lesion-episode-card" key={entityId(row, 'episode_id')}>
              <span className="lesion-card-mark"><Icon name="department-allergy" /></span><small>Hồ sơ {row.medical_record_id}</small>
              <h2><RouteLink to={path(entityId(row, 'episode_id'))}>{row.name}</RouteLink></h2><p>{row.description || 'Chưa có mô tả.'}</p>
              <footer><span>{displayDate(row.occurred_at ?? row.created_at)}</span><RouteLink to={path(entityId(row, 'episode_id'))}>Xem tiến triển →</RouteLink></footer>
            </article>)}</div>}
        </RequestState>
      </>}
    </section>
    {action?.voidPhoto ? <VoidPhotoDialog action={action} session={session} onExpired={onExpired} onDismiss={() => setAction(null)} onSaved={saved} />
      : action && <LesionEditor key={action.kind + (action.record?.photo_id ?? action.record?.episode_id ?? '')} {...{ action, episodeId, locationId, session, onExpired }}
      onDismiss={() => setAction(null)} onSaved={saved} />}
  </AppShell>
}

