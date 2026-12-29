import { NumberInput } from '../../shared/ui/NumberInput.jsx'
import { useEffect, useRef, useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { accountApi } from './accountApi.js'
import './account.css'

const fields = [
  ['full_name', 'Họ và tên'], ['year_of_birth', 'Năm sinh', 'number'],
  ['career', 'Nghề nghiệp'], ['ethnic', 'Dân tộc'],
  ['hamlet_address', 'Số nhà, thôn, phố'], ['commune_address', 'Xã, phường'],
  ['city_address', 'Tỉnh, thành phố'],
  ['health_insurance_number', 'Số thẻ bảo hiểm y tế'],
  ['health_insurance_validate', 'Bảo hiểm có giá trị đến', 'date'],
  ['next_of_kin_name', 'Họ tên, địa chỉ người liên hệ'], ['next_of_kin_phone', 'Số điện thoại người liên hệ', 'tel'],
]

export function AccountPage({ session, sections, onSignOut, onExpired, password = false }) {
  const [profile, setProfile] = useState(null)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [busy, setBusy] = useState(false)
  const [version, setVersion] = useState(0)
  const lock = useRef(false)
  useEffect(() => {
    if (password) return
    const controller = new AbortController()
    accountApi.profile({ accessToken: session.accessToken, signal: controller.signal })
      .then(setProfile).catch(failure => {
        if (controller.signal.aborted) return
        if (failure.status === 401) onExpired(session.accessToken)
        else setError(failure.message || 'Không tải được thông tin cá nhân.')
      })
    return () => controller.abort()
  }, [password, session.accessToken, onExpired, version])

  async function submit(event) {
    event.preventDefault()
    if (lock.current) return
    const form = event.currentTarget
    const values = Object.fromEntries(new FormData(form))
    setError(''); setNotice('')
    if (password && values.new_password !== values.confirm_password) {
      setError('Mật khẩu xác nhận chưa khớp.'); return
    }
    if (password && values.old_password === values.new_password) {
      setError('Vui lòng chọn mật khẩu khác mật khẩu hiện tại.'); return
    }
    lock.current = true; setBusy(true)
    try {
      const options = { accessToken: session.accessToken }
      if (password) {
        await accountApi.changePassword(values, options)
        form.reset()
        setNotice('Đã đổi mật khẩu.')
      } else {
        const body = Object.fromEntries(Object.entries(values)
          .filter(([key, value]) => String(value).trim() !== String(profile[key] ?? '').trim())
          .map(([key, value]) => [key, key === 'year_of_birth' && value !== '' ? Number(value) : String(value).trim()]))
        if (!Object.keys(body).length) { setNotice('Thông tin chưa có thay đổi.'); return }
        setProfile(await accountApi.saveProfile(body, options))
        setNotice('Đã lưu thông tin cá nhân.')
      }
    } catch (failure) {
      if (failure.status === 401) onExpired(session.accessToken)
      else setError(failure.code === '9995' ? 'Mật khẩu hiện tại không đúng.' : failure.message || 'Không lưu được thay đổi.')
    } finally { lock.current = false; setBusy(false) }
  }

  return <AppShell session={session} sections={sections} onSignOut={onSignOut}>
    <section className="account-page">
      <header><p>TÀI KHOẢN</p><h1>{password ? 'Đổi mật khẩu' : 'Thông tin cá nhân'}</h1>
        <p>{password ? 'Dùng mật khẩu riêng để bảo vệ tài khoản của bạn.' : 'Cập nhật thông tin phục vụ việc khám và liên hệ.'}</p></header>
      <nav className="account-tabs" aria-label="Cài đặt tài khoản">
        {session.roles.includes('patient') && <RouteLink to="/account/profile" aria-current={!password ? 'page' : undefined}>Thông tin cá nhân</RouteLink>}
        <RouteLink to="/account/password" aria-current={password ? 'page' : undefined}>Đổi mật khẩu</RouteLink>
      </nav>
      {error && <div role="alert">{error}{!password && !profile && <button type="button" className="button" onClick={() => { setError(''); setVersion(v => v + 1) }}>Thử lại</button>}</div>}
      {notice && <p role="status">{notice}</p>}
      {!password && !profile && !error && <p role="status">Đang tải thông tin…</p>}
      {(password || profile) && <form key={password ? 'password' : JSON.stringify(profile)} onSubmit={submit} className="account-card">
        <fieldset disabled={busy} className="account-fields">
          {password ? <>{[['old_password', 'Mật khẩu hiện tại', 'current-password'], ['new_password', 'Mật khẩu mới', 'new-password'], ['confirm_password', 'Xác nhận mật khẩu mới', 'new-password']].map(([name, label, autoComplete]) =>
            <label key={name}>{label}<input className="text-input" name={name} type="password" autoComplete={autoComplete} required /></label>)}</>
            : <>
              <label>Số điện thoại<input className="text-input" value={profile.phone || ''} readOnly /><small>Số điện thoại đăng nhập không thể thay đổi tại đây.</small></label>
              <label>Giới tính<select className="text-input" name="gender" defaultValue={profile.gender || ''}><option value="">Chưa cập nhật</option><option value="Nam">Nam</option><option value="Nu">Nữ</option></select></label>
              {!profile.year_of_birth && <label>Ngày sinh<input className="text-input" name="date_of_birth" type="date" min="1900-01-01" max={new Date().toISOString().slice(0, 10)} /></label>}
              {fields.filter(([name]) => name !== 'year_of_birth' || profile.year_of_birth).map(([name, label, type = 'text']) => <label key={name}>{label}<NumberInput className="text-input" name={name} type={type} defaultValue={profile[name] ?? ''} required={name === 'full_name'} min={type === 'number' ? 1900 : undefined} max={type === 'number' ? new Date().getFullYear() : undefined} /></label>)}
            </>}
        </fieldset>
        <div className="account-footer"><button className="button button-primary" disabled={busy}>{busy ? 'Đang lưu…' : password ? 'Đổi mật khẩu' : 'Lưu thay đổi'}</button></div>
      </form>}
    </section>
  </AppShell>
}
