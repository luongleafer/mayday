/* global importScripts, firebase, clients */
importScripts('https://www.gstatic.com/firebasejs/13.5.1/firebase-app-compat.js')
importScripts('https://www.gstatic.com/firebasejs/13.5.1/firebase-messaging-compat.js')

const firebaseConfig = {
  apiKey: '__VITE_FIREBASE_API_KEY__',
  authDomain: '__VITE_FIREBASE_AUTH_DOMAIN__',
  projectId: '__VITE_FIREBASE_PROJECT_ID__',
  storageBucket: '__VITE_FIREBASE_STORAGE_BUCKET__',
  messagingSenderId: '__VITE_FIREBASE_MESSAGING_SENDER_ID__',
  appId: '__VITE_FIREBASE_APP_ID__',
}

if (firebaseConfig.apiKey && !firebaseConfig.apiKey.startsWith('__VITE_')) {
  firebase.initializeApp(firebaseConfig)

  const messaging = firebase.messaging()

  messaging.onBackgroundMessage((payload) => {
    if (payload?.notification) {
      return
    }
    const title = payload?.data?.title || 'DrMayDay'
    const options = {
      body: payload?.data?.body || '',
      icon: '/favicon.svg',
      data: payload?.data || {},
    }
    return self.registration.showNotification(title, options)
  })
}

self.addEventListener('push', (event) => {
  event.waitUntil((async () => {
    const windowClients = await clients.matchAll({ type: 'window', includeUncontrolled: true })
    for (const client of windowClients) {
      client.postMessage({ type: 'MAYDAY_PUSH_RECEIVED' })
    }
  })())
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const targetUrl = event.notification?.data?.url || '/notifications'
  event.waitUntil((async () => {
    const windowClients = await clients.matchAll({ type: 'window', includeUncontrolled: true })
    for (const client of windowClients) {
      if ('focus' in client) {
        await client.focus()
        if ('navigate' in client) {
          try {
            await client.navigate(targetUrl)
          } catch {
            // Keep focused window even if cross-origin navigation is blocked.
          }
        }
        return
      }
    }
    await clients.openWindow(targetUrl)
  })())
})