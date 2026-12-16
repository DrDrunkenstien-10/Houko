import { render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { HomePage } from './HomePage.tsx'
import { PROVISIONING_MAX_ATTEMPTS, PROVISIONING_RETRY_MS } from './useProfile.ts'

vi.mock('@clerk/react', async () => (await import('../test-utils/clerkMock.tsx')).clerkMockModule)

const profile = { id: 'user_1', displayName: 'Ada Lovelace', timezone: 'Asia/Kolkata', createdAt: '2026-12-01T10:00:00Z' }

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status })
}

const notFound = () => json({ title: 'Not Found', detail: 'Profile not found', status: 404 }, 404)

let fetchMock: ReturnType<typeof vi.fn>

beforeEach(() => {
  fetchMock = vi.fn()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

test('shows the profile', async () => {
  fetchMock.mockResolvedValueOnce(json(profile))

  render(<HomePage />)

  expect(await screen.findByRole('heading', { name: 'Welcome, Ada Lovelace' })).toBeInTheDocument()
  expect(screen.getByText('Asia/Kolkata')).toBeInTheDocument()
})

test('waits for the profile to be created after sign-up', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  fetchMock.mockResolvedValueOnce(notFound()).mockResolvedValueOnce(json(profile))

  render(<HomePage />)

  expect(await screen.findByText('Setting up your account…')).toBeInTheDocument()
  await vi.advanceTimersByTimeAsync(PROVISIONING_RETRY_MS)
  expect(await screen.findByRole('heading', { name: 'Welcome, Ada Lovelace' })).toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledTimes(2)
})

test('gives up waiting after the last attempt', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  fetchMock.mockImplementation(async () => notFound())

  render(<HomePage />)

  await vi.advanceTimersByTimeAsync(PROVISIONING_RETRY_MS * PROVISIONING_MAX_ATTEMPTS)
  expect(await screen.findByRole('alert')).toHaveTextContent('still being set up')
  expect(fetchMock).toHaveBeenCalledTimes(PROVISIONING_MAX_ATTEMPTS)
})

test('shows an error with a working Retry button', async () => {
  fetchMock
    .mockResolvedValueOnce(json({ title: 'Internal Server Error', detail: 'An unexpected error occurred', status: 500 }, 500))
    .mockResolvedValueOnce(json(profile))

  render(<HomePage />)

  expect(await screen.findByRole('alert')).toHaveTextContent('An unexpected error occurred')
  screen.getByRole('button', { name: 'Retry' }).click()
  expect(await screen.findByRole('heading', { name: 'Welcome, Ada Lovelace' })).toBeInTheDocument()
})
