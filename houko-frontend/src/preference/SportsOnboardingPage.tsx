import { useAuth } from '@clerk/react'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { saveErrorMessage } from '../api/saveErrorMessage.ts'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { SelectableCard } from '../components/SelectableCard.tsx'
import { Spinner } from '../components/Spinner.tsx'
import { fetchMyCompetitions } from './competitions.ts'
import { fetchMyFollows } from './follows.ts'
import { fetchMySports, fetchSports, saveMySports, type Sport } from './sports.ts'

type LoadState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  /**
   * `savedSlugs` and `followed` (the user's competitions, teams and players) are what's stored, to warn about the
   * follows a removed sport takes along.
   */
  | { status: 'ready'; sports: Sport[]; savedSlugs: ReadonlySet<string>; followed: Followed[] }

interface Followed {
  id: string
  name: string
  sportSlug: string
}

const listFormat = new Intl.ListFormat('en', { type: 'conjunction' })

/** Onboarding step 1 (PRD 4.1): the user picks the sports they follow. */
export function SportsOnboardingPage() {
  const { getToken } = useAuth()
  const navigate = useNavigate()
  const [load, setLoad] = useState<LoadState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [selected, setSelected] = useState<ReadonlySet<string>>(new Set())
  const [confirming, setConfirming] = useState(false)
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)
  const confirmPanel = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([
      fetchSports(getToken, controller.signal),
      fetchMySports(getToken, controller.signal),
      fetchMyCompetitions(getToken, controller.signal),
      fetchMyFollows(getToken, controller.signal),
    ])
      .then(([sports, mine, { competitions }, { follows }]) => {
        const savedSlugs = new Set(mine.sports.map((sport) => sport.slug))
        setSelected(savedSlugs)
        setLoad({ status: 'ready', sports, savedSlugs, followed: [...competitions, ...follows] })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        setLoad({ status: 'error', message: error instanceof Error ? error.message : 'Something went wrong.' })
      })
    return () => controller.abort()
  }, [getToken, reloadKey])

  useEffect(() => {
    if (confirming) confirmPanel.current?.focus()
  }, [confirming])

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

  const { sports, savedSlugs, followed } = load
  // Saving unfollows the competitions, teams and players of every sport the user unchecks, so they confirm first.
  const dropped = followed.filter((f) => savedSlugs.has(f.sportSlug) && !selected.has(f.sportSlug))
  const droppedSports = sports.filter((sport) => dropped.some((c) => c.sportSlug === sport.slug))

  function toggle(slug: string) {
    setConfirming(false)
    setSelected((current) => {
      const next = new Set(current)
      if (next.has(slug)) next.delete(slug)
      else next.add(slug)
      return next
    })
  }

  async function save() {
    setSaving(true)
    setSaveError(null)
    try {
      await saveMySports(getToken, sports.filter((sport) => selected.has(sport.slug)).map((sport) => sport.slug))
      navigate('/onboarding/competitions', { replace: true })
    } catch (error) {
      setSaving(false)
      setConfirming(false)
      setSaveError(saveErrorMessage(error))
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (dropped.length > 0) setConfirming(true)
    else void save()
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
            <SelectableCard
              key={sport.slug}
              label={sport.name}
              checked={selected.has(sport.slug)}
              onChange={() => toggle(sport.slug)}
            />
          ))}
        </div>
      </fieldset>

      {saveError && (
        <p role="alert" className="rounded-lg border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-foreground">
          {saveError}
        </p>
      )}

      {confirming ? (
        <div
          ref={confirmPanel}
          role="alertdialog"
          aria-labelledby="remove-sports-title"
          aria-describedby="remove-sports-description"
          tabIndex={-1}
          className="rounded-xl border border-border bg-surface p-5 shadow-sm focus:outline-none"
        >
          <h2 id="remove-sports-title" className="font-semibold">
            Unfollow these?
          </h2>
          <div id="remove-sports-description" className="mt-2 text-sm text-muted-foreground">
            <p>Removing {listFormat.format(droppedSports.map((sport) => sport.name))} also unfollows:</p>
            <ul className="mt-2 list-disc pl-5 text-foreground">
              {dropped.map((item) => (
                <li key={item.id}>{item.name}</li>
              ))}
            </ul>
          </div>
          <div className="mt-5 flex justify-end gap-3">
            <button
              type="button"
              onClick={() => setConfirming(false)}
              className="rounded-lg border border-border px-4 py-2 text-sm font-medium transition-colors hover:bg-muted focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
            >
              Cancel
            </button>
            <button
              type="button"
              onClick={() => void save()}
              disabled={saving}
              className="rounded-lg bg-danger px-4 py-2 text-sm font-medium text-white shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-danger disabled:cursor-not-allowed disabled:opacity-50"
            >
              {saving ? 'Saving…' : 'Remove and continue'}
            </button>
          </div>
        </div>
      ) : (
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
      )}
    </form>
  )
}
