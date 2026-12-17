import { useAuth } from '@clerk/react'
import { useEffect } from 'react'
import { disconnectPush, syncPush } from './push.ts'

/**
 * Ties this browser's push subscription to whoever is signed in: registers it for them, and removes it once nobody
 * is, so a shared browser never shows the previous user's reminders.
 */
export function usePushSync(): void {
  const { isLoaded, isSignedIn, userId, getToken } = useAuth()

  useEffect(() => {
    if (!isLoaded) return
    // Runs in the background, so a failure isn't shown; the next page load tries again.
    const sync = isSignedIn ? syncPush(getToken) : disconnectPush()
    sync.catch((error: unknown) => console.warn('Could not update reminders in this browser', error))
  }, [isLoaded, isSignedIn, userId, getToken])
}
