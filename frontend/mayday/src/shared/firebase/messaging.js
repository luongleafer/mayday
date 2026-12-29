import { initializeApp } from 'firebase/app'
import { getMessaging, getToken, isSupported, onMessage } from 'firebase/messaging'

const firebaseConfig = {
    apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
    authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
    projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
    storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET,
    messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
    appId: import.meta.env.VITE_FIREBASE_APP_ID,
}

let appInstance = null

function getFirebaseApp() {
    if (!appInstance) {
        appInstance = initializeApp(firebaseConfig)
    }
    return appInstance
}

export async function requestRealFcmToken() {
    const supported = await isSupported()
    if (!supported) {
        throw new Error('Trình duyệt hiện tại không hỗ trợ Web Push (FCM).')
    }

    const registration = await navigator.serviceWorker.register('/firebase-messaging-sw.js')
    const messaging = getMessaging(getFirebaseApp())

    const token = await getToken(messaging, {
        vapidKey: import.meta.env.VITE_FIREBASE_VAPID_KEY,
        serviceWorkerRegistration: registration,
    })

    if (!token) {
        throw new Error('Không lấy được mã thiết bị từ Firebase.')
    }
    return token
}

export async function subscribeForegroundPush(onPayload) {
    const supported = await isSupported()
    if (!supported) return () => {}
    const messaging = getMessaging(getFirebaseApp())
    return onMessage(messaging, onPayload)
}
