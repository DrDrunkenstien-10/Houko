import { afterEach, expect, test, vi } from 'vitest'
import { ApiError, apiFetch } from './client.ts'

afterEach(() => vi.unstubAllGlobals())

test('sends the Clerk token as a bearer token and returns the JSON body', async () => {
  const fetchMock = vi.fn(async () => new Response(JSON.stringify({ id: 'user_1' })))
  vi.stubGlobal('fetch', fetchMock)

  const body = await apiFetch<{ id: string }>('/api/v1/me', async () => 'tok')

  expect(body).toEqual({ id: 'user_1' })
  const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
  expect(path).toBe('/api/v1/me')
  expect(new Headers(init.headers).get('Authorization')).toBe('Bearer tok')
})

test('turns a Problem Details response into an ApiError', async () => {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => new Response(JSON.stringify({ title: 'Not Found', detail: 'Profile not found', status: 404 }), { status: 404 })),
  )

  const error = await apiFetch('/api/v1/me', async () => 'tok').catch((e: unknown) => e)

  expect(error).toBeInstanceOf(ApiError)
  expect((error as ApiError).status).toBe(404)
  expect((error as ApiError).message).toBe('Profile not found')
})

test('still reports the status when the error body is not JSON', async () => {
  vi.stubGlobal('fetch', vi.fn(async () => new Response('gateway down', { status: 502 })))

  const error = await apiFetch('/api/v1/me', async () => 'tok').catch((e: unknown) => e)

  expect((error as ApiError).status).toBe(502)
  expect((error as ApiError).message).toBe('Request failed with status 502')
})
