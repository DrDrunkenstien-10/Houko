import { clientsClaim } from 'workbox-core'
import { cleanupOutdatedCaches, createHandlerBoundToURL, precacheAndRoute, type PrecacheEntry } from 'workbox-precaching'
import { NavigationRoute, registerRoute } from 'workbox-routing'
import { reminderBody, type ReminderPayload } from './notification/reminderText.ts'

/** The service worker: offline app shell, plus event reminders. Built by vite-plugin-pwa (`injectManifest`). */
declare const self: ServiceWorkerGlobalScope & { __WB_MANIFEST: (PrecacheEntry | string)[] }

// Update as soon as a new version is deployed.
void self.skipWaiting()
clientsClaim()

precacheAndRoute(self.__WB_MANIFEST)
cleanupOutdatedCaches()
// API responses are user-specific and live; never serve them from the cache.
registerRoute(new NavigationRoute(createHandlerBoundToURL('index.html'), { denylist: [/^\/api\//] }))

self.addEventListener('push', (event) => {
  if (!event.data) return
  const reminder = event.data.json() as ReminderPayload
  event.waitUntil(
    self.registration.showNotification(reminder.title, {
      body: reminderBody(reminder),
      icon: '/pwa-192x192.png',
      // The 1-hour reminder replaces the same event's 24-hour one.
      tag: reminder.eventId,
      // Without this, a replacement appears silently. Missing from TypeScript's types.
      renotify: true,
    } as NotificationOptions),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((windows) => {
      const [open] = windows
      return open ? open.focus() : self.clients.openWindow('/')
    }),
  )
})
