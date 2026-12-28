import { useEffect, useState } from 'react'
import { MatchText } from '../../shared/ui/MatchText.jsx'
import { EntityStatus } from '../../shared/ui/EntityStatus.jsx'
import { Modal } from '../../shared/ui/Modal.jsx'
import { PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { navigate } from '../../app/navigation.js'
import { canAccess, getHomePath } from '../../app/permissions.js'
import { patientErrorMessage, patientsApi } from './api/patients.js'
import { CreatePatientModal } from './components/CreatePatientModal.jsx'
import { PatientActionsMenu } from './components/PatientActionsMenu.jsx'
import { formatGenderLabel, formatPhoneDisplay, paginationBounds } from './model/patients.js'
import './patients.css'

const PAGE_SIZES = [10, 20, 50, 100]

export function PatientsPage({ session, sections, onSignOut, onExpired = () => {}, api = patientsApi }) {
  const allowed = canAccess(session, 'patients:view')
  const homePath = getHomePath(session, sections) || '/dashboard'

  const [keywordInput, setKeywordInput] = useState('')
  const [appliedKeyword, setAppliedKeyword] = useState('')
  const [composing, setComposing] = useState(false)
  const [genderFilter, setGenderFilter] = useState('')
  const [minYearFilter, setMinYearFilter] = useState('')
  const [maxYearFilter, setMaxYearFilter] = useState('')
  const [showFilters, setShowFilters] = useState(false)
  const [sort, setSort] = useState(null)
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(10)
  const [version, setVersion] = useState(0)
  const [createOpen, setCreateOpen] = useState(false)
  const [selectedPatient, setSelectedPatient] = useState(null)
  const [state, setState] = useState({ status: 'loading', items: [], totalRecords: 0, error: null })

  useEffect(() => {
    const keyword = keywordInput.trim()
    if (!allowed || composing || keyword === appliedKeyword) return
    const timeout = window.setTimeout(() => {
      setState((current) => ({ ...current, status: 'loading', error: null }))
      setPage(1)
      setSort(null)
      setAppliedKeyword(keyword)
    }, 300)
    return () => window.clearTimeout(timeout)
  }, [allowed, keywordInput, appliedKeyword, composing])

  useEffect(() => {
    if (!allowed) return
    const controller = new AbortController()
    let active = true

    api.search(
      {
        keyword: appliedKeyword,
        gender: genderFilter,
        minYear: minYearFilter,
        maxYear: maxYearFilter,
        page,
        limit: pageSize,
        sortBy: sort?.key, sortDir: sort?.dir,
      },
      { accessToken: session.accessToken, signal: controller.signal },
    )
      .then(({ items, totalRecords }) => {
        if (!active) return
        setState({ status: 'success', items, totalRecords, error: null })
      })
      .catch((error) => {
        if (!active || error.name === 'AbortError') return
        if (error.status === 401) {
          onExpired(session.accessToken)
          return
        }
        setState({ status: 'error', items: [], totalRecords: 0, error })
      })

    return () => {
      active = false
      controller.abort()
    }
  }, [allowed, appliedKeyword, genderFilter, minYearFilter, maxYearFilter, sort, page, pageSize, version, session.accessToken, onExpired, api])

  const forbiddenByServer = state.status === 'error' && (String(state.error?.code) === '3103' || state.error?.status === 403)

  function handleSearchSubmit(event) {
    event.preventDefault()
    if (composing) return
    setState((current) => ({ ...current, status: 'loading', error: null }))
    setPage(1)
    setSort(null)
    setVersion(v => v + 1)
    setAppliedKeyword(keywordInput.trim())
  }

  function handleClearKeyword() {
    setKeywordInput('')
    setGenderFilter('')
    setMinYearFilter('')
    setMaxYearFilter('')
    setState((current) => ({ ...current, status: 'loading', error: null }))
    setPage(1)
    setAppliedKeyword('')
    setVersion((value) => value + 1)
  }

  function handleLookupExisting(phone) {
    setCreateOpen(false)
    setKeywordInput(phone)
    setState((current) => ({ ...current, status: 'loading', error: null }))
    setPage(1)
    setAppliedKeyword(phone)
  }

  function goToCreateRecord(patient) {
    setCreateOpen(false)
    navigate(`/patients/${patient.user_id}/medical-records/new`, { patient })
  }

  function goToHistory(patient) {
    navigate(`/medical-history/${patient.user_id}`, { patient })
  }

  function goToUas7(patient) {
    navigate(`/uas7/patient/${patient.user_id}`, { patient })
  }

  if (!allowed || forbiddenByServer) {
    return (
      <AppShell sections={sections} activeSectionId="patients" session={session} onSignOut={onSignOut}>
        <div className="patients-page page-motion">
          <nav className="breadcrumb" aria-label="Đường dẫn">
            <span>Bệnh nhân</span>
          </nav>
          <header className="patients-heading">
            <div>
              <h1>Bệnh nhân</h1>
              <p>Chức năng hiện không khả dụng với vai trò của bạn.</p>
            </div>
          </header>

          <section className="patients-empty-card" aria-labelledby="patients-denied-title">
            <h2 id="patients-denied-title">Bạn không có quyền tra cứu bệnh nhân</h2>
            <p>Vui lòng quay lại trang được cấp quyền hoặc liên hệ người quản trị.</p>
            <RouteLink className="button button-primary" to={homePath}>
              Về trang được cấp quyền
            </RouteLink>
          </section>
        </div>
      </AppShell>
    )
  }

  const bounds = paginationBounds(page, pageSize, state.totalRecords, state.items.length)
  const hasFilters = Boolean(appliedKeyword || genderFilter || minYearFilter || maxYearFilter)

  return (
    <AppShell sections={sections} activeSectionId="patients" session={session} onSignOut={onSignOut}>
      <div className="patients-page page-motion">
        <nav className="breadcrumb" aria-label="Đường dẫn">
          <span>Bệnh nhân &amp; bệnh án</span>
          <span aria-hidden="true">›</span>
          <strong>Bệnh nhân</strong>
        </nav>

        <header className="patients-heading">
          <div>
            <h1>Bệnh nhân</h1>
            <p>Tra cứu bệnh nhân và bắt đầu hồ sơ khám mới.</p>
          </div>
          <button
            className="button button-primary"
            type="button"
            onClick={() => setCreateOpen(true)}
          >
            Thêm bệnh nhân
          </button>
        </header>

        <section className="patients-search-card" aria-label="Tìm kiếm bệnh nhân">
          <form onSubmit={handleSearchSubmit}>
            <label className="patients-search-label" htmlFor="patients-keyword">
              Tên hoặc số điện thoại
            </label>
            <div className="patients-search-row">
              <input
                id="patients-keyword"
                className="text-input patients-search-input"
                type="search"
                placeholder="Nhập tên hoặc số điện thoại bệnh nhân"
                value={keywordInput}
                onChange={(event) => setKeywordInput(event.target.value)}
                onCompositionStart={() => setComposing(true)}
                onCompositionEnd={(event) => {
                  setKeywordInput(event.currentTarget.value)
                  setComposing(false)
                }}
              />
              <button className="button button-primary" type="submit">
                Tìm kiếm
              </button>
              <button
                className="button button-secondary"
                type="button"
                onClick={handleClearKeyword}
                disabled={!keywordInput && !hasFilters}
              >
                Xóa từ khóa
              </button>
            </div>

            <div className="patients-filter-toggle">
              <button
                type="button"
                className="patient-inline-link"
                onClick={() => setShowFilters((open) => !open)}
              >
                {showFilters ? 'Ẩn bộ lọc nâng cao' : 'Bộ lọc nâng cao (giới tính, năm sinh)'}
              </button>
            </div>

            {showFilters && (
              <div className="patients-advanced-filters">
                <div className="field">
                  <label htmlFor="patients-gender-filter">Giới tính</label>
                  <select
                    id="patients-gender-filter"
                    className="text-input"
                    value={genderFilter}
                    onChange={(event) => {
                      setState((current) => ({ ...current, status: 'loading', error: null }))
                      setPage(1)
                      setGenderFilter(event.target.value)
                    }}
                  >
                    <option value="">Tất cả</option>
                    <option value="Nam">Nam</option>
                    <option value="Nu">Nữ</option>
                  </select>
                </div>

                <div className="field">
                  <label htmlFor="patients-min-year">Năm sinh từ</label>
                  <input
                    id="patients-min-year"
                    className="text-input"
                    type="number"
                    min="1900"
                    max="2100"
                    placeholder="VD: 1980"
                    value={minYearFilter}
                    onChange={(event) => {
                      setState((current) => ({ ...current, status: 'loading', error: null }))
                      setPage(1)
                      setMinYearFilter(event.target.value)
                    }}
                  />
                </div>

                <div className="field">
                  <label htmlFor="patients-max-year">Đến năm</label>
                  <input
                    id="patients-max-year"
                    className="text-input"
                    type="number"
                    min="1900"
                    max="2100"
                    placeholder="VD: 2010"
                    value={maxYearFilter}
                    onChange={(event) => {
                      setState((current) => ({ ...current, status: 'loading', error: null }))
                      setPage(1)
                      setMaxYearFilter(event.target.value)
                    }}
                  />
                </div>
              </div>
            )}
          </form>
        </section>

        {state.status === 'loading' && (
          <section className="patients-table-card patients-state-box" role="status">
            <p>Đang tải danh sách bệnh nhân…</p>
          </section>
        )}

        {state.status === 'error' && !forbiddenByServer && (
          <section className="patients-empty-card" role="alert">
            <h2>Không thể tải danh sách bệnh nhân</h2>
            <p>{patientErrorMessage(state.error)}</p>
            <button
              className="button button-secondary"
              type="button"
              onClick={() => {
                setState((current) => ({ ...current, status: 'loading', error: null }))
                setVersion((v) => v + 1)
              }}
            >
              Thử lại
            </button>
          </section>
        )}

        {state.status === 'success' && state.items.length === 0 && (
          <section className="patients-empty-card">
            <h2>{hasFilters ? 'Không tìm thấy bệnh nhân phù hợp' : 'Chưa có bệnh nhân trong hệ thống'}</h2>
            <p>
              {hasFilters
                ? 'Hãy thử thay đổi từ khóa tìm kiếm hoặc thêm hồ sơ bệnh nhân mới.'
                : 'Bắt đầu bằng cách thêm bệnh nhân mới để tạo hồ sơ khám.'}
            </p>
            <div className="patients-empty-actions">
              {hasFilters && (
                <button className="button button-secondary" type="button" onClick={handleClearKeyword}>
                  Xóa bộ lọc
                </button>
              )}
              <button className="button button-primary" type="button" onClick={() => setCreateOpen(true)}>
                Thêm bệnh nhân
              </button>
            </div>
          </section>
        )}

        {state.status === 'success' && state.items.length > 0 && (
          <section className="patients-table-card" aria-label="Danh sách bệnh nhân">
            <div className="patients-table-toolbar">
              <span>{state.totalRecords} bệnh nhân</span>
              <label className="patients-sort-control">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" aria-hidden="true">
                  <path d="M4 6h16M4 12h11M4 18h6" />
                </svg>
                <span>Sắp xếp</span>
                <select aria-label="Sắp xếp danh sách bệnh nhân"
                  value={sort ? `${sort.key}:${sort.dir}` : ''}
                  onChange={event => {
                    const [key, dir] = event.target.value.split(':')
                    setPage(1)
                    setSort(key ? { key, dir } : null)
                  }}>
                  <option value="">{appliedKeyword ? 'Phù hợp nhất' : 'Mặc định'}</option>
                  <option value="full_name:asc">Họ tên: A → Z</option>
                  <option value="full_name:desc">Họ tên: Z → A</option>
                  <option value="phone:asc">Số điện thoại: tăng dần</option>
                  <option value="phone:desc">Số điện thoại: giảm dần</option>
                </select>
              </label>
            </div>
            <div className="patients-table-wrap">
              <table className="patients-table">
                <thead>
                  <tr>
                    <th scope="col" aria-sort={sort?.key === 'full_name' ? (sort.dir === 'asc' ? 'ascending' : 'descending') : undefined}>Họ tên</th>
                    <th scope="col" aria-sort={sort?.key === 'phone' ? (sort.dir === 'asc' ? 'ascending' : 'descending') : undefined}>Số điện thoại</th>
                    <th scope="col">Thao tác</th>
                  </tr>
                </thead>
                <tbody>
                  {state.items.map((patient) => (
                    <tr key={patient.user_id}>
                      <td>
                        <button
                          className="patients-name-link"
                          type="button"
                          onClick={() => setSelectedPatient(patient)}
                          aria-haspopup="dialog"
                        >
                          <MatchText query={appliedKeyword}>{patient.full_name || `Bệnh nhân #${patient.user_id}`}</MatchText>
                        </button>
                        <small className="entity-secondary">Mã bệnh nhân {patient.user_id}</small>
                      </td>
                      <td className="patients-phone-cell">{patient.phone
                        ? <MatchText query={appliedKeyword}>{formatPhoneDisplay(patient.phone)}</MatchText>
                        : <EntityStatus tone="warning">Chưa có số liên hệ</EntityStatus>}</td>
                      <td className="patients-actions-cell">
                        <PatientActionsMenu patient={patient} canViewUas7={canAccess(session, 'uas7:view')}
                          onCreateRecord={goToCreateRecord} onViewHistory={goToHistory} onViewUas7={goToUas7} />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <footer className="patients-table-footer">
              <label className="patients-page-size">
                <span>Số bệnh nhân mỗi trang</span>
                <select className="text-input" value={pageSize} onChange={event => {
                  setState(current => ({ ...current, status: 'loading', error: null }))
                  setPage(1)
                  setPageSize(Number(event.target.value))
                }}>
                  {PAGE_SIZES.map(size => <option key={size} value={size}>{size}</option>)}
                </select>
              </label>
              <span className="patients-pagination-summary">
                Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} bệnh nhân
              </span>
              <div className="patients-pagination-controls">
                <button
                  className="button button-secondary patients-page-btn"
                  type="button"
                  disabled={page <= 1}
                  onClick={() => {
                    setState((current) => ({ ...current, status: 'loading', error: null }))
                    setPage((current) => Math.max(1, current - 1))
                  }}
                >
                  Trang trước
                </button>
                <div className="patients-page-numbers">
                  <PaginationNumbers
                    currentPage={page}
                    totalPages={bounds.totalPages}
                    buttonClass="patients-page-num"
                    onPageChange={(pageNum) => {
                      setState((current) => ({ ...current, status: 'loading', error: null }))
                      setPage(pageNum)
                    }}
                  />
                </div>
                <button
                  className="button button-secondary patients-page-btn"
                  type="button"
                  disabled={page >= bounds.totalPages}
                  onClick={() => {
                    setState((current) => ({ ...current, status: 'loading', error: null }))
                    setPage((current) => Math.min(bounds.totalPages, current + 1))
                  }}
                >
                  Trang sau
                </button>
              </div>
            </footer>
          </section>
        )}

        {selectedPatient && <Modal title="Thông tin bệnh nhân" compact onDismiss={() => setSelectedPatient(null)}
          footer={(_close, closing) => <>
            <button className="patients-row-action" type="button" disabled={closing}
              onClick={() => goToHistory(selectedPatient)}>Xem lịch sử</button>
            {canAccess(session, 'uas7:view') && <button className="patients-row-action" type="button" disabled={closing}
              onClick={() => goToUas7(selectedPatient)}>Theo dõi UAS7</button>}
            <button className="button button-primary" type="button" disabled={closing}
              onClick={() => goToCreateRecord(selectedPatient)}>Tạo bệnh án</button>
          </>}>
          <h3 className="patient-detail-name">{selectedPatient.full_name || 'Chưa có họ tên'}</h3>
          <dl className="patient-detail-fields">
            {[
              ['Mã bệnh nhân', selectedPatient.user_id],
              ['Số điện thoại', selectedPatient.phone ? formatPhoneDisplay(selectedPatient.phone) : ''],
              ['Giới tính', formatGenderLabel(selectedPatient.gender) === '—' ? '' : formatGenderLabel(selectedPatient.gender)],
              ['Năm sinh', selectedPatient.year_of_birth],
              ['Tỉnh/Thành phố', selectedPatient.province],
              ['Xã/Phường', selectedPatient.ward],
              ['Địa chỉ chi tiết', selectedPatient.address_detail],
              ['Mã HIS', selectedPatient.his_code],
              ['Nghề nghiệp', selectedPatient.occupation || selectedPatient.career],
              ['Dân tộc', selectedPatient.ethnic],
              ['Số thẻ BHYT', selectedPatient.insurance_card_number],
              ['Ngày hết hạn BHYT', selectedPatient.insurance_expire_date],
              ['Người nhà liên hệ', selectedPatient.guardian_info || selectedPatient.next_of_kin_name],
              ['SĐT người nhà', selectedPatient.guardian_phone || selectedPatient.next_of_kin_phone],
            ].map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value || 'Chưa có thông tin'}</dd></div>)}
          </dl>
        </Modal>}

        {createOpen && (
          <CreatePatientModal
            accessToken={session.accessToken}
            onExpired={onExpired}
            onDismiss={() => setCreateOpen(false)}
            onCreated={() => {
              const nextTotalPages = Math.max(1, Math.ceil((state.totalRecords + 1) / pageSize))
              if (nextTotalPages > bounds.totalPages) {
                setState((current) => ({ ...current, status: 'loading', error: null }))
                setPage(nextTotalPages)
              } else {
                setVersion((v) => v + 1)
              }
            }}
            onLookupExisting={handleLookupExisting}
            onStartMedicalRecord={goToCreateRecord}
            api={api}
          />
        )}
      </div>
    </AppShell>
  )
}
