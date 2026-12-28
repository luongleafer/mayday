import { useSyncExternalStore } from 'react'

const routeEvent = 'mayday:navigate'

function subscribe(onChange) {
  window.addEventListener('popstate', onChange)
  window.addEventListener(routeEvent, onChange)
  return () => {
    window.removeEventListener('popstate', onChange)
    window.removeEventListener(routeEvent, onChange)
  }
}

function pathname() {
  return window.location.pathname
}

export function usePathname() {
  return useSyncExternalStore(subscribe, pathname)
}

export function navigate(to, state = null) {
  if (to === pathname() && state === null) return
  window.history.pushState(state, '', to)
  window.scrollTo(0, 0)
  window.dispatchEvent(new Event(routeEvent))
}

export function getRouteState() {
  return window.history.state && typeof window.history.state === 'object' ? window.history.state : null
}
