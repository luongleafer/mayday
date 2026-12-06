import { ApiError, apiRequest } from '../../shared/api/http.js'
import { sessionFromToken } from './session.js'

export async function signIn(phone, password) {
  const data = await apiRequest('/auth/login', { method: 'POST', body: { phone, password } })
  if (typeof data?.token !== 'string' || !data.token.trim()) {
    throw new ApiError('Phản hồi đăng nhập thiếu token.')
  }

  return sessionFromToken(data.token, data.user_info)
}
