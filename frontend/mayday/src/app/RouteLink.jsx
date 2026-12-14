import { navigate } from './navigation.js'

export function RouteLink({ to, onClick, children, ...props }) {
  function follow(event) {
    onClick?.(event)
    if (event.defaultPrevented || event.button !== 0 || props.target ||
        event.metaKey || event.ctrlKey || event.altKey || event.shiftKey) return
    event.preventDefault()
    navigate(to)
  }

  return <a {...props} href={to} onClick={follow}>{children}</a>
}
