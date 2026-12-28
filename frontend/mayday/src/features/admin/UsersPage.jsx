import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { canAccess } from '../../app/permissions.js'
import { navigate } from '../../app/navigation.js'
import { Modal } from '../../shared/ui/Modal.jsx'
import { loadBranches, loadDepartments, loadRooms } from '../facilities/api/catalog.js'
import { paginationBounds } from '../patients/model/patients.js'
import { adminErrorMessage, adminUsersApi, rolesApi } from './api/admin.js'
import {
  formatRoleLabel,
  formatUserCode,
  getGenderLabel,
  isStaffRole,
  isUserActive,
  validateUserForm,
} from './model/admin.js'
import './admin.css'

const PAGE_LIMIT = 10

function EyeIcon() {
  return (
    <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
      <circle cx="12" cy="12" r="3" />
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

function RoleSelect({ id, value, options, onChange, placeholder = 'Chọn vai trò', openUp = false }) {
  const [open, setOpen] = useState(false)
  const wrapRef = useRef(null)

  useEffect(() => {
    if (!open) return
    function onPointerDown(event) {
      if (wrapRef.current && !wrapRef.current.contains(event.target)) {
        setOpen(false)
      }
    }
    function onKeyDown(event) {
      if (event.key === 'Escape') setOpen(false)
    }
    document.addEventListener('pointerdown', onPointerDown)
    document.addEventListener('keydown', onKeyDown)
    return () => {
      document.removeEventListener('pointerdown', onPointerDown)
      document.removeEventListener('keydown', onKeyDown)
    }
  }, [open])

  const selected = options.find((opt) => String(opt.value) === String(value))

  return (
    <div className="admin-dropdown" ref={wrapRef}>
      <button
        id={id}
        type="button"
        className="admin-dropdown-trigger"
        aria-haspopup="listbox"
        aria-expanded={open}
        onClick={() => setOpen((o) => !o)}
      >
        <span>{selected ? selected.label : placeholder}</span>
        <svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="m6 9 6 6 6-6" />
        </svg>
      </button>
      {open && (
        <div className={`admin-dropdown-menu ${openUp ? 'is-up' : ''}`} role="listbox">
          {options.map((opt) => {
            const active = String(opt.value) === String(value)
            return (
              <button
                key={opt.value}
                type="button"
                role="option"
                aria-selected={active}
                className={`admin-dropdown-option ${active ? 'is-selected' : ''}`}
                onClick={() => {
                  onChange(String(opt.value))
                  setOpen(false)
                }}
              >
                {opt.label}
              </button>
            )
          })}
        </div>
      )}
    </div>
  )
}

function StaffAssignmentFields({ idPrefix, catalog, loading, values, onChange }) {
  const branches = catalog?.branches ?? []
  const departments = (catalog?.departments ?? []).filter(
    (d) => String(d.branch_id) === String(values.branch_id),
  )
  const rooms = (catalog?.rooms ?? []).filter(
    (r) => String(r.department_id) === String(values.department_id),
  )

  return (
    <div className="admin-form-grid">
      <div className="admin-field">
        <label htmlFor={`${idPrefix}-branch`}>Chi nhánh làm việc *</label>
        <select
          id={`${idPrefix}-branch`}
          className="admin-select"
          disabled={loading}
          value={values.branch_id}
          onChange={(e) => {
            const nextBranch = e.target.value
            const nextDepts = (catalog?.departments ?? []).filter((d) => String(d.branch_id) === nextBranch)
            onChange({
              branch_id: nextBranch,
              department_id: nextDepts[0]?.id ? String(nextDepts[0].id) : '',
              room_id: '',
            })
          }}
        >
          <option value="">{loading ? 'Đang tải…' : 'Chọn chi nhánh'}</option>
          {branches.map((b) => (
            <option key={b.id} value={b.id}>{b.name}</option>
          ))}
        </select>
      </div>
      <div className="admin-field">
        <label htmlFor={`${idPrefix}-department`}>Khoa phòng *</label>
        <select
          id={`${idPrefix}-department`}
          className="admin-select"
          disabled={loading || !values.branch_id}
          value={values.department_id}
          onChange={(e) => onChange({ ...values, department_id: e.target.value, room_id: '' })}
        >
          <option value="">{loading ? 'Đang tải…' : 'Chọn khoa phòng'}</option>
          {departments.map((d) => (
            <option key={d.id} value={d.id}>{d.name}</option>
          ))}
        </select>
      </div>
      <div className="admin-field admin-field-full">
        <label htmlFor={`${idPrefix}-room`}>Phòng khám</label>
        <select
          id={`${idPrefix}-room`}
          className="admin-select"
          disabled={loading || !values.department_id}
          value={values.room_id}
          onChange={(e) => onChange({ ...values, room_id: e.target.value })}
        >
          <option value="">Không gán phòng cố định</option>
          {rooms.map((r) => (
            <option key={r.id} value={r.id}>{r.name}</option>
          ))}
        </select>
      </div>
    </div>
  )
}

export function UsersPage({ route, session, sections, onSignOut, onExpired }) {
  const allowed = canAccess(session, 'users:view')
  const [roles, setRoles] = useState([])
  const [banner, setBanner] = useState(null)

  useEffect(() => {
    if (!allowed || !session?.accessToken) return
    const controller = new AbortController()
    rolesApi
      .list({ accessToken: session.accessToken, signal: controller.signal })
      .then((data) => {
        setRoles(Array.isArray(data) ? data : [])
      })
      .catch(() => {})
    return () => controller.abort()
  }, [allowed, session?.accessToken])

  if (!allowed) {
    return (
      <AppShell sections={sections} activeSectionId="users" session={session} onSignOut={onSignOut}>
        <section className="access-state" aria-labelledby="users-denied-title">
          <h1 id="users-denied-title">Không có quyền truy cập</h1>
          <p>Bạn không có quyền Quản trị (Admin) để quản lý người dùng.</p>
          <button type="button" className="button button-primary" onClick={() => navigate('/dashboard')}>
            Về tổng quan
          </button>
        </section>
      </AppShell>
    )
  }

  return (
    <AppShell sections={sections} activeSectionId="users" session={session} onSignOut={onSignOut}>
      <div className="admin-page">
        {route.view === 'list' && (
          <UsersListView
            session={session}
            roles={roles}
            banner={banner}
            onClearBanner={() => setBanner(null)}
            onBanner={setBanner}
            onExpired={onExpired}
          />
        )}

        {route.view === 'create' && (
          <UserCreateView
            session={session}
            roles={roles}
            onSuccess={(msg) => {
              setBanner({ tone: 'success', text: msg })
              navigate('/users')
            }}
            onExpired={onExpired}
          />
        )}

        {route.view === 'detail' && (
          <UserDetailView
            userId={route.userId}
            session={session}
            roles={roles}
            onExpired={onExpired}
          />
        )}

        {route.view === 'edit' && (
          <UserEditView
            userId={route.userId}
            session={session}
            roles={roles}
            onSuccess={(msg) => {
              setBanner({ tone: 'success', text: msg })
              navigate(`/users/${encodeURIComponent(route.userId)}`)
            }}
            onExpired={onExpired}
          />
        )}

        {route.view === 'assign' && (
          <UserAssignView
            userId={route.userId}
            session={session}
            roles={roles}
            onSuccess={(msg) => {
              setBanner({ tone: 'success', text: msg })
              navigate(`/users/${encodeURIComponent(route.userId)}`)
            }}
            onExpired={onExpired}
          />
        )}
      </div>
    </AppShell>
  )
}

function UsersListView({ session, roles, banner, onClearBanner, onBanner, onExpired }) {
  const [users, setUsers] = useState([])
  const [roleFilter, setRoleFilter] = useState('')
  const [page, setPage] = useState(1)
  const [totalRecords, setTotalRecords] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [deleteTarget, setDeleteTarget] = useState(null)
  const [deleting, setDeleting] = useState(false)
  const [createOpen, setCreateOpen] = useState(false)
  const [createForm, setCreateForm] = useState({
    full_name: '',
    phone: '',
    password: '',
    gender: 'female',
    role_id: '',
    is_active: 1,
    branch_id: '',
    department_id: '',
    room_id: '',
  })
  const [createCatalog, setCreateCatalog] = useState({ branches: [], departments: [], rooms: [] })
  const [createCatalogLoading, setCreateCatalogLoading] = useState(false)
  const [creating, setCreating] = useState(false)
  const [createError, setCreateError] = useState('')
  const [detailTarget, setDetailTarget] = useState(null)
  const [detailData, setDetailData] = useState(null)
  const [detailLoading, setDetailLoading] = useState(false)
  const [editTarget, setEditTarget] = useState(null)
  const [editInitial, setEditInitial] = useState(null)
  const [editForm, setEditForm] = useState({ full_name: '', gender: 'female', role_id: '', is_active: 1 })
  const [editLoading, setEditLoading] = useState(false)
  const [editSaving, setEditSaving] = useState(false)
  const [editError, setEditError] = useState('')
  const [assignTarget, setAssignTarget] = useState(null)
  const [assignCatalog, setAssignCatalog] = useState({ branches: [], departments: [], rooms: [] })
  const [assignForm, setAssignForm] = useState({ branch_id: '', department_id: '', room_id: '' })
  const [assignLoading, setAssignLoading] = useState(false)
  const [assignSaving, setAssignSaving] = useState(false)
  const [assignError, setAssignError] = useState('')

  const [refreshTick, setRefreshTick] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    let active = true
    adminUsersApi
      .list(
        { page, limit: PAGE_LIMIT, roleId: roleFilter },
        { accessToken: session.accessToken, signal: controller.signal, returnEnvelope: true },
      )
      .then((envelope) => {
        if (!active) return
        const raw = envelope?.data
        const list = Array.isArray(raw) ? raw : []
        const filtered = roleFilter
          ? list.filter((u) => String(u.role_id) === String(roleFilter))
          : list
        const total = Number(envelope?.total ?? envelope?.total_records ?? filtered.length)
        setUsers(filtered)
        setTotalRecords(Number.isFinite(total) ? total : filtered.length)
        setError('')
      })
      .catch((err) => {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setError(adminErrorMessage(err, 'Không thể tải danh sách người dùng.'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [page, roleFilter, refreshTick, session.accessToken, onExpired])

  const loadList = useCallback(() => {
    setLoading(true)
    setRefreshTick((t) => t + 1)
  }, [])

  const displayedUsers = useMemo(() => {
    if (users.length <= PAGE_LIMIT) return users
    const start = (page - 1) * PAGE_LIMIT
    return users.slice(start, start + PAGE_LIMIT)
  }, [users, page])

  const bounds = paginationBounds(page, PAGE_LIMIT, totalRecords, displayedUsers.length)

  function openDetailModal(user) {
    setDetailTarget(user)
    setDetailData(user)
    setDetailLoading(true)
    adminUsersApi
      .detail(user.user_id, { accessToken: session.accessToken })
      .then((data) => {
        if (data) setDetailData(data)
      })
      .catch((err) => {
        if (err?.status === 401) onExpired?.(session.accessToken)
      })
      .finally(() => setDetailLoading(false))
  }

  function openEditModal(user) {
    const fallback = {
      full_name: user?.full_name || '',
      gender: user?.gender || 'female',
      role_id: String(user?.role_id ?? ''),
      is_active: isUserActive(user) ? 1 : 0,
    }
    setEditTarget(user)
    setEditInitial(fallback)
    setEditForm(fallback)
    setEditError('')
    setEditLoading(true)
    adminUsersApi
      .detail(user.user_id, { accessToken: session.accessToken })
      .then((data) => {
        if (!data) return
        const next = {
          full_name: data.full_name || '',
          gender: data.gender || 'female',
          role_id: String(data.role_id ?? ''),
          is_active: isUserActive(data) ? 1 : 0,
        }
        setEditInitial(next)
        setEditForm(next)
      })
      .catch((err) => {
        if (err?.status === 401) onExpired?.(session.accessToken)
      })
      .finally(() => setEditLoading(false))
  }

  const isEditDirty = Boolean(
    editInitial && (
      editForm.full_name.trim() !== editInitial.full_name.trim() ||
      editForm.gender !== editInitial.gender ||
      String(editForm.role_id) !== String(editInitial.role_id) ||
      Number(editForm.is_active) !== Number(editInitial.is_active)
    ),
  )

  async function handleEditSubmit(event) {
    event.preventDefault()
    if (!editTarget || !isEditDirty || editSaving) return
    const validationError = validateUserForm(editForm, { requirePassword: false })
    if (validationError) {
      setEditError(validationError)
      return
    }
    setEditSaving(true)
    setEditError('')
    try {
      await adminUsersApi.update(editTarget.user_id, editForm, { accessToken: session.accessToken })
      setEditTarget(null)
      onBanner?.({ tone: 'success', text: 'Đã lưu thay đổi thông tin người dùng.' })
      loadList()
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setEditError(adminErrorMessage(err, 'Không thể cập nhật người dùng.'))
    } finally {
      setEditSaving(false)
    }
  }

  function openAssignModal(user) {
    setDetailTarget(null)
    setAssignTarget(user)
    setAssignError('')
    setAssignLoading(true)
    Promise.all([
      loadBranches(undefined, { accessToken: session.accessToken }),
      loadDepartments(undefined, { accessToken: session.accessToken }),
      loadRooms(undefined, { accessToken: session.accessToken }),
    ])
      .then(([bList, dList, rList]) => {
        const b = Array.isArray(bList) ? bList : []
        const d = Array.isArray(dList) ? dList : []
        const r = Array.isArray(rList) ? rList : []
        setAssignCatalog({ branches: b, departments: d, rooms: r })
        const initBranch = user?.branch_id ? String(user.branch_id) : (b[0]?.id ? String(b[0].id) : '')
        const matchingDepts = d.filter((dep) => String(dep.branch_id) === initBranch)
        const initDept = user?.department_id ? String(user.department_id) : (matchingDepts[0]?.id ? String(matchingDepts[0].id) : '')
        setAssignForm({
          branch_id: initBranch,
          department_id: initDept,
          room_id: user?.room_id ? String(user.room_id) : '',
        })
      })
      .catch((err) => {
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setAssignError(adminErrorMessage(err, 'Không thể tải danh mục cơ sở.'))
      })
      .finally(() => setAssignLoading(false))
  }

  async function handleAssignSubmit(event) {
    event.preventDefault()
    if (!assignTarget || assignSaving) return
    if (!assignForm.branch_id || !assignForm.department_id) {
      setAssignError('Vui lòng chọn chi nhánh và khoa công tác.')
      return
    }
    setAssignSaving(true)
    setAssignError('')
    try {
      await adminUsersApi.assign(
        assignTarget.user_id,
        {
          branch_id: assignForm.branch_id,
          department_id: assignForm.department_id,
          room_id: assignForm.room_id || undefined,
        },
        { accessToken: session.accessToken },
      )
      setAssignTarget(null)
      onBanner?.({ tone: 'success', text: 'Đã lưu phân công công tác.' })
      loadList()
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setAssignError(adminErrorMessage(err, 'Không thể lưu phân công công tác.'))
    } finally {
      setAssignSaving(false)
    }
  }

  async function handleConfirmDelete() {
    if (!deleteTarget || deleting) return
    setDeleting(true)
    try {
      await adminUsersApi.remove(deleteTarget.user_id, { accessToken: session.accessToken })
      setDeleteTarget(null)
      onBanner?.({
        tone: 'success',
        text: `Đã xóa tài khoản ${deleteTarget.full_name || formatUserCode(deleteTarget.user_id)}. Hồ sơ bệnh án liên quan vẫn được giữ lại.`,
      })
      loadList()
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setDeleteTarget(null)
      onBanner?.({ tone: 'error', text: adminErrorMessage(err, 'Không thể xóa người dùng.') })
    } finally {
      setDeleting(false)
    }
  }

  const effectiveCreateRoleId = createForm.role_id || (roles[0]?.id ? String(roles[0].id) : '')
  const createIsStaff = isStaffRole(effectiveCreateRoleId, roles)

  useEffect(() => {
    if (!createOpen || !createIsStaff || createCatalog.branches.length > 0) return
    let active = true
    setCreateCatalogLoading(true)
    Promise.all([
      loadBranches(undefined, { accessToken: session.accessToken }),
      loadDepartments(undefined, { accessToken: session.accessToken }),
      loadRooms(undefined, { accessToken: session.accessToken }),
    ])
      .then(([bList, dList, rList]) => {
        if (!active) return
        const b = Array.isArray(bList) ? bList : []
        const d = Array.isArray(dList) ? dList : []
        const r = Array.isArray(rList) ? rList : []
        setCreateCatalog({ branches: b, departments: d, rooms: r })
        const initBranch = b[0]?.id ? String(b[0].id) : ''
        const matchingDepts = d.filter((dep) => String(dep.branch_id) === initBranch)
        const initDept = matchingDepts[0]?.id ? String(matchingDepts[0].id) : ''
        setCreateForm((p) => ({
          ...p,
          branch_id: p.branch_id || initBranch,
          department_id: p.department_id || initDept,
        }))
      })
      .catch((err) => {
        if (!active) return
        if (err?.status === 401) onExpired?.(session.accessToken)
        else setCreateError(adminErrorMessage(err, 'Không thể tải danh mục chi nhánh, khoa phòng.'))
      })
      .finally(() => {
        if (active) setCreateCatalogLoading(false)
      })
    return () => { active = false }
  }, [createOpen, createIsStaff, createCatalog.branches.length, session.accessToken, onExpired])

  function openCreateModal() {
    const firstBranch = createCatalog.branches[0]?.id ? String(createCatalog.branches[0].id) : ''
    const firstDept = createCatalog.departments.find((d) => String(d.branch_id) === firstBranch)?.id
    setCreateForm({
      full_name: '',
      phone: '',
      password: '',
      gender: 'female',
      role_id: roles[0]?.id ? String(roles[0].id) : '',
      is_active: 1,
      branch_id: firstBranch,
      department_id: firstDept ? String(firstDept) : '',
      room_id: '',
    })
    setCreateError('')
    setCreateOpen(true)
  }

  async function handleCreateSubmit(event) {
    event.preventDefault()
    if (creating) return
    const payload = { ...createForm, role_id: effectiveCreateRoleId }
    const validationError = validateUserForm(payload, { requirePassword: true })
    if (validationError) {
      setCreateError(validationError)
      return
    }
    if (createIsStaff && (!payload.branch_id || !payload.department_id)) {
      setCreateError('Vui lòng chọn chi nhánh và khoa phòng cho nhân viên.')
      return
    }
    setCreating(true)
    setCreateError('')
    try {
      if (createIsStaff) {
        await adminUsersApi.createStaff(payload, { accessToken: session.accessToken })
      } else {
        await adminUsersApi.create(payload, { accessToken: session.accessToken })
      }
      setCreateOpen(false)
      onBanner?.({ tone: 'success', text: `Đã tạo tài khoản ${createForm.full_name.trim()}.` })
      loadList()
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setCreateError(adminErrorMessage(err, 'Không thể tạo người dùng.'))
    } finally {
      setCreating(false)
    }
  }

  return (
    <>
      <nav className="breadcrumb" aria-label="Đường dẫn">
        <span>Người dùng &amp; quyền</span>
        <span aria-hidden="true">›</span>
        <strong>Quản lý người dùng</strong>
      </nav>

      <header className="admin-header">
        <div>
          <h1>Quản lý người dùng</h1>
          <p className="admin-subtitle">Xem và quản lý tài khoản bệnh nhân, bác sĩ và nhân viên.</p>
        </div>
        <div className="admin-header-actions">
          <button type="button" className="button button-primary" onClick={openCreateModal}>
            Thêm người dùng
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

      <section className="admin-card" aria-labelledby="users-list-title">
        <div className="admin-card-head">
          <h2 id="users-list-title">Danh sách người dùng</h2>
        </div>

        <div className="admin-filter-bar">
          <div style={{ minWidth: 200 }}>
            <RoleSelect
              id="users-role-filter"
              value={roleFilter}
              placeholder="Tất cả vai trò"
              options={[
                { value: '', label: 'Tất cả vai trò' },
                ...roles.map((r) => ({ value: r.id, label: formatRoleLabel(r.name, roles) })),
              ]}
              onChange={(val) => {
                setRoleFilter(val)
                setPage(1)
              }}
            />
          </div>
        </div>

        {error && (
          <div className="admin-banner admin-banner-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        {loading ? (
          <p className="admin-row-muted">Đang tải danh sách người dùng…</p>
        ) : displayedUsers.length === 0 ? (
          <p className="admin-row-muted">Chưa có tài khoản người dùng nào phù hợp.</p>
        ) : (
          <div className="admin-table-wrap">
            <table className="admin-table admin-table-users">
              <thead>
                <tr>
                  <th scope="col">Họ và tên</th>
                  <th scope="col">Mã người dùng</th>
                  <th scope="col">Số điện thoại</th>
                  <th scope="col">Vai trò</th>
                  <th scope="col">Trạng thái</th>
                  <th scope="col" aria-hidden="true" />
                </tr>
              </thead>
              <tbody>
                {displayedUsers.map((user) => {
                  const active = isUserActive(user)
                  return (
                    <tr key={user.user_id}>
                      <td className="admin-row-primary">{user.full_name || '—'}</td>
                      <td className="admin-row-muted">{formatUserCode(user.user_id)}</td>
                      <td className="admin-row-text">{user.phone || '—'}</td>
                      <td className="admin-row-text">{formatRoleLabel(user.role_id, roles)}</td>
                      <td>
                        <span className={`admin-pill ${active ? 'admin-pill-ok' : 'admin-pill-muted'}`}>
                          {active ? 'Đang hoạt động' : 'Đã khóa'}
                        </span>
                      </td>
                      <td className="admin-table-actions">
                        <div className="admin-row-actions">
                          <button
                            type="button"
                            className="admin-icon-btn"
                            aria-label={`Xem ${user.full_name || user.user_id}`}
                            title="Xem chi tiết"
                            onClick={() => openDetailModal(user)}
                          >
                            <EyeIcon />
                          </button>
                          <button
                            type="button"
                            className="admin-icon-btn"
                            aria-label={`Sửa ${user.full_name || user.user_id}`}
                            title="Sửa người dùng"
                            onClick={() => openEditModal(user)}
                          >
                            <EditIcon />
                          </button>
                          <button
                            type="button"
                            className="admin-icon-btn admin-icon-btn-danger"
                            aria-label={`Xóa ${user.full_name || user.user_id}`}
                            title="Xóa"
                            onClick={() => setDeleteTarget(user)}
                          >
                            <TrashIcon />
                          </button>
                        </div>
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
        )}

        <footer className="admin-footer">
          <span className="admin-pagination-summary">
            Hiển thị {bounds.start}–{bounds.end} trong {bounds.total} người dùng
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
        <Modal className="admin-modal" title="Thêm người dùng mới" onDismiss={() => !creating && setCreateOpen(false)}>
          <form className="admin-modal-form" onSubmit={handleCreateSubmit} noValidate>
            {createError && (
              <div className="admin-banner admin-banner-error" role="alert">
                <span>{createError}</span>
              </div>
            )}

            <div className="admin-field">
              <label htmlFor="modal-user-name">Họ và tên *</label>
              <input
                id="modal-user-name"
                className="admin-input"
                type="text"
                value={createForm.full_name}
                onChange={(e) => setCreateForm((p) => ({ ...p, full_name: e.target.value }))}
                placeholder="VD: Phạm Ngọc Anh"
              />
            </div>

            <div className="admin-field">
              <label htmlFor="modal-user-phone">Số điện thoại *</label>
              <input
                id="modal-user-phone"
                className="admin-input"
                type="tel"
                value={createForm.phone}
                onChange={(e) => setCreateForm((p) => ({ ...p, phone: e.target.value }))}
                placeholder="VD: 0900 000 052"
              />
            </div>

            <div className="admin-field">
              <label htmlFor="modal-user-password">Mật khẩu khởi tạo *</label>
              <input
                id="modal-user-password"
                className="admin-input"
                type="password"
                value={createForm.password}
                onChange={(e) => setCreateForm((p) => ({ ...p, password: e.target.value }))}
                placeholder="Tối thiểu 6 ký tự"
              />
            </div>

            <div className="admin-form-grid-3">
              <div className="admin-field">
                <label htmlFor="modal-user-gender">Giới tính</label>
                <RoleSelect
                  id="modal-user-gender"
                  value={createForm.gender}
                  options={[
                    { value: 'female', label: 'Nữ' },
                    { value: 'male', label: 'Nam' },
                    { value: 'other', label: 'Khác' },
                  ]}
                  onChange={(val) => setCreateForm((p) => ({ ...p, gender: val }))}
                />
              </div>
              <div className="admin-field">
                <label htmlFor="modal-user-role">Vai trò *</label>
                <RoleSelect
                  id="modal-user-role"
                  value={effectiveCreateRoleId}
                  options={roles.map((r) => ({ value: r.id, label: formatRoleLabel(r.name, roles) }))}
                  onChange={(val) => setCreateForm((p) => ({ ...p, role_id: val }))}
                />
              </div>
              <div className="admin-field">
                <label htmlFor="modal-user-status">Trạng thái</label>
                <RoleSelect
                  id="modal-user-status"
                  value={String(createForm.is_active)}
                  options={[
                    { value: '1', label: 'Đang hoạt động' },
                    { value: '0', label: 'Đã khóa' },
                  ]}
                  onChange={(val) => setCreateForm((p) => ({ ...p, is_active: Number(val) }))}
                />
              </div>
            </div>

            {createIsStaff && (
              <StaffAssignmentFields
                idPrefix="modal-staff"
                catalog={createCatalog}
                loading={createCatalogLoading}
                values={createForm}
                onChange={(next) => setCreateForm((p) => ({ ...p, ...next }))}
              />
            )}

            <div className="admin-modal-actions">
              <button
                type="button"
                className="button button-secondary"
                disabled={creating}
                onClick={() => setCreateOpen(false)}
              >
                Hủy
              </button>
              <button type="submit" className="button button-primary" disabled={creating}>
                {creating ? 'Đang tạo…' : 'Thêm người dùng'}
              </button>
            </div>
          </form>
        </Modal>
      )}

      {detailTarget && (
        <Modal className="admin-modal" title="Chi tiết người dùng" onDismiss={() => setDetailTarget(null)}>
          <div className="admin-modal-body">
            {detailLoading && !detailData ? (
              <p className="admin-row-muted">Đang tải chi tiết người dùng…</p>
            ) : (
              (() => {
                const u = detailData || detailTarget
                const active = isUserActive(u)
                const staff = isStaffRole(u.role_id, roles)
                return (
                  <>
                    <div className="admin-summary-card">
                      <div>
                        <h2>{u.full_name || '—'}</h2>
                        <p className="admin-summary-meta">
                          {formatUserCode(u.user_id)} · {formatRoleLabel(u.role_id, roles)}
                        </p>
                      </div>
                      <span className={`admin-pill ${active ? 'admin-pill-ok' : 'admin-pill-muted'}`}>
                        {active ? 'Đang hoạt động' : 'Đã khóa'}
                      </span>
                    </div>

                    <p className="admin-modal-section-title">Thông tin tài khoản</p>
                    <div className="admin-kv-list">
                      <div className="admin-kv-row">
                        <span className="admin-kv-label">Số điện thoại</span>
                        <span className="admin-kv-value">{u.phone || '—'}</span>
                      </div>
                      <div className="admin-kv-row">
                        <span className="admin-kv-label">Giới tính</span>
                        <span className="admin-kv-value">{getGenderLabel(u.gender)}</span>
                      </div>
                      <div className="admin-kv-row">
                        <span className="admin-kv-label">Vai trò</span>
                        <span className="admin-kv-value">{formatRoleLabel(u.role_id, roles)}</span>
                      </div>
                    </div>

                    {staff && (
                      <>
                        <p className="admin-modal-section-title">Vị trí công tác</p>
                        <div className="admin-kv-list">
                          <div className="admin-kv-row">
                            <span className="admin-kv-label">Chi nhánh</span>
                            <span className="admin-kv-value">{u.branch_name || (u.branch_id ? `#${u.branch_id}` : 'Chưa phân công')}</span>
                          </div>
                          <div className="admin-kv-row">
                            <span className="admin-kv-label">Khoa</span>
                            <span className="admin-kv-value">{u.department_name || (u.department_id ? `#${u.department_id}` : 'Chưa phân công')}</span>
                          </div>
                          <div className="admin-kv-row">
                            <span className="admin-kv-label">Phòng</span>
                            <span className="admin-kv-value">{u.room_name || (u.room_id ? `#${u.room_id}` : 'Chưa phân công')}</span>
                          </div>
                        </div>
                      </>
                    )}

                    <div className="admin-modal-actions">
                      {staff && (
                        <button
                          type="button"
                          className="button button-secondary"
                          onClick={() => openAssignModal(u)}
                        >
                          Phân công công tác
                        </button>
                      )}
                      <button
                        type="button"
                        className="button button-secondary"
                        onClick={() => {
                          setDetailTarget(null)
                          openEditModal(u)
                        }}
                      >
                        Sửa
                      </button>
                      <button
                        type="button"
                        className="button button-primary"
                        onClick={() => setDetailTarget(null)}
                      >
                        Đóng
                      </button>
                    </div>
                  </>
                )
              })()
            )}
          </div>
        </Modal>
      )}

      {editTarget && (
        <Modal className="admin-modal" title="Sửa người dùng" onDismiss={() => !editSaving && setEditTarget(null)}>
          <form className="admin-modal-form" onSubmit={handleEditSubmit} noValidate>
            {editLoading ? (
              <p className="admin-row-muted">Đang tải thông tin…</p>
            ) : (
              <>
                {editError && (
                  <div className="admin-banner admin-banner-error" role="alert">
                    <span>{editError}</span>
                  </div>
                )}

                <div className="admin-field">
                  <label htmlFor="modal-edit-user-name">Họ và tên *</label>
                  <input
                    id="modal-edit-user-name"
                    className="admin-input"
                    type="text"
                    value={editForm.full_name}
                    onChange={(e) => setEditForm((p) => ({ ...p, full_name: e.target.value }))}
                  />
                </div>

                <div className="admin-form-grid-3">
                  <div className="admin-field">
                    <label htmlFor="modal-edit-user-gender">Giới tính</label>
                    <RoleSelect
                      id="modal-edit-user-gender"
                      value={editForm.gender}
                      options={[
                        { value: 'female', label: 'Nữ' },
                        { value: 'male', label: 'Nam' },
                        { value: 'other', label: 'Khác' },
                      ]}
                      onChange={(val) => setEditForm((p) => ({ ...p, gender: val }))}
                    />
                  </div>
                  <div className="admin-field">
                    <label htmlFor="modal-edit-user-role">Vai trò *</label>
                    <RoleSelect
                      id="modal-edit-user-role"
                      value={editForm.role_id}
                      options={roles.map((r) => ({ value: r.id, label: formatRoleLabel(r.name, roles) }))}
                      onChange={(val) => setEditForm((p) => ({ ...p, role_id: val }))}
                    />
                  </div>
                  <div className="admin-field">
                    <label htmlFor="modal-edit-user-status">Trạng thái</label>
                    <RoleSelect
                      id="modal-edit-user-status"
                      value={String(editForm.is_active)}
                      options={[
                        { value: '1', label: 'Đang hoạt động' },
                        { value: '0', label: 'Đã khóa' },
                      ]}
                      onChange={(val) => setEditForm((p) => ({ ...p, is_active: Number(val) }))}
                    />
                  </div>
                </div>

                <div className="admin-modal-actions">
                  <button
                    type="button"
                    className="button button-secondary"
                    disabled={editSaving}
                    onClick={() => setEditTarget(null)}
                  >
                    Hủy
                  </button>
                  <button
                    type="submit"
                    className={`button ${isEditDirty ? 'button-primary' : 'button-secondary'}`}
                    disabled={!isEditDirty || editSaving}
                  >
                    {editSaving ? 'Đang lưu…' : 'Lưu thay đổi'}
                  </button>
                </div>
              </>
            )}
          </form>
        </Modal>
      )}

      {assignTarget && (
        <Modal className="admin-modal" title="Phân công công tác" onDismiss={() => !assignSaving && setAssignTarget(null)}>
          <form className="admin-modal-form" onSubmit={handleAssignSubmit} noValidate>
            {assignLoading ? (
              <p className="admin-row-muted">Đang tải danh mục cơ sở…</p>
            ) : (
              <>
                {assignError && (
                  <div className="admin-banner admin-banner-error" role="alert">
                    <span>{assignError}</span>
                  </div>
                )}

                <div className="admin-field">
                  <label htmlFor="modal-assign-branch">Chi nhánh *</label>
                  <select
                    id="modal-assign-branch"
                    className="admin-select"
                    value={assignForm.branch_id}
                    onChange={(e) => {
                      const nextBranch = e.target.value
                      const nextDepts = assignCatalog.departments.filter((d) => String(d.branch_id) === nextBranch)
                      setAssignForm({
                        branch_id: nextBranch,
                        department_id: nextDepts[0]?.id ? String(nextDepts[0].id) : '',
                        room_id: '',
                      })
                    }}
                  >
                    <option value="">Chọn chi nhánh</option>
                    {assignCatalog.branches.map((b) => (
                      <option key={b.id} value={b.id}>{b.name}</option>
                    ))}
                  </select>
                </div>

                <div className="admin-field">
                  <label htmlFor="modal-assign-dept">Khoa *</label>
                  <select
                    id="modal-assign-dept"
                    className="admin-select"
                    value={assignForm.department_id}
                    onChange={(e) => setAssignForm((p) => ({ ...p, department_id: e.target.value, room_id: '' }))}
                  >
                    <option value="">Chọn khoa</option>
                    {assignCatalog.departments
                      .filter((d) => !assignForm.branch_id || String(d.branch_id) === String(assignForm.branch_id))
                      .map((d) => (
                        <option key={d.id} value={d.id}>{d.name}</option>
                      ))}
                  </select>
                </div>

                <div className="admin-field">
                  <label htmlFor="modal-assign-room">Phòng khám</label>
                  <select
                    id="modal-assign-room"
                    className="admin-select"
                    value={assignForm.room_id}
                    onChange={(e) => setAssignForm((p) => ({ ...p, room_id: e.target.value }))}
                  >
                    <option value="">Không gán phòng cố định</option>
                    {assignCatalog.rooms
                      .filter((r) => !assignForm.department_id || String(r.department_id) === String(assignForm.department_id))
                      .map((r) => (
                        <option key={r.id} value={r.id}>{r.name}</option>
                      ))}
                  </select>
                </div>

                <div className="admin-modal-actions">
                  <button
                    type="button"
                    className="button button-secondary"
                    disabled={assignSaving}
                    onClick={() => setAssignTarget(null)}
                  >
                    Hủy
                  </button>
                  <button type="submit" className="button button-primary" disabled={assignSaving}>
                    {assignSaving ? 'Đang lưu…' : 'Lưu phân công'}
                  </button>
                </div>
              </>
            )}
          </form>
        </Modal>
      )}

      {deleteTarget && (
        <Modal className="admin-modal" title="Xác nhận xóa người dùng" onDismiss={() => !deleting && setDeleteTarget(null)}>
          <div className="admin-modal-body">
            <p>
              Bạn có chắc muốn xóa tài khoản <strong>{deleteTarget.full_name}</strong> ({formatUserCode(deleteTarget.user_id)})?
              Dữ liệu bệnh án liên quan vẫn được giữ lại theo quy chuẩn lưu trữ y tế.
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
                {deleting ? 'Đang xóa…' : 'Xóa người dùng'}
              </button>
            </div>
          </div>
        </Modal>
      )}
    </>
  )
}

function UserCreateView({ session, roles, onSuccess, onExpired }) {
  const [form, setForm] = useState({
    full_name: '',
    phone: '',
    password: '',
    gender: 'female',
    role_id: '',
    is_active: 1,
    branch_id: '',
    department_id: '',
    room_id: '',
  })
  const [catalog, setCatalog] = useState({ branches: [], departments: [], rooms: [] })
  const [catalogLoading, setCatalogLoading] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  const effectiveRoleId = form.role_id || (roles[0]?.id ? String(roles[0].id) : '')
  const staffRole = isStaffRole(effectiveRoleId, roles)

  useEffect(() => {
    if (!staffRole || catalog.branches.length > 0) return
    let active = true
    setCatalogLoading(true)
    Promise.all([
      loadBranches(undefined, { accessToken: session.accessToken }),
      loadDepartments(undefined, { accessToken: session.accessToken }),
      loadRooms(undefined, { accessToken: session.accessToken }),
    ])
      .then(([bList, dList, rList]) => {
        if (!active) return
        const b = Array.isArray(bList) ? bList : []
        const d = Array.isArray(dList) ? dList : []
        const r = Array.isArray(rList) ? rList : []
        setCatalog({ branches: b, departments: d, rooms: r })
        const initBranch = b[0]?.id ? String(b[0].id) : ''
        const matchingDepts = d.filter((dep) => String(dep.branch_id) === initBranch)
        const initDept = matchingDepts[0]?.id ? String(matchingDepts[0].id) : ''
        setForm((p) => ({
          ...p,
          branch_id: p.branch_id || initBranch,
          department_id: p.department_id || initDept,
        }))
      })
      .catch((err) => {
        if (!active) return
        if (err?.status === 401) onExpired?.(session.accessToken)
        else setError(adminErrorMessage(err, 'Không thể tải danh mục chi nhánh, khoa phòng.'))
      })
      .finally(() => {
        if (active) setCatalogLoading(false)
      })
    return () => { active = false }
  }, [staffRole, catalog.branches.length, session.accessToken, onExpired])

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    const payload = { ...form, role_id: effectiveRoleId }
    const validationError = validateUserForm(payload, { requirePassword: true })
    if (validationError) {
      setError(validationError)
      return
    }
    if (staffRole && (!payload.branch_id || !payload.department_id)) {
      setError('Vui lòng chọn chi nhánh và khoa phòng cho nhân viên.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      if (staffRole) {
        await adminUsersApi.createStaff(payload, { accessToken: session.accessToken })
      } else {
        await adminUsersApi.create(payload, { accessToken: session.accessToken })
      }
      onSuccess(`Đã tạo tài khoản ${form.full_name.trim()}.`)
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setError(adminErrorMessage(err, 'Không thể tạo người dùng.'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <div className="admin-header">
        <div>
          <p className="admin-breadcrumb">Người dùng &amp; quyền › Quản lý người dùng</p>
          <h1>Thêm người dùng</h1>
          <p className="admin-subtitle">Tạo tài khoản và gán vai trò trực tiếp.</p>
        </div>
        <div className="admin-header-actions">
          <button type="button" className="button button-secondary" onClick={() => navigate('/users')}>
            ← Về danh sách
          </button>
        </div>
      </div>

      <form className="admin-card" onSubmit={handleSubmit}>
        <div>
          <h2>Thông tin tài khoản</h2>
          <p className="admin-card-sub">Các trường có dấu * là bắt buộc.</p>
        </div>

        {error && (
          <div className="admin-banner admin-banner-error" role="alert">
            <span>{error}</span>
          </div>
        )}

        <div className="admin-form-grid">
          <div className="admin-field">
            <label htmlFor="user-create-name">Họ và tên *</label>
            <input
              id="user-create-name"
              className="admin-input"
              type="text"
              value={form.full_name}
              onChange={(e) => setForm((p) => ({ ...p, full_name: e.target.value }))}
              placeholder="Ví dụ: Phạm Ngọc Anh"
            />
          </div>
          <div className="admin-field">
            <label htmlFor="user-create-phone">Số điện thoại *</label>
            <input
              id="user-create-phone"
              className="admin-input"
              type="tel"
              value={form.phone}
              onChange={(e) => setForm((p) => ({ ...p, phone: e.target.value }))}
              placeholder="0900 000 052"
            />
          </div>
          <div className="admin-field admin-field-full">
            <label htmlFor="user-create-password">Mật khẩu khởi tạo *</label>
            <input
              id="user-create-password"
              className="admin-input"
              type="password"
              value={form.password}
              onChange={(e) => setForm((p) => ({ ...p, password: e.target.value }))}
              placeholder="••••••••"
            />
            <p className="admin-field-hint">Mật khẩu có tối thiểu 6 ký tự.</p>
          </div>
        </div>

        <div className="admin-form-grid-3">
          <div className="admin-field">
            <label htmlFor="user-create-gender">Giới tính</label>
            <RoleSelect
              id="user-create-gender"
              value={form.gender}
              options={[
                { value: 'female', label: 'Nữ' },
                { value: 'male', label: 'Nam' },
                { value: 'other', label: 'Khác' },
              ]}
              onChange={(val) => setForm((p) => ({ ...p, gender: val }))}
            />
          </div>
          <div className="admin-field">
            <label htmlFor="user-create-role">Vai trò *</label>
            <RoleSelect
              id="user-create-role"
              value={effectiveRoleId}
              options={roles.map((r) => ({ value: r.id, label: formatRoleLabel(r.name, roles) }))}
              onChange={(val) => setForm((p) => ({ ...p, role_id: val }))}
            />
          </div>
          <div className="admin-field">
            <label htmlFor="user-create-status">Trạng thái</label>
            <RoleSelect
              id="user-create-status"
              value={String(form.is_active)}
              options={[
                { value: '1', label: 'Đang hoạt động' },
                { value: '0', label: 'Đã khóa' },
              ]}
              onChange={(val) => setForm((p) => ({ ...p, is_active: Number(val) }))}
            />
          </div>
        </div>

        {staffRole && (
          <StaffAssignmentFields
            idPrefix="user-create-staff"
            catalog={catalog}
            loading={catalogLoading}
            values={form}
            onChange={(next) => setForm((p) => ({ ...p, ...next }))}
          />
        )}

        <div className="admin-form-actions">
          <button type="button" className="button button-secondary" onClick={() => navigate('/users')}>
            Hủy
          </button>
          <button type="submit" className="button button-primary" disabled={submitting}>
            {submitting ? 'Đang tạo…' : 'Tạo người dùng'}
          </button>
        </div>
      </form>
    </>
  )
}

function UserDetailView({ userId, session, roles, onExpired }) {
  const [user, setUser] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    let active = true
    adminUsersApi
      .detail(userId, { accessToken: session.accessToken, signal: controller.signal })
      .then((data) => {
        if (!active) return
        setUser(data)
        setError('')
      })
      .catch((err) => {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setError(adminErrorMessage(err, 'Không tìm thấy thông tin người dùng.'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [userId, session.accessToken, onExpired])

  if (loading) {
    return (
      <section className="admin-card">
        <p className="admin-row-muted">Đang tải chi tiết người dùng…</p>
      </section>
    )
  }

  if (error || !user) {
    return (
      <>
        <div className="admin-header">
          <div>
            <p className="admin-breadcrumb">Người dùng &amp; quyền › Quản lý người dùng</p>
            <h1>Chi tiết người dùng</h1>
          </div>
          <div className="admin-header-actions">
            <button type="button" className="button button-secondary" onClick={() => navigate('/users')}>
              ← Về danh sách
            </button>
          </div>
        </div>
        <section className="admin-card">
          <div className="admin-banner admin-banner-error" role="alert">
            <span>{error || 'Không tìm thấy người dùng.'}</span>
          </div>
          <div>
            <button type="button" className="button button-primary" onClick={() => navigate('/users')}>
              Quay lại danh sách
            </button>
          </div>
        </section>
      </>
    )
  }

  const active = isUserActive(user)
  const staff = isStaffRole(user.role_id, roles)

  return (
    <>
      <div className="admin-header">
        <div>
          <p className="admin-breadcrumb">Người dùng &amp; quyền › Quản lý người dùng</p>
          <h1>Chi tiết người dùng</h1>
          <p className="admin-subtitle">Thông tin tài khoản và vị trí công tác.</p>
        </div>
        <div className="admin-header-actions">
          <button type="button" className="button button-secondary" onClick={() => navigate('/users')}>
            ← Về danh sách
          </button>
          <button
            type="button"
            className="button button-primary"
            onClick={() => navigate(`/users/${encodeURIComponent(user.user_id)}/edit`)}
          >
            Sửa người dùng
          </button>
        </div>
      </div>

      <section className="admin-card admin-card-compact">
        <div className="admin-summary-card">
          <div>
            <h2>{user.full_name || '—'}</h2>
            <p className="admin-summary-meta">
              {formatUserCode(user.user_id)} · {formatRoleLabel(user.role_id, roles)}
            </p>
          </div>
          <span className={`admin-pill ${active ? 'admin-pill-ok' : 'admin-pill-muted'}`}>
            {active ? 'Đang hoạt động' : 'Đã khóa'}
          </span>
        </div>
      </section>

      <div className="admin-detail-grid">
        <section className="admin-card">
          <div>
            <h2>Thông tin tài khoản</h2>
            <p className="admin-card-sub">Hồ sơ tài khoản đăng nhập</p>
          </div>
          <div className="admin-kv-list">
            <div className="admin-kv-row">
              <span className="admin-kv-label">Số điện thoại</span>
              <span className="admin-kv-value">{user.phone || '—'}</span>
            </div>
            <div className="admin-kv-row">
              <span className="admin-kv-label">Giới tính</span>
              <span className="admin-kv-value">{getGenderLabel(user.gender)}</span>
            </div>
            <div className="admin-kv-row">
              <span className="admin-kv-label">Vai trò</span>
              <span className="admin-kv-value">{formatRoleLabel(user.role_id, roles)}</span>
            </div>
          </div>
        </section>

        <section className="admin-card">
          <div>
            <h2>Vị trí công tác</h2>
            <p className="admin-card-sub">{staff ? 'Phân công hiện tại' : 'Không áp dụng cho tài khoản bệnh nhân'}</p>
          </div>
          <div className="admin-kv-list">
            <div className="admin-kv-row">
              <span className="admin-kv-label">Chi nhánh</span>
              <span className="admin-kv-value">{user.branch_name || (user.branch_id ? `#${user.branch_id}` : 'Chưa phân công')}</span>
            </div>
            <div className="admin-kv-row">
              <span className="admin-kv-label">Khoa</span>
              <span className="admin-kv-value">{user.department_name || (user.department_id ? `#${user.department_id}` : 'Chưa phân công')}</span>
            </div>
            <div className="admin-kv-row">
              <span className="admin-kv-label">Phòng</span>
              <span className="admin-kv-value">{user.room_name || (user.room_id ? `#${user.room_id}` : 'Chưa phân công')}</span>
            </div>
          </div>
          {staff && (
            <div>
              <button
                type="button"
                className="button button-secondary"
                onClick={() => navigate(`/users/${encodeURIComponent(user.user_id)}/assign`)}
              >
                Phân công công tác
              </button>
            </div>
          )}
        </section>
      </div>
    </>
  )
}

function UserEditView({ userId, session, roles, onSuccess, onExpired }) {
  const [initialForm, setInitialForm] = useState(null)
  const [form, setForm] = useState({ full_name: '', gender: 'female', role_id: '', is_active: 1 })
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    let active = true
    adminUsersApi
      .detail(userId, { accessToken: session.accessToken, signal: controller.signal })
      .then((data) => {
        if (!active) return
        const next = {
          full_name: data?.full_name || '',
          gender: data?.gender || 'female',
          role_id: String(data?.role_id ?? ''),
          is_active: isUserActive(data) ? 1 : 0,
        }
        setInitialForm(next)
        setForm(next)
      })
      .catch((err) => {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setError(adminErrorMessage(err, 'Không thể tải thông tin người dùng.'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [userId, session.accessToken, onExpired])

  const isDirty = Boolean(
    initialForm && (
      form.full_name.trim() !== initialForm.full_name.trim() ||
      form.gender !== initialForm.gender ||
      String(form.role_id) !== String(initialForm.role_id) ||
      Number(form.is_active) !== Number(initialForm.is_active)
    ),
  )

  async function handleSubmit(event) {
    event.preventDefault()
    if (!isDirty || submitting) return
    const validationError = validateUserForm(form, { requirePassword: false })
    if (validationError) {
      setError(validationError)
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await adminUsersApi.update(userId, form, { accessToken: session.accessToken })
      onSuccess('Đã lưu thay đổi thông tin người dùng.')
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setError(adminErrorMessage(err, 'Không thể cập nhật người dùng.'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <div className="admin-header">
        <div>
          <p className="admin-breadcrumb">Người dùng &amp; quyền › Quản lý người dùng</p>
          <h1>Sửa người dùng</h1>
          <p className="admin-subtitle">Cập nhật họ tên, vai trò hoặc trạng thái tài khoản.</p>
        </div>
        <div className="admin-header-actions">
          <button
            type="button"
            className="button button-secondary"
            onClick={() => navigate(`/users/${encodeURIComponent(userId)}`)}
          >
            ← Về chi tiết
          </button>
        </div>
      </div>

      <form className="admin-card" onSubmit={handleSubmit}>
        {loading ? (
          <p className="admin-row-muted">Đang tải thông tin…</p>
        ) : (
          <>
            {error && (
              <div className="admin-banner admin-banner-error" role="alert">
                <span>{error}</span>
              </div>
            )}

            <div className="admin-form-grid">
              <div className="admin-field">
                <label htmlFor="user-edit-name">Họ và tên *</label>
                <input
                  id="user-edit-name"
                  className="admin-input"
                  type="text"
                  value={form.full_name}
                  onChange={(e) => setForm((p) => ({ ...p, full_name: e.target.value }))}
                />
              </div>
              <div className="admin-field">
                <label htmlFor="user-edit-gender">Giới tính</label>
                <RoleSelect
                  id="user-edit-gender"
                  value={form.gender}
                  options={[
                    { value: 'female', label: 'Nữ' },
                    { value: 'male', label: 'Nam' },
                    { value: 'other', label: 'Khác' },
                  ]}
                  onChange={(val) => setForm((p) => ({ ...p, gender: val }))}
                />
              </div>
              <div className="admin-field">
                <label htmlFor="user-edit-role">Vai trò *</label>
                <RoleSelect
                  id="user-edit-role"
                  value={form.role_id}
                  options={roles.map((r) => ({ value: r.id, label: formatRoleLabel(r.name, roles) }))}
                  onChange={(val) => setForm((p) => ({ ...p, role_id: val }))}
                />
              </div>
              <div className="admin-field">
                <label htmlFor="user-edit-status">Trạng thái</label>
                <RoleSelect
                  id="user-edit-status"
                  value={String(form.is_active)}
                  options={[
                    { value: '1', label: 'Đang hoạt động' },
                    { value: '0', label: 'Đã khóa' },
                  ]}
                  onChange={(val) => setForm((p) => ({ ...p, is_active: Number(val) }))}
                />
              </div>
            </div>

            <div className="admin-form-actions">
              <button
                type="button"
                className="button button-secondary"
                onClick={() => navigate(`/users/${encodeURIComponent(userId)}`)}
              >
                Hủy
              </button>
              <button
                type="submit"
                className={`button ${isDirty ? 'button-primary' : 'button-secondary'}`}
                disabled={!isDirty || submitting}
              >
                {submitting ? 'Đang lưu…' : 'Lưu thay đổi'}
              </button>
            </div>
          </>
        )}
      </form>
    </>
  )
}

function UserAssignView({ userId, session, roles, onSuccess, onExpired }) {
  const [user, setUser] = useState(null)
  const [branches, setBranches] = useState([])
  const [departments, setDepartments] = useState([])
  const [rooms, setRooms] = useState([])
  const [branchId, setBranchId] = useState('')
  const [departmentId, setDepartmentId] = useState('')
  const [roomId, setRoomId] = useState('')
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    const controller = new AbortController()
    let active = true
    Promise.all([
      adminUsersApi.detail(userId, { accessToken: session.accessToken, signal: controller.signal }),
      loadBranches(undefined, { accessToken: session.accessToken, signal: controller.signal }),
      loadDepartments(undefined, { accessToken: session.accessToken, signal: controller.signal }),
      loadRooms(undefined, { accessToken: session.accessToken, signal: controller.signal }),
    ])
      .then(([u, bList, dList, rList]) => {
        if (!active) return
        setUser(u)
        const b = Array.isArray(bList) ? bList : []
        const d = Array.isArray(dList) ? dList : []
        const r = Array.isArray(rList) ? rList : []
        setBranches(b)
        setDepartments(d)
        setRooms(r)
        const initBranch = u?.branch_id ? String(u.branch_id) : (b[0]?.id ? String(b[0].id) : '')
        setBranchId(initBranch)
        const matchingDepts = d.filter((dep) => String(dep.branch_id) === initBranch)
        const initDept = u?.department_id ? String(u.department_id) : (matchingDepts[0]?.id ? String(matchingDepts[0].id) : '')
        setDepartmentId(initDept)
        setRoomId(u?.room_id ? String(u.room_id) : '')
      })
      .catch((err) => {
        if (!active || err?.name === 'AbortError') return
        if (err?.status === 401) {
          onExpired?.(session.accessToken)
          return
        }
        setError(adminErrorMessage(err, 'Không thể tải dữ liệu phân công.'))
      })
      .finally(() => {
        if (active) setLoading(false)
      })
    return () => {
      active = false
      controller.abort()
    }
  }, [userId, session.accessToken, onExpired])

  const filteredDepartments = useMemo(() => {
    if (!branchId) return departments
    return departments.filter((d) => String(d.branch_id) === String(branchId))
  }, [departments, branchId])

  const filteredRooms = useMemo(() => {
    if (!departmentId) return rooms
    return rooms.filter((r) => String(r.department_id) === String(departmentId))
  }, [rooms, departmentId])

  async function handleSubmit(event) {
    event.preventDefault()
    if (submitting) return
    if (!branchId || !departmentId) {
      setError('Vui lòng chọn chi nhánh và khoa công tác.')
      return
    }
    setSubmitting(true)
    setError('')
    try {
      await adminUsersApi.assign(
        userId,
        { branch_id: branchId, department_id: departmentId, room_id: roomId || undefined },
        { accessToken: session.accessToken },
      )
      onSuccess('Đã lưu phân công công tác.')
    } catch (err) {
      if (err?.status === 401) {
        onExpired?.(session.accessToken)
        return
      }
      setError(adminErrorMessage(err, 'Không thể lưu phân công công tác.'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <>
      <div className="admin-header">
        <div>
          <p className="admin-breadcrumb">Người dùng &amp; quyền › Quản lý người dùng</p>
          <h1>Phân công công tác</h1>
          <p className="admin-subtitle">Chọn chi nhánh, khoa và phòng công tác cho nhân viên.</p>
        </div>
        <div className="admin-header-actions">
          <button
            type="button"
            className="button button-secondary"
            onClick={() => navigate(`/users/${encodeURIComponent(userId)}`)}
          >
            ← Về chi tiết
          </button>
        </div>
      </div>

      {user && (
        <section className="admin-card admin-card-compact">
          <div className="admin-summary-card">
            <div>
              <h2>{user.full_name}</h2>
              <p className="admin-summary-meta">
                {formatUserCode(user.user_id)} · {formatRoleLabel(user.role_id, roles)}
              </p>
            </div>
            <span className={`admin-pill ${isUserActive(user) ? 'admin-pill-ok' : 'admin-pill-muted'}`}>
              {isUserActive(user) ? 'Đang hoạt động' : 'Đã khóa'}
            </span>
          </div>
        </section>
      )}

      <form className="admin-card" onSubmit={handleSubmit}>
        <div>
          <h2>Vị trí công tác mới</h2>
          <p className="admin-card-sub">Phòng khám (nếu có) phải trực thuộc khoa đã chọn.</p>
        </div>

        {loading ? (
          <p className="admin-row-muted">Đang tải danh mục cơ sở…</p>
        ) : (
          <>
            {error && (
              <div className="admin-banner admin-banner-error" role="alert">
                <span>{error}</span>
              </div>
            )}

            <div className="admin-form-grid">
              <div className="admin-field">
                <label htmlFor="assign-branch">Chi nhánh *</label>
                <select
                  id="assign-branch"
                  className="admin-select"
                  value={branchId}
                  onChange={(e) => {
                    const nextBranch = e.target.value
                    setBranchId(nextBranch)
                    const nextDepts = departments.filter((d) => String(d.branch_id) === nextBranch)
                    const nextDeptId = nextDepts[0]?.id ? String(nextDepts[0].id) : ''
                    setDepartmentId(nextDeptId)
                    setRoomId('')
                  }}
                >
                  <option value="">Chọn chi nhánh</option>
                  {branches.map((b) => (
                    <option key={b.id} value={b.id}>{b.name}</option>
                  ))}
                </select>
              </div>
              <div className="admin-field">
                <label htmlFor="assign-department">Khoa *</label>
                <select
                  id="assign-department"
                  className="admin-select"
                  value={departmentId}
                  onChange={(e) => {
                    setDepartmentId(e.target.value)
                    setRoomId('')
                  }}
                >
                  <option value="">Chọn khoa</option>
                  {filteredDepartments.map((d) => (
                    <option key={d.id} value={d.id}>{d.name}</option>
                  ))}
                </select>
              </div>
              <div className="admin-field admin-field-full">
                <label htmlFor="assign-room">Phòng khám</label>
                <select
                  id="assign-room"
                  className="admin-select"
                  value={roomId}
                  onChange={(e) => setRoomId(e.target.value)}
                >
                  <option value="">Không gán phòng cố định</option>
                  {filteredRooms.map((r) => (
                    <option key={r.id} value={r.id}>{r.name}</option>
                  ))}
                </select>
              </div>
            </div>

            <div className="admin-form-actions">
              <button
                type="button"
                className="button button-secondary"
                onClick={() => navigate(`/users/${encodeURIComponent(userId)}`)}
              >
                Hủy
              </button>
              <button type="submit" className="button button-primary" disabled={submitting}>
                {submitting ? 'Đang lưu…' : 'Lưu phân công'}
              </button>
            </div>
          </>
        )}
      </form>
    </>
  )
}
