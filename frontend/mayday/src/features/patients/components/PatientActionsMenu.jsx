import { useEffect, useId, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Icon } from '../../../shared/ui/Icon.jsx'

export function PatientActionsMenu({ patient, canViewUas7, onCreateRecord, onViewHistory, onViewUas7 }) {
  const triggerRef = useRef(null)
  const menuRef = useRef(null)
  const menuId = useId()
  const [menu, setMenu] = useState(null)
  const name = patient.full_name || `Bệnh nhân #${patient.user_id}`
  const actions = [
    { label: 'Tạo bệnh án', icon: 'nav-records', onSelect: onCreateRecord },
    { label: 'Xem lịch sử', icon: 'nav-history', onSelect: onViewHistory },
    ...(canViewUas7 ? [{ label: 'Theo dõi UAS7', icon: 'nav-treatment', onSelect: onViewUas7 }] : []),
  ]

  function openMenu(last = false) {
    const anchor = triggerRef.current.getBoundingClientRect()
    const width = Math.min(248, window.innerWidth - 24)
    const height = actions.length * 44 + 12
    const below = anchor.bottom + 6
    setMenu({
      left: Math.max(12, Math.min(anchor.right - width, window.innerWidth - width - 12)),
      top: below + height <= window.innerHeight - 12 ? below : Math.max(12, anchor.top - height - 6),
      width,
      last,
    })
  }

  useEffect(() => {
    if (!menu) return
    const items = menuRef.current.querySelectorAll('[role="menuitem"]')
    items[menu.last ? items.length - 1 : 0]?.focus({ preventScroll: true })

    function outside(event) {
      if (!menuRef.current?.contains(event.target) && !triggerRef.current?.contains(event.target)) setMenu(null)
    }
    function dismiss() { setMenu(null) }
    document.addEventListener('pointerdown', outside)
    document.addEventListener('focusin', outside)
    document.addEventListener('scroll', dismiss, true)
    window.addEventListener('resize', dismiss)
    return () => {
      document.removeEventListener('pointerdown', outside)
      document.removeEventListener('focusin', outside)
      document.removeEventListener('scroll', dismiss, true)
      window.removeEventListener('resize', dismiss)
    }
  }, [menu])

  function handleMenuKey(event) {
    const items = [...menuRef.current.querySelectorAll('[role="menuitem"]')]
    const current = items.indexOf(document.activeElement)
    if (event.key === 'Escape' || event.key === 'Tab') {
      if (event.key === 'Escape') { event.preventDefault(); event.stopPropagation() }
      triggerRef.current.focus({ preventScroll: true })
      setMenu(null)
      return
    }
    const next = { ArrowDown: (current + 1) % items.length,
      ArrowUp: (current - 1 + items.length) % items.length, Home: 0, End: items.length - 1 }[event.key]
    if (next !== undefined) {
      event.preventDefault()
      items[next].focus({ preventScroll: true })
    }
  }

  return <>
    <button ref={triggerRef} type="button" className="patients-actions-trigger"
      aria-label={`Thao tác cho ${name}`} title="Thao tác"
      aria-haspopup="menu" aria-expanded={Boolean(menu)} aria-controls={menu ? menuId : undefined}
      onClick={() => menu ? setMenu(null) : openMenu()}
      onKeyDown={event => {
        if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
          event.preventDefault()
          openMenu(event.key === 'ArrowUp')
        }
      }}>
      <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
        <circle cx="12" cy="5" r="1.8" /><circle cx="12" cy="12" r="1.8" /><circle cx="12" cy="19" r="1.8" />
      </svg>
    </button>
    {menu && createPortal(
      <div ref={menuRef} id={menuId} role="menu" aria-label={`Thao tác cho ${name}`}
        className="patients-actions-menu" style={{ left: menu.left, top: menu.top, width: menu.width }}
        onKeyDown={handleMenuKey}>
        {actions.map(action => <button key={action.label} type="button" role="menuitem" tabIndex={-1}
          onClick={() => { setMenu(null); action.onSelect(patient) }}>
          <Icon name={action.icon} />{action.label}
        </button>)}
      </div>, document.body,
    )}
  </>
}
