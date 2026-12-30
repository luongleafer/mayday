import { RequiredMark } from '../../shared/ui/RequiredMark.jsx'
import { NumberInput } from '../../shared/ui/NumberInput.jsx'
import { useEffect, useState } from 'react'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { ActionsMenu } from '../../shared/ui/ActionsMenu.jsx'
import { PageSizeSelect, PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { paginationBounds } from '../patients/model/patients.js'
import { templateErrorMessage, templatesApi } from './api/templates.js'
import { templateStatus, templateStatusLabel, templateStatusTone, validateTemplateForm, templateEditChanges } from './model/templates.js'

const PAGE_LIMIT = 10

export function TemplatesListView({ session, onExpired }) {
  const [items, setItems] = useState([])
  const [totalRecords, setTotalRecords] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(PAGE_LIMIT)
  const [version, setVersion] = useState(0)
  const [banner, setBanner] = useState(null)

  const [formModal, setFormModal] = useState(null) // { mode: 'create' | 'edit', template? }
  const [formValues, setFormValues] = useState({ codeTemplate: '', name: '', description: '', version: '1', isActive: 'NHAP' })
  const [formErrors, setFormErrors] = useState({})
  const [formSubmitError, setFormSubmitError] = useState('')
  const [saving, setSaving] = useState(false)

  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [lifecycle, setLifecycle] = useState(null)
  const [changingStatus, setChangingStatus] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const envelope = await templatesApi.listAll(
          { page, limit: pageSize, isActive: statusFilter || undefined },
          { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true },
        )
        if (!active) return
        const raw = envelope?.data
        const list = Array.isArray(raw) ? raw : Array.isArray(raw?.items) ? raw.items : []
        const total = Number(envelope?.total_records ?? envelope?.total ?? raw?.total_records ?? raw?.total ?? 0)
        setItems(list)
        setTotalRecords(Number.isFinite(total) && total > 0 ? total : (page - 1) * pageSize + list.length)
      } catch (err) {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.()
          return
        }
        setError(templateErrorMessage(err, 'Không thể tải danh sách mẫu phiếu khám.'))
      } finally {
        if (active) setLoading(false)
      }
    }

    load()
    return () => {
      active = false
      controller.abort()
    }
  }, [page, pageSize, statusFilter, version, session.accessToken, onExpired])

  function openCreateModal() {
    setFormValues({ codeTemplate: '', name: '', description: '', version: '1', isActive: 'NHAP' })
    setFormErrors({})
    setFormSubmitError('')
    setFormModal({ mode: 'create' })
  }

  function openNewVersion(tmpl) {
    setFormValues({ codeTemplate: tmpl.code_template, name: tmpl.name, description: tmpl.description || '', version: String(Number(tmpl.version || 1) + 1), isActive: 'NHAP' })
    setFormErrors({})
    setFormSubmitError('')
    setFormModal({ mode: 'create' })
  }

  async function changeStatus() {
    if (!lifecycle || changingStatus) return
    setChangingStatus(true)
    setBanner(null)
    try {
      const id = lifecycle.template.id ?? lifecycle.template.code_template
      if (lifecycle.kind === 'publish') await templatesApi.publish(id, { accessToken: session.accessToken })
      else await templatesApi.update(id, { isActive: 'NGUNG_DUNG' }, { accessToken: session.accessToken })
      setBanner({ tone: 'success', text: lifecycle.kind === 'publish' ? 'Đã phát hành mẫu phiếu.' : 'Đã ngừng dùng mẫu phiếu.' })
      setLifecycle(null)
      setVersion(v => v + 1)
    } catch (err) {
      if (err?.status === 401) onExpired?.()
      else setBanner({ tone: 'error', text: templateErrorMessage(err) })
      setLifecycle(null)
    } finally { setChangingStatus(false) }
  }

  function openEditModal(tmpl) {
    const initialValues = {
      codeTemplate: tmpl.code_template || '',
      name: tmpl.name || '',
      description: tmpl.description || '',
      version: String(tmpl.version || '1'),
      isActive: templateStatus(tmpl) || 'NHAP',
    }
    setFormValues(initialValues)
    setFormErrors({})
    setFormSubmitError('')
    setFormModal({ mode: 'edit', template: tmpl, initialValues })
  }

  const isUnchangedEdit =
    formModal?.mode === 'edit' &&
    JSON.stringify(formValues) === JSON.stringify(formModal.initialValues)
  const editingPublished = formModal?.mode === 'edit' && formModal.initialValues.isActive !== 'NHAP'

  async function handleSaveTemplate(event) {
    event.preventDefault()
    setFormSubmitError('')
    const check = validateTemplateForm(formValues)
    if (!check.valid) {
      setFormErrors(check.errors)
      return
    }
    setFormErrors({})
    setSaving(true)
    try {
      if (formModal.mode === 'create') {
        await templatesApi.create(formValues, { accessToken: session.accessToken })
        setBanner({ tone: 'success', text: `Đã tạo mẫu phiếu ${formValues.codeTemplate.trim()}.` })
      } else {
        await templatesApi.update(
          formModal.template.id ?? formModal.template.code_template,
          templateEditChanges(formValues, formModal.initialValues),
          { accessToken: session.accessToken },
        )
        setBanner({ tone: 'success', text: `Đã cập nhật mẫu phiếu ${formModal.template.code_template}.` })
      }
      setFormModal(null)
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setFormSubmitError(templateErrorMessage(err))
    } finally {
      setSaving(false)
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget || deleting) return
    setDeleting(true)
    setBanner(null)
    try {
      await templatesApi.remove(deleteTarget.id ?? deleteTarget.code_template, { accessToken: session.accessToken })
      setDeleteTarget(null)
      setBanner({ tone: 'success', text: `Đã xóa mẫu phiếu ${deleteTarget.code_template}.` })
      setVersion((v) => v + 1)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setDeleteTarget(null)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setDeleting(false)
    }
  }

  const visibleItems = statusFilter
    ? items.filter((it) => String(it?.is_active ?? '') === statusFilter)
    : items
  const bounds = paginationBounds(page, pageSize, totalRecords, visibleItems.length)

  return (
    <div className="tmpl-page page-motion">
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Tổng quan</span>
        <span aria-hidden="true">›</span>
        <strong>Mẫu phiếu khám</strong>
      </nav>

      <header className="tmpl-heading">
        <div>
          <h1>Mẫu phiếu khám</h1>
          <p>Quản lý các mẫu phiếu dùng để tạo bệnh án mới.</p>
        </div>
        <button type="button" className="button button-primary" onClick={openCreateModal}>
          Tạo mẫu phiếu
        </button>
      </header>

      {banner && (
        <div className={`tmpl-banner tmpl-banner-${banner.tone}`} role={banner.tone === 'error' ? 'alert' : 'status'}>
          <span>{banner.text}</span>
        </div>
      )}

      <section className="tmpl-card">
        <h2>Danh sách mẫu phiếu</h2>

        <div className="tmpl-filter-bar">
          <select
            className="tmpl-select"
            aria-label="Lọc trạng thái mẫu phiếu"
            value={statusFilter}
            onChange={(e) => {
              setPage(1)
              setStatusFilter(e.target.value)
            }}
          >
            <option value="">Tất cả trạng thái</option>
            <option value="NHAP">Bản nháp</option>
            <option value="DANG_DUNG">Đang dùng</option>
            <option value="NGUNG_DUNG">Ngừng dùng</option>
          </select>
        </div>

        {loading && <p className="tmpl-muted">Đang tải danh sách mẫu phiếu...</p>}

        {!loading && error && (
          <div className="tmpl-banner tmpl-banner-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        {!loading && !error && visibleItems.length === 0 && (
          <div className="tmpl-empty">
            <strong>Chưa có mẫu phiếu khám nào</strong>
            <p>Bắt đầu bằng cách tạo mẫu phiếu mới cho hệ thống.</p>
          </div>
        )}

        {!loading && !error && visibleItems.length > 0 && (
          <div className="tmpl-table-wrap">
            <table className="tmpl-table">
              <thead>
                <tr>
                  <th>MÃ MẪU</th>
                  <th>TÊN MẪU PHIẾU</th>
                  <th>PHIÊN BẢN</th>
                  <th>TRẠNG THÁI</th>
                  <th className="tmpl-table-actions-col">
                    Thao tác
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibleItems.map((tmpl) => {
                  const rowKey = tmpl.id ?? tmpl.code_template
                  return (
                    <tr key={rowKey}>
                      <td>
                        <button
                          type="button"
                          className="tmpl-code-link"
                          onClick={() => navigate(`/templates/${encodeURIComponent(rowKey)}`)}
                        >
                          {tmpl.code_template}
                        </button>
                      </td>
                      <td>
                        <strong className="tmpl-name">{tmpl.name}</strong>
                      </td>
                      <td>{tmpl.version || '1'}</td>
                      <td>
                        <span className={`tmpl-pill tmpl-pill-${templateStatusTone(tmpl)}`}>
                          {templateStatusLabel(tmpl)}
                        </span>
                      </td>
                      <td>
                        <ActionsMenu label={tmpl.name} actions={[
                          { label: 'Sửa', hidden: templateStatus(tmpl) !== 'NHAP', onSelect: () => openEditModal(tmpl) },
                          { label: 'Phát hành', icon: 'nav-records', hidden: templateStatus(tmpl) !== 'NHAP', onSelect: () => setLifecycle({ kind: 'publish', template: tmpl }) },
                          { label: 'Ngừng dùng', icon: 'lock', hidden: templateStatus(tmpl) !== 'DANG_DUNG', onSelect: () => setLifecycle({ kind: 'stop', template: tmpl }) },
                          { label: 'Tạo phiên bản mới', icon: 'nav-records', hidden: templateStatus(tmpl) !== 'NGUNG_DUNG', onSelect: () => openNewVersion(tmpl) },
                          { label: 'Xem cấu trúc', onSelect: () => navigate(`/templates/${encodeURIComponent(rowKey)}`) },
                          { label: 'Xóa', danger: true, hidden: templateStatus(tmpl) !== 'NHAP', onSelect: () => setDeleteTarget(tmpl) },
                        ]} />
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}

        <footer className="tmpl-list-footer">
          <PageSizeSelect
            label="Số mẫu mỗi trang"
            value={pageSize}
            disabled={loading}
            onChange={(nextSize) => {
              setPage(1)
              setPageSize(nextSize)
            }}
          />
          <span className="tmpl-pagination-summary">
            Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} mẫu phiếu
          </span>
          <div className="tmpl-pagination-controls">
            <button
              type="button"
              className="button button-secondary tmpl-page-btn"
              disabled={page <= 1 || loading}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
            >
              Trang trước
            </button>
            <div className="tmpl-page-numbers">
              <PaginationNumbers
                currentPage={page}
                totalPages={bounds.totalPages}
                buttonClass="tmpl-page-num"
                disabled={loading}
                onPageChange={setPage}
              />
            </div>
            <button
              type="button"
              className="button button-secondary tmpl-page-btn"
              disabled={page >= bounds.totalPages || loading}
              onClick={() => setPage((p) => Math.min(bounds.totalPages, p + 1))}
            >
              Trang sau
            </button>
          </div>
        </footer>
      </section>

      {lifecycle && <Modal className="tmpl-modal" title={lifecycle.kind === 'publish' ? 'Phát hành mẫu phiếu' : 'Ngừng dùng mẫu phiếu'} onDismiss={() => !changingStatus && setLifecycle(null)}>
        <div className="tmpl-modal-form">
          <p>{lifecycle.kind === 'publish' ? 'Sau khi phát hành, nội dung mẫu sẽ được khóa. Mẫu cần có câu hỏi trước khi phát hành.' : 'Mẫu sẽ không được dùng cho hồ sơ mới. Dữ liệu đã ghi nhận vẫn được giữ lại.'}</p>
          <strong>{lifecycle.template.name}</strong>
          <div className="tmpl-modal-actions">
            <button className="button button-secondary" type="button" disabled={changingStatus} onClick={() => setLifecycle(null)}>Hủy</button>
            <button className="button button-primary" type="button" disabled={changingStatus} onClick={changeStatus}>{changingStatus ? 'Đang xử lý…' : 'Xác nhận'}</button>
          </div>
        </div>
      </Modal>}

      {formModal && (
        <Modal
          className="tmpl-modal"
          title={formModal.mode === 'create' ? 'Tạo mẫu phiếu khám mới' : 'Chỉnh sửa thông tin mẫu phiếu'}
          onDismiss={() => !saving && setFormModal(null)}
        >
          <form className="tmpl-modal-form" onSubmit={handleSaveTemplate} noValidate>
            {formSubmitError && (
              <div className="tmpl-banner tmpl-banner-error" role="alert">
                <span>{formSubmitError}</span>
              </div>
            )}

            <label className="tmpl-field">
              <span>Mã định danh mẫu <RequiredMark /></span>
              <input
                className="tmpl-input"
                type="text"
                disabled={formModal.mode === 'edit'}
                value={formValues.codeTemplate}
                onChange={(e) => setFormValues((v) => ({ ...v, codeTemplate: e.target.value }))}
                placeholder="VD: TMPL_URT"
              />
              {formErrors.codeTemplate && <small className="tmpl-field-err">{formErrors.codeTemplate}</small>}
            </label>

            <label className="tmpl-field">
              <span>Tên mẫu phiếu <RequiredMark /></span>
              <input
                className="tmpl-input"
                type="text"
                value={formValues.name}
                disabled={editingPublished || saving}
                onChange={(e) => setFormValues((v) => ({ ...v, name: e.target.value }))}
                placeholder="VD: Mẫu khám mề đay"
              />
              {formErrors.name && <small className="tmpl-field-err">{formErrors.name}</small>}
            </label>

            <label className="tmpl-field">
              <span>Mô tả</span>
              <textarea
                className="tmpl-textarea"
                rows={2}
                value={formValues.description}
                disabled={editingPublished || saving}
                onChange={(e) => setFormValues((v) => ({ ...v, description: e.target.value }))}
                placeholder="Mô tả mục đích sử dụng mẫu phiếu"
              />
            </label>

            <div className="tmpl-two-cols">
              <label className="tmpl-field">
                <span>Phiên bản</span>
                <NumberInput
                  className="tmpl-input"
                  type="number"
                  min="1"
                  value={formValues.version}
                  disabled={editingPublished || saving}
                  onChange={(e) => setFormValues((v) => ({ ...v, version: e.target.value }))}
                  placeholder="1"
                />
              </label>

              <label className="tmpl-field">
                <span>Trạng thái</span>
                <select
                  className="tmpl-select"
                  value={formValues.isActive}
                  onChange={(e) => setFormValues((v) => ({ ...v, isActive: e.target.value }))}
                >
                  <option value="NHAP" disabled={editingPublished}>Bản nháp</option>
                  {formModal.mode === 'edit' && formModal.initialValues.isActive === 'DANG_DUNG' && <option value="DANG_DUNG">Đang dùng (giữ nguyên)</option>}
                  <option value="NGUNG_DUNG">Ngừng dùng</option>
                </select>
              </label>
            </div>

            <small className="tmpl-form-hint">{editingPublished ? 'Mẫu đã phát hành không sửa nội dung; có thể ngừng dùng.' : 'Lưu bản nháp, thêm câu hỏi rồi chọn Phát hành trong menu Thao tác.'}</small>
            <div className="tmpl-modal-actions">
              <button
                type="button"
                className="button button-secondary"
                disabled={saving}
                onClick={() => setFormModal(null)}
              >
                Hủy
              </button>
              <button
                type="submit"
                className={`button ${isUnchangedEdit ? 'button-secondary' : 'button-primary'}`}
                disabled={saving || isUnchangedEdit}
              >
                {saving ? 'Đang lưu...' : formModal.mode === 'create' ? 'Tạo mẫu phiếu' : 'Lưu thay đổi'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {deleteTarget && (
        <Modal className="tmpl-modal" title="Xác nhận xóa mẫu phiếu" onDismiss={() => !deleting && setDeleteTarget(null)}>
          <div className="tmpl-modal-form">
            <p>
              Bạn có chắc muốn xóa mẫu phiếu <strong>{deleteTarget.name}</strong> ({deleteTarget.code_template})?
              Toàn bộ nội dung và câu hỏi bên trong sẽ bị xóa.
            </p>
            <div className="tmpl-modal-actions">
              <button
                type="button"
                className="button button-secondary"
                disabled={deleting}
                onClick={() => setDeleteTarget(null)}
              >
                Hủy
              </button>
              <button
                type="button"
                className="button button-danger"
                disabled={deleting}
                onClick={handleConfirmDelete}
              >
                {deleting ? 'Đang xóa...' : 'Xóa mẫu phiếu'}
              </button>
            </div>
          </div>
        </Modal>
      )}
    </div>
  )
}
