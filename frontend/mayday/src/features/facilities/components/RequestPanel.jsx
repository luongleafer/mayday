import { Icon } from '../../../shared/ui/Icon.jsx'

export function RequestPanel({ request, onRetry, back }) {
  if (request.status === 'loading') {
    return (
      <div className="request-panel loading-panel" role="status" aria-label="Đang tải dữ liệu">
        <div className="skeleton-line" />
        <div className="skeleton-line" />
        <div className="skeleton-line" />
      </div>
    )
  }

  const status = request.error?.status
  const denied = status === 403
  const missing = status === 404
  return (
    <div className="request-panel request-error" role="alert">
      <span className="request-icon"><Icon name={denied ? 'lock' : 'info'} /></span>
      <strong>{denied ? 'Không có quyền truy cập' : missing ? 'Không tìm thấy bản ghi' : 'Không tải được dữ liệu'}</strong>
      <p>{denied ? 'Tài khoản của bạn chưa có quyền xem dữ liệu này.' : missing
        ? 'Bản ghi có thể đã được xóa.'
        : 'Kiểm tra kết nối và thử tải lại.'}</p>
      {missing && back ? back : (!denied && onRetry &&
        <button className="button button-secondary" type="button" onClick={onRetry}>Thử lại</button>
      )}
    </div>
  )
}
