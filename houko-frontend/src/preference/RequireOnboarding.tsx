import { useAuth } from '@clerk/react'
import { useEffect, useState, type ReactNode } from 'react'
import { Navigate } from 'react-router'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { Spinner } from '../components/Spinner.tsx'
import { fetchMyCompetitions } from './competitions.ts'
import { fetchMySports } from './sports.ts'

/** `nextStep` is the first onboarding step the user hasn't completed, or null once they've done them all. */
type State = { status: 'loading' } | { status: 'error'; message: string } | { status: 'ready'; nextStep: string | null }

/**
 * Renders its children only once the user has chosen their sports and competitions; otherwise sends them to the
 * first missing onboarding step. An empty selection means that step isn't done: the backend never stores one.
 */
export function RequireOnboarding({ children }: { children: ReactNode }) {
  const { getToken } = useAuth()
  const [state, setState] = useState<State>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    Promise.all([fetchMySports(getToken, controller.signal), fetchMyCompetitions(getToken, controller.signal)])
      .then(([{ sports }, { competitions }]) => {
        const nextStep =
          sports.length === 0 ? '/onboarding/sports' : competitions.length === 0 ? '/onboarding/competitions' : null
        setState({ status: 'ready', nextStep })
      })
      .catch((error: unknown) => {
        if (controller.signal.aborted) return
        setState({ status: 'error', message: error instanceof Error ? error.message : 'Something went wrong.' })
      })
    return () => controller.abort()
  }, [getToken, reloadKey])

  switch (state.status) {
    case 'loading':
      return <Spinner label="Loading…" />
    case 'error':
      return (
        <ErrorAlert
          message={state.message}
          onRetry={() => {
            setState({ status: 'loading' })
            setReloadKey((key) => key + 1)
          }}
        />
      )
    case 'ready':
      return state.nextStep === null ? children : <Navigate to={state.nextStep} replace />
  }
}
