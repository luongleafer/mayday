self.addEventListener('notificationclick', (event) => {
    event.notification.close()
    event.waitUntil(clients.openWindow('/notifications'))
})
/* global importScripts, firebase, clients */
importScripts('https://www.gstatic.com/firebasejs/13.5.1/firebase-app-compat.js')
importScripts('https://www.gstatic.com/firebasejs/13.5.1/firebase-messaging-compat.js')

firebase.initializeApp({
    apiKey: 'AIzaSyCuin2lNraaHj0Tgt2JoNSQMm8f6MjEQ3Q',
    authDomain: 'mayday-notifications.firebaseapp.com',
    projectId: 'mayday-notifications',
    storageBucket: 'mayday-notifications.firebasestorage.app',
    messagingSenderId: '463994153943',
    appId: '1:463994153943:web:67fdb5606c3e1827557992',
})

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


