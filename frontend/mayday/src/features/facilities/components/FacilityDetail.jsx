import { RouteLink } from '../../../app/RouteLink.jsx'
import { Icon } from '../../../shared/ui/Icon.jsx'
import departmentPhoto from '../../../assets/figma/department-photo.jpg'
import { displayDate, displayPhone, matchingId } from '../model/rows.js'
import { facilitySections, recordPath } from '../model/sections.js'
import { BackToList, Breadcrumb } from './FacilityHeading.jsx'
import { RequestPanel } from './RequestPanel.jsx'

function EditButton({ onClick, primary = false }) {
  return (
    <button className={'button ' + (primary ? 'button-primary' : 'button-secondary')} type="button" onClick={onClick}>
      <Icon name={primary ? 'edit-white' : 'edit'} /> Chỉnh sửa
    </button>
  )
}

function DetailFooter({ section, onEdit }) {
  return <div className="detail-footer"><BackToList section={section} button /><EditButton onClick={onEdit} primary /></div>
}

function DetailHero({ section, record, parent, orphaned, onEdit, onRemove }) {
  const isBranch = section.id === 'branches'
  const isRoom = section.id === 'rooms'
  return (
    <header className={'entity-hero' + (isBranch ? ' branch-hero' : '')}>
      <div className="entity-title">
        <span className="entity-mark"><Icon name={section.icon} /></span>
        <div>
          <div className="entity-name">
            <h1 id="detail-title">{record.name}</h1>
            {orphaned && <span className="tag tag-warning"><Icon name="warning-badge" /> Chưa gán khoa</span>}
          </div>
          {parent && !isBranch && (
            <span className="tag tag-blue"><Icon name="assigned-badge" /> {isRoom ? 'Thuộc ' + parent.name : 'Thuộc chi nhánh'}</span>
          )}
          {!isBranch && <p className="entity-id">ID hệ thống <strong>{record.id}</strong></p>}
        </div>
      </div>
      <div className="entity-actions">
        {section.id === 'departments' && <BackToList section={section} />}
        <EditButton onClick={onEdit} />
        <button className="button button-danger-outline" type="button" onClick={onRemove}>
          <Icon name="trash" /> Xóa
        </button>
      </div>
    </header>
  )
}

function DetailField({ label, hint, icon, children }) {
  return (
    <div className="detail-field">
      <dt>{icon && <span className="field-mark"><Icon name={icon} /></span>}
        <span><strong>{label}</strong>{hint && <small>{hint}</small>}</span>
      </dt>
      <dd>{children}</dd>
    </div>
  )
}

function BranchInformation({ record }) {
  return (
    <div className="detail-card branch-information">
      <header className="detail-card-heading"><h2><Icon name="info" /> Thông tin chi nhánh</h2><small>Đặc tả thực thể</small></header>
      <dl>
        <DetailField label="Tên chi nhánh" hint="Tên định danh pháp lý cơ sở y tế" icon="branch-field"><strong>{record.name}</strong></DetailField>
        <DetailField label="Địa chỉ" hint="Vị trí thực địa tiếp nhận bệnh nhân" icon="address">{record.address}</DetailField>
        <DetailField label="Số điện thoại" icon="phone">{displayPhone(record.phone)}</DetailField>
      </dl>
    </div>
  )
}

function ParentLink({ section, parent, icon }) {
  return (
    <RouteLink className="parent-link" to={recordPath(section, parent.id)}>
      <Icon name={icon} />
      <span>{parent.name}{parent.address && <small>{parent.address}</small>}</span>
      <Icon name="external" />
    </RouteLink>
  )
}

function DepartmentInformation({ record, branch, catalog, catalogReady, onEdit, section }) {
  const rooms = catalogReady ? catalog.rooms.filter((room) => matchingId(room.department_id, record.id)) : null
  return (
    <div className="department-layout">
      <section className="detail-card department-information">
        <header className="detail-card-heading">
          <div><h2>Thông tin khoa</h2><small>ĐẶC TẢ THỰC THỂ</small></div>
          <Icon name="info" />
        </header>
        <dl>
          <DetailField label="Tên khoa" hint="Tên định danh chuyên môn" icon="department-row"><strong>{record.name}</strong></DetailField>
          <DetailField label="Chi nhánh" hint="Cơ sở trực thuộc" icon="branch-field">
            {branch ? <ParentLink section={facilitySections[0]} parent={branch} icon="address" /> : 'Chi nhánh không khả dụng'}
          </DetailField>
          {record.description && <DetailField label="Mô tả">{record.description}</DetailField>}
        </dl>
        <DetailFooter section={section} onEdit={onEdit} />
      </section>
      <aside className="department-aside">
        <section className="detail-card operation-card" aria-labelledby="department-operation">
          <h2 id="department-operation"><Icon name="card-status" /> Vị thế &amp; Quy mô lâm sàng</h2>
          {branch && <p>{branch.name}</p>}
          <dl>
            {rooms && <div><dt>Phòng trực thuộc</dt><dd>{rooms.length}</dd></div>}
            {record.updated_at && <div><dt>Cập nhật lần cuối</dt><dd>{displayDate(record.updated_at)}</dd></div>}
          </dl>
        </section>
        <figure className="detail-card department-photo">
          <figcaption><Icon name="card-photo" /> Không gian chuyên khoa</figcaption>
          <div className="department-photo-frame">
            <img src={departmentPhoto} alt="Minh họa không gian khám chuyên khoa" />
            <span>{record.name}{branch && ' • ' + branch.name}</span>
          </div>
        </figure>
      </aside>
    </div>
  )
}

