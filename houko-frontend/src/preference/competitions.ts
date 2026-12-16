import { apiFetch, type GetToken } from '../api/client.ts'

export interface Competition {
  id: string
  sportSlug: string
  slug: string
  name: string
}

export interface MyCompetitions {
  competitions: Competition[]
}

/** Every active competition, ordered by sport and then name. */
export function fetchCompetitions(getToken: GetToken, signal?: AbortSignal): Promise<Competition[]> {
  return apiFetch<Competition[]>('/api/v1/competitions', getToken, { signal })
}

/** The competitions the signed-in user follows. Empty until they finish that onboarding step. */
export function fetchMyCompetitions(getToken: GetToken, signal?: AbortSignal): Promise<MyCompetitions> {
  return apiFetch<MyCompetitions>('/api/v1/me/competitions', getToken, { signal })
}

/** Replaces the signed-in user's whole selection; each must be in one of their selected sports. */
export function saveMyCompetitions(getToken: GetToken, ids: string[]): Promise<MyCompetitions> {
  return apiFetch<MyCompetitions>('/api/v1/me/competitions', getToken, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ competitionIds: ids }),
  })
}
