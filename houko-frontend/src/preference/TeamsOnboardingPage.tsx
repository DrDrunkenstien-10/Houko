import { useAuth } from '@clerk/react'
import { useEffect, useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { saveErrorMessage } from '../api/saveErrorMessage.ts'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { SelectableCard } from '../components/SelectableCard.tsx'
import { Spinner } from '../components/Spinner.tsx'
import { fetchMyCompetitions } from './competitions.ts'
import { fetchCompetitionEntities, fetchMyFollows, saveMyFollows, type FollowedEntity } from './follows.ts'

interface Group {
  key: string
  title: string
  entities: FollowedEntity[]
}

type LoadState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'no-competitions' }
  | { status: 'ready'; groups: Group[] }

/**
 * Onboarding step 3 (PRD 3.4), optional: the user follows teams or players from their competitions. Following is
 * global, so follows outside those competitions get an "Also following" group: every follow stays visible, and
 * saving the whole list never drops one the user couldn't see.
 */
export function TeamsOnboardingPage() {
  const { getToken } = useAuth()
  const navigate = useNavigate()
  const [load, setLoad] = useState<LoadState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)
  const [selected, setSelected] = useState<ReadonlySet<string>>(new Set())
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState<string | null>(null)

  useEffect(() => {
    const controller = new AbortController()

    async function loadGroups() {
      const [{ competitions }, { follows }] = await Promise.all([
        fetchMyCompetitions(getToken, controller.signal),
        fetchMyFollows(getToken, controller.signal),
      ])
      if (competitions.length === 0) {
        setLoad({ status: 'no-competitions' })
        return
      }
      // Needs the competition ids, so it can't join the requests above.
      const memberships = await fetchCompetitionEntities(
        getToken,
        competitions.map((competition) => competition.id),
        controller.signal,
      )
      const groups: Group[] = competitions.map((competition) => ({
        key: competition.id,
        title: competition.name,
        entities: memberships.find((m) => m.competitionId === competition.id)?.entities ?? [],
      }))
      const shown = new Set(groups.flatMap((group) => group.entities.map((entity) => entity.id)))
      const elsewhere = follows.filter((entity) => !shown.has(entity.id))
      if (elsewhere.length > 0) groups.push({ key: 'also-following', title: 'Also following', entities: elsewhere })

      setSelected(new Set(follows.map((entity) => entity.id)))
      setLoad({ status: 'ready', groups })
    }

    loadGroups().catch((error: unknown) => {
      if (controller.signal.aborted) return
      setLoad({ status: 'error', message: error instanceof Error ? error.message : 'Something went wrong.' })
    })
    return () => controller.abort()
  }, [getToken, reloadKey])

  if (load.status === 'loading') return <Spinner label="Loading teams and players…" />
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
  // Teams and players are offered from the user's competitions, so a user without any goes back a step.
  if (load.status === 'no-competitions') return <Navigate to="/onboarding/competitions" replace />

  const { groups } = load

  // An entity in two competitions has a card in each; both read and write this one set, so they stay in sync.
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
      await saveMyFollows(getToken, [...selected])
      navigate('/', { replace: true })
    } catch (error) {
      setSaving(false)
      setSaveError(saveErrorMessage(error))
    }
  }

  return (
    <form onSubmit={handleSubmit} className="mx-auto max-w-2xl space-y-8">
      <div>
        <h1 className="text-3xl font-semibold tracking-tight">Follow teams and players</h1>
        <p className="mt-2 text-muted-foreground">
          Optional. You'll see their matches in every competition, including ones you don't follow.
        </p>
      </div>

      {groups.map((group) => (
        <fieldset key={group.key}>
          <legend className="mb-3 text-sm font-semibold text-muted-foreground">{group.title}</legend>
          {group.entities.length === 0 ? (
            <p className="text-sm text-muted-foreground">No teams or players listed yet.</p>
          ) : (
            <div className="grid gap-3 sm:grid-cols-2">
              {group.entities.map((entity) => (
                <SelectableCard
                  key={entity.id}
                  label={entity.name}
                  checked={selected.has(entity.id)}
                  onChange={() => toggle(entity.id)}
                />
              ))}
            </div>
          )}
        </fieldset>
      ))}

      {saveError && (
        <p role="alert" className="rounded-lg border border-danger/30 bg-danger/10 px-4 py-3 text-sm text-foreground">
          {saveError}
        </p>
      )}

      <div className="flex flex-wrap items-center justify-between gap-4">
        <Link
          to="/onboarding/competitions"
          className="rounded-lg border border-border px-4 py-2.5 text-sm font-medium transition-colors hover:bg-muted focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
        >
          Back
        </Link>
        <div className="flex items-center gap-4">
          <Link
            to="/"
            className="rounded-md text-sm font-medium text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
          >
            Skip for now
          </Link>
          <button
            type="submit"
            disabled={saving}
            className="rounded-lg bg-primary px-5 py-2.5 text-sm font-medium text-primary-foreground shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50"
          >
            {saving ? 'Saving…' : 'Continue'}
          </button>
        </div>
      </div>
    </form>
  )
}