function RoomInformation({ section, record, department, orphaned, onEdit, onAssign }) {
  return (
    <>
      {orphaned && (
        <div className="notice notice-warning unassigned-notice">
          <Icon name="unassigned-info" />
          <div><strong>Trạng thái liên kết khoa</strong><p>Phòng này chưa được gán khoa. Bạn có thể gán phòng vào một khoa khi cần.</p></div>
        </div>
      )}
      <section className={'detail-card room-information' + (orphaned ? ' orphan-information' : '')}>
        <header className="detail-card-heading">
          <h2><Icon name="info" /> Thông tin chi tiết</h2>
          {record.updated_at && <small>Cập nhật lần cuối {displayDate(record.updated_at)}</small>}
        </header>
        <dl>
          <DetailField label="Tên phòng" icon={orphaned ? 'room-row' : undefined}>
            <strong>{record.name}</strong><small>Tên hiển thị trên lịch hẹn và hồ sơ khám</small>
          </DetailField>
          <DetailField label="Khoa trực thuộc" icon={orphaned ? 'department-input' : undefined}>
            {orphaned ? <span className="tag tag-warning"><Icon name="warning-badge" /> Chưa được gán khoa</span>
              : department ? <ParentLink section={facilitySections[1]} parent={department} icon="department-badge" />
                : 'Khoa không khả dụng'}
          </DetailField>
          {record.description && <DetailField label="Mô tả">{record.description}</DetailField>}
        </dl>
        {orphaned && (
          <>
            <div className="assign-notice">
              <span className="row-mark"><Icon name="unassigned-action" /></span>
              <strong>Gán khoa cho phòng này</strong>
              <button className="button button-primary" type="button" onClick={onAssign}>
                <Icon name="unassigned-action-white" /> Gán khoa ngay
              </button>
            </div>
            <DetailFooter section={section} onEdit={onEdit} />
          </>
        )}
      </section>
    </>
  )
}

export function FacilityDetail({ section, request, catalog, catalogReady, onRetry, onEdit, onRemove }) {
  const record = request.data
  if (request.status !== 'success' || !record) {
    return (
      <section className="facility-detail page-motion">
        <div className="detail-nav"><Breadcrumb section={section} /><BackToList section={section} /></div>
        <div className="detail-card"><RequestPanel request={request} onRetry={onRetry} back={<BackToList section={section} button />} /></div>
      </section>
    )
  }

  const isDepartment = section.id === 'departments'
  const isRoom = section.id === 'rooms'
  const orphaned = isRoom && record.department_id == null
  const parent = isDepartment
    ? catalog.branchById.get(String(record.branch_id))
    : catalog.departmentById.get(String(record.department_id))
  const edit = () => onEdit(record, 'edit', true)

  return (
    <section className={'facility-detail page-motion detail-' + section.id + (orphaned ? ' detail-orphan' : '')} aria-labelledby="detail-title">
      <div className="detail-nav">
        <Breadcrumb section={section} name={record.name} />
        <BackToList section={section} />
      </div>
      <DetailHero section={section} record={record} parent={parent} orphaned={orphaned} onEdit={edit} onRemove={() => onRemove(record)} />
      {section.id === 'branches' && <BranchInformation record={record} />}
      {isDepartment && <DepartmentInformation section={section} record={record} branch={parent} catalog={catalog} catalogReady={catalogReady} onEdit={edit} />}
      {isRoom && <RoomInformation section={section} record={record} department={parent} orphaned={orphaned}
        onEdit={edit} onAssign={() => onEdit(record, 'assign', true)} />}
      {!isDepartment && !orphaned && <DetailFooter section={section} onEdit={edit} />}
    </section>
  )
}
