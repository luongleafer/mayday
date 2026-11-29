import { ApiError, apiRequest } from '../../shared/api/http.js'
import { isAdminToken } from './session.js'

export async function signIn(phone, password) {
  const data = await apiRequest('/v1/auth/login', { method: 'POST', body: { phone, password } })
  if (typeof data?.token !== 'string' || !data.token.trim()) {
    throw new ApiError('Phản hồi đăng nhập thiếu token.')
  }

  const isAdmin = isAdminToken(data.token)
  if (!isAdmin) {
    throw new ApiError('Tài khoản chưa có quyền quản trị.', { status: 403, code: 'NON_ADMIN' })
  }

  return {
    accessToken: data.token,
    user: data.user_info,
    isAdmin,
  }
}
