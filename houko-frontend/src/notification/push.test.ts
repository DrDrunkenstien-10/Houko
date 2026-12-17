import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { PUBLIC_KEY, removePush, stubPush } from '../test-utils/pushMock.ts'
import { disconnectPush, enablePush, getPushStatus, syncPush } from './push.ts'

const getToken = async () => 'test-token'
let fetchMock: ReturnType<typeof vi.fn>

beforeEach(() => {
  fetchMock = vi.fn(async (path: string) =>
    path === '/api/v1/push/public-key'
      ? new Response(JSON.stringify({ publicKey: PUBLIC_KEY }))
      : new Response(null, { status: 204 }),
  )
  vi.stubGlobal('fetch', fetchMock)
})

afterEach(() => {
  vi.unstubAllGlobals()
  removePush()
})

const savedBodies = () =>
  fetchMock.mock.calls
    .filter(([path]) => path === '/api/v1/me/push-subscriptions')
    .map(([, init]) => JSON.parse(init.body as string))

test('subscribes and registers the browser once the user allows it', async () => {
  const { pushManager } = stubPush()
  expect(await getPushStatus()).toBe('off')

  await enablePush(getToken)

  expect(pushManager.subscribe).toHaveBeenCalledWith({ userVisibleOnly: true, applicationServerKey: PUBLIC_KEY })
  expect(savedBodies()).toEqual([{ endpoint: 'https://push.test/1', keys: { p256dh: 'p', auth: 'a' } }])
  expect(await getPushStatus()).toBe('on')
})

test('does nothing when the user refuses', async () => {
  const { pushManager } = stubPush({ answer: 'denied' })
  await enablePush(getToken)
  expect(pushManager.subscribe).not.toHaveBeenCalled()
  expect(await getPushStatus()).toBe('blocked')
})

test('sync never asks for permission', async () => {
  const { notification, pushManager } = stubPush()
  await syncPush(getToken)
  expect(notification.requestPermission).not.toHaveBeenCalled()
  expect(pushManager.subscribe).not.toHaveBeenCalled()
})

test('sync registers an existing subscription again without replacing it', async () => {
  const { pushManager, subscribeWith } = stubPush({ permission: 'granted' })
  const existing = subscribeWith()
  await syncPush(getToken)
  expect(existing.unsubscribe).not.toHaveBeenCalled()
  expect(pushManager.subscribe).not.toHaveBeenCalled()
  expect(savedBodies()).toHaveLength(1)
})

test('replaces a subscription made with another server key', async () => {
  const { pushManager, subscribeWith } = stubPush({ permission: 'granted' })
  const old = subscribeWith([9, 9, 9])
  await syncPush(getToken)
  expect(old.unsubscribe).toHaveBeenCalled()
  expect(pushManager.subscribe).toHaveBeenCalled()
})

test('subscribes only once when the button and the background sync overlap', async () => {
  const { pushManager } = stubPush({ permission: 'granted' })
  await Promise.all([syncPush(getToken), enablePush(getToken)])
  expect(pushManager.subscribe).toHaveBeenCalledTimes(1)
})

test('signing out during a sync still leaves the browser unsubscribed', async () => {
  stubPush({ permission: 'granted' })
  await Promise.all([syncPush(getToken), disconnectPush()])
  expect(await getPushStatus()).toBe('off')
})

test('a failed change does not block the next one', async () => {
  stubPush({ permission: 'granted' })
  fetchMock.mockRejectedValueOnce(new Error('offline'))
  await expect(syncPush(getToken)).rejects.toThrow('offline')
  await syncPush(getToken)
  expect(await getPushStatus()).toBe('on')
})

test('disconnecting unsubscribes the browser', async () => {
  const { subscribeWith } = stubPush({ permission: 'granted' })
  subscribeWith()
  await disconnectPush()
  expect(await getPushStatus()).toBe('off')
})

test('a browser without push is unsupported and is left alone', async () => {
  expect(await getPushStatus()).toBe('unsupported')
  await syncPush(getToken)
  await disconnectPush()
  expect(fetchMock).not.toHaveBeenCalled()
})
