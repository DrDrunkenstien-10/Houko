import { SignIn, SignUp, UserButton, useAuth } from '@clerk/react'
import type { ReactNode } from 'react'
import { Link, Navigate, Route, Routes } from 'react-router'
import { RequireAuth } from './auth/RequireAuth.tsx'
import { Logo } from './components/Logo.tsx'
import { SettingsPage } from './notification/SettingsPage.tsx'
import { usePushSync } from './notification/usePushSync.ts'
import { CompetitionsOnboardingPage } from './preference/CompetitionsOnboardingPage.tsx'
import { RequireOnboarding } from './preference/RequireOnboarding.tsx'
import { SportsOnboardingPage } from './preference/SportsOnboardingPage.tsx'
import { TeamsOnboardingPage } from './preference/TeamsOnboardingPage.tsx'
import { HomePage } from './profile/HomePage.tsx'

/** Centres Clerk's sign-in and sign-up cards in the space below the header. */
function AuthScreen({ children }: { children: ReactNode }) {
  return <div className="flex flex-1 items-center justify-center px-4 py-12">{children}</div>
}

/** The content column for signed-in pages. */
function Page({ children }: { children: ReactNode }) {
  return <div className="mx-auto w-full max-w-5xl px-4 py-10 sm:px-6">{children}</div>
}

function App() {
  const { isSignedIn } = useAuth()
  usePushSync()

  return (
    <div className="flex min-h-svh flex-col">
      <header className="sticky top-0 z-10 border-b border-border bg-surface/80 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-5xl items-center justify-between px-4 sm:px-6">
          <Link to="/" className="rounded-md focus-visible:outline-2 focus-visible:outline-primary">
            <Logo />
          </Link>
          {/* The account menu covers sign-out and "Manage account" (password, delete account) as a modal. */}
          {isSignedIn && (
            <div className="flex items-center gap-4">
              <Link
                to="/settings"
                className="rounded-md text-sm font-medium text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary"
              >
                Settings
              </Link>
              <UserButton />
            </div>
          )}
        </div>
      </header>

      <main className="flex flex-1 flex-col">
        <Routes>
          <Route
            path="/sign-in/*"
            element={
              <AuthScreen>
                <SignIn routing="path" path="/sign-in" signUpUrl="/sign-up" />
              </AuthScreen>
            }
          />
          <Route
            path="/sign-up/*"
            element={
              <AuthScreen>
                <SignUp routing="path" path="/sign-up" signInUrl="/sign-in" />
              </AuthScreen>
            }
          />
          <Route
            path="/"
            element={
              <RequireAuth>
                <Page>
                  <RequireOnboarding>
                    <HomePage />
                  </RequireOnboarding>
                </Page>
              </RequireAuth>
            }
          />
          <Route
            path="/onboarding/sports"
            element={
              <RequireAuth>
                <Page>
                  <SportsOnboardingPage />
                </Page>
              </RequireAuth>
            }
          />
          <Route
            path="/onboarding/competitions"
            element={
              <RequireAuth>
                <Page>
                  <CompetitionsOnboardingPage />
                </Page>
              </RequireAuth>
            }
          />
          <Route
            path="/onboarding/teams"
            element={
              <RequireAuth>
                <Page>
                  <TeamsOnboardingPage />
                </Page>
              </RequireAuth>
            }
          />
          <Route
            path="/settings"
            element={
              <RequireAuth>
                <Page>
                  <SettingsPage />
                </Page>
              </RequireAuth>
            }
          />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  )
}

export default App
