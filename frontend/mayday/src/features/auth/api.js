import { ApiError, apiRequest } from '../../shared/api/http.js'

function readScope(token) {
  try {
    const claims = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(claims)).scope
  } catch {
    return null
  }
}

export async function signIn(phone, password) {
  const data = await apiRequest('/v1/auth/login', { method: 'POST', body: { phone, password } })
  if (typeof data?.token !== 'string' || !data.token.trim()) {
    throw new ApiError('Phản hồi đăng nhập thiếu token.')
  }

  const isAdmin = String(readScope(data.token) ?? '').split(/\s+/).includes('admin')
  if (!isAdmin) {
    throw new ApiError('Tài khoản chưa có quyền quản trị.', { status: 403, code: 'NON_ADMIN' })
  }

  return {
    accessToken: data.token,
    user: data.user_info,
    isAdmin,
  }
}
