import { ClerkProvider } from '@clerk/react'
import type { ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { clerkAppearance } from './clerkAppearance.ts'

/** Clerk, wired to React Router so its components navigate without reloading the page. */
export function ClerkWithRouter({ publishableKey, children }: { publishableKey: string; children: ReactNode }) {
  const navigate = useNavigate()
  return (
    <ClerkProvider
      publishableKey={publishableKey}
      appearance={clerkAppearance}
      routerPush={(to) => navigate(to)}
      routerReplace={(to) => navigate(to, { replace: true })}
      signInUrl="/sign-in"
      signUpUrl="/sign-up"
      signInFallbackRedirectUrl="/"
      signUpFallbackRedirectUrl="/"
      afterSignOutUrl="/sign-in"
    >
      {children}
    </ClerkProvider>
  )
}
