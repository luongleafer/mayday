/* global importScripts, firebase, clients */
self.addEventListener('notificationclick', (event) => {
    event.notification.close()
    event.waitUntil(clients.openWindow('/notifications'))
})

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
        const title = payload?.notification?.title || payload?.data?.title || 'DrMayDay'
        const options = {
            body: payload?.notification?.body || payload?.data?.body || '',
            icon: '/favicon.ico',
            data: payload?.data || {},
        }
        self.registration.showNotification(title, options)
    })
}


