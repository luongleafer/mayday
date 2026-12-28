import { useCallback, useState } from 'react'
import { LoginPage } from './features/auth/LoginPage.jsx'
import { clearSession, restoreSession, saveSession } from './features/auth/session.js'
import { AppRouter } from './app/AppRouter.jsx'
import './App.css'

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
    <AppRouter
      session={auth.session}
      onExpired={expireSession}
      onSignOut={signOut}
    />
  )
}

export default App
