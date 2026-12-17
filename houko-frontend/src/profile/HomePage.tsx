import { Spinner } from '../components/Spinner.tsx'
import { ReminderPrompt } from '../notification/ReminderPrompt.tsx'
import { useProfile } from './useProfile.ts'

export function HomePage() {
  const { state, retry } = useProfile()

  switch (state.status) {
    case 'loading':
      return <Spinner label="Loading your profile…" />
    case 'provisioning':
      return <Spinner label="Setting up your account…" />
    case 'error':
      return (
        <div role="alert" className="mx-auto max-w-md rounded-xl border border-danger/30 bg-danger/10 p-6 text-center">
          <p className="text-sm text-foreground">{state.message}</p>
          <button
            type="button"
            onClick={retry}
            className="mt-4 rounded-lg bg-primary px-4 py-2 text-sm font-medium text-primary-foreground shadow-sm transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
          >
            Retry
          </button>
        </div>
      )
    case 'ready': {
      const { profile } = state
      return (
        <div className="space-y-8">
          <div>
            <h1 className="text-3xl font-semibold tracking-tight">
              Welcome{profile.displayName ? `, ${profile.displayName}` : ''}
            </h1>
            <p className="mt-2 text-muted-foreground">Here's your Houko profile.</p>
          </div>
          <ReminderPrompt />
          <section className="rounded-xl border border-border bg-surface p-6 shadow-sm">
            <h2 className="text-base font-semibold">Profile</h2>
            <dl className="mt-4 grid gap-6 sm:grid-cols-3">
              <div>
                <dt className="text-sm text-muted-foreground">Name</dt>
                <dd className="mt-1 font-medium">{profile.displayName ?? '—'}</dd>
              </div>
              <div>
                <dt className="text-sm text-muted-foreground">Timezone</dt>
                <dd className="mt-1 font-medium">{profile.timezone}</dd>
              </div>
              <div>
                <dt className="text-sm text-muted-foreground">Member since</dt>
                <dd className="mt-1 font-medium">
                  {new Date(profile.createdAt).toLocaleDateString(undefined, { dateStyle: 'long' })}
                </dd>
              </div>
            </dl>
          </section>
        </div>
      )
    }
  }
}
