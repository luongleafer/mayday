import './entity-status.css'

export function EntityStatus({ tone = 'neutral', children }) {
  return <span className={'entity-status entity-status-' + tone}>
    <span className="entity-status-dot" aria-hidden="true" />{children}
  </span>
}
