const storageKey = 'mayday.auth.session'

function readClaims(token) {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')
    return JSON.parse(atob(payload))
  } catch {
    return null
  }
}

function isValidAdminToken(token) {
  if (typeof token !== 'string' || !token.trim()) return false
  const claims = readClaims(token)
  return Number.isFinite(claims?.exp) && claims.exp * 1000 > Date.now() &&
    String(claims.scope ?? '').split(/\s+/).includes('admin')
}

export function isAdminToken(token) {
  return String(readClaims(token)?.scope ?? '').split(/\s+/).includes('admin')
}

export function restoreSession() {
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey))
    if (isValidAdminToken(saved?.accessToken)) {
      return { accessToken: saved.accessToken, user: saved.user, isAdmin: true }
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
