import { RequiredMark } from '../../shared/ui/RequiredMark.jsx'
import { NumberInput } from '../../shared/ui/NumberInput.jsx'
import { useEffect, useState } from 'react'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { ActionsMenu } from '../../shared/ui/ActionsMenu.jsx'
import { PageSizeSelect, PaginationNumbers } from '../../shared/ui/PaginationNumbers.jsx'
import { paginationBounds } from '../patients/model/patients.js'
import { templateErrorMessage, templatesApi } from './api/templates.js'
import {
  canManageTemplate,
  isSystemSharedTemplate,
  templateShareScope,
  templateShareScopeLabel,
  templateShareScopeTone,
  templateStatus,
  templateStatusLabel,
  templateStatusTone,
  validateTemplateForm,
  templateEditChanges,
} from './model/templates.js'

const PAGE_LIMIT = 10

export function TemplatesListView({ session, onExpired }) {
  const [items, setItems] = useState([])
  const [totalRecords, setTotalRecords] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [shareScopeFilter, setShareScopeFilter] = useState('')
  const [page, setPage] = useState(1)
  const [pageSize, setPageSize] = useState(PAGE_LIMIT)
  const [version, setVersion] = useState(0)
  const [banner, setBanner] = useState(null)

  const [formModal, setFormModal] = useState(null) // { mode: 'create' | 'edit', template? }
  const [formValues, setFormValues] = useState({ codeTemplate: '', name: '', description: '', version: '1', isActive: 'NHAP', phamViChiaSe: 'RIENG_TU' })
  const [formErrors, setFormErrors] = useState({})
  const [formSubmitError, setFormSubmitError] = useState('')
  const [saving, setSaving] = useState(false)

  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [lifecycle, setLifecycle] = useState(null)
  const [changingStatus, setChangingStatus] = useState(false)
  const [newVersionConfirm, setNewVersionConfirm] = useState(null)
  const [creatingNewVersion, setCreatingNewVersion] = useState(false)

  useEffect(() => {
    const controller = new AbortController()
    let active = true

    async function load() {
      setLoading(true)
      setError('')
      try {
        const envelope = await templatesApi.listAll(
          {
            page,
            limit: pageSize,
            isActive: statusFilter || undefined,
            phamViChiaSe: shareScopeFilter || undefined,
          },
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
  }, [page, pageSize, statusFilter, shareScopeFilter, version, session.accessToken, onExpired])

  function openCreateModal() {
    setFormValues({
      codeTemplate: '',
      name: '',
      description: '',
      version: '1',
      isActive: 'NHAP',
      phamViChiaSe: isAdmin ? 'CONG_KHAI' : 'RIENG_TU',
    })
    setFormErrors({})
    setFormSubmitError('')
    setFormModal({ mode: 'create', isNewVersion: false })
  }

  async function openNewVersion(tmpl) {
    if (creatingNewVersion) return
    setBanner(null)
    setCreatingNewVersion(true)
    try {
      const info = await templatesApi.nextVersionInfo(tmpl.id ?? tmpl.code_template, {
        accessToken: session.accessToken,
      })
      const sourceVersion = Number(info?.source_version ?? tmpl.version ?? 1)
      const targetVersion = Number(info?.target_version ?? sourceVersion + 1)
      const latestVersion = Number(info?.latest_version ?? sourceVersion)
      const nextVersion = Number(info?.next_version ?? latestVersion + 1)
      if (info?.target_version_exists) {
        setNewVersionConfirm({
          template: tmpl,
          sourceVersion,
          targetVersion,
          latestVersion,
          nextVersion,
        })
        return
      }
      setFormValues({
        codeTemplate: tmpl.code_template || '',
        name: tmpl.name || '',
        description: tmpl.description || '',
        version: String(targetVersion),
        isActive: 'NHAP',
        phamViChiaSe: templateShareScope(tmpl) || 'RIENG_TU',
      })
      setFormErrors({})
      setFormSubmitError('')
      setFormModal({ mode: 'create', isNewVersion: true, sourceTemplate: tmpl })
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setCreatingNewVersion(false)
    }
  }

  async function handleConfirmNextVersion() {
    if (!newVersionConfirm || creatingNewVersion) return
    const { template, nextVersion } = newVersionConfirm
    setCreatingNewVersion(true)
    setBanner(null)
    try {
      const created = await templatesApi.createNewVersion(
        template.id,
        {
          description: template.description || '',
          version: String(nextVersion),
          phamViChiaSe: templateShareScope(template) || 'RIENG_TU',
        },
        { accessToken: session.accessToken },
      )
      setNewVersionConfirm(null)
      const successText = `Đã tạo phiên bản ${nextVersion} của mẫu phiếu ${template.name}.`
      if (created?.id) {
        navigate(`/templates/${encodeURIComponent(created.id)}`, {
          flash: { tone: 'success', text: successText },
        })
        return
      }
      setStatusFilter('')
      setShareScopeFilter('')
      setPage(1)
      setVersion((v) => v + 1)
      setBanner({
        tone: 'success',
        text: successText,
      })
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.()
        return
      }
      setNewVersionConfirm(null)
      setBanner({ tone: 'error', text: templateErrorMessage(err) })
    } finally {
      setCreatingNewVersion(false)
    }
  }

  async function changeStatus() {
    if (!lifecycle || changingStatus) return
    setChangingStatus(true)
    setBanner(null)
    try {
      const id = lifecycle.template.id ?? lifecycle.template.code_template
      if (lifecycle.kind === 'publish') {
        await templatesApi.publish(id, { accessToken: session.accessToken })
        setBanner({ tone: 'success', text: 'Đã phát hành mẫu phiếu.' })
      } else if (lifecycle.kind === 'share') {
        await templatesApi.update(
          id,
          { phamViChiaSe: lifecycle.nextScope },
          { accessToken: session.accessToken },
        )
        setBanner({
          tone: 'success',
          text: lifecycle.nextScope === 'CONG_KHAI'
            ? 'Đã chuyển mẫu phiếu sang chế độ Công khai.'
            : 'Đã chuyển mẫu phiếu về chế độ Riêng tư.',
        })
      } else {
        await templatesApi.update(id, { isActive: 'NGUNG_DUNG' }, { accessToken: session.accessToken })
        setBanner({ tone: 'success', text: 'Đã ngừng dùng mẫu phiếu.' })
      }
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
      phamViChiaSe: templateShareScope(tmpl),
    }
    setFormValues(initialValues)
    setFormErrors({})
    setFormSubmitError('')
    setFormModal({ mode: 'edit', template: tmpl, initialValues })
  }

  const isAdmin = (session?.roles ?? []).includes('admin')
  const isUnchangedEdit =
    formModal?.mode === 'edit' &&
    JSON.stringify(formValues) === JSON.stringify(formModal.initialValues)
  const editingPublished = formModal?.mode === 'edit' && formModal.initialValues.isActive !== 'NHAP'
  const editingSystemTemplate = formModal?.mode === 'edit' && isSystemSharedTemplate(formModal?.template)
  const isNewVersionModal = formModal?.mode === 'create' && Boolean(formModal?.isNewVersion)
  const isDraftV1Edit =
    formModal?.mode === 'edit' &&
    formModal.initialValues.isActive === 'NHAP' &&
    Number(formModal.initialValues.version || 1) === 1
  const canEditCode = (formModal?.mode === 'create' && !isNewVersionModal) || isDraftV1Edit
  const canEditName = (formModal?.mode === 'create' && !isNewVersionModal) || isDraftV1Edit
  const canEditDescription = formModal?.mode === 'create' || !editingPublished
  const showShareScope = formModal?.mode === 'create' || Boolean(formModal?.initialValues?.phamViChiaSe)
  const canEditShareScope =
    formModal?.mode === 'create' ||
    (!editingPublished && Boolean(formModal?.initialValues?.phamViChiaSe) && (!editingSystemTemplate || isAdmin))
  const canEditVersion = formModal?.mode === 'create' && !isNewVersionModal

  async function handleSaveTemplate(event) {
    event.preventDefault()
    setFormSubmitError('')
    const normalizedValues = {
      ...formValues,
      codeTemplate: String(formValues.codeTemplate ?? '').trim().toUpperCase(),
    }
    const check = validateTemplateForm(normalizedValues)
    if (!check.valid) {
      setFormErrors(check.errors)
      return
    }
    setFormErrors({})
    setSaving(true)
    try {
      if (formModal.mode === 'create') {
        const created = isNewVersionModal && formModal.sourceTemplate?.id != null
          ? await templatesApi.createNewVersion(
              formModal.sourceTemplate.id,
              {
                description: normalizedValues.description,
                version: normalizedValues.version,
                phamViChiaSe: normalizedValues.phamViChiaSe,
              },
              { accessToken: session.accessToken },
            )
          : await templatesApi.create(normalizedValues, { accessToken: session.accessToken })
        const successText = isNewVersionModal
          ? `Đã tạo phiên bản ${normalizedValues.version} của mẫu phiếu ${normalizedValues.name}.`
          : `Đã tạo mẫu phiếu ${normalizedValues.codeTemplate}.`
        setFormModal(null)
        if (created?.id) {
          navigate(`/templates/${encodeURIComponent(created.id)}`, {
            flash: { tone: 'success', text: successText },
          })
          return
        }
        setBanner({ tone: 'success', text: successText })
        setStatusFilter('')
        setShareScopeFilter('')
        setPage(1)
      } else {
        await templatesApi.update(
          formModal.template.id ?? formModal.template.code_template,
          templateEditChanges(normalizedValues, formModal.initialValues),
          { accessToken: session.accessToken },
        )
        setBanner({ tone: 'success', text: `Đã cập nhật mẫu phiếu ${normalizedValues.codeTemplate}.` })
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

  const visibleItems = items.filter((it) => {
    const shareScope = templateShareScope(it)
    if (!isAdmin && shareScope !== 'CONG_KHAI') {
      if (it?.ma_nguoi_tao == null || session?.userId == null || String(it.ma_nguoi_tao) !== String(session.userId)) {
        return false
      }
    }
    if (statusFilter && String(it?.is_active ?? '') !== statusFilter) return false
    if (shareScopeFilter && shareScope !== shareScopeFilter) return false
    return true
  })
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
          <select
            className="tmpl-select"
            aria-label="Lọc chế độ mẫu phiếu"
            value={shareScopeFilter}
            onChange={(e) => {
              setPage(1)
              setShareScopeFilter(e.target.value)
            }}
          >
            <option value="">Tất cả chế độ</option>
            <option value="RIENG_TU">Riêng tư</option>
            <option value="CONG_KHAI">Công khai</option>
          </select>
          <button
            type="button"
            className="button button-primary tmpl-filter-reset"
            onClick={() => {
              setPage(1)
              setStatusFilter('')
              setShareScopeFilter('')
            }}
          >
            Đặt lại
          </button>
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
                  <th>CHẾ ĐỘ</th>
                  <th className="tmpl-table-actions-col">
                    Thao tác
                  </th>
                </tr>
              </thead>
              <tbody>
                {visibleItems.map((tmpl) => {
                  const rowKey = tmpl.id ?? tmpl.code_template
                  const shareScope = templateShareScope(tmpl)
                  const status = templateStatus(tmpl)
                  const canManage = canManageTemplate(tmpl, session)
                  const isSystem = isSystemSharedTemplate(tmpl)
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
                        {shareScope ? (
                          <span className={`tmpl-pill tmpl-pill-${templateShareScopeTone(tmpl)}`}>
                            {templateShareScopeLabel(tmpl)}
                          </span>
                        ) : (
                          <span className="tmpl-muted">—</span>
                        )}
                      </td>
                      <td>
                        <ActionsMenu label={tmpl.name} actions={[
                          { label: 'Sửa', hidden: !canManage || status !== 'NHAP', onSelect: () => openEditModal(tmpl) },
                          { label: 'Phát hành', icon: 'nav-records', hidden: !canManage || status !== 'NHAP', onSelect: () => setLifecycle({ kind: 'publish', template: tmpl }) },
                          {
                            label: shareScope === 'CONG_KHAI' ? 'Chuyển về Riêng tư' : 'Chuyển sang Công khai',
                            hidden: !canManage || status !== 'DANG_DUNG' || (isSystem && !isAdmin),
                            onSelect: () => setLifecycle({
                              kind: 'share',
                              template: tmpl,
                              nextScope: shareScope === 'CONG_KHAI' ? 'RIENG_TU' : 'CONG_KHAI',
                            }),
                          },
                          { label: 'Ngừng dùng', icon: 'lock', hidden: !canManage || status !== 'DANG_DUNG', onSelect: () => setLifecycle({ kind: 'stop', template: tmpl }) },
                          { label: 'Tạo phiên bản mới', icon: 'nav-records', hidden: !canManage || isSystem || (status !== 'NGUNG_DUNG' && status !== 'DANG_DUNG'), onSelect: () => openNewVersion(tmpl) },
                          { label: 'Xem chi tiết', onSelect: () => navigate(`/templates/${encodeURIComponent(rowKey)}`) },
                          { label: 'Xóa', danger: true, hidden: !canManage || status !== 'NHAP', onSelect: () => setDeleteTarget(tmpl) },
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

      {lifecycle && <Modal
        className="tmpl-modal"
        title={
          lifecycle.kind === 'publish'
            ? 'Phát hành mẫu phiếu'
            : lifecycle.kind === 'share'
              ? 'Đổi chế độ chia sẻ mẫu phiếu'
              : 'Ngừng dùng mẫu phiếu'
        }
        onDismiss={() => !changingStatus && setLifecycle(null)}
      >
        <div className="tmpl-modal-form">
          <p>
            {lifecycle.kind === 'publish'
              ? 'Sau khi phát hành, nội dung mẫu sẽ được khóa. Mẫu cần có câu hỏi trước khi phát hành.'
              : lifecycle.kind === 'share'
                ? lifecycle.nextScope === 'CONG_KHAI'
                  ? 'Chuyển sang Công khai cho phép các bác sĩ khác sử dụng mẫu này khi tạo phiên khám.'
                  : 'Chuyển về Riêng tư chỉ cho phép tác giả sử dụng mẫu này cho hồ sơ mới; các hồ sơ đã tạo trước đó vẫn giữ nguyên.'
                : 'Mẫu sẽ không được dùng cho hồ sơ mới. Dữ liệu đã ghi nhận vẫn được giữ lại.'}
          </p>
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
                disabled={!canEditCode || saving}
                value={formValues.codeTemplate}
                onChange={(e) => setFormValues((v) => ({ ...v, codeTemplate: e.target.value.toUpperCase() }))}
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
                disabled={!canEditName || saving}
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
                disabled={!canEditDescription || saving}
                onChange={(e) => setFormValues((v) => ({ ...v, description: e.target.value }))}
                placeholder="Mô tả mục đích sử dụng mẫu phiếu"
              />
            </label>

            <div className={showShareScope ? 'tmpl-two-cols' : undefined}>
              <label className="tmpl-field">
                <span>Phiên bản</span>
                <NumberInput
                  className="tmpl-input"
                  type="number"
                  min="1"
                  value={formValues.version}
                  disabled={!canEditVersion || saving}
                  onChange={(e) => setFormValues((v) => ({ ...v, version: e.target.value }))}
                  placeholder="1"
                />
              </label>

              {showShareScope && (
                <label className="tmpl-field">
                  <span>Chế độ</span>
                  <select
                    className="tmpl-select"
                    value={formValues.phamViChiaSe || 'RIENG_TU'}
                    disabled={!canEditShareScope || saving}
                    onChange={(e) => setFormValues((v) => ({ ...v, phamViChiaSe: e.target.value }))}
                  >
                    <option value="RIENG_TU">Riêng tư</option>
                    <option value="CONG_KHAI">Công khai</option>
                  </select>
                </label>
              )}
            </div>

            {editingSystemTemplate && !isAdmin && !editingPublished && (
              <small className="tmpl-form-hint">
                Mẫu dùng chung của hệ thống mặc định là Công khai; chỉ quản trị viên mới có quyền đổi về Riêng tư.
              </small>
            )}

            <small className="tmpl-form-hint">
              {isNewVersionModal
                ? 'Phiên bản mới sẽ sao chép toàn bộ nội dung và câu hỏi từ phiên bản nguồn ở trạng thái Bản nháp.'
                : formModal.mode === 'create'
                  ? 'Mẫu mới được tạo ở trạng thái Bản nháp; thêm câu hỏi rồi chọn Phát hành để đưa vào sử dụng.'
                  : 'Sau khi hoàn thiện nội dung và câu hỏi, chọn Phát hành trong menu Thao tác.'}
            </small>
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

      {newVersionConfirm && (
        <Modal
          className="tmpl-modal"
          title="Xác nhận tạo phiên bản mới"
          onDismiss={() => !creatingNewVersion && setNewVersionConfirm(null)}
        >
          <div className="tmpl-modal-form">
            <p>
              Phiên bản {newVersionConfirm.targetVersion} của mẫu{' '}
              <strong>{newVersionConfirm.template.code_template}</strong> đã tồn tại trước đó. Phiên bản mới nhất hiện đang tồn tại của mẫu này là phiên bản{' '}
              <strong>{newVersionConfirm.latestVersion}</strong>.
            </p>
            <p>
              Bạn có muốn tạo mẫu phiên bản <strong>{newVersionConfirm.nextVersion}</strong> (số kế tiếp của phiên mới nhất) không?
            </p>
            <div className="tmpl-modal-actions">
              <button
                type="button"
                className="button button-secondary"
                disabled={creatingNewVersion}
                onClick={() => setNewVersionConfirm(null)}
              >
                Hủy
              </button>
              <button
                type="button"
                className="button button-primary"
                disabled={creatingNewVersion}
                onClick={handleConfirmNextVersion}
              >
                {creatingNewVersion ? 'Đang tạo...' : 'Tạo mẫu phiếu'}
              </button>
            </div>
          </div>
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
