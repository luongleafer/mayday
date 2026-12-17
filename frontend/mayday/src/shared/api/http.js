import { handleNotifTmplMockRequest, isMockDemoLogin, isMockDemoToken } from './notifTmplMock.js'

const defaultBaseUrl = '/api'

function baseUrl() {
  return (import.meta.env?.VITE_API_BASE_URL?.trim() || defaultBaseUrl).replace(/\/+$/, '')
}

export class ApiError extends Error {
  constructor(message, { status, code, details } = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.details = details
  }
}

export async function apiRequest(path, { method = 'GET', body, headers, signal, accessToken, successCodes = ['1000'], returnEnvelope = false } = {}) {
  if (isMockDemoLogin(path, method, body) || isMockDemoToken(accessToken)) {
    return handleNotifTmplMockRequest(path, { method, body, returnEnvelope })
  }

  const response = await fetch(`${baseUrl()}${path}`, {
    method,
    signal,
    headers: {
      Accept: 'application/json',
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
      ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}),
      ...headers,
    },
    ...(body === undefined ? {} : { body: JSON.stringify(body) }),
  })

  let payload
  try {
    payload = await response.json()
  } catch {
    payload = null
  }

  if (!response.ok) {
    const message = response.status === 401
      ? 'Cần đăng nhập để truy cập API.'
      : 'Không thể hoàn tất yêu cầu.'
    throw new ApiError(payload?.message || message, {
      status: response.status,
      code: payload?.code,
      details: payload?.data,
    })
  }

  if (!payload || !successCodes.includes(payload.code)) {
    throw new ApiError(payload?.message || 'Phản hồi API không hợp lệ.', {
      status: response.status,
      code: payload?.code,
      details: payload?.data,
    })
  }

  return returnEnvelope ? payload : payload.data
}
