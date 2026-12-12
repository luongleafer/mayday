import { ApiError, apiRequest } from '../../shared/api/http.js'
import { sessionFromToken } from './session.js'

export async function signIn(phone, password) {
  const data = await apiRequest('/auth/login', { method: 'POST', body: { phone, password } })
  if (typeof data?.token !== 'string' || !data.token.trim()) {
    throw new ApiError('Phản hồi đăng nhập thiếu token.')
  }

  return sessionFromToken(data.token, data.user_info)
}

export async function signUp({ fullName, phone, password, gender }) {
  const body = {
    full_name: String(fullName ?? '').trim(),
    phone: String(phone ?? '').replace(/[\s.-]+/g, '').trim(),
    password: String(password ?? ''),
  }
  if (gender) body.gender = gender

  return apiRequest('/auth/signup', {
    method: 'POST',
    body,
    successCodes: ['1000', '1001'],
  })
}
