import { useAuth } from '@clerk/react'
import { useEffect, useState } from 'react'
import { ApiError, apiFetch } from '../api/client.ts'

export interface Profile {
  id: string
  displayName: string | null
  timezone: string
  createdAt: string
}

export type ProfileState =
  | { status: 'loading' }
  /** Signed up, but Clerk's webhook hasn't created the profile yet. */
  | { status: 'provisioning' }
  | { status: 'ready'; profile: Profile }
  | { status: 'error'; message: string }

export const PROVISIONING_RETRY_MS = 2000
export const PROVISIONING_MAX_ATTEMPTS = 5

/** Loads the signed-in user's profile, waiting briefly for it to be created after sign-up. */
export function useProfile(): { state: ProfileState; retry: () => void } {
  const { getToken } = useAuth()
  const [state, setState] = useState<ProfileState>({ status: 'loading' })
  const [reloadKey, setReloadKey] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    let timer: ReturnType<typeof setTimeout> | undefined

    async function load(attempt: number) {
      try {
        const profile = await apiFetch<Profile>('/api/v1/me', getToken, { signal: controller.signal })
        setState({ status: 'ready', profile })
      } catch (error) {
        if (controller.signal.aborted) return
        if (error instanceof ApiError && error.status === 404) {
          if (attempt < PROVISIONING_MAX_ATTEMPTS) {
            setState({ status: 'provisioning' })
            timer = setTimeout(() => void load(attempt + 1), PROVISIONING_RETRY_MS)
            return
          }
          setState({ status: 'error', message: 'Your account is still being set up. Please try again in a moment.' })
          return
        }
        setState({ status: 'error', message: error instanceof Error ? error.message : 'Something went wrong.' })
      }
    }

    void load(1)
    return () => {
      controller.abort()
      clearTimeout(timer)
    }
  }, [getToken, reloadKey])

  const retry = () => {
    setState({ status: 'loading' })
    setReloadKey((key) => key + 1)
  }
  return { state, retry }
}
