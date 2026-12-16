import { render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { CompetitionsOnboardingPage } from './CompetitionsOnboardingPage.tsx'

vi.mock('@clerk/react', async () => (await import('../test-utils/clerkMock.tsx')).clerkMockModule)

const cricket = { id: 's1', slug: 'cricket', name: 'Cricket' }
const football = { id: 's2', slug: 'football', name: 'Football' }

const candidates = { id: 'c0', sportSlug: 'chess', slug: 'candidates-tournament', name: 'Candidates Tournament' }
const ipl = { id: 'c1', sportSlug: 'cricket', slug: 'ipl', name: 'Indian Premier League' }
const laLiga = { id: 'c2', sportSlug: 'football', slug: 'la-liga', name: 'La Liga' }
const premierLeague = { id: 'c3', sportSlug: 'football', slug: 'premier-league', name: 'Premier League' }

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status })
}

/** Answers GETs from the given selections; PUTs get `putResponse`. */
function stubApi({
  mySports = [cricket, football],
  myCompetitions = [] as (typeof ipl)[],
  putResponse = () => json({ competitions: [] }),
} = {}) {
  const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
    if (init?.method === 'PUT') return putResponse()
    if (path === '/api/v1/me/sports') return json({ sports: mySports })
    if (path === '/api/v1/me/competitions') return json({ competitions: myCompetitions })
    if (path === '/api/v1/competitions') return json([candidates, ipl, laLiga, premierLeague])
    throw new Error(`Unexpected request ${path}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage() {
  return render(
    <MemoryRouter initialEntries={['/onboarding/competitions']}>
      <Routes>
        <Route path="/onboarding/competitions" element={<CompetitionsOnboardingPage />} />
        <Route path="/onboarding/sports" element={<p>Sports step</p>} />
        <Route path="/onboarding/teams" element={<p>Teams step</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

async function selectAndContinue(name: string) {
  ;(await screen.findByRole('checkbox', { name })).click()
  await waitFor(() => expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled())
  screen.getByRole('button', { name: 'Continue' }).click()
}

afterEach(() => vi.unstubAllGlobals())

test('groups the competitions of the selected sports, with Continue disabled until one is chosen', async () => {
  stubApi()
  renderPage()

  expect(await screen.findByRole('heading', { name: 'Which competitions do you follow?' })).toBeInTheDocument()
  const cricketGroup = screen.getByRole('group', { name: 'Cricket' })
  const footballGroup = screen.getByRole('group', { name: 'Football' })
  expect(cricketGroup).toHaveTextContent('Indian Premier League')
  expect(footballGroup).toHaveTextContent('La Liga')
  expect(footballGroup).toHaveTextContent('Premier League')
  expect(screen.queryByText('Candidates Tournament')).not.toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'Continue' })).toBeDisabled()
})

test('pre-selects competitions the user already follows', async () => {
  stubApi({ myCompetitions: [laLiga] })
  renderPage()

  expect(await screen.findByRole('checkbox', { name: 'La Liga' })).toBeChecked()
  expect(screen.getByRole('checkbox', { name: 'Indian Premier League' })).not.toBeChecked()
  expect(screen.getByRole('button', { name: 'Continue' })).toBeEnabled()
})

test('saves the selection and goes to the teams step', async () => {
  const fetchMock = stubApi({ myCompetitions: [laLiga] })
  renderPage()

  await selectAndContinue('Indian Premier League')

  expect(await screen.findByText('Teams step')).toBeInTheDocument()
  const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')!
  expect(put[0]).toBe('/api/v1/me/competitions')
  expect(JSON.parse(put[1]!.body as string)).toEqual({ competitionIds: ['c1', 'c2'] })
})

test('shows a save error and keeps the selection', async () => {
  stubApi({
    putResponse: () => json({ detail: 'These competitions are not in your selected sports: IPL', status: 400 }, 400),
  })
  renderPage()

  await selectAndContinue('Indian Premier League')

  expect(await screen.findByRole('alert')).toHaveTextContent('not in your selected sports')
  expect(screen.getByRole('checkbox', { name: 'Indian Premier League' })).toBeChecked()
})

test('explains a missing profile right after sign-up', async () => {
  stubApi({ putResponse: () => json({ detail: 'Profile not found', status: 404 }, 404) })
  renderPage()

  await selectAndContinue('La Liga')

  expect(await screen.findByRole('alert')).toHaveTextContent('still being set up')
})

test('sends a user without sports back to the sports step', async () => {
  stubApi({ mySports: [] })
  renderPage()

  expect(await screen.findByText('Sports step')).toBeInTheDocument()
})

test('links back to the sports step', async () => {
  stubApi()
  renderPage()

  expect(await screen.findByRole('link', { name: 'Back' })).toHaveAttribute('href', '/onboarding/sports')
})

test('shows a load error with a working Retry button', async () => {
  const fetchMock = stubApi()
  fetchMock.mockResolvedValueOnce(json({ detail: 'An unexpected error occurred', status: 500 }, 500))
  renderPage()

  expect(await screen.findByRole('alert')).toHaveTextContent('An unexpected error occurred')
  screen.getByRole('button', { name: 'Retry' }).click()
  expect(await screen.findByRole('checkbox', { name: 'La Liga' })).toBeInTheDocument()
})
