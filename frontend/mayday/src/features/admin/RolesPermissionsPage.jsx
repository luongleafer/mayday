import { useCallback, useEffect, useMemo, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { canAccess } from '../../app/permissions.js'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { paginationBounds } from '../patients/model/patients.js'
import { adminErrorMessage, permissionsApi, rolePermissionsApi, rolesApi } from './api/admin.js'
import { buildRoleTree, filterPermissionsByQuery, formatRoleLabel } from './model/admin.js'
import './admin.css'

const PAGE_LIMIT = 10

function ShieldIcon() {
  return (
    <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z" />
    </svg>
  )
}

function SearchIcon() {
  return (
    <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <circle cx="11" cy="11" r="8" />
      <path d="m21 21-4.3-4.3" />
    </svg>
  )
}

function EditIcon() {
  return (
    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M12 20h9" />
      <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4Z" />
    </svg>
  )
}

function TrashIcon() {
  return (
    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M3 6h18" />
      <path d="M8 6V4h8v2" />
      <path d="M19 6l-1 14H6L5 6" />
    </svg>
  )
}

export function RolesPermissionsPage({
  session,
  sections,
  onSignOut,
  onExpired,
  initialTab = 'roles',
  activeSectionId = 'roles',
  showTabs = false,
}) {
  const allowed =
    canAccess(session, `${activeSectionId}:view`) ||
    canAccess(session, 'roles-permissions:view') ||
    canAccess(session, 'roles:view') ||
    canAccess(session, 'permissions:view')

  const [tabState, setTabState] = useState({ key: initialTab, value: initialTab })
  const tab = tabState.key === initialTab ? tabState.value : initialTab
  const setTab = (next) => setTabState({ key: initialTab, value: next })

  const [roles, setRoles] = useState([])
  const [permissions, setPermissions] = useState([])
  const [loading, setLoading] = useState(true)
  const [banner, setBanner] = useState(null)
  const [error, setError] = useState('')
  const [refreshTick, setRefreshTick] = useState(0)

  useEffect(() => {
    if (!allowed || !session?.accessToken) return
    const controller = new AbortController()
    let active = true
    Promise.all([
      rolesApi.list({ accessToken: session.accessToken, signal: controller.signal }),
      permissionsApi.list({ accessToken: session.accessToken, signal: controller.signal }),
    ])
      .then(([rolesList, permsList]) => {
        if (!active) return
        setRoles(Array.isArray(rolesList) ? rolesList : [])
        setPermissions(Array.isArray(permsList) ? permsList : [])
        setError('')
      })
      .catch((err) => {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setError(adminErrorMessage(err, 'Không thể tải dữ liệu vai trò & quyền hạn.'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [allowed, session?.accessToken, refreshTick, onExpired])

  const loadCatalogs = useCallback(() => {
    setRefreshTick((t) => t + 1)
  }, [])

  if (!allowed) {
    return (
      <AppShell sections={sections} activeSectionId={activeSectionId} session={session} onSignOut={onSignOut}>
        <section className="access-state" aria-labelledby="rp-denied-title">
          <h1 id="rp-denied-title">Không có quyền truy cập</h1>
          <p>Bạn không có quyền Quản trị (Admin) để quản lý vai trò và quyền hạn.</p>
          <button type="button" className="button button-primary" onClick={() => navigate('/dashboard')}>
            Về tổng quan
          </button>
        </section>
      </AppShell>
    )
  }

  return (
    <AppShell sections={sections} activeSectionId={activeSectionId} session={session} onSignOut={onSignOut}>
      <div className="admin-page">
        {showTabs && (
          <div className="admin-tabs" role="tablist" aria-label="Phân hệ Vai trò và Quyền hạn">
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'roles'}
              className={`admin-tab ${tab === 'roles' ? 'is-active' : ''}`}
              onClick={() => {
                setTab('roles')
                setBanner(null)
              }}
            >
              Vai trò
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={tab === 'permissions'}
              className={`admin-tab ${tab === 'permissions' ? 'is-active' : ''}`}
              onClick={() => {
                setTab('permissions')
                setBanner(null)
              }}
            >
              Quyền hạn
            </button>
          </div>
        )}

        {tab === 'roles' && (
          <RolesTreeView
            session={session}
            roles={roles}
            allPermissions={permissions}
            loading={loading}
            banner={banner}
            error={error}
            onClearBanner={() => setBanner(null)}
            onCreated={(msg, createdRole) => {
              if (createdRole?.id) {
                setRoles((prev) => [createdRole, ...prev])
              }
              setBanner({ tone: 'success', text: msg })
              loadCatalogs()
            }}
            onBanner={setBanner}
            onExpired={onExpired}
          />
        )}

        {tab === 'permissions' && (
          <PermissionsListView
            session={session}
            permissions={permissions}
            loading={loading}
            banner={banner}
            error={error}
            onClearBanner={() => setBanner(null)}
            onMutated={(updater) => setPermissions(updater)}
            onReload={loadCatalogs}
            onBanner={setBanner}
            onExpired={onExpired}
          />
        )}
      </div>
    </AppShell>
  )
}

function RolesTreeView({
  session,
  roles,
  allPermissions,
  loading,
  banner,
  error,
  onClearBanner,
  onCreated,
  onBanner,
  onExpired,
}) {
  const orderedRoles = useMemo(() => buildRoleTree(roles), [roles])
  const [page, setPage] = useState(1)
  const pagedRoles = useMemo(() => {
    const start = (page - 1) * PAGE_LIMIT
    return orderedRoles.slice(start, start + PAGE_LIMIT)
  }, [orderedRoles, page])
  const bounds = paginationBounds(page, PAGE_LIMIT, orderedRoles.length, pagedRoles.length)
  const [createOpen, setCreateOpen] = useState(false)
  const [name, setName] = useState('')
  const [description, setDescription] = useState('')
  const [parentRoleId, setParentRoleId] = useState('')
  const [submitting, setSubmitting] = useState(false)
  const [createError, setCreateError] = useState('')

  const [roleModal, setRoleModal] = useState(null) // { role, mode: 'list' | 'grant', origin: 'list' | 'table' }
  const [rolePermCounts, setRolePermCounts] = useState({})
  const [assignedPerms, setAssignedPerms] = useState([])
  const [permsLoading, setPermsLoading] = useState(false)
  const [permsError, setPermsError] = useState('')
  const [revokeConfirm, setRevokeConfirm] = useState(null)
  const [revoking, setRevoking] = useState(false)
  const [selectedPermIds, setSelectedPermIds] = useState([])
  const [grantSaving, setGrantSaving] = useState(false)

  useEffect(() => {
    if (!session?.accessToken || roles.length === 0) return
    const controller = new AbortController()
    let active = true
    Promise.all(
      roles.map((role) =>
        rolePermissionsApi
          .listByRole(role.id, { accessToken: session.accessToken, signal: controller.signal })
          .then((data) => [String(role.id), Array.isArray(data) ? data.length : 0])
          .catch(() => null),
      ),
    ).then((entries) => {
      if (!active) return
      const next = {}
      for (const entry of entries) {
        if (entry) next[entry[0]] = entry[1]
      }
      if (Object.keys(next).length > 0) {
        setRolePermCounts((prev) => ({ ...prev, ...next }))
      }
    })
    return () => {
      active = false
      controller.abort()
    }
  }, [roles, session?.accessToken])

  function openPermissionsModal(role) {
    setRoleModal({ role, mode: 'list', origin: 'list' })
    setRevokeConfirm(null)
    setSelectedPermIds([])
    setPermsError('')
    setPermsLoading(true)
    rolePermissionsApi
      .listByRole(role.id, { accessToken: session.accessToken })
      .then((data) => {
        const list = Array.isArray(data) ? data : []
        setAssignedPerms(list)
        setRolePermCounts((prev) => ({ ...prev, [String(role.id)]: list.length }))
      })
      .catch((err) => {
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setPermsError(adminErrorMessage(err, 'Không thể tải danh sách quyền của vai trò.'))
      })
      .finally(() => setPermsLoading(false))
  }

  function openGrantModal(role) {
    setRoleModal({ role, mode: 'grant', origin: 'table' })
    setAssignedPerms([])
    setRevokeConfirm(null)
    setSelectedPermIds([])
    setPermsError('')
    setPermsLoading(false)
  }

  async function handleConfirmRevokeInline() {
    if (!roleModal?.role || !revokeConfirm || revoking) return
    setRevoking(true)
    setPermsError('')
    try {
      await rolePermissionsApi.revoke(roleModal.role.id, revokeConfirm.permission_id, {
        accessToken: session.accessToken,
      })
      const nextAssigned = assignedPerms.filter(
        (item) => String(item.permission_id) !== String(revokeConfirm.permission_id),
      )
      setAssignedPerms(nextAssigned)
      setRolePermCounts((prev) => ({ ...prev, [String(roleModal.role.id)]: nextAssigned.length }))
      setRevokeConfirm(null)
      onBanner?.({ tone: 'success', text: `Đã thu hồi quyền ${revokeConfirm.name}.` })
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setPermsError(adminErrorMessage(err, 'Không thể thu hồi quyền.'))
    } finally {
      setRevoking(false)
    }
  }

  async function handleGrantSubmit() {
    if (!roleModal?.role || selectedPermIds.length === 0 || grantSaving) return
    setGrantSaving(true)
    setPermsError('')
    try {
      await rolePermissionsApi.assign(
        { roleId: roleModal.role.id, permissions: selectedPermIds },
        { accessToken: session.accessToken },
      )
      const fresh = await rolePermissionsApi.listByRole(roleModal.role.id, {
        accessToken: session.accessToken,
      })
      const nextAssigned = Array.isArray(fresh) ? fresh : []
      setAssignedPerms(nextAssigned)
      setRolePermCounts((prev) => ({ ...prev, [String(roleModal.role.id)]: nextAssigned.length }))
      onBanner?.({
        tone: 'success',
        text: `Đã cấp ${selectedPermIds.length} quyền cho vai trò ${formatRoleLabel(roleModal.role.name, roles)}.`,
      })
      setSelectedPermIds([])
      setRoleModal(null)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setPermsError(adminErrorMessage(err, 'Không thể cấp quyền cho vai trò.'))
    } finally {
      setGrantSaving(false)
    }
  }

  function openCreateModal() {
    setName('')
    setDescription('')
    setParentRoleId('')
    setCreateError('')
    setCreateOpen(true)
  }

  async function handleCreateSubmit(event) {
    event.preventDefault()
    if (submitting) return
    if (!name.trim()) {
      setCreateError('Vui lòng nhập tên vai trò.')
      return
    }
    setSubmitting(true)
    setCreateError('')
    try {
      const createdRole = await rolesApi.create(
        {
          name: name.trim(),
          description: description.trim() || undefined,
          parent_role_id: parentRoleId || undefined,
        },
        { accessToken: session.accessToken },
      )
      setCreateOpen(false)
      onCreated?.(`Đã tạo vai trò ${name.trim()}.`, createdRole)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setCreateError(adminErrorMessage(err, 'Không thể tạo vai trò mới.'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Người dùng &amp; quyền</span>
        <span aria-hidden="true">›</span>
        <strong>Quản lý vai trò</strong>
      </nav>

      <header className="admin-header">
        <div>
          <h1>Quản lý vai trò</h1>
          <p className="admin-subtitle">Xem cấu trúc phân cấp vai trò trong hệ thống.</p>
        </div>
        <div className="admin-header-actions">
          <button type="button" className="button button-primary" onClick={openCreateModal}>
            Tạo vai trò
          </button>
        </div>
      </header>

      {banner && (
        <div className={`admin-banner ${banner.tone === 'error' ? 'admin-banner-error' : 'admin-banner-success'}`} role="status">
          <span>{banner.text}</span>
          <button type="button" className="admin-banner-close" aria-label="Đóng thông báo" onClick={onClearBanner}>
            ×
          </button>
        </div>
      )}

      {error && (
        <div className="admin-banner admin-banner-error" role="alert">
          <span>{error}</span>
        </div>
      )}

      <section className="admin-card" aria-labelledby="roles-tree-title">
        <div>
          <h2 id="roles-tree-title">Cây vai trò</h2>
          <p className="admin-card-sub">Vai trò con được hiển thị thụt vào dưới vai trò cha.</p>
        </div>

        {loading ? (
          <p className="admin-row-muted">Đang tải danh sách vai trò…</p>
        ) : pagedRoles.length === 0 ? (
          <p className="admin-row-muted">Chưa có vai trò nào trong hệ thống.</p>
        ) : (
          <div className="admin-table-wrap">
            <table className="admin-table admin-table-roles">
              <thead>
                <tr>
                  <th scope="col">Tên vai trò</th>
                  <th scope="col">Mô tả</th>
                  <th scope="col" aria-hidden="true" />
                </tr>
              </thead>
              <tbody>
                {pagedRoles.map((role) => (
                  <tr key={role.id}>
                    <td>
                      <span className="admin-role-cell" style={{ '--depth': role.depth }}>
                        <span className="admin-role-icon"><ShieldIcon /></span>
                        <span className="admin-row-primary">{formatRoleLabel(role.name, roles)}</span>
                      </span>
                    </td>
                    <td className="admin-row-muted">{role.description || 'Chưa có mô tả vai trò.'}</td>
                    <td className="admin-table-actions">
                      {rolePermCounts[String(role.id)] === 0 ? (
                        <button
                          type="button"
                          className="button button-primary"
                          onClick={() => openGrantModal(role)}
                        >
                          Cấp quyền
                        </button>
                      ) : (
                        <button
                          type="button"
                          className="button button-secondary"
                          onClick={() => openPermissionsModal(role)}
                        >
                          Xem quyền
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <footer className="admin-footer">
          <span className="admin-pagination-summary">
            Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} vai trò
          </span>
          <div className="admin-pagination-controls">
            <button
              type="button"
              className="button button-secondary admin-page-btn"
              disabled={page <= 1 || loading}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
            >
              Trang trước
            </button>
            <div className="admin-page-numbers">
              {Array.from({ length: bounds.totalPages }, (_, i) => i + 1).map((pageNum) => (
                <button
                  key={pageNum}
                  type="button"
                  className={`button admin-page-num ${pageNum === page ? 'button-primary' : 'button-secondary'}`}
                  aria-current={pageNum === page ? 'page' : undefined}
                  disabled={loading}
                  onClick={() => {
                    if (pageNum !== page) setPage(pageNum)
                  }}
                >
                  {pageNum}
                </button>
              ))}
            </div>
            <button
              type="button"
              className="button button-secondary admin-page-btn"
              disabled={page >= bounds.totalPages || loading}
              onClick={() => setPage((p) => Math.min(bounds.totalPages, p + 1))}
            >
              Trang sau
            </button>
          </div>
        </footer>
      </section>

      {createOpen && (
        <Modal className="admin-modal" title="Tạo vai trò mới" onDismiss={() => !submitting && setCreateOpen(false)}>
          <form className="admin-modal-form" onSubmit={handleCreateSubmit} noValidate>
            {createError && (
              <div className="admin-banner admin-banner-error" role="alert">
                <span>{createError}</span>
              </div>
            )}

            <div className="admin-field">
              <label htmlFor="modal-role-name">Tên vai trò *</label>
              <input
                id="modal-role-name"
                className="admin-input"
                type="text"
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="VD: Thực tập sinh"
              />
            </div>

            <div className="admin-field">
              <label htmlFor="modal-role-parent">Vai trò cha</label>
              <select
                id="modal-role-parent"
                className="admin-select"
                value={parentRoleId}
                onChange={(e) => setParentRoleId(e.target.value)}
              >
                <option value="">Không có vai trò cha</option>
                {roles.map((r) => (
                  <option key={r.id} value={r.id}>
                    {formatRoleLabel(r.name, roles)}
                  </option>
                ))}
              </select>
            </div>

            <div className="admin-field">
              <label htmlFor="modal-role-desc">Mô tả</label>
              <textarea
                id="modal-role-desc"
                className="admin-textarea"
                rows={2}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Mô tả chức năng và phạm vi của vai trò"
              />
            </div>

            <div className="admin-modal-actions">
              <button
                type="button"
                className="button button-secondary"
                disabled={submitting}
                onClick={() => setCreateOpen(false)}
              >
                Hủy
              </button>
              <button type="submit" className="button button-primary" disabled={submitting}>
                {submitting ? 'Đang tạo…' : 'Tạo vai trò'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {roleModal && (
        <Modal
          className="admin-modal"
          title={
            roleModal.mode === 'grant'
              ? `Cấp quyền: ${formatRoleLabel(roleModal.role.name, roles)}`
              : `Quyền của vai trò: ${formatRoleLabel(roleModal.role.name, roles)}`
          }
          onDismiss={() => !revoking && !grantSaving && setRoleModal(null)}
        >
          <div className="admin-modal-body">
            <p className="admin-summary-meta">
              {roleModal.role.description || 'Chưa có mô tả vai trò.'}
            </p>

            {permsError && (
              <div className="admin-banner admin-banner-error" role="alert">
                <span>{permsError}</span>
              </div>
            )}

            {roleModal.mode === 'list' ? (
              <>
                {revokeConfirm && (
                  <div className="admin-banner admin-banner-error" role="alert">
                    <span>Thu hồi quyền <strong>{revokeConfirm.name}</strong> khỏi vai trò này?</span>
                    <div className="admin-row-actions">
                      <button
                        type="button"
                        className="button button-secondary"
                        disabled={revoking}
                        onClick={() => setRevokeConfirm(null)}
                      >
                        Hủy
                      </button>
                      <button
                        type="button"
                        className="button admin-btn-danger"
                        disabled={revoking}
                        onClick={handleConfirmRevokeInline}
                      >
                        {revoking ? 'Đang thu hồi…' : 'Thu hồi'}
                      </button>
                    </div>
                  </div>
                )}

                {permsLoading ? (
                  <p className="admin-row-muted">Đang tải danh sách quyền…</p>
                ) : assignedPerms.length === 0 ? (
                  <p className="admin-row-muted">Vai trò này chưa được cấp quyền nào.</p>
                ) : (
                  <div className="admin-modal-scroll">
                    {assignedPerms.map((item) => (
                      <div key={item.permission_id} className="admin-kv-row">
                        <div>
                          <div className="admin-row-primary">{item.name}</div>
                          <div className="admin-summary-meta">{item.description || '—'}</div>
                        </div>
                        <button
                          type="button"
                          className="admin-icon-btn admin-icon-btn-danger"
                          aria-label={`Thu hồi ${item.name}`}
                          title="Thu hồi"
                          onClick={() => setRevokeConfirm(item)}
                        >
                          <TrashIcon />
                        </button>
                      </div>
                    ))}
                  </div>
                )}

                <div className="admin-modal-actions">
                  <button
                    type="button"
                    className="button button-secondary"
                    onClick={() => setRoleModal(null)}
                  >
                    Đóng
                  </button>
                  <button
                    type="button"
                    className="button button-primary"
                    onClick={() => {
                      setRevokeConfirm(null)
                      setSelectedPermIds([])
                      setPermsError('')
                      setRoleModal((prev) => (prev ? { ...prev, mode: 'grant' } : null))
                    }}
                  >
                    Cấp quyền
                  </button>
                </div>
              </>
            ) : (
              <>
                <div className="admin-modal-scroll">
                  {allPermissions.length === 0 ? (
                    <p className="admin-row-muted">Chưa có quyền hạn nào trong hệ thống.</p>
                  ) : (
                    allPermissions.map((perm) => {
                      const key = String(perm.id)
                      const already = assignedPerms.some((a) => String(a.permission_id) === key)
                      const checked = selectedPermIds.includes(key)
                      return (
                        <label
                          key={perm.id}
                          className={`admin-check-row ${checked ? 'is-selected' : ''} ${already ? 'is-assigned' : ''}`}
                        >
                          <input
                            type="checkbox"
                            checked={checked}
                            disabled={already}
                            onChange={() => {
                              if (already) return
                              setSelectedPermIds((prev) =>
                                prev.includes(key) ? prev.filter((x) => x !== key) : [...prev, key],
                              )
                            }}
                          />
                          <div className="admin-check-info">
                            <strong>{perm.name}</strong>
                            <span>{perm.description || '—'}</span>
                          </div>
                          {already && <span className="admin-pill admin-pill-muted">Đã cấp</span>}
                        </label>
                      )
                    })
                  )}
                </div>

                <div className="admin-footer">
                  <span className="admin-pagination-summary">{selectedPermIds.length} quyền đã chọn</span>
                  <div className="admin-modal-actions">
                    <button
                      type="button"
                      className="button button-secondary"
                      disabled={grantSaving}
                      onClick={() =>
                        setRoleModal((prev) =>
                          prev?.origin === 'table' ? null : prev ? { ...prev, mode: 'list' } : null,
                        )
                      }
                    >
                      Quay lại
                    </button>
                    <button
                      type="button"
                      className={`button ${selectedPermIds.length > 0 ? 'button-primary' : 'button-secondary'}`}
                      disabled={selectedPermIds.length === 0 || grantSaving}
                      onClick={handleGrantSubmit}
                    >
                      {grantSaving ? 'Đang cấp quyền…' : 'Cấp quyền'}
                    </button>
                  </div>
                </div>
              </>
            )}
          </div>
        </Modal>
      )}
    </>
  )
}

function PermissionsListView({
  session,
  permissions,
  loading,
  banner,
  error,
  onClearBanner,
  onMutated,
  onReload,
  onBanner,
  onExpired,
}) {
  const [query, setQuery] = useState('')
  const [page, setPage] = useState(1)
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [formModal, setFormModal] = useState(null) // { mode: 'create' | 'edit', permission?: obj }
  const [formName, setFormName] = useState('')
  const [formDesc, setFormDesc] = useState('')
  const [saving, setSaving] = useState(false)
  const [formError, setFormError] = useState('')

  const filtered = useMemo(() => filterPermissionsByQuery(permissions, query), [permissions, query])
  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_LIMIT))
  const currentPage = Math.min(page, totalPages)
  const paged = useMemo(() => {
    const start = (currentPage - 1) * PAGE_LIMIT
    return filtered.slice(start, start + PAGE_LIMIT)
  }, [filtered, currentPage])
  const bounds = paginationBounds(currentPage, PAGE_LIMIT, filtered.length, paged.length)

  function openCreateModal() {
    setFormName('')
    setFormDesc('')
    setFormError('')
    setFormModal({ mode: 'create' })
  }

  function openEditModal(perm) {
    setFormName(perm.name || '')
    setFormDesc(perm.description || '')
    setFormError('')
    setFormModal({ mode: 'edit', permission: perm })
  }

  const isEditMode = formModal?.mode === 'edit'
  const isFormDirty = isEditMode
    ? formName.trim() !== (formModal?.permission?.name || '').trim() ||
      formDesc.trim() !== (formModal?.permission?.description || '').trim()
    : true

  async function handleSavePerm(event) {
    event.preventDefault()
    if (saving || !isFormDirty) return
    if (!formName.trim()) {
      setFormError('Vui lòng nhập tên định danh quyền hạn.')
      return
    }
    setSaving(true)
    setFormError('')
    try {
      if (isEditMode) {
        const updated = await permissionsApi.update(
          formModal.permission.id,
          { name: formName.trim(), description: formDesc.trim() },
          { accessToken: session.accessToken },
        )
        const nextItem = updated?.id
          ? updated
          : { ...formModal.permission, name: formName.trim(), description: formDesc.trim() }
        onMutated?.((prev) => prev.map((p) => (String(p.id) === String(nextItem.id) ? nextItem : p)))
        setFormModal(null)
        onBanner?.({ tone: 'success', text: `Đã cập nhật quyền hạn ${formName.trim()}.` })
      } else {
        const created = await permissionsApi.create(
          { name: formName.trim(), description: formDesc.trim() },
          { accessToken: session.accessToken },
        )
        if (created?.id) {
          onMutated?.((prev) => [created, ...prev])
        }
        setFormModal(null)
        onBanner?.({ tone: 'success', text: `Đã tạo quyền hạn ${formName.trim()}.` })
      }
      onReload?.()
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setFormError(adminErrorMessage(err, 'Không thể lưu quyền hạn.'))
    } finally {
      setSaving(false)
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget || deleting) return
    setDeleting(true)
    try {
      await permissionsApi.remove(deleteTarget.id, { accessToken: session.accessToken })
      onMutated?.((prev) => prev.filter((p) => String(p.id) !== String(deleteTarget.id)))
      setDeleteTarget(null)
      onBanner?.({
        tone: 'success',
        text: `Đã xóa quyền ${deleteTarget.name}. Các vai trò đang sở hữu quyền này cũng đã được gỡ quyền tương ứng.`,
      })
      onReload?.()
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setDeleteTarget(null)
      onBanner?.({ tone: 'error', text: adminErrorMessage(err, 'Không thể xóa quyền hạn.') })
    } finally {
      setDeleting(false)
    }
  }

  return (
    <>
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Người dùng &amp; quyền</span>
        <span aria-hidden="true">›</span>
        <strong>Quản lý quyền hạn</strong>
      </nav>

      <header className="admin-header">
        <div>
          <h1>Quản lý quyền hạn</h1>
          <p className="admin-subtitle">Quản lý danh mục quyền thao tác trong hệ thống.</p>
        </div>
        <div className="admin-header-actions">
          <button type="button" className="button button-primary" onClick={openCreateModal}>
            Tạo quyền hạn
          </button>
        </div>
      </header>

      {banner && (
        <div className={`admin-banner ${banner.tone === 'error' ? 'admin-banner-error' : 'admin-banner-success'}`} role="status">
          <span>{banner.text}</span>
          <button type="button" className="admin-banner-close" aria-label="Đóng thông báo" onClick={onClearBanner}>
            ×
          </button>
        </div>
      )}

      {error && (
        <div className="admin-banner admin-banner-error" role="alert">
          <span>{error}</span>
        </div>
      )}

      <section className="admin-card" aria-labelledby="perms-list-title">
        <div>
          <h2 id="perms-list-title">Danh mục quyền hạn</h2>
          <p className="admin-card-sub">Tên định danh phân biệt từng quyền thao tác.</p>
        </div>

        <div className="admin-filter-bar">
          <div className="admin-search-wrap">
            <SearchIcon />
            <input
              className="admin-input"
              type="search"
              aria-label="Tìm theo tên định danh"
              placeholder="Tìm theo tên định danh"
              value={query}
              onChange={(e) => {
                setQuery(e.target.value)
                setPage(1)
              }}
            />
          </div>
        </div>

        {loading ? (
          <p className="admin-row-muted">Đang tải danh mục quyền hạn…</p>
        ) : paged.length === 0 ? (
          <p className="admin-row-muted">Không có quyền hạn nào phù hợp.</p>
        ) : (
          <div className="admin-table-wrap">
            <table className="admin-table admin-table-perms">
              <thead>
                <tr>
                  <th scope="col">Tên định danh</th>
                  <th scope="col">Mô tả</th>
                  <th scope="col" aria-hidden="true" />
                </tr>
              </thead>
              <tbody>
                {paged.map((perm) => (
                  <tr key={perm.id}>
                    <td className="admin-row-primary">{perm.name}</td>
                    <td className="admin-row-muted">{perm.description || '—'}</td>
                    <td className="admin-table-actions">
                      <div className="admin-row-actions">
                        <button
                          type="button"
                          className="admin-icon-btn"
                          aria-label={`Sửa ${perm.name}`}
                          title="Sửa quyền hạn"
                          onClick={() => openEditModal(perm)}
                        >
                          <EditIcon />
                        </button>
                        <button
                          type="button"
                          className="admin-icon-btn admin-icon-btn-danger"
                          aria-label={`Xóa ${perm.name}`}
                          title="Xóa quyền hạn"
                          onClick={() => setDeleteTarget(perm)}
                        >
                          <TrashIcon />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <footer className="admin-footer">
          <span className="admin-pagination-summary">
            Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} quyền hạn
          </span>
          <div className="admin-pagination-controls">
            <button
              type="button"
              className="button button-secondary admin-page-btn"
              disabled={page <= 1 || loading}
              onClick={() => setPage((p) => Math.max(1, p - 1))}
            >
              Trang trước
            </button>
            <div className="admin-page-numbers">
              {Array.from({ length: bounds.totalPages }, (_, i) => i + 1).map((pageNum) => (
                <button
                  key={pageNum}
                  type="button"
                  className={`button admin-page-num ${pageNum === page ? 'button-primary' : 'button-secondary'}`}
                  aria-current={pageNum === page ? 'page' : undefined}
                  disabled={loading}
                  onClick={() => {
                    if (pageNum !== page) setPage(pageNum)
                  }}
                >
                  {pageNum}
                </button>
              ))}
            </div>
            <button
              type="button"
              className="button button-secondary admin-page-btn"
              disabled={page >= bounds.totalPages || loading}
              onClick={() => setPage((p) => Math.min(bounds.totalPages, p + 1))}
            >
              Trang sau
            </button>
          </div>
        </footer>
      </section>

      {formModal && (
        <Modal
          className="admin-modal"
          title={isEditMode ? 'Sửa quyền hạn' : 'Tạo quyền hạn mới'}
          onDismiss={() => !saving && setFormModal(null)}
        >
          <form className="admin-modal-form" onSubmit={handleSavePerm} noValidate>
            {formError && (
              <div className="admin-banner admin-banner-error" role="alert">
                <span>{formError}</span>
              </div>
            )}

            <div className="admin-field">
              <label htmlFor="modal-perm-name">Tên định danh *</label>
              <input
                id="modal-perm-name"
                className="admin-input"
                type="text"
                value={formName}
                onChange={(e) => setFormName(e.target.value)}
                placeholder="VD: create_medical_record"
              />
            </div>

            <div className="admin-field">
              <label htmlFor="modal-perm-desc">Mô tả</label>
              <textarea
                id="modal-perm-desc"
                className="admin-textarea"
                rows={2}
                value={formDesc}
                onChange={(e) => setFormDesc(e.target.value)}
                placeholder="Mô tả chức năng của quyền thao tác"
              />
            </div>

            <div className="admin-modal-actions">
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
                className={`button ${isFormDirty ? 'button-primary' : 'button-secondary'}`}
                disabled={!isFormDirty || saving}
              >
                {saving ? 'Đang lưu…' : isEditMode ? 'Lưu thay đổi' : 'Tạo quyền hạn'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {deleteTarget && (
        <Modal className="admin-modal" title="Xác nhận xóa quyền hạn" onDismiss={() => !deleting && setDeleteTarget(null)}>
          <div className="admin-modal-body">
            <p>
              Bạn có chắc muốn xóa quyền <strong>{deleteTarget.name}</strong>? Các vai trò đang sở hữu quyền này cũng sẽ tự động bị thu hồi quyền tương ứng.
            </p>
            <div className="admin-modal-actions">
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
                className="button admin-btn-danger"
                disabled={deleting}
                onClick={handleConfirmDelete}
              >
                {deleting ? 'Đang xóa…' : 'Xóa quyền'}
              </button>
            </div>
          </div>
        </Modal>
      )}
    </>
  )
}
