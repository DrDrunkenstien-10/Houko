import { useAuth } from '@clerk/react'
import { useEffect, useState } from 'react'
import { saveErrorMessage } from '../api/saveErrorMessage.ts'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { Spinner } from '../components/Spinner.tsx'
import {
  fetchNotificationPreferences,
  saveNotificationPreferences,
  type NotificationPreferences,
} from './preferences.ts'
import { enablePush, getPushStatus, type PushStatus } from './push.ts'

type LoadState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'ready'; preferences: NotificationPreferences }

const SWITCHES: { key: keyof NotificationPreferences; label: string; description: string }[] = [
  { key: 'pushEnabled', label: 'Push notifications', description: 'Reminders on every browser you turn them on in.' },
  { key: 'reminder24hEnabled', label: '24-hour reminders', description: 'The day before an event starts.' },
  { key: 'reminder1hEnabled', label: '1-hour reminders', description: 'Shortly before an event starts.' },
]

const ALERT_CLASS = 'rounded-lg border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-foreground'

/** Settings (PRD 3.7). Only notification preferences so far; each switch saves as soon as it changes. */
export function SettingsPage() {
  const { getToken } = useAuth()
  const [load, setLoad] = useState<LoadState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    fetchNotificationPreferences(getToken, controller.signal)
      .then((preferences) => setLoad({ status: 'ready', preferences }))
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        setLoad({ status: 'error', message: saveErrorMessage(error) })
      })
    return () => controller.abort()
  }, [getToken, reloadKey])

  if (load.status === 'loading') return <Spinner label="Loading settings…" />
  if (load.status === 'error') {
    return (
      <ErrorAlert
        message={load.message}
        onRetry={() => {
          setLoad({ status: 'loading' })
          setReloadKey((key) => key + 1)
        }}
      />
    )
  }

  const { preferences } = load

  async function toggle(key: keyof NotificationPreferences) {
    // One save at a time, as each sends all three switches.
    if (saving) return
    const changed = { ...preferences, [key]: !preferences[key] }
    setSaving(true)
    setSaveError(null)
    setLoad({ status: 'ready', preferences: changed })
    try {
      await saveNotificationPreferences(getToken, changed)
    } catch (error) {
      setLoad({ status: 'ready', preferences })
      setSaveError(saveErrorMessage(error))
    }
    setSaving(false)
  }

  return (
    <div className="mx-auto max-w-2xl space-y-8">
      <h1 className="text-3xl font-semibold tracking-tight">Settings</h1>
      <section className="rounded-xl border border-border bg-surface p-6 shadow-sm">
        <h2 className="text-base font-semibold">Event reminders</h2>
        <ul className="mt-4 divide-y divide-border">
          {SWITCHES.map(({ key, label, description }) => {
            const disabled = key !== 'pushEnabled' && !preferences.pushEnabled
            return (
              <li key={key}>
                <label
                  className={`flex items-center justify-between gap-4 py-4 ${disabled ? 'opacity-50' : 'cursor-pointer'}`}
                >
                  <span>
                    <span className="block font-medium">{label}</span>
                    <span className="block text-sm text-muted-foreground">{description}</span>
                  </span>
                  <input
                    type="checkbox"
                    role="switch"
                    aria-label={label}
                    checked={preferences[key]}
                    disabled={disabled}
                    onChange={() => void toggle(key)}
                    className="size-5 shrink-0 accent-primary"
                  />
                </label>
              </li>
            )
          })}
        </ul>
        {saveError && (
          <p role="alert" className={ALERT_CLASS}>
            {saveError}
          </p>
        )}
        {preferences.pushEnabled && <ThisBrowser />}
      </section>
    </div>
  )
}

/** Whether this browser gets the reminders, and how to fix it if not. */
function ThisBrowser() {
  const { getToken } = useAuth()
  const [status, setStatus] = useState<PushStatus | null>(null)
  const [enabling, setEnabling] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    let active = true
    void getPushStatus().then((current) => {
      if (active) setStatus(current)
    })
    return () => {
      active = false
    }
  }, [])

  async function handleEnable() {
    setEnabling(true)
    setError(null)
    try {
      await enablePush(getToken)
    } catch (cause) {
      setError(saveErrorMessage(cause))
    }
    setStatus(await getPushStatus())
    setEnabling(false)
  }

  if (status === null) return null

  return (
    <div className="space-y-3 border-t border-border pt-4 text-sm">
      {status === 'on' && <p>Reminders are on in this browser.</p>}
      {status === 'off' && (
        <>
          <p>Reminders are off in this browser.</p>
          <button
            type="button"
            onClick={handleEnable}
            disabled={enabling}
            className="rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
          >
            {enabling ? 'Turning on…' : 'Turn on reminders'}
          </button>
        </>
      )}
      {status === 'blocked' && (
        <p>Your browser is blocking notifications from Houko. Allow them in the browser's site settings, then reload.</p>
      )}
      {status === 'unsupported' && (
        <p>
          {isAppleMobile()
            ? 'To get reminders on this device, add Houko to your Home Screen (Share → Add to Home Screen) and open it from there.'
            : 'This browser does not support reminders.'}
        </p>
      )}
      {error && (
        <p role="alert" className={ALERT_CLASS}>
          {error}
        </p>
      )}
    </div>
  )
}

/** iPhone or iPad, where only an installed web app can receive push. iPads identify themselves as Macs. */
function isAppleMobile(): boolean {
  return /iPhone|iPad/.test(navigator.userAgent) || (/Macintosh/.test(navigator.userAgent) && navigator.maxTouchPoints > 1)
}
