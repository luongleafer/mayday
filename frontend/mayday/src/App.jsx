import { useCallback, useState } from 'react'
import { LoginPage } from './features/auth/LoginPage.jsx'
import { clearSession, restoreSession, saveSession } from './features/auth/session.js'
import { AppRouter } from './app/AppRouter.jsx'
import { navigate } from './app/navigation.js'
import { dashboardLink, getHomePath } from './app/permissions.js'
import { facilitySections } from './features/facilities/model/sections.js'
import './App.css'
import { accountApi } from './features/auth/accountApi.js'
import { notificationsApi } from './features/notifications/api/notifications.js'
import { getFcmStorageKey } from './features/notifications/model/notifications.js'
import { deleteRealFcmToken } from './shared/firebase/messaging.js'

function App() {
  const [auth, setAuth] = useState(() => ({ session: restoreSession() }))
  const expireSession = useCallback((accessToken) => {
    clearSession(accessToken)
    setAuth((current) => current.session?.accessToken === accessToken
      ? { session: null, notice: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.' }
      : current)
  }, [])

  function signIn(session) {
    saveSession(session)
    const home = getHomePath(session, facilitySections) || dashboardLink.path
    navigate(home)
    setAuth({ session })
  }

  async function signOut() {
    const currentSession = auth.session
    const accessToken = currentSession?.accessToken
    const fcmStorageKey = getFcmStorageKey(currentSession)
    let fcmToken
    try {
      fcmToken = localStorage.getItem(fcmStorageKey) || ''
    } catch {
      fcmToken = ''
    }
    if (fcmToken && accessToken) {
      await notificationsApi.unregisterDeviceToken({ fcmToken }, { accessToken }).catch(() => {})
    }
    await deleteRealFcmToken().catch(() => {})
    try {
      localStorage.removeItem(fcmStorageKey)
    } catch {
      // ignore storage restrictions
    }

    let notice
    try {
      await accountApi.logout({ accessToken })
    } catch (error) {
      if (error.status !== 401) {
        notice = 'Đã đăng xuất trên thiết bị này. Hệ thống chưa xác nhận thu hồi phiên đăng nhập trên máy chủ.'
      }
    }
    clearSession(accessToken)
    navigate('/')
    setAuth({ session: null, notice })
  }

  if (!auth.session) {
    return <LoginPage notice={auth.notice} onSignIn={signIn} />
  }

  return (
    <AppRouter
      session={auth.session}
      onExpired={expireSession}
      onSignOut={signOut}
    />
  )
}

export default App
