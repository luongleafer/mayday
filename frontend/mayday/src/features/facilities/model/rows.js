function byId(records) {
  return new Map(records.map((record) => [String(record.id), record]))
}

export function createCatalog(branches, departments, rooms) {
  return {
    branches, departments, rooms,
    branchById: byId(branches),
    departmentById: byId(departments),
    roomById: byId(rooms),
  }
}

export function matchingId(first, second) {
  return first != null && second != null && String(first) === String(second)
}

export function getRows(sectionId, catalog) {
  if (sectionId === 'branches') return catalog.branches
  if (sectionId === 'departments') {
    return catalog.departments.map((record) => {
      const branch = catalog.branchById.get(String(record.branch_id))
      return { ...record, branch: branch?.name ?? 'Chi nhánh không khả dụng', branchAddress: branch?.address }
    })
  }
  return catalog.rooms.map((record) => {
    const department = catalog.departmentById.get(String(record.department_id))
    const branch = catalog.branchById.get(String(department?.branch_id))
    return {
      ...record,
      department: department?.name ?? (record.department_id == null ? 'Chưa được gán khoa' : 'Khoa không khả dụng'),
      branch: branch?.name,
      unassigned: record.department_id == null,
    }
  })
}

export function parentOptions(sectionId, catalog) {
  if (sectionId === 'departments') {
    return catalog.branches.map(({ id, name, address }) => ({ id, label: name, context: address }))
  }
  if (sectionId === 'rooms') {
    return catalog.departments.map(({ id, name, branch_id: branchId }) => ({
      id, label: name, context: catalog.branchById.get(String(branchId))?.name,
    }))
  }
  return []
}

const dateFormat = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Ho_Chi_Minh',
})

export function displayDate(value) {
  const date = value && new Date(value)
  return date && Number.isFinite(date.getTime()) ? dateFormat.format(date) : '—'
}

export function displayPhone(phone) {
  return phone?.replace(/^(\d{3})(\d{3})(\d{4})$/, '$1 $2 $3') || 'Chưa có số điện thoại'
}
