// Lucian UX/UI Prompt #040 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#040
import { useEffect, useRef, useState } from 'react'
import { RouteLink } from './RouteLink.jsx'
import { canAccess, dashboardLink, getVisibleResourceGroups, notificationsLink, templatesLink } from './permissions.js'
import { Icon } from '../shared/ui/Icon.jsx'
import './sidebar.css'

export function ResourceSidebar({ sections, activeSectionId, pathname, session }) {
  const [openBy, setOpenBy] = useState(null)
  const [pinned, setPinned] = useState(() => {
    try { return sessionStorage.getItem('mayday.sidebar.pinned') === 'true' }
    catch { return false }
  })
  const rail = !pinned && openBy === null
  const toggleLabel = pinned ? 'Thu gọn thanh bên' : 'Ghim thanh bên'

  function togglePin() {
    setPinned(!pinned)
    setOpenBy(null)
    try { sessionStorage.setItem('mayday.sidebar.pinned', String(!pinned)) }
    catch { /* Pinning still works when storage is unavailable. */ }
  }

  const sidebar = useRef(null)
  const nav = useRef(null)
  const groups = getVisibleResourceGroups(session, sections)
  const activeGroupId = groups.find((group) => group.items.some((item) => item.id === activeSectionId || item.path === pathname))?.id
  const [selection, setSelection] = useState(null)
  const openGroup = selection?.pathname === pathname ? selection.group : activeGroupId
  useEffect(() => {
    if (openBy !== 'touch') return
    function closeOutside(event) {
      if (!sidebar.current?.contains(event.target)) setOpenBy(null)
    }
    document.addEventListener('pointerdown', closeOutside)
    return () => document.removeEventListener('pointerdown', closeOutside)
  }, [openBy])

  function item(link, child = false, index = 0) {
    const active = child
      ? activeSectionId === link.id || pathname === link.path
      : activeSectionId === link.id || pathname === link.path || pathname.startsWith(link.path + '/')
    return <li key={link.id}><RouteLink className={'u040-it' + (child ? ' is-child' : '')}
      style={{ '--i': index }} to={link.path} title={link.label} aria-label={link.label} aria-current={active ? 'page' : undefined}>
      <Icon name={link.icon} /><span className="u040-label" aria-hidden={rail}>{link.label}</span>
    </RouteLink></li>
  }

  return <div className={'ux u040' + (rail ? '' : ' is-wide')}>
    <aside className="u040-rail" aria-label="Điều hướng chính" ref={sidebar}
      onPointerEnter={(event) => { if (event.pointerType === 'mouse') setOpenBy(current => current || 'hover') }}
      onPointerLeave={() => setOpenBy(current => current === 'hover' ? null : current)}
      onPointerDown={(event) => { if (event.pointerType === 'mouse') setOpenBy('hover') }}
      onFocus={(event) => { if (event.target.matches(':focus-visible')) setOpenBy('keyboard') }}
      onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setOpenBy(null) }}
      onKeyDown={(event) => {
        if (event.key === 'Escape') {
          sidebar.current.querySelector('.u040-top').focus()
          setOpenBy(null)
        } else if (event.key === 'Tab' || event.key.startsWith('Arrow')) setOpenBy('keyboard')
      }}
      onClick={(event) => { if (openBy === 'touch' && event.target.closest('a')) setOpenBy(null) }}>
      <RouteLink to={dashboardLink.path} className="u040-top" aria-label="DrMayDay — Tổng quan"><span className="u040-logo"><Icon name="brand-mark" /></span><b className="u040-name" aria-hidden={rail}>DrMayDay</b></RouteLink>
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
            <button type="button" className="u040-it" style={{ '--i': 0 }} title={group.label} aria-label={group.label}
              aria-current={active && (rail || !expanded) ? 'page' : undefined}
              aria-expanded={!rail && expanded} aria-controls={listId}
              onClick={() => {
                if (rail) setOpenBy('touch')
                setSelection({ pathname, group: rail || !expanded ? group.id : null })
              }}>
              <Icon name={group.icon} /><span className="u040-label" aria-hidden={rail}>{group.label}</span>
              <span className="u040-group-arrow" aria-hidden="true">{expanded ? '⌄' : '›'}</span>
            </button>
            <ul id={listId} className="u040-nav u040-children" hidden={rail || !expanded}>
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
            <button type="button" className="u040-it" style={{ '--i': 0 }} title={group.label} aria-label={group.label}
              aria-current={active && (rail || !expanded) ? 'page' : undefined}
              aria-expanded={!rail && expanded} aria-controls={listId}
              onClick={() => {
                if (rail) setOpenBy('touch')
                setSelection({ pathname, group: rail || !expanded ? group.id : null })
              }}>
              <Icon name={group.icon} /><span className="u040-label" aria-hidden={rail}>{group.label}</span>
              <span className="u040-group-arrow" aria-hidden="true">{expanded ? '⌄' : '›'}</span>
            </button>
            <ul id={listId} className="u040-nav u040-children" hidden={rail || !expanded}>
              {group.items.map((link, index) => item(link, true, groupIndex + index + 1))}
            </ul>
          </li>
        })}
      </ul>
      <div className="u040-footer">
        <button type="button" className="u040-it" aria-label={toggleLabel} title={toggleLabel}
          aria-controls="resource-navigation" onClick={togglePin}>
          <svg viewBox="0 0 24 24" aria-hidden="true">
            <rect x="3" y="4" width="18" height="16" rx="2" />
            <path d="M9 4v16" />
            <path d={pinned ? 'm16 9-3 3 3 3' : 'm14 9 3 3-3 3'} />
          </svg>
          <span className="u040-label" aria-hidden={rail}>{toggleLabel}</span>
        </button>
      </div>
    </aside>
  </div>
}
