import { useAuth } from '@clerk/react'
import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { ApiError } from '../api/client.ts'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { Spinner } from '../components/Spinner.tsx'
import { fetchMySports, fetchSports, saveMySports, type Sport } from './sports.ts'

type LoadState = { status: 'loading' } | { status: 'error'; message: string } | { status: 'ready'; sports: Sport[] }

/** Shown on a card while its checkbox is checked (`group-has-checked`). Static, so built once. */
const checkMark = (
  <svg
    viewBox="0 0 20 20"
    fill="currentColor"
    aria-hidden="true"
    className="size-5 shrink-0 text-primary opacity-0 transition-opacity group-has-checked:opacity-100"
  >
    <path
      fillRule="evenodd"
      d="M16.7 5.3a1 1 0 0 1 0 1.4l-8 8a1 1 0 0 1-1.4 0l-4-4a1 1 0 1 1 1.4-1.4L8 12.6l7.3-7.3a1 1 0 0 1 1.4 0Z"
      clipRule="evenodd"
    />
  </svg>
)

/** Onboarding step 1 (PRD 4.1): the user picks the sports they follow. */
export function SportsOnboardingPage() {
  const { getToken } = useAuth()
  const navigate = useNavigate()
  const [load, setLoad] = useState<LoadState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [selected, setSelected] = useState<ReadonlySet<string>>(new Set())
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([fetchSports(getToken, controller.signal), fetchMySports(getToken, controller.signal)])
      .then(([sports, mine]) => {
        setSelected(new Set(mine.sports.map((sport) => sport.slug)))
        setLoad({ status: 'ready', sports })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        setLoad({ status: 'error', message: error instanceof Error ? error.message : 'Something went wrong.' })
      })
    return () => controller.abort()
  }, [getToken, reloadKey])

  if (load.status === 'loading') return <Spinner label="Loading sports…" />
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

  const { sports } = load

  function toggle(slug: string) {
    setSelected((current) => {
      const next = new Set(current)
      if (next.has(slug)) next.delete(slug)
      else next.add(slug)
      return next
    })
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setSaveError(null)
    try {
      await saveMySports(getToken, sports.filter((sport) => selected.has(sport.slug)).map((sport) => sport.slug))
      navigate('/', { replace: true })
    } catch (error) {
      setSaving(false)
      if (error instanceof ApiError && error.status === 404) {
        // The profile can lag sign-up until Clerk's webhook arrives.
        setSaveError('Your account is still being set up. Please try again in a moment.')
      } else {
        setSaveError(error instanceof Error ? error.message : 'Something went wrong.')
      }
    }
  }

  const nothingSelected = selected.size === 0

  return (
    <form onSubmit={handleSubmit} className="mx-auto max-w-2xl space-y-8">
      <div>
        <h1 className="text-3xl font-semibold tracking-tight">Which sports do you follow?</h1>
        <p className="mt-2 text-muted-foreground">Pick one or more. You can change this later in settings.</p>
      </div>

      <fieldset>
        <legend className="sr-only">Sports</legend>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
          {sports.map((sport) => (
            <label
              key={sport.slug}
              className="group flex cursor-pointer items-center justify-between gap-2 rounded-xl border border-border bg-surface p-4 shadow-sm transition-colors hover:border-muted-foreground has-checked:border-primary has-checked:ring-1 has-checked:ring-primary has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary"
            >
              <input
                type="checkbox"
                className="sr-only"
                checked={selected.has(sport.slug)}
                onChange={() => toggle(sport.slug)}
              />
              <span className="font-medium">{sport.name}</span>
              {checkMark}
            </label>
          ))}
        </div>
      </fieldset>

      {saveError && (
        <p role="alert" className="rounded-lg border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-foreground">
          {saveError}
        </p>
      )}

      <div className="flex items-center justify-end gap-4">
        {nothingSelected && <p className="text-sm text-muted-foreground">Select at least one sport to continue.</p>}
        <button
          type="submit"
          disabled={nothingSelected || saving}
          className="rounded-lg bg-primary px-5 py-2.5 text-sm font-medium text-primary-foreground shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
        >
          {saving ? 'Saving…' : 'Continue'}
        </button>
      </div>
    </form>
  )
}
