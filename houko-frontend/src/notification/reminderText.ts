/** What the backend sends in a push message (`ReminderService.Payload`). */
export interface ReminderPayload {
  eventId: string
  title: string
  competition: string
  /** ISO 8601, UTC. */
  startTime: string
}

function dayLabel(start: Date, now: Date): string {
  const tomorrow = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1)
  if (start.toDateString() === now.toDateString()) return 'Today'
  if (start.toDateString() === tomorrow.toDateString()) return 'Tomorrow'
  return start.toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' })
}

/**
 * The notification's second line, e.g. "La Liga · Today at 8:00 PM". It gives the start time rather than "in 1 hour",
 * because a push can arrive late. The time is in the device's own timezone and format.
 */
export function reminderBody({ competition, startTime }: ReminderPayload, now = new Date()): string {
  const start = new Date(startTime)
  const time = start.toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })
  return `${competition} · ${dayLabel(start, now)} at ${time}`
}
