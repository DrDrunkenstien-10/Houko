import { useAuth } from '@clerk/react'
import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { saveErrorMessage } from '../api/saveErrorMessage.ts'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { SelectableCard } from '../components/SelectableCard.tsx'
import { Spinner } from '../components/Spinner.tsx'
import { fetchCompetitions, fetchMyCompetitions, saveMyCompetitions, type Competition } from './competitions.ts'
import { fetchMySports, type Sport } from './sports.ts'

type LoadState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  /** One group per selected sport, in the order the backend lists the user's sports. */
  | { status: 'ready'; groups: { sport: Sport; competitions: Competition[] }[] }

/** Onboarding step 2 (PRD 4.1): the user picks competitions within their sports, then goes on to teams and players. */
export function CompetitionsOnboardingPage() {
  const { getToken } = useAuth()
  const navigate = useNavigate()
  const [load, setLoad] = useState<LoadState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [selected, setSelected] = useState<ReadonlySet<string>>(new Set())
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()
    // All three in parallel; competitions are filtered to the user's sports here rather than by a second request.
    Promise.all([
      fetchMySports(getToken, controller.signal),
      fetchMyCompetitions(getToken, controller.signal),
      fetchCompetitions(getToken, controller.signal),
    ])
      .then(([mySports, myCompetitions, competitions]) => {
        setSelected(new Set(myCompetitions.competitions.map((competition) => competition.id)))
        setLoad({
          status: 'ready',
          groups: mySports.sports.map((sport) => ({
            sport,
            competitions: competitions.filter((competition) => competition.sportSlug === sport.slug),
          })),
        })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        setLoad({ status: 'error', message: error instanceof Error ? error.message : 'Something went wrong.' })
      })
    return () => controller.abort()
  }, [getToken, reloadKey])

  if (load.status === 'loading') return <Spinner label="Loading competitions…" />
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

  const { groups } = load
  // Competitions depend on sports (PRD 3.2), so a user who hasn't picked any goes back a step.
  if (groups.length === 0) return <Navigate to="/onboarding/sports" replace />

  // Only competitions shown on this page count, in case the stored selection is stale.
  const visibleSelected = groups.flatMap((group) => group.competitions).filter((c) => selected.has(c.id))

  function toggle(id: string) {
    setSelected((current) => {
      const next = new Set(current)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSaving(true)
    setSaveError(null)
    try {
      await saveMyCompetitions(getToken, visibleSelected.map((competition) => competition.id))
      navigate('/onboarding/teams', { replace: true })
    } catch (error) {
      setSaving(false)
      setSaveError(saveErrorMessage(error))
    }
  }

  const nothingSelected = visibleSelected.length === 0

  return (
    <form onSubmit={handleSubmit} className="mx-auto max-w-2xl space-y-8">
      <div>
        <h1 className="text-3xl font-semibold tracking-tight">Which competitions do you follow?</h1>
        <p className="mt-2 text-muted-foreground">
          You'll get their fixtures, results and standings. You can change this later in settings.
        </p>
      </div>

      {groups.map(({ sport, competitions }) => (
        <fieldset key={sport.slug}>
          <legend className="mb-3 text-sm font-semibold text-muted-foreground">{sport.name}</legend>
          <div className="grid gap-3 sm:grid-cols-2">
            {competitions.map((competition) => (
              <SelectableCard
                key={competition.id}
                label={competition.name}
                checked={selected.has(competition.id)}
                onChange={() => toggle(competition.id)}
              />
            ))}
          </div>
        </fieldset>
      ))}

      {saveError && (
        <p role="alert" className="rounded-lg border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-foreground">
          {saveError}
        </p>
      )}

      <div className="flex items-center justify-between gap-4">
        <Link
          to="/onboarding/sports"
          className="rounded-lg border border-border px-4 py-2.5 text-sm font-medium transition-colors hover:bg-muted focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          Back
        </Link>
        <div className="flex items-center gap-4">
          {nothingSelected && (
            <p className="text-sm text-muted-foreground">Select at least one competition to continue.</p>
          )}
          <button
            type="submit"
            disabled={nothingSelected || saving}
            className="rounded-lg bg-primary px-5 py-2.5 text-sm font-medium text-primary-foreground shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
          >
            {saving ? 'Saving…' : 'Continue'}
          </button>
        </div>
      </div>
    </form>
  )
}
