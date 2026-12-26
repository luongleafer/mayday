import { MatchText } from '../../../shared/ui/MatchText.jsx'
import { RouteLink } from '../../../app/RouteLink.jsx'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { normalizeSearch } from '../model/searchRows.js'
import { facilitySections, recordPath } from '../model/sections.js'

function rowIcon(section, row) {
  const name = normalizeSearch(row.name)
  if (section.id === 'rooms') {
    if (row.unassigned) return 'room-warning'
    if (name.includes('xet nghiem')) return 'room-lab'
    if (name.includes('quang tri lieu')) return 'room-light'
    return 'room-row'
  }
  if (name.includes('di ung')) return 'department-allergy'
  if (name.includes('tong quat')) return 'department-general'
  if (/\bnhi\b/.test(name)) return 'department-child'
  return 'department-row'
}

function branchText(value, fallback) {
  const text = String(value ?? '').trim()
  return text && text.toLowerCase() !== 'null' ? text : fallback
}

function RowName({ section, row, query }) {
  if (section.id === 'branches') {
    return <RouteLink className="branch-name" to={recordPath(section, row.id)}><MatchText query={query}>{branchText(row.name, 'Chưa có tên')}</MatchText></RouteLink>
  }
  return (
    <RouteLink className="row-name" to={recordPath(section, row.id)}>
      <span className="row-mark"><Icon name={rowIcon(section, row)} /></span>
      <span>
        <strong><MatchText query={query}>{row.name}</MatchText></strong>
        {section.id === 'rooms' && (row.description || row.unassigned) &&
          <small><MatchText query={query}>{row.description || 'Phòng chưa được phân bổ khoa'}</MatchText></small>}
      </span>
    </RouteLink>
  )
}

function TableValue({ column, row, section, query }) {
  if (column === 'name') return <RowName query={query} section={section} row={row} />
  if (section.id === 'branches' && column === 'address') return <MatchText query={query}>{branchText(row.address, 'Chưa cập nhật')}</MatchText>
  if (column === 'branch') {
    const branch = facilitySections[0]
    const branchLink = row.branch_id != null ? recordPath(branch, row.branch_id) : null
    return (
      <span className="branch-cell">
        <Icon name="branch-row" />{' '}
        {branchLink
          ? <RouteLink className="branch-link" to={branchLink} title={'Xem chi tiết ' + row.branch}><MatchText query={query}>{row.branch}</MatchText></RouteLink>
          : <span>{row.branch}</span>}
        {row.branchAddress && <small className="branch-address" title={row.branchAddress}>(<MatchText query={query}>{row.branchAddress}</MatchText>)</small>}
      </span>
    )
  }
  if (column === 'department') {
    if (row.unassigned) return <span className="tag tag-warning"><Icon name="warning-badge" /> <MatchText query={query}>{row.department}</MatchText></span>
    if (!row.branch && row.department === 'Khoa không khả dụng') return <span className="tag"><MatchText query={query}>{row.department}</MatchText></span>
    return (
      <RouteLink className="tag tag-blue" to={recordPath(facilitySections[1], row.department_id)}>
        <Icon name="department-badge" /> <MatchText query={query}>{row.department}</MatchText>
      </RouteLink>
    )
  }
  return <MatchText query={query}>{row[column] ?? '—'}</MatchText>
}

export function FacilityTable({ query, section, rows, fallback, onEdit, onRemove }) {
  const { columns } = section
  return (
    <div className="table-scroll">
      <table className="facility-table">
        <thead>
          <tr>
            {columns.map(({ key, label }) => <th key={key} scope="col">{label}</th>)}
            <th className="table-actions" scope="col">Thao tác</th>
          </tr>
        </thead>
        <tbody>
          {!rows.length && <tr className="table-fallback"><td colSpan={columns.length + 1}>{fallback}</td></tr>}
          {rows.map((row) => (
            <tr key={row.id} className={row.unassigned ? 'unassigned-row' : undefined}>
              {columns.map(({ key, label }) => (
                <td key={key} data-label={key === 'name' ? undefined : label}>
                  <TableValue query={query} column={key} row={row} section={section} />
                </td>
              ))}
              <td className="table-actions">
                <div className="row-actions">
                  <button type="button" className={row.unassigned ? 'button button-primary assign-button' : 'row-action'}
                    onClick={() => onEdit(row, row.unassigned ? 'assign' : 'edit')}
                    aria-label={(row.unassigned ? 'Gán khoa cho ' : 'Chỉnh sửa ') + row.name}>
                    {section.id !== 'departments' && <Icon name={row.unassigned ? 'edit-white' : 'edit-link'} />}
                    {row.unassigned ? 'Gán khoa' : 'Chỉnh sửa'}
                  </button>
                  <button className="row-action row-delete" type="button" onClick={() => onRemove(row)}
                    aria-label={'Xóa ' + row.name} title={'Xóa ' + row.name}>
                    {section.id !== 'departments' && <Icon name="trash-link" />}
                    {section.id !== 'rooms' && 'Xóa'}
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
