import { apiFetch, type GetToken } from '../api/client.ts'

/** The account's reminder switches. The two timings apply only while `pushEnabled` is on. */
export interface NotificationPreferences {
  pushEnabled: boolean
  reminder1hEnabled: boolean
  reminder24hEnabled: boolean
}

const PATH = '/api/v1/me/notification-preferences'

export function fetchNotificationPreferences(getToken: GetToken, signal?: AbortSignal): Promise<NotificationPreferences> {
  return apiFetch<NotificationPreferences>(PATH, getToken, { signal })
}

export function saveNotificationPreferences(
  getToken: GetToken,
  preferences: NotificationPreferences,
): Promise<NotificationPreferences> {
  return apiFetch<NotificationPreferences>(PATH, getToken, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(preferences),
  })
}
