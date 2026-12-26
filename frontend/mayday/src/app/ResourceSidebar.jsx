// Lucian UX/UI Prompt #040 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#040
import { useEffect, useRef, useState } from 'react'
import { RouteLink } from './RouteLink.jsx'
import { canAccess, dashboardLink, getVisibleResourceGroups, notificationsLink, templatesLink } from './permissions.js'
import { Icon } from '../shared/ui/Icon.jsx'
import './sidebar.css'

export function ResourceSidebar({ sections, activeSectionId, pathname, session }) {
  const nav = useRef(null)
  const groups = getVisibleResourceGroups(session, sections)
  const activeGroupId = groups.find((group) => group.items.some((item) => item.id === activeSectionId || item.path === pathname))?.id
  const [selection, setSelection] = useState(null)
  const openGroup = selection?.pathname === pathname ? selection.group : activeGroupId

  useEffect(() => {
    setSelection(null)
  }, [pathname])

  function item(link, child = false, index = 0) {
    const active = child
      ? activeSectionId === link.id || pathname === link.path
      : activeSectionId === link.id || pathname === link.path || pathname.startsWith(link.path + '/')
    return <li key={link.id}><RouteLink className={'u040-it' + (child ? ' is-child' : '')}
      style={{ '--i': index }} to={link.path} title={link.label} aria-label={link.label} aria-current={active ? 'page' : undefined}>
      <Icon name={link.icon} /><span className="u040-label">{link.label}</span>
    </RouteLink></li>
  }

  return <div className="ux u040 is-wide">
    <aside className="u040-rail" aria-label="Điều hướng chính">
      <RouteLink to={dashboardLink.path} className="u040-top" aria-label="DrMayDay — Tổng quan"><span className="u040-logo"><Icon name="brand-mark" /></span><b className="u040-name">DrMayDay</b></RouteLink>
      <ul className="u040-nav" id="resource-navigation" ref={nav} onKeyDown={(event) => {
        if (!['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) return
        const items = [...nav.current.querySelectorAll('a, button')].filter((node) => !node.closest('[hidden]'))
        const index = items.indexOf(document.activeElement)
        const next = event.key === 'Home' ? 0 : event.key === 'End' ? items.length - 1 : index + (event.key === 'ArrowDown' ? 1 : -1)
        if (items[next]) { event.preventDefault(); items[next].focus() }
      }}>
        {canAccess(session, 'dashboard:view') && item(dashboardLink)}
        {groups.filter((group) => group.id !== 'system').map((group, groupIndex) => {
          const expanded = openGroup === group.id
          const active = group.items.some((link) => activeSectionId === link.id || pathname === link.path)
          const listId = 'resource-group-' + group.id
          return <li key={group.id}>
            <button type="button" className={'u040-it u040-group-trigger' + (expanded ? ' is-expanded' : '') + (active ? ' has-active-child' : '')} style={{ '--i': 0 }} title={group.label} aria-label={group.label}
              aria-current={active && !expanded ? 'page' : undefined}
              aria-expanded={expanded} aria-controls={listId}
              onClick={() => {
                setSelection({ pathname, group: expanded ? null : group.id })
              }}>
              <Icon name={group.icon} /><span className="u040-label">{group.label}</span>
              <span className="u040-group-arrow" aria-hidden="true">{expanded ? '⌄' : '›'}</span>
            </button>
            <ul id={listId} className="u040-nav u040-children" hidden={!expanded}>
              {group.items.map((link, index) => item(link, true, groupIndex + index + 1))}
            </ul>
          </li>
        })}
        {canAccess(session, 'templates:view') && item(templatesLink)}
        {canAccess(session, 'notifications:view') && item(notificationsLink)}
        {groups.filter((group) => group.id === 'system').map((group, groupIndex) => {
          const expanded = openGroup === group.id
          const active = group.items.some((link) => activeSectionId === link.id || pathname === link.path)
          const listId = 'resource-group-' + group.id
          return <li key={group.id}>
            <button type="button" className={'u040-it u040-group-trigger' + (expanded ? ' is-expanded' : '') + (active ? ' has-active-child' : '')} style={{ '--i': 0 }} title={group.label} aria-label={group.label}
              aria-current={active && !expanded ? 'page' : undefined}
              aria-expanded={expanded} aria-controls={listId}
              onClick={() => {
                setSelection({ pathname, group: expanded ? null : group.id })
              }}>
              <Icon name={group.icon} /><span className="u040-label">{group.label}</span>
              <span className="u040-group-arrow" aria-hidden="true">{expanded ? '⌄' : '›'}</span>
            </button>
            <ul id={listId} className="u040-nav u040-children" hidden={!expanded}>
              {group.items.map((link, index) => item(link, true, groupIndex + index + 1))}
            </ul>
          </li>
        })}
      </ul>
      <div className="u040-footer" aria-label="Thông tin ứng dụng">
        <span className="u040-footer-mark"><Icon name="brand-mark" /></span>
        <span className="u040-footer-copy"><b>DrMayDay</b><small>v1.0</small></span>
      </div>
    </aside>
  </div>
}
