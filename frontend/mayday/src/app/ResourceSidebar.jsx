// Lucian UX/UI Prompt #040 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#040
import { useLayoutEffect, useRef, useState } from 'react'
import { RouteLink } from './RouteLink.jsx'
import { canAccess, dashboardLink, getVisibleResourceGroups } from './permissions.js'
import { Icon } from '../shared/ui/Icon.jsx'
import './sidebar.css'

export function ResourceSidebar({ sections, activeSectionId, pathname, session, onSignOut }) {
  const [rail, setRail] = useState(() => window.matchMedia('(max-width: 700px)').matches)
  const [expandedGroups, setExpandedGroups] = useState(() => new Set(['patients-records', 'facilities']))
  const nav = useRef(null)
  const [position, setPosition] = useState(null)
  const groups = getVisibleResourceGroups(session, sections)
  const activeGroupId = groups.find((group) => group.items.some((item) => item.id === activeSectionId || item.path === pathname))?.id
  useLayoutEffect(() => {
    const active = nav.current?.querySelector('[aria-current="page"]')
    setPosition(active && !active.closest('[hidden]') ? active.getBoundingClientRect().top - nav.current.getBoundingClientRect().top : null)
    if (activeGroupId) setExpandedGroups((current) => new Set(current).add(activeGroupId))
  }, [pathname, activeSectionId, activeGroupId, rail])

  function item(link, child = false, index = 0) {
    const active = child ? activeSectionId === link.id || pathname === link.path : pathname === link.path
    return <li key={link.id}><RouteLink className={'u040-it' + (child ? ' is-child' : '')}
      style={{ '--i': index }} to={link.path} title={link.label} aria-label={link.label} aria-current={active ? 'page' : undefined}>
      <Icon name={link.icon} /><span className="u040-label" aria-hidden={rail}>{link.label}</span>
    </RouteLink></li>
  }

  return <div className={'ux u040' + (rail ? '' : ' is-wide')}>
    <aside className="u040-rail" aria-label="Điều hướng chính">
      <RouteLink to={dashboardLink.path} className="u040-top" aria-label="DrMayDay — Tổng quan"><span className="u040-logo"><Icon name="brand-mark" /></span><b className="u040-name" aria-hidden={rail}>DrMayDay</b></RouteLink>
      <ul className="u040-nav" id="resource-navigation" ref={nav} onKeyDown={(event) => {
        if (!['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key)) return
        const items = [...nav.current.querySelectorAll('a, button')].filter((node) => !node.closest('[hidden]'))
        const index = items.indexOf(document.activeElement)
        const next = event.key === 'Home' ? 0 : event.key === 'End' ? items.length - 1 : index + (event.key === 'ArrowDown' ? 1 : -1)
        if (items[next]) { event.preventDefault(); items[next].focus() }
      }}>
        {!rail && position !== null && <li className="u040-hl" aria-hidden="true" style={{ '--y': position + 'px' }} />}
        {canAccess(session, 'dashboard:view') && item(dashboardLink)}
        {groups.map((group, groupIndex) => {
          const expanded = expandedGroups.has(group.id)
          const active = group.items.some((link) => activeSectionId === link.id || pathname === link.path)
          const listId = 'resource-group-' + group.id
          return <li key={group.id}>
            <button type="button" className="u040-it" title={group.label} aria-label={group.label}
              aria-current={active && (rail || !expanded) ? 'page' : undefined}
              aria-expanded={!rail && expanded} aria-controls={listId} data-open={expanded && !rail}
              onClick={() => {
                if (rail) { setRail(false); setExpandedGroups((current) => new Set(current).add(group.id)); return }
                setExpandedGroups((current) => {
                  const next = new Set(current)
                  if (next.has(group.id)) next.delete(group.id)
                  else next.add(group.id)
                  return next
                })
              }}>
              <Icon name={group.icon} /><span className="u040-label" aria-hidden={rail}>{group.label}</span>
              <span className="u040-group-arrow" aria-hidden="true">⌄</span>
            </button>
            <ul id={listId} className="u040-nav u040-children" hidden={rail} data-open={expanded} aria-hidden={rail || !expanded} inert={rail || !expanded}>
              {group.items.map((link, index) => item(link, true, groupIndex + index + 1))}
            </ul>
          </li>
        })}
      </ul>
      <div className="u040-footer"><button type="button" className="u040-it" aria-label="Đăng xuất" title="Đăng xuất" onClick={onSignOut}><Icon name="nav-logout" /><span className="u040-label" aria-hidden={rail}>Đăng xuất</span></button></div>
      <button className="u040-tog" type="button" aria-controls="resource-navigation" aria-expanded={!rail}
        aria-label={rail ? 'Mở rộng menu' : 'Thu gọn menu'} onClick={() => setRail(!rail)}>
        <svg viewBox="0 0 16 16" aria-hidden="true"><path d="M6 3.5L10.5 8 6 12.5" /></svg>
      </button>
    </aside>
  </div>
}
