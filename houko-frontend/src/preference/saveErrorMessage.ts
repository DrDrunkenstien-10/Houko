import { ApiError } from '../api/client.ts'

/** What to tell the user when saving a preference fails. */
export function saveErrorMessage(error: unknown): string {
  // The profile can lag sign-up until Clerk's webhook arrives.
  if (error instanceof ApiError && error.status === 404) {
    return 'Your account is still being set up. Please try again in a moment.'
  }
  return error instanceof Error ? error.message : 'Something went wrong.'
}
