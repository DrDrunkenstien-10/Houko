import { useAuth } from '@clerk/react'
import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { Spinner } from '../components/Spinner.tsx'

/**
 * Renders its children only for a signed-in user; otherwise sends them to sign-in, to come back here afterwards.
 *
 * The return address comes from the router's location (always the protected page) rather than the browser URL:
 * Clerk's <RedirectToSignIn> read the browser URL, which during sign-out could already be /sign-in, and then
 * signing in redirected back to /sign-in forever.
 */
export function RequireAuth({ children }: { children: ReactNode }) {
  const { isLoaded, isSignedIn } = useAuth()
  const location = useLocation()

  if (!isLoaded) return <Spinner label="Loading…" />
  if (!isSignedIn) {
    const returnTo = location.pathname + location.search + location.hash
    return <Navigate to={`/sign-in?redirect_url=${encodeURIComponent(returnTo)}`} replace />
  }
  return children
}
