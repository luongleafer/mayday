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

export function navigate(to) {
  if (to === pathname()) return
  window.history.pushState(null, '', to)
  window.scrollTo(0, 0)
  window.dispatchEvent(new Event(routeEvent))
}
