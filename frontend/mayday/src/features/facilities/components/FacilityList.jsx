import { useId, useState } from 'react'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { PageSizeSelect, PaginationNumbers } from '../../../shared/ui/PaginationNumbers.jsx'
import { SortControl } from '../../../shared/ui/SortControl.jsx'
import { sortRows } from '../../../shared/sort.js'
import { getRows } from '../model/rows.js'
import { searchRows } from '../model/searchRows.js'
import { FacilityTable } from './FacilityTable.jsx'
import { AddButton, Breadcrumb } from './FacilityHeading.jsx'
import { RequestPanel } from './RequestPanel.jsx'

const DEFAULT_PAGE_SIZE = 10

function ListSearch({ section, query, onSearch, count, enabled, sort, onSort }) {
  const id = useId()
  return (
    <div className="list-toolbar">
      <div className="list-search">
        <label className="sr-only" htmlFor={id}>Tìm trong danh sách {section.label.toLowerCase()}</label>
        <Icon name="search" />
        <input id={id} type="search" placeholder={section.searchPlaceholder + '…'}
          value={query} onChange={(event) => onSearch(event.target.value)} disabled={!enabled} />
      </div>
      <div className="list-toolbar-meta">
        {enabled && <span className="list-count" role="status">{count} {section.label.toLowerCase()}</span>}
        <SortControl label={'Sắp xếp danh sách ' + section.label.toLowerCase()} value={sort} onChange={onSort}
          disabled={!enabled} searching={Boolean(query.trim())}
          options={section.columns.flatMap(column => [
            { value: column.key + ':asc', label: column.label + ': A → Z' },
            { value: column.key + ':desc', label: column.label + ': Z → A' },
          ])} />
      </div>
    </div>
  )
}

function EmptyList({ section, query, onAdd, onClear }) {
  return (
    <div className="empty-list">
      <div className={'empty-mark ' + section.id}>
        <Icon name={query ? 'search' : section.emptyIcon} />
        {!query && section.id === 'departments' && (
          <span className="empty-accent"><Icon name="empty-department-accent" /></span>
        )}
      </div>
      <h2>{query ? 'Không tìm thấy kết quả' : 'Chưa có ' + section.label.toLowerCase()}</h2>
      <p>{query ? 'Hãy thử một từ khóa khác.' : section.emptyDescription}</p>
      {query
        ? <button className="button button-secondary" type="button" onClick={onClear}>Xóa từ khóa</button>
        : <AddButton section={section} onAdd={onAdd} />}
    </div>
  )
}

function ListFooter({ section, page, pageSize, pageCount, filteredCount, onPage, onPageSize }) {
  if (!filteredCount) return null
  const first = (page - 1) * pageSize + 1
  const last = Math.min(page * pageSize, filteredCount)

  return (
    <div className="list-footer">
      <PageSizeSelect
        label="Số mục mỗi trang"
        value={pageSize}
        onChange={onPageSize}
      />
      <p>Hiển thị {first}–{last} trong {filteredCount} {section.label.toLowerCase()}</p>
      <nav className="pagination" aria-label="Phân trang">
        <button className="button button-secondary facility-page-btn" type="button" disabled={page <= 1} onClick={() => onPage(page - 1)}>
          Trang trước
        </button>
        <div className="facility-page-numbers">
          <PaginationNumbers
            currentPage={page}
            totalPages={pageCount}
            buttonClass="facility-page-num"
            onPageChange={onPage}
          />
        </div>
        <button className="button button-secondary facility-page-btn" type="button" disabled={page >= pageCount} onClick={() => onPage(page + 1)}>
          Trang sau
        </button>
      </nav>
    </div>
  )
}

export function FacilityList({ section, catalog, request, onRetry, onAdd, onEdit, onRemove }) {
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(DEFAULT_PAGE_SIZE)
  const [sort, setSort] = useState('')
  const ready = request.status === 'success'
  const rows = ready ? getRows(section.id, catalog) : []
  const searchColumns = [...section.columns, { key: 'branchAddress' }, { key: 'branch' }, { key: 'description' }]
  const matches = sortRows(searchRows(rows, searchColumns, query), sort, section.columns.map(column => column.key))
  const pageCount = Math.max(1, Math.ceil(matches.length / pageSize))
  const currentPage = Math.min(page, pageCount)
  const visibleRows = matches.slice((currentPage - 1) * pageSize, currentPage * pageSize)
  const onSearch = (value) => {
    setQuery(value)
    setPage(1)
    setSort('')
  }
  const toolbar = (
    <ListSearch section={section} query={query} onSearch={onSearch} count={matches.length} enabled={ready}
      sort={sort} onSort={value => { setSort(value); setPage(1) }} />
  )

  const fallback = ready
    ? <EmptyList section={section} query={query.trim()} onAdd={onAdd} onClear={() => onSearch('')} />
    : <RequestPanel request={request} onRetry={onRetry} />
  return (
    <section className={'facility-list page-motion list-' + section.id} aria-labelledby="page-title">
      <Breadcrumb section={section} />
      <div className="page-heading">
        <div className="page-title-group">
          <h1 id="page-title">{section.label}</h1>
          <p>{section.description}</p>
        </div>
        <AddButton section={section} onAdd={onAdd} />
      </div>
      <div className="facility-panel">
        {toolbar}
        <FacilityTable query={query} section={section} rows={visibleRows} fallback={fallback} onEdit={onEdit} onRemove={onRemove} />
        {ready && (
          <ListFooter
            section={section}
            page={currentPage}
            pageSize={pageSize}
            pageCount={pageCount}
            filteredCount={matches.length}
            onPage={setPage}
            onPageSize={(nextSize) => {
              setPage(1)
              setPageSize(nextSize)
            }}
          />
        )}
      </div>
    </section>
  )
}
