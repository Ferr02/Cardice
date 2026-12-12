import { Capacitor } from '@capacitor/core'
import { PushNotifications } from '@capacitor/push-notifications'

// Notificacions push (Firebase). Només al mòbil i només si l'app s'ha compilat amb google-services.json.
const TOKEN_KEY = 'cardice_push_token'

let listening = false

const available = () => __PUSH_ENABLED__ && Capacitor.isNativePlatform()

// Cridar cada vegada que s'entra: el mòbil s'ha de registrar per a l'usuari actual.
export async function startPush(api, openPage) {
  if (!available()) return
  try {
    if (!listening) {
      listening = true
      await PushNotifications.createChannel({ id: 'matches', name: 'Matches', importance: 4, visibility: 1 })
      await PushNotifications.createChannel({ id: 'friends', name: 'Friends', importance: 4, visibility: 1 })
      await PushNotifications.addListener('registration', ({ value }) => {
        localStorage.setItem(TOKEN_KEY, value)
        api('/me/devices', { method: 'POST', body: { token: value } }).catch(() => {})
      })
      await PushNotifications.addListener('registrationError', error => console.warn('Push registration failed', error))
      // En tocar la notificació s'obri la pantalla corresponent ("matches" o "friends").
      await PushNotifications.addListener('pushNotificationActionPerformed', ({ notification }) => {
        openPage(notification.data?.type)
      })
    }
    let permission = await PushNotifications.checkPermissions()
    if (permission.receive.startsWith('prompt')) permission = await PushNotifications.requestPermissions()
    if (permission.receive === 'granted') await PushNotifications.register()
  } catch (error) {
    console.warn('Push could not start', error)
  }
}

// Cridar ABANS de tancar la sessió: la petició la necessita.
export async function forgetPushDevice(api) {
  const token = localStorage.getItem(TOKEN_KEY)
  if (!token) return
  await api('/me/devices/unregister', { method: 'POST', body: { token } }).catch(() => {})
}
