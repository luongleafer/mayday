import { useRef, useState } from 'react'
import hospitalImage from '../../assets/hospital-login.webp'
import { Icon } from '../../shared/ui/Icon.jsx'
import { signIn } from './api.js'

export function LoginPage({ notice, onSignIn }) {
  const inFlight = useRef(false)
  const [submission, setSubmission] = useState({ busy: false, error: '' })
  const [showPassword, setShowPassword] = useState(false)

  async function submit(event) {
    event.preventDefault()
    if (inFlight.current) return
    const fields = new FormData(event.currentTarget)
    inFlight.current = true
    setSubmission({ busy: true, error: '' })
    try {
      const session = await signIn(String(fields.get('phone')).trim(), String(fields.get('password')))
      onSignIn(session)
    } catch (error) {
      const invalidCredentials = [401, 403, 404].includes(error.status)
      setSubmission({
        busy: false,
        error: error.code === 'NON_ADMIN'
          ? 'Tài khoản này chưa có quyền quản trị.'
          : invalidCredentials
          ? 'Số điện thoại hoặc mật khẩu chưa đúng.'
          : 'Đăng nhập chưa thành công. Vui lòng thử lại.',
      })
    } finally {
      inFlight.current = false
    }
  }

  return (
    <main className="sign-in">
      <section className="sign-in-card" aria-labelledby="sign-in-title">
        <aside className="sign-in-visual" aria-label="DrMayDay">
          <img className="sign-in-image" src={hospitalImage} alt="" />
          <div className="sign-in-visual-content">
            <span className="sign-in-visual-brand"><Icon name="brand-mark" /> DrMayDay</span>
            <div className="sign-in-welcome">
              <h2>Chào mừng<br />trở lại</h2>
            </div>
          </div>
        </aside>
        <div className="sign-in-content">
          <div className="sign-in-content-inner">
            <h1 id="sign-in-title">Đăng nhập</h1>
            <p className="sign-in-subtitle">Nhập thông tin tài khoản của bạn</p>
            {notice && <p className="notice notice-warning" role="status">{notice}</p>}
            <form onSubmit={submit}>
              <fieldset disabled={submission.busy}>
                <div className="field">
                  <label htmlFor="sign-in-phone">Số điện thoại</label>
                  <span className="sign-in-input-wrap">
                    <Icon name="phone" />
                    <input className="text-input" id="sign-in-phone" name="phone" type="tel"
                      inputMode="tel" autoComplete="username" placeholder="Nhập số điện thoại" required />
                  </span>
                </div>
                <div className="field">
                  <label htmlFor="sign-in-password">Mật khẩu</label>
                  <span className="sign-in-input-wrap">
                    <Icon name="lock" />
                    <input className="text-input" id="sign-in-password" name="password"
                      type={showPassword ? 'text' : 'password'} autoComplete="current-password"
                      placeholder="Nhập mật khẩu" required />
                    <button className="sign-in-password-toggle" type="button" disabled={submission.busy}
                      aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                      aria-pressed={showPassword}
                      onClick={() => setShowPassword((visible) => !visible)}>
                      {showPassword ? 'Ẩn' : 'Hiện'}
                    </button>
                  </span>
                </div>
                {submission.error && <p className="notice notice-error" role="alert">{submission.error}</p>}
                <button className="button button-primary sign-in-submit" type="submit">
                  {submission.busy ? 'Đang đăng nhập…' : 'Đăng nhập'}
                </button>
              </fieldset>
            </form>
          </div>
        </div>
      </section>
    </main>
  )
}
