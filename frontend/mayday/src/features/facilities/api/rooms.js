import { apiRequest } from '../../../shared/api/http.js'

const path = '/rooms'

function toRequestBody(values) {
  const body = {}
  if (values.name !== undefined) body.name = values.name
  if (values.description !== undefined) body.description = values.description
  if (values.departmentId !== undefined) body.department_id = values.departmentId
  return body
}

export const roomsApi = {
  list({ departmentId, ...options } = {}) {
    const query = departmentId == null ? '' : `?department_id=${encodeURIComponent(departmentId)}`
    return apiRequest(`${path}${query}`, options)
  },
  detail(id, options) {
    return apiRequest(`${path}/${encodeURIComponent(id)}`, options)
  },
  create(values, options) {
    return apiRequest(path, {
      ...options,
      method: 'POST',
      body: toRequestBody(values),
    })
  },
  update(id, changes, options) {
    return apiRequest(`${path}/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      body: toRequestBody(changes),
    })
  },
  remove(id, options) {
    return apiRequest(`${path}/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
    })
  },
}
