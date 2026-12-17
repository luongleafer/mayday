import { useRef, useState } from 'react'
import cloud from '../../assets/login/cloud.png'
import userIcon from '../../assets/login/user.png'
import keyIcon from '../../assets/login/key.png'
import logo from '../../assets/login/logo.svg'
import { Modal } from '../../shared/ui/Modal.jsx'
import { MOCK_ADMIN_CREDENTIALS } from '../../shared/api/notifTmplMock.js'
import { signIn, signUp } from './api.js'
import './login.css'

function EyeToggle({ visible, disabled, onClick }) {
  return (
    <button
      className="login-password-toggle"
      type="button"
      disabled={disabled}
      aria-label={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
      aria-pressed={visible}
      onClick={onClick}
    >
      <svg
        viewBox="0 0 24 24"
        aria-hidden="true"
        fill="none"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      >
        {visible ? (
          <>
            <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" />
            <circle cx="12" cy="12" r="3" />
          </>
        ) : (
          <>
            <path d="M3 12s3.3-6 9-6 9 6 9 6-3.3 6-9 6-9-6-9-6Z" />
            <circle cx="12" cy="12" r="2.5" />
            <path d="m4 4 16 16" />
          </>
        )}
      </svg>
    </button>
  )
}

function ChevronDown() {
  return (
    <svg
      className="login-chevron"
      viewBox="0 0 24 24"
      aria-hidden="true"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.2"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d="m6 9 6 6 6-6" />
    </svg>
  )
}

export function LoginPage({ notice, onSignIn }) {
  const inFlight = useRef(false)
  const [mode, setMode] = useState('login') // 'login' | 'register'
  const [submission, setSubmission] = useState({ busy: false, error: '', info: '' })
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)
  const [prefillPhone, setPrefillPhone] = useState('')
  const [passwordReady, setPasswordReady] = useState(false)
  const [help, setHelp] = useState(null)

  const isRegister = mode === 'register'

  function switchMode(nextMode) {
    if (submission.busy) return
    setPasswordReady(false)
    setMode(nextMode)
    setSubmission({ busy: false, error: '', info: '' })
    setShowPassword(false)
    setShowConfirmPassword(false)
  }

  async function submitLogin(event) {
    event.preventDefault()
    if (inFlight.current) return
    const fields = new FormData(event.currentTarget)
    inFlight.current = true
    setSubmission({ busy: true, error: '', info: '' })
    try {
      const session = await signIn(String(fields.get('phone')).trim(), String(fields.get('password')))
      onSignIn(session)
    } catch (error) {
      const invalidCredentials = [401, 403].includes(error.status)
      setSubmission({
        busy: false,
        info: '',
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

  async function submitRegister(event) {
    event.preventDefault()
    if (inFlight.current) return
    const fields = new FormData(event.currentTarget)
    const fullName = String(fields.get('full_name') ?? '').trim()
    const phone = String(fields.get('phone') ?? '').trim()
    const gender = String(fields.get('gender') ?? '').trim()
    const password = String(fields.get('password') ?? '')
    const confirmPassword = String(fields.get('confirm_password') ?? '')

    if (!fullName || !phone || !password) {
      setSubmission({ busy: false, info: '', error: 'Vui lòng nhập đầy đủ họ tên, số điện thoại và mật khẩu.' })
      return
    }
    if (password.length < 6) {
      setSubmission({ busy: false, info: '', error: 'Mật khẩu phải có tối thiểu 6 ký tự.' })
      return
    }
    if (password !== confirmPassword) {
      setSubmission({ busy: false, info: '', error: 'Mật khẩu xác nhận không khớp.' })
      return
    }

    inFlight.current = true
    setSubmission({ busy: true, error: '', info: '' })
    try {
      await signUp({ fullName, phone, password, gender })
      setPrefillPhone(phone)
      setMode('login')
      setShowPassword(false)
      setShowConfirmPassword(false)
      setSubmission({
        busy: false,
        error: '',
        info: 'Đăng ký tài khoản thành công. Vui lòng đăng nhập để tiếp tục.',
      })
    } catch (error) {
      const code = String(error.code ?? '')
      let message = 'Đăng ký chưa thành công. Vui lòng thử lại.'
      if (code === '9996' || code === '3006') {
        message = 'Số điện thoại này đã được đăng ký trong hệ thống.'
      } else if (code === '1002') {
        message = 'Vui lòng điền đầy đủ thông tin bắt buộc.'
      } else if (error.status === 404) {
        message = 'Không tìm thấy API đăng ký. Vui lòng kiểm tra cấu hình backend.'
      } else if (error.message) {
        message = error.message
      }
      setSubmission({ busy: false, info: '', error: message })
    } finally {
      inFlight.current = false
    }
  }

  return (
    <main className={'login-page' + (isRegister ? ' is-register' : '')}>
      <aside className="login-welcome" aria-labelledby="login-welcome-title">
        <img className="login-cloud login-cloud-top" src={cloud} alt="" aria-hidden="true" />
        <img className="login-cloud login-cloud-bottom" src={cloud} alt="" aria-hidden="true" />
        <a className="login-brand" href="/" aria-label="DrMayDay — Trang chủ">
          <img src={logo} alt="" /> <span>DrMayDay</span>
        </a>
        <div className="login-welcome-copy">
          <h2 id="login-welcome-title">{isRegister ? 'Chào mừng trở lại!' : 'Xin chào!'}</h2>
          <p>
            {isRegister
              ? 'Để giữ kết nối với chúng tôi, vui lòng đăng nhập bằng thông tin cá nhân của bạn.'
              : 'Nhập thông tin cá nhân và bắt đầu hành trình cùng chúng tôi.'}
          </p>
          <button
            className="login-pill login-welcome-switch"
            type="button"
            disabled={submission.busy}
            onClick={() => switchMode(isRegister ? 'login' : 'register')}
          >
            {isRegister ? 'Đăng nhập' : 'Đăng ký'}
          </button>
        </div>
      </aside>

      <section className="login-content" aria-labelledby="login-title">
        <div className="login-form-container">
          <h1 id="login-title">{isRegister ? 'Tạo tài khoản' : 'Đăng nhập vào DrMayDay'}</h1>
          {notice && <p className="notice notice-warning login-notice" role="status">{notice}</p>}
          {submission.info && <p className="notice notice-info login-notice" role="status">{submission.info}</p>}

          {!isRegister ? (
            <form key="login-form" onSubmit={submitLogin} aria-busy={submission.busy}>
              <fieldset disabled={submission.busy}>
                <legend className="sr-only">Thông tin đăng nhập</legend>
                <div className="login-fields">
                  <div className="login-control">
                    <img className="login-field-icon" src={userIcon} alt="" />
                    <label className="sr-only" htmlFor="login-phone">Tên hoặc số điện thoại</label>
                    <input
                      id="login-phone"
                      name="phone"
                      type="text"
                      autoComplete="username"
                      placeholder="Tên hoặc số điện thoại"
                      defaultValue={prefillPhone}
                      required
                    />
                  </div>
                  <div className="login-control">
                    <img className="login-field-icon" src={keyIcon} alt="" />
                    <label className="sr-only" htmlFor="login-password">Mật khẩu</label>
                    <input
                      id="login-password"
                      name="password"
                      type={showPassword ? 'text' : 'password'}
                      autoComplete="current-password"
                      onChange={(event) => setPasswordReady(event.target.value.length >= 6)}
                      placeholder="Mật khẩu"
                      required
                    />
                    <EyeToggle
                      visible={showPassword}
                      disabled={submission.busy}
                      onClick={() => setShowPassword((visible) => !visible)}
                    />
                  </div>
                </div>
                {submission.error && <p className="notice notice-error login-error" role="alert">{submission.error}</p>}
                <button className="login-text-action login-forgot" type="button" onClick={() => setHelp('password')}>
                  Quên mật khẩu ?
                </button>
                <button className={'login-pill login-submit' + (passwordReady ? '' : ' is-muted')} type="submit">
                  {submission.busy ? 'Đang đăng nhập…' : 'Đăng nhập'}
                </button>
                <button
                  className="login-text-action"
                  type="button"
                  style={{ marginTop: 10, width: '100%', textAlign: 'center' }}
                  onClick={async () => {
                    if (inFlight.current) return
                    inFlight.current = true
                    setSubmission({ busy: true, error: '', info: '' })
                    try {
                      const session = await signIn(MOCK_ADMIN_CREDENTIALS.phone, MOCK_ADMIN_CREDENTIALS.password)
                      onSignIn(session)
                    } catch (error) {
                      setSubmission({ busy: false, info: '', error: error.message })
                    } finally {
                      inFlight.current = false
                    }
                  }}
                >
                  Dùng thử Admin — Test Thông báo &amp; Mẫu phiếu ({MOCK_ADMIN_CREDENTIALS.phone} / {MOCK_ADMIN_CREDENTIALS.password})
                </button>
              </fieldset>
            </form>
          ) : (
            <form key="register-form" onSubmit={submitRegister} aria-busy={submission.busy}>
              <fieldset disabled={submission.busy}>
                <legend className="sr-only">Thông tin đăng ký</legend>
                <div className="login-fields">
                  <div className="login-control">
                    <img className="login-field-icon" src={userIcon} alt="" />
                    <label className="sr-only" htmlFor="register-full-name">Họ và tên</label>
                    <input
                      id="register-full-name"
                      name="full_name"
                      type="text"
                      autoComplete="name"
                      placeholder="Họ và tên"
                      required
                    />
                  </div>
                  <div className="login-control">
                    <img className="login-field-icon" src={userIcon} alt="" />
                    <label className="sr-only" htmlFor="register-phone">Số điện thoại</label>
                    <input
                      id="register-phone"
                      name="phone"
                      type="tel"
                      inputMode="tel"
                      autoComplete="tel"
                      placeholder="Số điện thoại"
                      required
                    />
                  </div>
                  <div className="login-control">
                    <img className="login-field-icon" src={userIcon} alt="" />
                    <label className="sr-only" htmlFor="register-gender">Giới tính</label>
                    <select id="register-gender" name="gender" defaultValue="">
                      <option value="">Giới tính (không bắt buộc)</option>
                      <option value="male">Nam</option>
                      <option value="female">Nữ</option>
                      <option value="other">Khác</option>
                    </select>
                    <ChevronDown />
                  </div>
                  <div className="login-control">
                    <img className="login-field-icon" src={keyIcon} alt="" />
                    <label className="sr-only" htmlFor="register-password">Mật khẩu</label>
                    <input
                      id="register-password"
                      name="password"
                      type={showPassword ? 'text' : 'password'}
                      autoComplete="new-password"
                      placeholder="Mật khẩu (tối thiểu 6 ký tự)"
                      required
                    />
                    <EyeToggle
                      visible={showPassword}
                      disabled={submission.busy}
                      onClick={() => setShowPassword((visible) => !visible)}
                    />
                  </div>
                  <div className="login-control">
                    <img className="login-field-icon" src={keyIcon} alt="" />
                    <label className="sr-only" htmlFor="register-confirm-password">Xác nhận mật khẩu</label>
                    <input
                      id="register-confirm-password"
                      name="confirm_password"
                      type={showConfirmPassword ? 'text' : 'password'}
                      autoComplete="new-password"
                      placeholder="Xác nhận mật khẩu"
                      required
                    />
                    <EyeToggle
                      visible={showConfirmPassword}
                      disabled={submission.busy}
                      onClick={() => setShowConfirmPassword((visible) => !visible)}
                    />
                  </div>
                </div>
                {submission.error && <p className="notice notice-error login-error" role="alert">{submission.error}</p>}
                <button className="login-pill login-submit login-submit-register" type="submit">
                  {submission.busy ? 'Đang đăng ký…' : 'Đăng ký'}
                </button>
              </fieldset>
            </form>
          )}
        </div>
      </section>

      {help && (
        <Modal compact title="Quên mật khẩu" onDismiss={() => setHelp(null)}>
          <p>Khôi phục mật khẩu trực tuyến hiện chưa khả dụng. Vui lòng liên hệ cơ sở y tế để được hỗ trợ.</p>
        </Modal>
      )}
    </main>
  )
}
