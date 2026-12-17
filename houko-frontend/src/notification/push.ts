import { apiFetch, type GetToken } from '../api/client.ts'

/** Whether this browser receives reminders. `off` means the user can turn them on here. */
export type PushStatus = 'unsupported' | 'blocked' | 'off' | 'on'

/** The last subscription change. Each waits for the one before, so two can't both subscribe this browser. */
let pending: Promise<unknown> = Promise.resolve()

function afterPending(change: () => Promise<void>): Promise<void> {
  const result = pending.then(change)
  pending = result.catch(() => {})
  return result
}

function isSupported(): boolean {
  return 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window
}

/** The browser can send reminders but the user hasn't yet been asked to allow them. */
export function canAskForPermission(): boolean {
  return isSupported() && Notification.permission === 'default'
}

export async function getPushStatus(): Promise<PushStatus> {
  if (!isSupported()) return 'unsupported'
  if (Notification.permission === 'denied') return 'blocked'
  if (Notification.permission === 'default') return 'off'
  const registration = await navigator.serviceWorker.getRegistration()
  return (await registration?.pushManager.getSubscription()) ? 'on' : 'off'
}

/** Asks for permission if needed, then subscribes this browser. Call it from a click: browsers require one. */
export async function enablePush(getToken: GetToken): Promise<void> {
  if ((await Notification.requestPermission()) === 'granted') await afterPending(() => subscribe(getToken))
}

/** Keeps the server's copy of this browser's subscription current. Does nothing until the user has allowed reminders. */
export async function syncPush(getToken: GetToken): Promise<void> {
  if (isSupported() && Notification.permission === 'granted') await afterPending(() => subscribe(getToken))
}

/** Stops reminders in this browser. The server drops the subscription when the push service reports it gone. */
export async function disconnectPush(): Promise<void> {
  if (!isSupported()) return
  await afterPending(async () => {
    const registration = await navigator.serviceWorker.getRegistration()
    const subscription = await registration?.pushManager.getSubscription()
    await subscription?.unsubscribe()
  })
}

async function subscribe(getToken: GetToken): Promise<void> {
  // `ready` would wait forever without a service worker, as on the dev server.
  if (!(await navigator.serviceWorker.getRegistration())) {
    throw new Error('Reminders are not ready yet. Reload the page and try again.')
  }
  const { pushManager } = await navigator.serviceWorker.ready
  const { publicKey } = await apiFetch<{ publicKey: string }>('/api/v1/push/public-key', getToken)

  let subscription = await pushManager.getSubscription()
  if (subscription && toBase64Url(subscription.options.applicationServerKey) !== publicKey) {
    // Made with an older server key, so the server could no longer send to it.
    await subscription.unsubscribe()
    subscription = null
  }
  subscription ??= await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: publicKey })

  await apiFetch<void>('/api/v1/me/push-subscriptions', getToken, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(subscription),
  })
}

function toBase64Url(key: ArrayBuffer | null): string {
  return btoa(String.fromCharCode(...new Uint8Array(key ?? new ArrayBuffer(0))))
    .replaceAll('+', '-')
    .replaceAll('/', '_')
    .replaceAll('=', '')
}
