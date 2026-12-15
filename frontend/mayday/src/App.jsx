import { lazy, useCallback, useState } from 'react'

import { clearSession, restoreSession, saveSession } from './features/auth/session.js'
import { FacilityWorkspace } from './features/facilities/FacilityWorkspace.jsx'
import './App.css'

const LoginPage = lazy(() => import('./features/auth/LoginPage.jsx').then(module => ({ default: module.LoginPage })))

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
    setAuth({ session })
  }

  function signOut() {
    clearSession()
    setAuth({ session: null })
  }

  if (!auth.session) {
    return <LoginPage notice={auth.notice} onSignIn={signIn} />
  }

  return (
    <FacilityWorkspace
      session={auth.session}
      onExpired={expireSession}
      onSignOut={signOut}
    />
  )
}

export default App
