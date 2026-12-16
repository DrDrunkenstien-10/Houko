import { apiFetch, type GetToken } from '../api/client.ts'

/** A team or individual participant. */
export interface FollowedEntity {
  id: string
  sportSlug: string
  name: string
  type: 'TEAM' | 'PERSON'
  country: string | null
}

/** The teams or participants of one competition's current season. */
export interface CompetitionEntities {
  competitionId: string
  entities: FollowedEntity[]
}

export interface MyFollows {
  follows: FollowedEntity[]
}

/** The current teams or participants of each competition, one group per competition. */
export function fetchCompetitionEntities(
  getToken: GetToken,
  competitionIds: string[],
  signal?: AbortSignal,
): Promise<CompetitionEntities[]> {
  const query = new URLSearchParams(competitionIds.map((id) => ['competition', id]))
  return apiFetch<CompetitionEntities[]>(`/api/v1/competitions/entities?${query}`, getToken, { signal })
}

/** The teams and players the signed-in user follows. Following them is optional, so this may stay empty. */
export function fetchMyFollows(getToken: GetToken, signal?: AbortSignal): Promise<MyFollows> {
  return apiFetch<MyFollows>('/api/v1/me/follows', getToken, { signal })
}

/** Replaces the signed-in user's whole follow list; an empty list unfollows everyone. */
export function saveMyFollows(getToken: GetToken, ids: string[]): Promise<MyFollows> {
  return apiFetch<MyFollows>('/api/v1/me/follows', getToken, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ entityIds: ids }),
  })
}
