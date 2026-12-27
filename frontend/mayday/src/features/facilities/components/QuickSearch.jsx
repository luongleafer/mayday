import { useEffect, useState } from 'react'
import { RouteLink } from '../../../app/RouteLink.jsx'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { MatchText } from '../../../shared/ui/MatchText.jsx'
import { searchFacilities } from '../api/search.js'
import { useFacilityRequest } from '../hooks/useFacilityRequest.js'
import { facilitySections, recordPath } from '../model/sections.js'
import { RequestPanel } from './RequestPanel.jsx'

export function QuickSearch({ accessToken, onExpired, onDismiss }) {
  const [query, setQuery] = useState('')
  const [debounced, setDebounced] = useState('')
  const [version, setVersion] = useState(0)
  const keyword = query.trim()
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(keyword), 250)
    return () => clearTimeout(timer)
  }, [keyword])
  const request = useFacilityRequest(keyword && keyword === debounced ? searchFacilities : null,
    { id: debounced, version, accessToken, onExpired })
  const matches = request.status === 'success' ? request.data.map(item => ({
    section: facilitySections.find(section => section.id === item.type), row: item, context: item.context,
  })).filter(item => item.section) : []
  return (
    <Modal title="Tìm nhanh cơ sở vật chất" className="quick-search-dialog" onDismiss={onDismiss} icon="search-blue">
      <div className="list-search quick-search-field">
        <label className="sr-only" htmlFor="quick-search">Tên chi nhánh, khoa hoặc phòng</label>
        <Icon name="search" />
        <input id="quick-search" type="search" value={query} onChange={(event) => setQuery(event.target.value)}
          placeholder="Tìm chi nhánh, khoa, phòng…" maxLength={120} autoComplete="off" data-initial-focus />
      </div>
      {!keyword ? <div className="suggestions"><p>Nhập tên hoặc địa chỉ để xem gợi ý.</p></div>
        : keyword !== debounced || request.status === 'loading' ? <RequestPanel request={{ status: 'loading' }} />
        : request.status === 'error' && request.error.status === 404 ? <div className="request-panel request-error" role="alert">
          <strong>Tìm nhanh chưa khả dụng</strong><p>Vui lòng thử lại sau hoặc liên hệ quản trị viên.</p>
        </div>
        : request.status === 'error' ? <RequestPanel request={request} onRetry={() => setVersion(value => value + 1)} /> : (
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
