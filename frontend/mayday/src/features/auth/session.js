const storageKey = 'mayday.auth.session'

function readClaims(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload))
  } catch {
    return null
  }
}

function isValidToken(token) {
  if (typeof token !== 'string' || !token.trim()) return false
  const claims = readClaims(token)
  return Number.isFinite(claims?.exp) && claims.exp * 1000 > Date.now()
}

export function sessionFromToken(accessToken, user) {
  const claims = readClaims(accessToken)
  const values = [claims?.scope, claims?.roles].flatMap((value) => Array.isArray(value) ? value : String(value ?? '').split(/\s+/))
  const roles = [...new Set(values.map((role) => String(role).replace(/^ROLE_/i, '').toLowerCase()).filter(Boolean))]
  const rawUserId = user?.user_id ?? user?.id ?? claims?.user_id ?? claims?.sub ?? null
  const userId = rawUserId !== null && rawUserId !== undefined && String(rawUserId).trim() !== '' ? String(rawUserId).trim() : null
  return { accessToken, user, userId, roles, isAdmin: roles.includes('admin') }
}

export function getRoleLabel(session) {
  const roles = session?.roles ?? []
  if (roles.includes('admin')) return 'Quản trị viên'
  if (roles.includes('doctor')) return 'Bác sĩ'
  if (roles.includes('receptionist')) return 'Lễ tân'
  if (roles.includes('patient')) return 'Bệnh nhân'
  return 'Tài khoản'
}

export function restoreSession() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey))
    if (isValidToken(saved?.accessToken)) {
      return sessionFromToken(saved.accessToken, saved.user)
    }
    localStorage.removeItem(storageKey)
  } catch {
    // Storage can be unavailable or contain stale data.
  }
  return null
}

export function saveSession(session) {
  try {
    localStorage.setItem(storageKey, JSON.stringify({
      accessToken: session.accessToken,
      user: session.user,
    }))
  } catch {
    // Login still works for this page when storage is unavailable.
  }
}

export function clearSession(accessToken) {
  try {
    if (accessToken) {
      let saved
      try {
        saved = JSON.parse(localStorage.getItem(storageKey))
      } catch {
        saved = null
      }
      if (saved?.accessToken && saved.accessToken !== accessToken) return
    }
    localStorage.removeItem(storageKey)
  } catch {
    // Storage may be unavailable.
  }
}
