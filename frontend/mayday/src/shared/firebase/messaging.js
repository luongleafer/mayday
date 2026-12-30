import { initializeApp } from 'firebase/app'
import { deleteToken, getMessaging, getToken, isSupported, onMessage } from 'firebase/messaging'

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN,
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID,
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET,
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
  appId: import.meta.env.VITE_FIREBASE_APP_ID,
}

let appInstance = null

function assertFirebaseEnv() {
  const missing = []
  if (!firebaseConfig.apiKey) missing.push('VITE_FIREBASE_API_KEY')
  if (!firebaseConfig.projectId) missing.push('VITE_FIREBASE_PROJECT_ID')
  if (!firebaseConfig.messagingSenderId) missing.push('VITE_FIREBASE_MESSAGING_SENDER_ID')
  if (!firebaseConfig.appId) missing.push('VITE_FIREBASE_APP_ID')
  if (!import.meta.env.VITE_FIREBASE_VAPID_KEY) missing.push('VITE_FIREBASE_VAPID_KEY')
  if (missing.length > 0) {
    throw new Error(`Thiếu cấu hình Firebase Web Push: ${missing.join(', ')}.`)
  }
}

function getFirebaseApp() {
  assertFirebaseEnv()
  if (!appInstance) {
    appInstance = initializeApp(firebaseConfig)
  }
  return appInstance
}

export async function isWebPushSupported() {
  try {
    return await isSupported()
  } catch {
    return false
  }
}

export async function requestRealFcmToken() {
  const supported = await isWebPushSupported()
  if (!supported || typeof navigator === 'undefined' || !('serviceWorker' in navigator)) {
    throw new Error('Trình duyệt hiện tại không hỗ trợ Web Push (FCM).')
  }

  assertFirebaseEnv()
  const registration = await navigator.serviceWorker.register('/firebase-messaging-sw.js')
  await navigator.serviceWorker.ready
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

export async function deleteRealFcmToken() {
  const supported = await isWebPushSupported()
  if (!supported) return false
  try {
    assertFirebaseEnv()
    const messaging = getMessaging(getFirebaseApp())
    return await deleteToken(messaging)
  } catch {
    return false
  }
}

export async function subscribeForegroundPush(onPayload) {
  const supported = await isWebPushSupported()
  if (!supported) return () => {}
  try {
    if (
      typeof Notification !== 'undefined' &&
      Notification.permission === 'granted' &&
      typeof navigator !== 'undefined' &&
      'serviceWorker' in navigator
    ) {
      await navigator.serviceWorker.register('/firebase-messaging-sw.js').catch(() => null)
    }
    const messaging = getMessaging(getFirebaseApp())
    return onMessage(messaging, onPayload)
  } catch {
    return () => {}
  }
}
