import { useAuth } from '@clerk/react'
import { useEffect, useState } from 'react'
import { saveErrorMessage } from '../api/saveErrorMessage.ts'
import { fetchNotificationPreferences } from './preferences.ts'
import { canAskForPermission, enablePush } from './push.ts'

const DISMISSED_KEY = 'houko.reminder-prompt-dismissed'

/** Offers to turn on reminders in this browser, until the user answers the browser's question or dismisses the card. */
export function ReminderPrompt() {
  const { getToken } = useAuth()
  const [visible, setVisible] = useState(false)
  const [enabling, setEnabling] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    if (!canAskForPermission() || localStorage.getItem(DISMISSED_KEY)) return
    const controller = new AbortController()
    fetchNotificationPreferences(getToken, controller.signal)
      .then(({ pushEnabled }) => setVisible(pushEnabled))
      // The card is only a suggestion, so without the preferences it just stays hidden.
      .catch(() => {})
    return () => controller.abort()
  }, [getToken])

  if (!visible) return null

  async function handleEnable() {
    setEnabling(true)
    setError(null)
    try {
      await enablePush(getToken)
      // Stays if the user closed the browser's question without answering it.
      setVisible(canAskForPermission())
    } catch (cause) {
      setError(saveErrorMessage(cause))
    }
    setEnabling(false)
  }

  function handleDismiss() {
    localStorage.setItem(DISMISSED_KEY, 'true')
    setVisible(false)
  }

  return (
    <section aria-labelledby="reminder-prompt" className="rounded-xl border border-border bg-surface p-6 shadow-sm">
      <h2 id="reminder-prompt" className="text-base font-semibold">
        Never miss a start
      </h2>
      <p className="mt-1 text-sm text-muted-foreground">
        Get a reminder in this browser 24 hours and 1 hour before the events you follow.
      </p>
      {error && (
        <p role="alert" className="mt-4 rounded-lg border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-foreground">
          {error}
        </p>
      )}
      <div className="mt-4 flex items-center gap-4">
        <button
          type="button"
          onClick={handleEnable}
          disabled={enabling}
          className="rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
        >
          {enabling ? 'Turning on…' : 'Turn on reminders'}
        </button>
        <button
          type="button"
          onClick={handleDismiss}
          className="rounded-md text-sm font-medium text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          Not now
        </button>
      </div>
    </section>
  )
}
