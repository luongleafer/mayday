import { useRef, useState } from 'react'
import cloud from '../../assets/login/cloud.png'
import userIcon from '../../assets/login/user.png'
import keyIcon from '../../assets/login/key.png'
import logo from '../../assets/login/logo.svg'
import { Modal } from '../../shared/ui/Modal.jsx'
import { signIn } from './api.js'
import './login.css'

export function LoginPage({ notice, onSignIn }) {
  const inFlight = useRef(false)
  const [submission, setSubmission] = useState({ busy: false, error: '' })
  const [showPassword, setShowPassword] = useState(false)
  const [help, setHelp] = useState(null)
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
      const invalidCredentials = [401, 403].includes(error.status)
      setSubmission({
        busy: false,
        error: invalidCredentials
          ? 'Số điện thoại hoặc mật khẩu chưa đúng.'
          : error.status === 404
            ? 'Không tìm thấy API đăng nhập. Vui lòng kiểm tra cấu hình backend.'
          : 'Đăng nhập chưa thành công. Vui lòng thử lại.',
      })
    } finally {
      inFlight.current = false
    }
  }

  return (
    <main className="login-page">
      <aside className="login-welcome" aria-labelledby="login-welcome-title">
        <img className="login-cloud login-cloud-top" src={cloud} alt="" aria-hidden="true" />
        <img className="login-cloud login-cloud-bottom" src={cloud} alt="" aria-hidden="true" />
        <a className="login-brand" href="/" aria-label="DrMayDay — Trang chủ">
          <img src={logo} alt="" /> <span>DrMayDay</span>
        </a>
        <div className="login-welcome-copy">
          <h2 id="login-welcome-title">Xin chào!</h2>
          <p>Nhập thông tin cá nhân và bắt đầu hành trình cùng chúng tôi.</p>
        </div>
      </aside>
      <section className="login-content" aria-labelledby="login-title">
        <div className="login-form-container">
          <h1 id="login-title">Đăng nhập vào DrMayDay</h1>
          {notice && <p className="notice notice-warning" role="status">{notice}</p>}
          <form onSubmit={submit} aria-busy={submission.busy}>
            <fieldset disabled={submission.busy}>
              <legend className="sr-only">Thông tin đăng nhập</legend>
              <div className="login-fields">
                <div className="login-control">
                  <img className="login-field-icon" src={userIcon} alt="" />
                  <label className="sr-only" htmlFor="login-phone">Tên hoặc số điện thoại</label>
                  <input id="login-phone" name="phone" type="text" autoComplete="username" placeholder="Tên hoặc số điện thoại" required />
                </div>
                <div className="login-control">
                  <img className="login-field-icon" src={keyIcon} alt="" />
                  <label className="sr-only" htmlFor="login-password">Mật khẩu</label>
                  <input id="login-password" name="password" type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password" placeholder="Mật khẩu" required />
                  <button className="login-password-toggle" type="button" disabled={submission.busy}
                    aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    aria-pressed={showPassword}
                    onClick={() => setShowPassword((visible) => !visible)}>
                    <svg viewBox="0 0 24 24" aria-hidden="true" fill="none" stroke="currentColor"
                      strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">
                      {showPassword
                        ? <><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" /></>
                        : <><path d="M3 12s3.3-6 9-6 9 6 9 6-3.3 6-9 6-9-6-9-6Z" /><circle cx="12" cy="12" r="2.5" /><path d="m4 4 16 16" /></>}
                    </svg>
                  </button>
                </div>
              </div>
              {submission.error && <p className="notice notice-error login-error" role="alert">{submission.error}</p>}
              <button className="login-text-action login-forgot" type="button" onClick={() => setHelp('password')}>Quên mật khẩu ?</button>
              <button className="login-pill login-submit" type="submit">{submission.busy ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
            </fieldset>
          </form>
        </div>
      </section>
      {help && <Modal compact title="Quên mật khẩu" onDismiss={() => setHelp(null)}>
        <p>Khôi phục mật khẩu trực tuyến hiện chưa khả dụng. Vui lòng liên hệ cơ sở y tế để được hỗ trợ.</p>
      </Modal>}
    </main>
  )
}
