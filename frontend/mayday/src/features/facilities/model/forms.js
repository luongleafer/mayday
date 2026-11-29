export const maxLength = { name: 150, address: 500, phone: 20, description: 1000 }

export function formValues(formData, sectionId) {
  const read = (name) => String(formData.get(name) ?? '').trim()
  const name = read('name')
  if (sectionId === 'branches') {
    return { name, address: read('address'), phone: read('phone') }
  }

  const values = { name, description: read('description') }
  const key = sectionId === 'departments' ? 'branchId' : 'departmentId'
  const option = read(key)
  if (option) values[key] = Number(option)
  return values
}

export function validateForm(sectionId, values, needsParent) {
  const fields = {}
  const labels = { branches: 'chi nhánh', departments: 'khoa', rooms: 'phòng' }
  if (!values.name) fields.name = 'Vui lòng nhập tên ' + labels[sectionId] + '.'

  if (sectionId === 'branches') {
    if (!values.address) fields.address = 'Vui lòng nhập địa chỉ.'
    const compactPhone = values.phone.replace(/[\s.()-]/g, '').replace(/^\+84/, '0')
    if (values.phone && !/^0[35789]\d{8}$/.test(compactPhone)) {
      fields.phone = 'Số điện thoại không hợp lệ. Ví dụ 090 123 4567.'
    }
  } else if (needsParent) {
    const isDepartment = sectionId === 'departments'
    const key = isDepartment ? 'branchId' : 'departmentId'
    if (!(Number.isSafeInteger(values[key]) && values[key] > 0)) {
      fields[key] = isDepartment ? 'Vui lòng chọn chi nhánh.' : 'Vui lòng chọn khoa.'
    }
  }

  for (const [key, limit] of Object.entries(maxLength)) {
    if (values[key]?.length > limit) fields[key] = 'Nhập tối đa ' + limit + ' ký tự.'
  }
  return fields
}

export function changedValues(values, record) {
  const previous = {
    name: record.name ?? '',
    address: record.address ?? '',
    phone: record.phone ?? '',
    description: record.description ?? '',
    branchId: record.branch_id,
    departmentId: record.department_id,
  }
  return Object.fromEntries(Object.entries(values).filter(([key, value]) => String(value) !== String(previous[key])))
}

export function requestMessage(error) {
  if (error?.status === 403) return 'Bạn không có quyền thực hiện thao tác này.'
  if (error?.status === 404) return 'Bản ghi này không còn tồn tại.'
  if (error?.status === 409) return 'Dữ liệu đang có xung đột. Hãy tải lại và thử lại.'
  return 'Không thể hoàn tất thao tác. Vui lòng thử lại.'
}

const duplicateFields = {
  'branch name already exists': ['name', 'Tên chi nhánh đã tồn tại.'],
  'branch address already exists': ['address', 'Địa chỉ này đã được dùng cho một chi nhánh khác.'],
  'branch phone already exists': ['phone', 'Số điện thoại này đã được dùng cho một chi nhánh khác.'],
  'department name already exists in this branch': ['name', 'Tên khoa đã tồn tại trong chi nhánh này.'],
  'room name already exists in this department': ['name', 'Tên phòng đã tồn tại trong khoa này.'],
  'room name already exists in this branch': ['name', 'Tên phòng đã tồn tại trong chi nhánh của khoa đã chọn.'],
}

export function formFailure(error, sectionId, values, needsParent) {
  const message = error.message?.trim().toLowerCase()
  const conflict = error.status === 409 && duplicateFields[message]
  if (conflict) return { fields: { [conflict[0]]: conflict[1] } }
  if (error.code === '2004' && sectionId === 'branches') {
    return { fields: { phone: 'Số điện thoại không hợp lệ.' } }
  }
  if (error.status === 404 && sectionId === 'departments' && message?.startsWith('branch with id ')) {
    return { fields: { branchId: 'Chi nhánh đã chọn không còn khả dụng. Vui lòng chọn lại.' } }
  }
  if (error.status === 404 && sectionId === 'rooms' && message?.startsWith('department with id ')) {
    return { fields: { departmentId: 'Khoa đã chọn không còn khả dụng. Vui lòng chọn lại.' } }
  }
  if (error.status === 400 && error.details && typeof error.details === 'object') {
    const fields = validateForm(sectionId, values, needsParent)
    for (const sourceKey of Object.keys(error.details)) {
      const key = ({ branch_id: 'branchId', department_id: 'departmentId' })[sourceKey] ?? sourceKey
      if (Object.hasOwn(maxLength, key) || ['branchId', 'departmentId'].includes(key)) {
        fields[key] ??= 'Giá trị đã nhập chưa hợp lệ.'
      }
    }
    if (Object.keys(fields).length) return { fields }
  }
  return { error: requestMessage(error) }
}
