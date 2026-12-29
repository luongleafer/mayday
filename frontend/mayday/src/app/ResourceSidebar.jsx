// Lucian UX/UI Prompt #040 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#040
import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { RouteLink } from './RouteLink.jsx'
import { canAccess, dashboardLink, getVisibleResourceGroups, notificationsLink, templatesLink } from './permissions.js'
import { Icon } from '../shared/ui/Icon.jsx'
import './sidebar.css'

export function ResourceSidebar({ sections, activeSectionId, pathname, session, collapsed = false, onToggle, unreadNotifications = 0 }) {
  const root = useRef(null)
  const toggle = useRef(null)
  const flyout = useRef(null)
  const triggers = useRef({})
  const groups = getVisibleResourceGroups(session, sections)
  const activeGroupId = groups.find(group => group.items.some(item => item.id === activeSectionId || item.path === pathname))?.id
  const [selection, setSelection] = useState(null)
  const openGroup = selection?.pathname === pathname && selection.collapsed === collapsed
    ? selection.group : collapsed ? null : activeGroupId
  const flyoutGroup = collapsed ? groups.find(group => group.id === openGroup) : null

  useEffect(() => {
    if (!collapsed || !openGroup || !flyout.current) return
    flyout.current.querySelector('a')?.focus({ preventScroll: true })
    function outside(event) {
      if (!root.current?.contains(event.target) && !flyout.current?.contains(event.target)) setSelection(null)
    }
    function dismiss() { setSelection(null) }
    function escape(event) {
      if (event.key !== 'Escape') return
      event.preventDefault()
      setSelection(null)
      triggers.current[openGroup]?.focus({ preventScroll: true })
    }
    document.addEventListener('pointerdown', outside)
    document.addEventListener('focusin', outside)
    document.addEventListener('keydown', escape)
    document.addEventListener('scroll', dismiss, true)
    window.addEventListener('resize', dismiss)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('focusin', outside)
      document.removeEventListener('keydown', escape)
      document.removeEventListener('scroll', dismiss, true)
      window.removeEventListener('resize', dismiss)
    }
  }, [collapsed, openGroup])

  function toggleSidebar() {
    setSelection(null)
    onToggle?.()
  }

  function keyboardNavigation(event) {
    if (!['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) return
    const items = [...event.currentTarget.querySelectorAll('a, button')].filter(node => !node.closest('[hidden]'))
    const index = items.indexOf(document.activeElement)
    const next = event.key === 'Home' ? 0 : event.key === 'End' ? items.length - 1 : index + (event.key === 'ArrowDown' ? 1 : -1)
    if (items[next]) { event.preventDefault(); items[next].focus({ preventScroll: true }) }
  }

  function item(link, child = false, index = 0) {
    const active = child ? activeSectionId === link.id || pathname === link.path
      : activeSectionId === link.id || pathname === link.path || pathname.startsWith(link.path + '/')
    const badgeCount = link.id === notificationsLink.id ? Number(unreadNotifications) || 0 : 0
    return <li key={link.id}><RouteLink className={'u040-it' + (child ? ' is-child' : '')}
      style={{ '--i': index }} to={link.path} title={link.label} aria-label={link.label}
      aria-current={active ? 'page' : undefined} onClick={() => setSelection(null)}>
      <Icon name={link.icon} /><span className="u040-label">{link.label}</span>
      {badgeCount > 0 && (
        <span className="sidebar-notif-badge" aria-label={`${badgeCount} thông báo chưa đọc`}>
          {badgeCount}
        </span>
      )}
    </RouteLink></li>
  }

  function groupItem(group, groupIndex) {
    const expanded = openGroup === group.id
    const active = group.items.some(link => activeSectionId === link.id || pathname === link.path)
    const listId = 'resource-group-' + group.id
    return <li key={group.id}>
      <button ref={node => { triggers.current[group.id] = node }} type="button"
        className={'u040-it u040-group-trigger' + (expanded ? ' is-expanded' : '') + (active ? ' has-active-child' : '')}
        style={{ '--i': 0 }} title={group.label} aria-label={group.label}
        aria-current={active && !expanded ? 'page' : undefined} aria-expanded={expanded}
        aria-controls={!collapsed || expanded ? listId : undefined}
        onClick={event => {
          const anchor = event.currentTarget.getBoundingClientRect()
          const width = Math.min(264, window.innerWidth - 24)
          const height = Math.min(group.items.length * 44 + 58, window.innerHeight - 24)
          setSelection({ pathname, collapsed, group: expanded ? null : group.id,
            left: Math.max(12, Math.min(anchor.right + 12, window.innerWidth - width - 12)),
            top: Math.max(12, Math.min(anchor.top, window.innerHeight - height - 12)), width })
        }}>
        <Icon name={group.icon} /><span className="u040-label">{group.label}</span>
        <span className="u040-group-arrow" aria-hidden="true">›</span>
      </button>
      {!collapsed && <ul id={listId} className="u040-nav u040-children" hidden={!expanded}>
        {group.items.map((link, index) => item(link, true, groupIndex + index + 1))}
      </ul>}
    </li>
  }

  return <>
    <div ref={root} className={'ux u040 ' + (collapsed ? 'is-collapsed' : 'is-wide')}
      onKeyDown={event => {
        if (event.key === 'Escape' && !collapsed && window.matchMedia('(max-width: 700px)').matches) {
          toggleSidebar()
          toggle.current?.focus({ preventScroll: true })
        }
      }}>
      <aside className="u040-rail" aria-label="Điều hướng chính">
        <div className="u040-topbar">
          <button ref={toggle} type="button" className="u040-tog"
            aria-label={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'}
            title={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'}
            aria-expanded={!collapsed} aria-controls="resource-navigation" onClick={toggleSidebar}>
            <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 6h16M4 12h16M4 18h16" /></svg>
          </button>
          <span className="u040-section-title">Điều hướng</span>
        </div>
        <ul className="u040-nav" id="resource-navigation" onKeyDown={keyboardNavigation}>
          {canAccess(session, 'dashboard:view') && item(dashboardLink)}
          {groups.filter(group => group.id !== 'system').map(groupItem)}
          {canAccess(session, 'templates:view') && item(templatesLink)}
          {canAccess(session, 'notifications:view') && item(notificationsLink)}
          {groups.filter(group => group.id === 'system').map(groupItem)}
        </ul>
        <div className="u040-footer" aria-label="DrMayDay — Thông tin ứng dụng" title="DrMayDay · v1.0">
          <span className="u040-footer-mark"><Icon name="brand-mark" /></span>
          <span className="u040-footer-copy">
            <b>DrMayDay</b>
            <small>Hệ thống quản lý khám bệnh</small>
          </span>
        </div>
      </aside>
    </div>
    {!collapsed && createPortal(<button className="u040-backdrop" type="button" tabIndex={-1}
      aria-label="Đóng thanh điều hướng" onClick={toggleSidebar} />, document.body)}
    {flyoutGroup && createPortal(
      <nav ref={flyout} id={'resource-group-' + flyoutGroup.id} className="u040-flyout"
        aria-label={flyoutGroup.label} style={{ left: selection.left, top: selection.top, width: selection.width }}
        onKeyDown={keyboardNavigation}>
        <strong>{flyoutGroup.label}</strong>
        <ul>{flyoutGroup.items.map(link => <li key={link.id}>
          <RouteLink to={link.path} className="u040-flyout-link" onClick={() => setSelection(null)}
            aria-current={activeSectionId === link.id || pathname === link.path ? 'page' : undefined}>
            <Icon name={link.icon} /><span>{link.label}</span>
          </RouteLink>
        </li>)}</ul>
      </nav>, document.body,
    )}
  </>
}
