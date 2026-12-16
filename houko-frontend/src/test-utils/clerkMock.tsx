import { vi } from 'vitest'

/** Mutable auth state shared by the `@clerk/react` mock; reset it in `beforeEach`. */
export const clerkAuth = {
  isLoaded: true,
  isSignedIn: true,
  getToken: vi.fn(async () => 'test-token' as string | null),
}

/** Stand-ins for Clerk's hosted UI, so tests can see which screen is shown. */
export const clerkMockModule = {
  useAuth: () => clerkAuth,
  SignIn: () => <div>Clerk sign-in</div>,
  SignUp: () => <div>Clerk sign-up</div>,
  UserButton: () => <button type="button">User menu</button>,
}
