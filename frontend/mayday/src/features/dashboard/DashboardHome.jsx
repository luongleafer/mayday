import { useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { getVisibleResourceGroups } from '../../app/permissions.js'
import { Icon } from '../../shared/ui/Icon.jsx'
import { Card } from '../../shared/stageshow/parts/Card'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { dashboardStats, loadDashboardStats } from './api.js'
import './dashboard.css'

const noop = () => {}
function firstName(session) {
  const name = session.user?.full_name?.trim()
  const last = name?.split(/\s+/).at(-1)
  return name && /^\d+$/.test(last) ? name : last || 'bạn'
}

export function DashboardHome({ sections, session, onSignOut, onExpired = noop, statsLoader = loadDashboardStats, preview = false }) {
  const groups = getVisibleResourceGroups(session, sections)
  const admin = session.roles?.includes('admin')
  const [version, setVersion] = useState(0)
  const request = useFacilityRequest(admin ? statsLoader : null, { version, accessToken: session.accessToken, onExpired })
  const loading = request.status === 'loading'
  const counts = request.data ?? {}
  return <AppShell sections={sections} session={session} onSignOut={onSignOut}>
    <div className="dashboard-page" aria-labelledby="dashboard-title">
      <div className="overview-breadcrumb">Không gian làm việc <span>/</span> <b>Tổng quan</b></div>
      <header className="overview-intro"><div><p className="overview-kicker">DRMAYDAY · KHÔNG GIAN LÀM VIỆC</p><h1 id="dashboard-title">Chào {firstName(session)}, một ngày tốt lành.</h1><p>{admin ? 'Nắm bắt quy mô bệnh nhân, hồ sơ và cơ sở y tế của bạn.' : 'Chọn chức năng để tiếp tục công việc và theo dõi điều trị.'}</p></div><span className="overview-role">{admin ? 'Quản trị viên' : 'Tài khoản của bạn'}</span></header>
      {admin && <section aria-labelledby="overview-stats-title"><div className="overview-section-title"><div><h2 id="overview-stats-title">Thống kê hệ thống</h2><p>{preview ? 'Dữ liệu minh họa cho bản thiết kế' : 'Số lượng hiện có trong hệ thống'}</p></div><button className="overview-refresh" type="button" disabled={loading} onClick={() => setVersion(v => v + 1)}>{loading ? 'Đang tải…' : 'Làm mới số liệu'}</button></div>
        <div className="overview-metrics" aria-busy={loading}>{dashboardStats.map(item => {
          const stat = counts[item.id]
          const success = stat?.status === 'success'
          const caption = loading ? 'Đang tải số liệu' : success ? 'Đã ghi nhận trong hệ thống' : stat?.status === 'error' || request.status === 'error' ? 'Không tải được số liệu' : 'Chưa có thống kê'
          return <Card pad="large" className={`overview-metric overview-tone-${item.color}`} key={item.id} gap={18}>
            <div className="overview-metric-top"><span>{item.label}</span><span className="overview-metric-icon"><Icon name={item.icon} /></span></div>
            <strong aria-label={`${item.label}: ${success ? stat.count : caption}`}>{success ? stat.count.toLocaleString('vi-VN') : '—'}</strong>
            <div className="overview-metric-bottom"><small>{caption}</small>{item.path && <RouteLink to={item.path} aria-label={`Mở ${item.label.toLowerCase()}`}><Icon name="next" /></RouteLink>}</div>
          </Card>
        })}</div>
      </section>}
      <section className="overview-modules" aria-labelledby="overview-modules-title"><div className="overview-section-title"><div><h2 id="overview-modules-title">Truy cập nhanh</h2><p>Các chức năng dành cho tài khoản của bạn</p></div><span>{groups.length} nhóm chức năng</span></div><div className="overview-module-grid">{groups.map(group => <Card pad="large" className="overview-module" key={group.id} gap={18}><div className="overview-module-title"><span><Icon name={group.icon} /></span><h3>{group.label}</h3></div><div>{group.items.map(item => <RouteLink to={item.path} key={item.id}>{item.label}<span aria-hidden="true">→</span></RouteLink>)}</div></Card>)}</div></section>
      <footer className="overview-footnote"><Icon name="info" /><span>{admin ? 'Các số liệu chưa khả dụng hiển thị dấu —. Bạn có thể làm mới để tải lại số lượng.' : 'Các chức năng hiển thị theo quyền truy cập của tài khoản.'}</span></footer>
    </div>
  </AppShell>
}
