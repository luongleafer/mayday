import { apiRequest } from '../../shared/api/http.js'

export const accountApi = {
  profile: (options) => apiRequest('/v1/profile', options),
  saveProfile: (body, options) => apiRequest('/v1/profile', { ...options, method: 'PUT', body }),
  changePassword: (body, options) => apiRequest('/v1/auth/change-password', { ...options, method: 'POST', body }),
  logout: (options) => apiRequest('/v1/auth/logout', { ...options, method: 'POST' }),
}
