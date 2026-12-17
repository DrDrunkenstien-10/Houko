import { fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { PUBLIC_KEY, removePush, stubPush } from '../test-utils/pushMock.ts'
import { SettingsPage } from './SettingsPage.tsx'

vi.mock('@clerk/react', async () => (await import('../test-utils/clerkMock.tsx')).clerkMockModule)

const allOn = { pushEnabled: true, reminder1hEnabled: true, reminder24hEnabled: true }
let saved = allOn
let saveResponse: () => Response
let fetchMock: ReturnType<typeof vi.fn>

beforeEach(() => {
  saved = allOn
  saveResponse = () => new Response(JSON.stringify(saved))
  fetchMock = vi.fn(async (path: string, init: RequestInit) => {
    if (path === '/api/v1/push/public-key') return new Response(JSON.stringify({ publicKey: PUBLIC_KEY }))
    if (path === '/api/v1/me/push-subscriptions') return new Response(null, { status: 204 })
    return init.method === 'PUT' ? saveResponse() : new Response(JSON.stringify(saved))
  })
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.unstubAllGlobals()
  removePush()
})

const toggle = (name: string) => screen.findByRole('switch', { name })
const savedBodies = () =>
  fetchMock.mock.calls.filter(([, init]) => init.method === 'PUT').map(([, init]) => JSON.parse(init.body as string))

test('saves each switch as it changes', async () => {
  render(<SettingsPage />)
  expect(await toggle('1-hour reminders')).toBeChecked()

  fireEvent.click(await toggle('1-hour reminders'))

  expect(await toggle('1-hour reminders')).not.toBeChecked()
  expect(await toggle('24-hour reminders')).toBeChecked()
  await waitFor(() => expect(savedBodies()).toEqual([{ ...allOn, reminder1hEnabled: false }]))
})

test('keeps the timings but disables them while push is off', async () => {
  saved = { ...allOn, pushEnabled: false }
  render(<SettingsPage />)
  expect(await toggle('1-hour reminders')).toBeDisabled()
  expect(await toggle('1-hour reminders')).toBeChecked()
  expect(await toggle('24-hour reminders')).toBeDisabled()
  expect(await toggle('Push notifications')).toBeEnabled()
})

test('puts a switch back when saving fails', async () => {
  saveResponse = () => new Response(JSON.stringify({ detail: 'An unexpected error occurred' }), { status: 500 })
  render(<SettingsPage />)
  fireEvent.click(await toggle('Push notifications'))
  expect(await screen.findByRole('alert')).toHaveTextContent('An unexpected error occurred')
  expect(await toggle('Push notifications')).toBeChecked()
})

test('offers Retry when loading fails', async () => {
  fetchMock.mockResolvedValueOnce(new Response(JSON.stringify({ detail: 'Nope' }), { status: 500 }))
  render(<SettingsPage />)
  expect(await screen.findByRole('alert')).toHaveTextContent('Nope')
  fireEvent.click(screen.getByRole('button', { name: 'Retry' }))
  expect(await toggle('Push notifications')).toBeChecked()
})

test('turns reminders on in this browser', async () => {
  stubPush()
  render(<SettingsPage />)
  fireEvent.click(await screen.findByRole('button', { name: 'Turn on reminders' }))
  expect(await screen.findByText('Reminders are on in this browser.')).toBeInTheDocument()
})

test('explains a blocked browser', async () => {
  stubPush({ permission: 'denied' })
  render(<SettingsPage />)
  expect(await screen.findByText(/blocking notifications/)).toBeInTheDocument()
})

test('tells iPhone users to add Houko to the Home Screen', async () => {
  const userAgent = vi.spyOn(navigator, 'userAgent', 'get').mockReturnValue('Mozilla/5.0 (iPhone; CPU iPhone OS 19_0)')
  render(<SettingsPage />)
  expect(await screen.findByText(/Add to Home Screen/)).toBeInTheDocument()
  userAgent.mockRestore()
})

test('says when the browser has no push support', async () => {
  render(<SettingsPage />)
  expect(await screen.findByText('This browser does not support reminders.')).toBeInTheDocument()
})
