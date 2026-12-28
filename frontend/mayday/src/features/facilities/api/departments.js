import { apiRequest } from '../../../shared/api/http.js'

const path = '/departments'

function toRequestBody(values) {
  const body = {}
  if (values.name !== undefined) body.name = values.name
  if (values.description !== undefined) body.description = values.description
  if (values.branchId !== undefined) body.branch_id = values.branchId
  return body
}

export const departmentsApi = {
  list({ branchId, ...options } = {}) {
    const query = branchId == null ? '' : `?branch_id=${encodeURIComponent(branchId)}`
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
