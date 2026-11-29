import { useEffect, useId, useRef, useState } from 'react'
import { Icon } from './Icon.jsx'

export function Modal({
  title, subtitle, eyebrow, icon, className = '', compact = false, danger = false,
  busy = false, dismissible = true, closeIcon = 'close', onDismiss, footer, children,
}) {
  const dialogRef = useRef(null)
  const headingId = useId()
  const subtitleId = useId()
  const [closing, setClosing] = useState(false)

  useEffect(() => {
    const dialog = dialogRef.current
    const opener = document.activeElement
    dialog.showModal()
    dialog.querySelector('[data-initial-focus]')?.focus()
    return () => {
      dialog.close()
      if (opener instanceof HTMLElement && opener.isConnected) {
        opener.focus({ preventScroll: true })
      }
    }
  }, [])

  function close() {
    if (busy || closing) return
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      onDismiss()
      return
    }
    setClosing(true)
  }

  return (
    <dialog
      ref={dialogRef}
      className={'modal ' + (compact ? 'modal-compact ' : '') + className}
      data-closing={closing || undefined}
      aria-labelledby={headingId}
      aria-describedby={subtitle ? subtitleId : undefined}
      aria-busy={busy || undefined}
      onCancel={(event) => {
        event.preventDefault()
        close()
      }}
      onClick={(event) => {
        if (dismissible && event.target === event.currentTarget) {
          const bounds = event.currentTarget.getBoundingClientRect()
          if (event.clientX < bounds.left || event.clientX > bounds.right ||
              event.clientY < bounds.top || event.clientY > bounds.bottom) close()
        }
      }}
      onAnimationEnd={(event) => {
        if (event.target === event.currentTarget && event.animationName === 'mayday-dialog-exit') {
          onDismiss()
        }
      }}
    >
      <header className="modal-header">
        {icon && <span className={'modal-mark' + (danger ? ' is-danger' : '')}><Icon name={icon} /></span>}
        <div className="modal-heading">
          {eyebrow && <p className="modal-eyebrow">{eyebrow}</p>}
          <h2 id={headingId}>{title}</h2>
          {subtitle && <p id={subtitleId}>{subtitle}</p>}
        </div>
        {dismissible && (
          <button className="icon-button modal-close" type="button" aria-label="Đóng" onClick={close} disabled={busy || closing}>
            <Icon name={closeIcon} />
          </button>
        )}
      </header>
      <div className="modal-body" inert={closing}>{children}</div>
      {footer && <footer className="modal-footer">{footer(close, closing)}</footer>}
    </dialog>
  )
}
