import { useCallback, useState } from 'react'
import { LoginPage } from './features/auth/LoginPage.jsx'
import { FacilityWorkspace } from './features/facilities/FacilityWorkspace.jsx'
import './App.css'

function App() {
  const [auth, setAuth] = useState({ session: null })
  const expireSession = useCallback((accessToken) => {
    setAuth((current) => current.session?.accessToken === accessToken
      ? { session: null, notice: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.' }
      : current)
  }, [])

  if (!auth.session) {
    return <LoginPage notice={auth.notice} onSignIn={(session) => setAuth({ session })} />
  }

  return (
    <FacilityWorkspace
      session={auth.session}
      onExpired={expireSession}
      onSignOut={() => setAuth({ session: null })}
    />
  )
}

export default App
