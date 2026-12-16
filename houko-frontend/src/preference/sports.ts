import { apiFetch, type GetToken } from '../api/client.ts'

export interface Sport {
  id: string
  slug: string
  name: string
}

export interface MySports {
  sports: Sport[]
}

/** The active sports a user can choose from. */
export function fetchSports(getToken: GetToken, signal?: AbortSignal): Promise<Sport[]> {
  return apiFetch<Sport[]>('/api/v1/sports', getToken, { signal })
}

/** The signed-in user's selection. Empty until they finish onboarding. */
export function fetchMySports(getToken: GetToken, signal?: AbortSignal): Promise<MySports> {
  return apiFetch<MySports>('/api/v1/me/sports', getToken, { signal })
}

/** Replaces the signed-in user's whole selection; the backend requires at least one sport. */
export function saveMySports(getToken: GetToken, slugs: string[]): Promise<MySports> {
  return apiFetch<MySports>('/api/v1/me/sports', getToken, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ sports: slugs }),
  })
}
