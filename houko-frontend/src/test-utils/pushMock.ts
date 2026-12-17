import { vi } from 'vitest'

/** The server's VAPID public key in tests: base64url of the bytes 1, 2, 3. */
export const PUBLIC_KEY = 'AQID'

/** Gives jsdom the push APIs it lacks. Undo with `vi.unstubAllGlobals()` and `removePush()`. */
export function stubPush({ permission = 'default' as NotificationPermission, answer = 'granted' as NotificationPermission } = {}) {
  let subscription: ReturnType<typeof makeSubscription> | null = null

  function makeSubscription(key = [1, 2, 3]) {
    return {
      options: { applicationServerKey: new Uint8Array(key).buffer },
      toJSON: () => ({ endpoint: 'https://push.test/1', keys: { p256dh: 'p', auth: 'a' } }),
      unsubscribe: vi.fn(async () => {
        subscription = null
        return true
      }),
    }
  }

  const pushManager = {
    getSubscription: vi.fn(async () => subscription),
    // Takes a moment, as in a real browser, so overlapping calls show up.
    subscribe: vi.fn(async () => {
      await new Promise((resolve) => setTimeout(resolve, 5))
      return (subscription = makeSubscription())
    }),
  }
  const registration = { pushManager }
  const notification = {
    permission,
    requestPermission: vi.fn(async () => (notification.permission = answer)),
  }
  vi.stubGlobal('Notification', notification)
  vi.stubGlobal('PushManager', class {})
  Object.defineProperty(navigator, 'serviceWorker', {
    configurable: true,
    value: { getRegistration: vi.fn(async () => registration), ready: Promise.resolve(registration) },
  })

  return {
    notification,
    pushManager,
    /** Subscribes the browser beforehand, optionally with another server key. */
    subscribeWith(key?: number[]) {
      return (subscription = makeSubscription(key))
    },
  }
}

export function removePush() {
  Reflect.deleteProperty(navigator, 'serviceWorker')
}
