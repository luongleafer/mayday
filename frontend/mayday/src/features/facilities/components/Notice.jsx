import { Icon } from '../../../shared/ui/Icon.jsx'

export function Notice({ tone = 'info', icon, title, children }) {
  return (
    <div className={'notice notice-' + tone}>
      <Icon name={icon ?? (tone === 'warning' ? 'warning' : 'form-info')} />
      <div>{title && <strong>{title}</strong>}<p>{children}</p></div>
    </div>
  )
}
