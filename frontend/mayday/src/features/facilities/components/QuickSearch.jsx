import { useState } from 'react'
import { RouteLink } from '../../../app/RouteLink.jsx'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { getRows } from '../model/rows.js'
import { MatchText } from '../../../shared/ui/MatchText.jsx'
import { rankedResults } from '../../../shared/search.js'
import { facilitySections, recordPath } from '../model/sections.js'
import { RequestPanel } from './RequestPanel.jsx'

function suggestions(catalog, query) {
  if (!query.trim()) return []
  const candidates = facilitySections.flatMap(section => getRows(section.id, catalog).map(row => ({
    section, row, context: [row.department, row.branch, row.address].filter(Boolean).join(' · '),
  })))
  return rankedResults(candidates, query, item => [item.row.name, item.context]).slice(0, 8)
}

export function QuickSearch({ catalog, request, onRetry, onDismiss }) {
  const [query, setQuery] = useState('')
  const matches = request.status === 'success' ? suggestions(catalog, query) : []
  return (
    <Modal title="Tìm nhanh cơ sở vật chất" className="quick-search-dialog" onDismiss={onDismiss} icon="search-blue">
      <div className="list-search quick-search-field">
        <label className="sr-only" htmlFor="quick-search">Tên chi nhánh, khoa hoặc phòng</label>
        <Icon name="search" />
        <input id="quick-search" type="search" value={query} onChange={(event) => setQuery(event.target.value)}
          placeholder="Tìm chi nhánh, khoa, phòng…" autoComplete="off" data-initial-focus />
      </div>
      {request.status !== 'success' ? <RequestPanel request={request} onRetry={onRetry} /> : (
        <div className="suggestions" aria-live="polite">
          {matches.length ? <ul>{matches.map(({ section, row, context }) => (
            <li key={section.id + '/' + row.id}>
              <RouteLink to={recordPath(section, row.id)} className="suggestion-link" onClick={onDismiss}>
                <span className="row-mark"><Icon name={section.icon} /></span>
                <span><strong><MatchText query={query}>{row.name}</MatchText></strong>{context && <small><MatchText query={query}>{context}</MatchText></small>}</span>
                <span className="tag tag-blue">{section.label}</span>
              </RouteLink>
            </li>
          ))}</ul> : <p>{query.trim() ? 'Không tìm thấy kết quả phù hợp.' : 'Nhập tên hoặc địa chỉ để xem gợi ý.'}</p>}
        </div>
      )}
    </Modal>
  )
}
