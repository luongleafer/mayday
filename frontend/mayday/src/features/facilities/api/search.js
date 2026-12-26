import { apiRequest } from '../../../shared/api/http.js'

export function searchFacilities(query, options) {
  const params = new URLSearchParams({ q: query, limit: '8' })
  return apiRequest('/v1/search/facilities?' + params, options)
}
