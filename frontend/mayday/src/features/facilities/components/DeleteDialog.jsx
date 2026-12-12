import { useRef, useState } from 'react'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { requestMessage } from '../model/forms.js'
import { matchingId } from '../model/rows.js'
import { Notice } from './Notice.jsx'

const noun = { branches: 'chi nhánh', departments: 'khoa', rooms: 'phòng' }
const headingIcon = { branches: 'delete-branch', departments: 'delete-department', rooms: 'delete-room' }
const buttonIcon = { branches: 'delete-white', departments: 'delete-department-button', rooms: 'delete-room-white' }

function DeleteSummary({ section, record, catalog }) {
  if (section.id === 'departments') {
    const count = catalog.rooms.filter((room) => matchingId(room.department_id, record.id)).length
    return (
      <>
        <Notice tone="warning" title="Lưu ý quan trọng">
          Các phòng trực thuộc vẫn được giữ lại và chuyển sang trạng thái <strong>Chưa được gán khoa</strong>.
        </Notice>
        <div className="delete-count">
          <span><Icon name="delete-related" /> {count} phòng trực thuộc</span>
          {count > 0 && <span className="tag tag-warning">Cần gán lại khoa</span>}
        </div>
      </>
    )
  }

  const isBranch = section.id === 'branches'
  const department = catalog.departmentById.get(String(record.department_id))
  return (
    <dl className="record-summary">
      <div><dt>{isBranch ? 'Tên chi nhánh' : 'Tên phòng'}</dt><dd><strong>{record.name}</strong></dd></div>
      <div><dt>{isBranch ? 'Địa chỉ' : 'Khoa trực thuộc'}</dt>
        <dd>{isBranch ? record.address : department?.name ?? (record.department_id == null ? 'Chưa được gán khoa' : 'Khoa không khả dụng')}</dd>
      </div>
    </dl>
  )
}

function BlockedDelete({ section, record, catalog, onDismiss }) {
  const isBranch = section.id === 'branches'
  const departments = isBranch ? catalog.departments.filter((item) => matchingId(item.branch_id, record.id)) : []
  return (
    <Modal title={'Không thể xóa ' + record.name} compact danger dismissible={false} onDismiss={onDismiss}
      eyebrow={isBranch && <><Icon name="lock" /> Thao tác bị chặn</>}
      icon={isBranch ? 'blocked' : 'room-blocked'}
      className={'blocked-dialog' + (isBranch ? ' blocked-branch' : '')}
      footer={(close, closing) => (
        <button className="button button-primary full-button" type="button" onClick={close} disabled={closing} data-initial-focus>
          {isBranch && <Icon name="check-white" />} Đóng
        </button>
      )}>
      <Notice tone="error" icon={isBranch ? 'blocked-icon' : 'room-blocked-alert'}
        title={departments.length ? 'Cần xử lý liên kết trước khi xóa' : undefined}>
        {departments.length ? 'Chi nhánh này còn khoa trực thuộc. Hãy xử lý các liên kết còn tồn tại trước khi xóa.'
          : 'Bản ghi đang được sử dụng. Hãy kiểm tra dữ liệu liên quan trước khi thử lại.'}
      </Notice>
      {!!departments.length && (
        <section className="blocked-related" aria-label="Dữ liệu liên quan">
          <h3><Icon name="related-branch" /> {departments.length} khoa trực thuộc</h3>
          <ul>{departments.map(({ id, name }) => <li key={id} className="tag"><span className="status-dot" />{name}</li>)}</ul>
        </section>
      )}
    </Modal>
  )
}

export function DeleteDialog({ section, record, catalog, accessToken, onExpired, onDismiss, onRemoved }) {
  const [submission, setSubmission] = useState({ busy: false, blocked: false, error: '' })
  const inFlight = useRef(false)
  const label = noun[section.id]

  async function remove() {
    if (inFlight.current) return
    inFlight.current = true
    setSubmission({ busy: true, blocked: false, error: '' })
    try {
      await section.api.remove(record.id, { accessToken })
      onRemoved('Đã xóa ' + label + '.')
    } catch (error) {
      if (error.status === 401) onExpired(accessToken)
      else if (error.status === 409) setSubmission({ busy: false, blocked: true, error: '' })
      else setSubmission({ busy: false, blocked: false, error: requestMessage(error) })
    } finally {
      inFlight.current = false
    }
  }

  if (submission.blocked) {
    return <BlockedDelete section={section} record={record} catalog={catalog} onDismiss={onDismiss} />
  }

  return (
    <Modal title={'Xóa ' + record.name + '?'} subtitle={section.id === 'rooms' ? 'Xác nhận xóa bản ghi phòng khám' : undefined}
      eyebrow={section.id === 'departments' ? 'Xác nhận tác vụ quản trị' : undefined}
      icon={headingIcon[section.id]} compact danger busy={submission.busy} onDismiss={onDismiss}
      className={'delete-dialog delete-' + section.id}
      footer={(close, closing) => (
        <>
          <button className="button button-quiet" type="button" onClick={close}
            disabled={submission.busy || closing} data-initial-focus>Hủy</button>
          <button className={"button button-danger" + (submission.busy ? " facility-action-busy" : "")} type="button" onClick={remove} disabled={submission.busy || closing} aria-busy={submission.busy}>
            {!submission.busy && <Icon name={buttonIcon[section.id]} />} {submission.busy ? 'Đang xóa…' : 'Xóa ' + label}
          </button>
        </>
      )}>
      <p>Bạn có chắc muốn xóa {label} này khỏi hệ thống? Thao tác này không thể hoàn tác.</p>
      <DeleteSummary section={section} record={record} catalog={catalog} />
      {submission.error && <p className="notice notice-error" role="alert">{submission.error}</p>}
    </Modal>
  )
}
