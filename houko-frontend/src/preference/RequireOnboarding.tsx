import { useAuth } from '@clerk/react'
import { useEffect, useState, type ReactNode } from 'react'
import { Navigate } from 'react-router'
import { ErrorAlert } from '../components/ErrorAlert.tsx'
import { Spinner } from '../components/Spinner.tsx'
import { fetchMySports } from './sports.ts'

type State = { status: 'loading' } | { status: 'error'; message: string } | { status: 'ready'; onboarded: boolean }

/**
 * Renders its children only once the user has chosen their sports; otherwise sends them to onboarding.
 * An empty selection means onboarding isn't done, because the backend never stores an empty one.
 */
export function RequireOnboarding({ children }: { children: ReactNode }) {
  const { getToken } = useAuth()
  const [state, setState] = useState<State>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    fetchMySports(getToken, controller.signal)
      .then(({ sports }) => setState({ status: 'ready', onboarded: sports.length > 0 }))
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
      return state.onboarded ? children : <Navigate to="/onboarding/sports" replace />
  }
}
