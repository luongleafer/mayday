import { useEffect, useState } from 'react'
import { navigate } from '../../app/navigation.js'
import {
  formatDateTime,
  formatRecordCode,
} from '../medical-records/model/medicalRecords.js'
import { rxLabApi, rxLabErrorMessage } from './api/rxLab.js'
import { evaluateRecordWriteEligibility, formatLabStatusLabel, parseRecordIdInput } from './model/rxLab.js'
import { RxLabRecordPicker } from './RxLabRecordPicker.jsx'

export function LabResultsView({ session, routeRecordId, onExpired }) {
  const [selectedRecordId, setSelectedRecordId] = useState(routeRecordId || '')
  const [recordDetail, setRecordDetail] = useState(null)
  const [requests, setRequests] = useState([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState(null)
  const [loadedRecordId, setLoadedRecordId] = useState('')

  const cleanId = parseRecordIdInput(selectedRecordId)

  useEffect(() => {
    if (!cleanId) {
      return
    }

    const controller = new AbortController()
    let active = true

    async function loadResults() {
      setLoading(true)
      setError(null)
      try {
        const data = await rxLabApi.getLabResults(session.accessToken, cleanId, controller.signal)
        if (!active) return
        setRequests(Array.isArray(data) ? data : [])
        setLoadedRecordId(cleanId)
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.()
          return
        }
        setRequests([])
        setLoadedRecordId(cleanId)
        setError({
          code: String(err?.code ?? ''),
          status: err?.status,
          message: rxLabErrorMessage(err, 'Không thể tải kết quả xét nghiệm.'),
        })
      } finally {
        if (active) setLoading(false)
      }
    }

    loadResults()
    return () => {
      active = false
      controller.abort()
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [cleanId, session?.accessToken])

  const totalItems = requests.reduce(
    (sum, req) => sum + (Array.isArray(req.items) ? req.items.length : 0),
    0,
  )

  return (
    <div className="rxlab-page-body page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Đơn thuốc &amp; xét nghiệm</span>
        <span aria-hidden="true">›</span>
        <strong>Kết quả xét nghiệm</strong>
      </nav>

      <header className="rxlab-heading">
        <div>
          <h1>Kết quả xét nghiệm</h1>
          <p>Danh sách kết quả đã trả về theo hồ sơ bệnh án.</p>
        </div>
      </header>

      <RxLabRecordPicker
        session={session}
        routeRecordId={routeRecordId}
        selectedRecordId={selectedRecordId}
        onSelectRecordId={(id) => {
          setSelectedRecordId(id)
          setError(null)
        }}
        recordDetail={recordDetail}
        onRecordLoaded={setRecordDetail}
        onExpired={onExpired}
        doctorScope="participated"
      />

      {loading && (
        <div className="rxlab-card rxlab-state-card">
          <p>Đang truy xuất danh sách kết quả xét nghiệm...</p>
        </div>
      )}

      {!loading && error && (
        <div className="rxlab-banner rxlab-banner-error" role="alert">
          <div>
            <strong>
              {error.code === '3106' || error.status === 403
                ? 'Không thể hiển thị kết quả xét nghiệm'
                : 'Không thể truy xuất kết quả xét nghiệm'}
            </strong>
            <p>{error.message}</p>
          </div>
          <button
            type="button"
            className="rxlab-btn-outline"
            onClick={() => navigate('/dashboard')}
          >
            Quay lại
          </button>
        </div>
      )}

      {!loading && !error && cleanId && loadedRecordId === cleanId && (
        <div className="rxlab-results-stack">
          <div className="rxlab-card rxlab-result-card">
            <div className="rxlab-card-head">
              <div>
                <h2 className="rxlab-card-title">Kết quả xét nghiệm</h2>
                <p className="rxlab-card-sub">
                  {requests.length > 0
                    ? `${requests.length} phiếu xét nghiệm theo hồ sơ ${formatRecordCode(loadedRecordId)}`
                    : 'Chưa có dữ liệu kết quả xét nghiệm'}
                </p>
              </div>
              <span className="rxlab-status-pill rxlab-status-ok">{totalItems} kết quả</span>
            </div>

            {requests.length === 0 ? (
              <div className="rxlab-empty-box">
                <strong>Chưa có kết quả xét nghiệm</strong>
                <p>Chưa có phiếu yêu cầu hoặc kết quả xét nghiệm nào cho bệnh án này.</p>
              </div>
            ) : (
              <div className="rxlab-request-groups">
                {requests.map((req) => {
                  const statusMeta = formatLabStatusLabel(req.status)
                  const reqItems = Array.isArray(req.items) ? req.items : []
                  return (
                    <div key={req.id} className="rxlab-request-group">
                      <div className="rxlab-request-group-head">
                        <div>
                          <strong className="rxlab-group-title">
                            Phiếu xét nghiệm LAB{String(req.id).padStart(3, '0')}
                          </strong>
                          <span className="rxlab-group-meta">
                            Ngày chỉ định: {formatDateTime(req.created_at)}
                            {(req.requested_by_name || req.requested_by)
                              ? ` • ${req.requested_by_name || `Bác sĩ #${req.requested_by}`}`
                              : ''}
                            {req.note ? ` • ${req.note}` : ''}
                          </span>
                        </div>
                        <span className={`rxlab-status-pill rxlab-status-${statusMeta.tone}`}>
                          {statusMeta.label}
                        </span>
                      </div>

                      <div className="rxlab-col-headers rxlab-col-grid-results">
                        <span>Xét nghiệm</span>
                        <span>Kết quả</span>
                        <span>Trạng thái</span>
                        <span>Ghi chú / Bác sĩ kết luận</span>
                      </div>

                      <div className="rxlab-rows-list">
                        {reqItems.length === 0 ? (
                          <div className="rxlab-result-row">
                            <span className="rxlab-pending-text">Không có mục xét nghiệm nào trong phiếu này.</span>
                          </div>
                        ) : (
                          reqItems.map((item) => {
                            const hasResult = Boolean(item.result_value || item.result_id)
                            const itemCancelled = statusMeta.cancelled && !hasResult
                            return (
                              <div key={item.id} className="rxlab-result-row rxlab-col-grid-results">
                                <span className="rxlab-res-name">{item.test_name}</span>
                                <span className={item.result_value ? 'rxlab-res-value' : 'rxlab-pending-text'}>
                                  {item.result_value || (itemCancelled ? '—' : 'Chưa có kết quả')}
                                </span>
                                <span>
                                  <span
                                    className={`rxlab-status-pill ${
                                      hasResult
                                        ? 'rxlab-status-ok'
                                        : itemCancelled
                                          ? 'rxlab-status-neutral'
                                          : 'rxlab-status-info'
                                    }`}
                                  >
                                    {hasResult ? 'Đã trả kết quả' : itemCancelled ? 'Đã hủy' : 'Đang chờ'}
                                  </span>
                                </span>
                                <span className="rxlab-res-note">
                                  {item.result_note || item.concluded_by_name || (item.concluded_by ? `BS #${item.concluded_by}` : '—')}
                                </span>
                              </div>
                            )
                          })
                        )}
                      </div>
                    </div>
                  )
                })}
              </div>
            )}

            <p className="rxlab-footer-note">
              Kết quả hiển thị theo dữ liệu trả về của bệnh án {formatRecordCode(loadedRecordId)}.
            </p>
          </div>

          <div className="rxlab-actions-row">
            <button
              type="button"
              className="rxlab-btn-outline"
              onClick={() => navigate(`/medical-records/${loadedRecordId}`)}
            >
              Về bệnh án
            </button>
            {evaluateRecordWriteEligibility(recordDetail, session).eligible && (
              <button
                type="button"
                className="rxlab-btn-primary"
                onClick={() => navigate(`/lab-requests/${loadedRecordId}`)}
              >
                Chỉ định xét nghiệm
              </button>
            )}
          </div>
        </div>
      )}
    </div>
  )
}
