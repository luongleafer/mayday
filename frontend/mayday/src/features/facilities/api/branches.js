import { apiRequest } from '../../../shared/api/http.js'

const path = '/branches'

export const branchesApi = {
  list(options) {
    return apiRequest(path, options)
  },
  detail(id, options) {
    return apiRequest(`${path}/${encodeURIComponent(id)}`, options)
  },
  create({ name, address, phone }, options) {
    return apiRequest(path, {
      ...options,
      method: 'POST',
      body: { name, address, phone },
    })
  },
  update(id, changes, options) {
    return apiRequest(`${path}/${encodeURIComponent(id)}`, {
      ...options,
      method: 'PUT',
      body: changes,
    })
  },
  remove(id, options) {
    return apiRequest(`${path}/${encodeURIComponent(id)}`, {
      ...options,
      method: 'DELETE',
    })
  },
}
