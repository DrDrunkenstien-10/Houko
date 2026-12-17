import { expect, test } from 'vitest'
import { reminderBody } from './reminderText.ts'

/** Local times, so the tests pass in any timezone. */
const now = new Date(2026, 11, 31, 20, 0)
const body = (start: Date) =>
  reminderBody({ eventId: 'e1', title: 'Barcelona vs Real Madrid', competition: 'La Liga', startTime: start.toISOString() }, now)
const time = (date: Date) => date.toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' })

test('says today, in local time', () => {
  const start = new Date(2026, 11, 31, 21, 0)
  expect(body(start)).toBe(`La Liga · Today at ${time(start)}`)
})

test('says tomorrow across a year end', () => {
  const start = new Date(2027, 0, 1, 20, 0)
  expect(body(start)).toBe(`La Liga · Tomorrow at ${time(start)}`)
})

test('gives the date of a later day', () => {
  const start = new Date(2027, 0, 2, 0, 30)
  const date = start.toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long' })
  expect(body(start)).toBe(`La Liga · ${date} at ${time(start)}`)
})
