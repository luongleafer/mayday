import { useState } from 'react'
import { AppShell } from '../../app/AppShell.jsx'
import { RouteLink } from '../../app/RouteLink.jsx'
import { canAccess, getVisibleResourceGroups, notificationsLink, templatesLink } from '../../app/permissions.js'
import { Icon } from '../../shared/ui/Icon.jsx'
import { Card } from '../../shared/stageshow/parts/Card'
import { useFacilityRequest } from '../facilities/hooks/useFacilityRequest.js'
import { dashboardStats, loadDashboardStats } from './api.js'
import './dashboard.css'

const noop = () => {}

export function DashboardHome({ sections, session, onSignOut, onExpired = noop, statsLoader = loadDashboardStats, preview = false }) {
  const groups = getVisibleResourceGroups(session, sections)
  const mainGroups = groups.filter((group) => group.id !== 'system')
  const systemGroups = groups.filter((group) => group.id === 'system')
  const shortcuts = [
    ...mainGroups.map((group) => ({
      id: group.id,
      path: group.items[0].path,
      label: group.label,
      icon: group.icon,
      title: group.items.map((item) => item.label).join(' · '),
    })),
    ...(canAccess(session, 'templates:view') ? [templatesLink] : []),
    ...(canAccess(session, 'notifications:view') ? [notificationsLink] : []),
    ...systemGroups.map((group) => ({
      id: group.id,
      path: group.items[0].path,
      label: group.label,
      icon: group.icon,
      title: group.items.map((item) => item.label).join(' · '),
    })),
  ]
  const admin = session.roles?.includes('admin')
  const [version, setVersion] = useState(0)
  const request = useFacilityRequest(admin ? statsLoader : null, { version, accessToken: session.accessToken, onExpired })
  const loading = request.status === 'loading'
  const counts = request.data ?? {}
  return <AppShell sections={sections} session={session} onSignOut={onSignOut}>
    <div className="dashboard-page" aria-labelledby="dashboard-title">
      <nav className="breadcrumb" aria-label="Đường dẫn"><span>Không gian làm việc</span><span aria-hidden="true">›</span><strong>Tổng quan</strong></nav>
      <header className="overview-intro"><div><h1 id="dashboard-title">Tổng quan khám bệnh</h1><p>{admin ? 'Bệnh nhân, hồ sơ và cơ sở y tế trong hệ thống' : 'Hồ sơ khám bệnh và các chức năng theo dõi điều trị'}</p></div></header>
      <section className="overview-shortcuts" aria-labelledby="overview-modules-title"><h2 id="overview-modules-title">Truy cập nhanh</h2><div className="overview-shortcut-list">{shortcuts.map(item => <RouteLink key={item.id} to={item.path} title={item.title || item.label}><Icon name={item.icon} /><span>{item.label}</span><span aria-hidden="true">→</span></RouteLink>)}</div></section>
      {admin && <section aria-labelledby="overview-stats-title"><div className="overview-section-title"><div><h2 id="overview-stats-title">Thống kê hệ thống</h2><p>{preview ? 'Dữ liệu minh họa cho bản thiết kế' : 'Số lượng hiện có trong hệ thống'}</p></div><button className="overview-refresh" type="button" disabled={loading} onClick={() => setVersion(v => v + 1)}>{loading ? 'Đang tải…' : 'Làm mới số liệu'}</button></div>
        <div className="overview-metrics" aria-busy={loading}>{dashboardStats.map(item => {
          const stat = counts[item.id]
          const success = stat?.status === 'success'
          const caption = loading ? 'Đang tải số liệu' : success ? 'Đã ghi nhận trong hệ thống' : stat?.status === 'error' || request.status === 'error' ? 'Không tải được số liệu' : 'Chưa có thống kê'
          return <Card pad="large" className={`overview-metric overview-tone-${item.color}`} key={item.id} gap={18}>
            <div className="overview-metric-top"><span>{item.label}</span></div>
            <strong aria-label={`${item.label}: ${success ? stat.count : caption}`}>{success ? stat.count.toLocaleString('vi-VN') : '—'}</strong>
            <div className="overview-metric-bottom"><small>{caption}</small>{item.path && <RouteLink to={item.path} aria-label={`Mở ${item.label.toLowerCase()}`}><Icon name="next" /></RouteLink>}</div>
          </Card>
        })}</div>
      </section>}
      <footer className="overview-footnote"><Icon name="info" /><span>{admin ? 'Các số liệu chưa khả dụng hiển thị dấu —. Bạn có thể làm mới để tải lại số lượng.' : 'Các chức năng hiển thị theo quyền truy cập của tài khoản.'}</span></footer>
    </div>
  </AppShell>
}
