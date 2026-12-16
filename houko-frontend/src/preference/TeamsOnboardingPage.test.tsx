import { render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import { TeamsOnboardingPage } from './TeamsOnboardingPage.tsx'

vi.mock('@clerk/react', async () => (await import('../test-utils/clerkMock.tsx')).clerkMockModule)

const laLiga = { id: 'c1', sportSlug: 'football', slug: 'la-liga', name: 'La Liga' }
const ucl = { id: 'c2', sportSlug: 'football', slug: 'uefa-champions-league', name: 'UEFA Champions League' }

function team(id: string, name: string) {
  return { id, sportSlug: 'football', name, type: 'TEAM', country: null }
}
const barcelona = team('e1', 'Barcelona')
const realMadrid = team('e2', 'Real Madrid')
const bayern = team('e3', 'Bayern Munich')
const arsenal = team('e4', 'Arsenal')

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status })
}

/** Answers GETs from the given selections; PUTs get `putResponse`. */
function stubApi({
  myCompetitions = [laLiga, ucl],
  myFollows = [] as (typeof barcelona)[],
  putResponse = () => json({ follows: [] }),
} = {}) {
  const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
    if (init?.method === 'PUT') return putResponse()
    if (path === '/api/v1/me/competitions') return json({ competitions: myCompetitions })
    if (path === '/api/v1/me/follows') return json({ follows: myFollows })
    if (path.startsWith('/api/v1/competitions/entities?')) {
      return json([
        { competitionId: 'c1', entities: [barcelona, realMadrid] },
        { competitionId: 'c2', entities: [barcelona, bayern] },
      ])
    }
    throw new Error(`Unexpected request ${path}`)
  })
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function renderPage() {
  return render(
    <MemoryRouter initialEntries={['/onboarding/teams']}>
      <Routes>
        <Route path="/onboarding/teams" element={<TeamsOnboardingPage />} />
        <Route path="/onboarding/competitions" element={<p>Competitions step</p>} />
        <Route path="/" element={<p>Home page</p>} />
      </Routes>
    </MemoryRouter>,
  )
}

function putBody(fetchMock: ReturnType<typeof stubApi>) {
  const put = fetchMock.mock.calls.find(([, init]) => init?.method === 'PUT')!
  expect(put[0]).toBe('/api/v1/me/follows')
  return JSON.parse(put[1]!.body as string) as { entityIds: string[] }
}

afterEach(() => vi.unstubAllGlobals())

test('groups teams by followed competition, asking for all of them in one request', async () => {
  const fetchMock = stubApi()
  renderPage()

  expect(await screen.findByRole('heading', { name: 'Follow teams and players' })).toBeInTheDocument()
  const laLigaGroup = screen.getByRole('group', { name: 'La Liga' })
  expect(within(laLigaGroup).getByRole('checkbox', { name: 'Barcelona' })).toBeInTheDocument()
  expect(within(laLigaGroup).getByRole('checkbox', { name: 'Real Madrid' })).toBeInTheDocument()
  expect(within(screen.getByRole('group', { name: 'UEFA Champions League' })).getByRole('checkbox', { name: 'Bayern Munich' })).toBeInTheDocument()
  expect(screen.queryByRole('group', { name: 'Also following' })).not.toBeInTheDocument()
  expect(fetchMock).toHaveBeenCalledWith('/api/v1/competitions/entities?competition=c1&competition=c2', expect.anything())
})

test('keeps a team that is in two competitions in sync', async () => {
  stubApi()
  renderPage()

  const [inLaLiga, inUcl] = await screen.findAllByRole('checkbox', { name: 'Barcelona' })
  inLaLiga.click()

  await waitFor(() => expect(inUcl).toBeChecked())
  expect(inLaLiga).toBeChecked()
})

test('shows follows outside the followed competitions under "Also following", pre-selected', async () => {
  stubApi({ myFollows: [barcelona, arsenal] })
  renderPage()

  const elsewhere = await screen.findByRole('group', { name: 'Also following' })
  expect(within(elsewhere).getByRole('checkbox', { name: 'Arsenal' })).toBeChecked()
  expect(within(elsewhere).queryByRole('checkbox', { name: 'Barcelona' })).not.toBeInTheDocument()
  for (const card of screen.getAllByRole('checkbox', { name: 'Barcelona' })) expect(card).toBeChecked()
})

test('saves the follow list and goes to the home page', async () => {
  const fetchMock = stubApi({ myFollows: [arsenal] })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Bayern Munich' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Bayern Munich' })).toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByText('Home page')).toBeInTheDocument()
  expect(putBody(fetchMock).entityIds.toSorted()).toEqual(['e3', 'e4'])
})

test('saves an empty list when nothing is selected', async () => {
  const fetchMock = stubApi({ myFollows: [arsenal] })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Arsenal' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Arsenal' })).not.toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByText('Home page')).toBeInTheDocument()
  expect(putBody(fetchMock)).toEqual({ entityIds: [] })
})

test('Skip leaves without saving', async () => {
  const fetchMock = stubApi()
  renderPage()

  ;(await screen.findByRole('link', { name: 'Skip for now' })).click()

  expect(await screen.findByText('Home page')).toBeInTheDocument()
  expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'PUT')).toBe(false)
})

test('links back to the competitions step', async () => {
  stubApi()
  renderPage()

  expect(await screen.findByRole('link', { name: 'Back' })).toHaveAttribute('href', '/onboarding/competitions')
})

test('sends a user without competitions back to the competitions step', async () => {
  stubApi({ myCompetitions: [] })
  renderPage()

  expect(await screen.findByText('Competitions step')).toBeInTheDocument()
})

test('shows a save error and keeps the selection', async () => {
  stubApi({ putResponse: () => json({ detail: 'Profile not found', status: 404 }, 404) })
  renderPage()

  ;(await screen.findByRole('checkbox', { name: 'Real Madrid' })).click()
  await waitFor(() => expect(screen.getByRole('checkbox', { name: 'Real Madrid' })).toBeChecked())
  screen.getByRole('button', { name: 'Continue' }).click()

  expect(await screen.findByRole('alert')).toHaveTextContent('still being set up')
  expect(screen.getByRole('checkbox', { name: 'Real Madrid' })).toBeChecked()
})

test('shows a load error with a working Retry button', async () => {
  const fetchMock = stubApi()
  fetchMock.mockResolvedValueOnce(json({ detail: 'An unexpected error occurred', status: 500 }, 500))
  renderPage()

  expect(await screen.findByRole('alert')).toHaveTextContent('An unexpected error occurred')
  screen.getByRole('button', { name: 'Retry' }).click()
  expect(await screen.findByRole('group', { name: 'La Liga' })).toBeInTheDocument()
})
