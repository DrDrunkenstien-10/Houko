import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { SportsOnboardingPage } from './SportsOnboardingPage.tsx'

vi.mock('@clerk/react', async () => (await import('../test-utils/clerkMock.tsx')).clerkMockModule)

const sports = [
  { id: '1', slug: 'chess', name: 'Chess' },
  { id: '2', slug: 'cricket', name: 'Cricket' },
  { id: '3', slug: 'football', name: 'Football' },
  { id: '4', slug: 'formula1', name: 'Formula 1' },
]

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status })
}

const ipl = { id: 'c1', sportSlug: 'cricket', slug: 'ipl', name: 'Indian Premier League' }
const laLiga = { id: 'c2', sportSlug: 'football', slug: 'la-liga', name: 'La Liga' }
const mumbaiIndians = { id: 'e1', sportSlug: 'cricket', name: 'Mumbai Indians', type: 'TEAM', country: 'India' }
const barcelona = { id: 'e2', sportSlug: 'football', name: 'Barcelona', type: 'TEAM', country: 'Spain' }

/** Answers GETs from the given selections; PUTs get `putResponse`. */
function stubApi({
  mine = [] as typeof sports,
  myCompetitions = [] as (typeof ipl)[],
  myFollows = [] as (typeof barcelona)[],
  putResponse = () => json({ sports: [] }),
} = {}) {
  const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
    if (init?.method === 'PUT') return putResponse()
    if (path === '/api/v1/sports') return json(sports)
    if (path === '/api/v1/me/sports') return json({ sports: mine })
    if (path === '/api/v1/me/competitions') return json({ competitions: myCompetitions })
    if (path === '/api/v1/me/follows') return json({ follows: myFollows })
    throw new Error(`Unexpected request ${path}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage() {
  return render(
    <MemoryRouter initialEntries={['/onboarding/sports']}>
      <Routes>
        <Route path="/onboarding/sports" element={<SportsOnboardingPage />} />
        <Route path="/onboarding/competitions" element={<p>Competitions step</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

beforeEach(() => {
  stubApi()
})

afterEach(() => vi.unstubAllGlobals())

test('lists the sports, with Continue disabled until one is selected', async () => {
  renderPage()

  expect(await screen.findByRole('heading', { name: 'Which sports do you follow?' })).toBeInTheDocument()
  for (const sport of sports) {
    expect(screen.getByRole('checkbox', { name: sport.name })).not.toBeChecked()
  }
  expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled()

  screen.getByRole('checkbox', { name: 'Cricket' }).click()
  await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled())
})

test('pre-selects sports the user already chose', async () => {
  stubApi({ mine: [sports[0]] })

  renderPage()

  expect(await screen.findByRole('checkbox', { name: 'Chess' })).toBeChecked()
  expect(screen.getByRole('checkbox', { name: 'Football' })).not.toBeChecked()
  expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled()
})

test('saves the selection and goes to the competitions step', async () => {
  const fetchMock = stubApi()
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Formula 1' })).click()
  screen.getByRole('checkbox', { name: 'Cricket' }).click()
  await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByText('Competitions step')).toBeInTheDocument()
  const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')!
  expect(put[0]).toBe('/api/v1/me/sports')
  expect(new Headers(put[1]!.headers).get('Content-Type')).toBe('application/json')
  expect(JSON.parse(put[1]!.body as string)).toEqual({ sports: ['cricket', 'formula1'] })
})

test('shows a save error and keeps the selection', async () => {
  stubApi({ putResponse: () => json({ title: 'Bad Request', detail: 'Unknown or unsupported sports: chess', status: 400 }, 400) })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Chess' })).click()
  await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByRole('alert')).toHaveTextContent('Unknown or unsupported sports: chess')
  expect(screen.getByRole('checkbox', { name: 'Chess' })).toBeChecked()
  expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled()
})

test('explains a missing profile right after sign-up', async () => {
  stubApi({ putResponse: () => json({ title: 'Not Found', detail: 'Profile not found', status: 404 }, 404) })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Chess' })).click()
  await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByRole('alert')).toHaveTextContent('still being set up')
})

test('shows a load error with a working Retry button', async () => {
  const fetchMock = stubApi()
  fetchMock.mockResolvedValueOnce(json({ title: 'Internal Server Error', detail: 'An unexpected error occurred', status: 500 }, 500))

  renderPage()

  expect(await screen.findByRole('alert')).toHaveTextContent('An unexpected error occurred')
  screen.getByRole('button', { name: 'Retry' }).click()
  expect(await screen.findByRole('checkbox', { name: 'Chess' })).toBeInTheDocument()
})

test('asks before unfollowing the competitions and teams of a removed sport, and Cancel saves nothing', async () => {
  const fetchMock = stubApi({
    mine: [sports[1], sports[2]],
    myCompetitions: [ipl, laLiga],
    myFollows: [mumbaiIndians, barcelona],
  })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Cricket' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Cricket' })).not.toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()

  const dialog = await screen.findByRole('alertdialog', { name: 'Unfollow these?' })
  expect(dialog).toHaveTextContent('Removing Cricket also unfollows:')
  expect(dialog).toHaveTextContent('Indian Premier League')
  expect(dialog).toHaveTextContent('Mumbai Indians')
  expect(dialog).not.toHaveTextContent('La Liga')
  expect(dialog).not.toHaveTextContent('Barcelona')
  expect(dialog).toHaveFocus()

  screen.getByRole('button', { name: 'Cancel' }).click()
  await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument())
  expect(screen.getByRole('checkbox', { name: 'Cricket' })).not.toBeChecked()
  expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'PUT')).toBe(false)
})

test('saves after the user confirms unfollowing', async () => {
  const fetchMock = stubApi({ mine: [sports[1], sports[2]], myCompetitions: [ipl, laLiga] })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Cricket' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Cricket' })).not.toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()
  ;(await screen.findByRole('button', { name: 'Remove and continue' })).click()

  expect(await screen.findByText('Competitions step')).toBeInTheDocument()
  const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')!
  expect(JSON.parse(put[1]!.body as string)).toEqual({ sports: ['football'] })
})

test('saves without asking when the removed sport has no followed competitions', async () => {
  stubApi({ mine: [sports[0], sports[2]], myCompetitions: [laLiga] })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Chess' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Chess' })).not.toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByText('Competitions step')).toBeInTheDocument()
  expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument()
})

test('asks when the removed sport has only followed teams or players', async () => {
  stubApi({ mine: [sports[1], sports[2]], myFollows: [mumbaiIndians] })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Cricket' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Cricket' })).not.toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByRole('alertdialog')).toHaveTextContent('Mumbai Indians')
})
