import { act, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { PUBLIC_KEY, removePush, stubPush } from '../test-utils/pushMock.ts'
import { ReminderPrompt } from './ReminderPrompt.tsx'

vi.mock('@clerk/react', async () => (await import('../test-utils/clerkMock.tsx')).clerkMockModule)

let pushEnabled = true
let subscriptionStatus = 204
const fetchMock = vi.fn(async (path: string) => {
  if (path === '/api/v1/push/public-key') return new Response(JSON.stringify({ publicKey: PUBLIC_KEY }))
  if (path === '/api/v1/me/push-subscriptions') return new Response(null, { status: subscriptionStatus })
  return new Response(JSON.stringify({ pushEnabled, reminder1hEnabled: true, reminder24hEnabled: true }))
})

beforeEach(() => {
  pushEnabled = true
  subscriptionStatus = 204
  localStorage.clear()
  fetchMock.mockClear()
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.unstubAllGlobals()
  removePush()
})

const enableButton = () => screen.findByRole('button', { name: 'Turn on reminders' })
const expectHidden = () => waitFor(() => expect(screen.queryByRole('button')).not.toBeInTheDocument())

test('turns reminders on and disappears', async () => {
  const { pushManager } = stubPush()
  render(<ReminderPrompt />)
  fireEvent.click(await enableButton())
  await expectHidden()
  expect(pushManager.subscribe).toHaveBeenCalled()
})

test('stays away once dismissed', async () => {
  stubPush()
  const { unmount } = render(<ReminderPrompt />)
  fireEvent.click(await screen.findByRole('button', { name: 'Not now' }))
  await expectHidden()
  unmount()

  fetchMock.mockClear()
  render(<ReminderPrompt />)
  expect(fetchMock).not.toHaveBeenCalled()
})

test('stays hidden if the account has push turned off', async () => {
  stubPush()
  pushEnabled = false
  render(<ReminderPrompt />)
  await waitFor(() => expect(fetchMock).toHaveBeenCalled())
  await act(async () => {})
  expect(screen.queryByRole('button')).not.toBeInTheDocument()
})

test.each(['granted', 'denied'] as const)('stays hidden once permission is %s', (permission) => {
  stubPush({ permission })
  render(<ReminderPrompt />)
  expect(fetchMock).not.toHaveBeenCalled()
})

test('shows why it could not turn reminders on', async () => {
  stubPush()
  subscriptionStatus = 404
  render(<ReminderPrompt />)
  fireEvent.click(await enableButton())
  expect(await screen.findByRole('alert')).toHaveTextContent('still being set up')
})
