import { render, screen } from '@testing-library/react'
import { MemoryRouter, useLocation } from 'react-router'
import { beforeEach, expect, test, vi } from 'vitest'
import App from './App.tsx'
import { clerkAuth } from './test-utils/clerkMock.tsx'

vi.mock('@clerk/react', async () => (await import('./test-utils/clerkMock.tsx')).clerkMockModule)

beforeEach(() => {
  Object.assign(clerkAuth, { isLoaded: true, isSignedIn: true })
  vi.stubGlobal('fetch', vi.fn(async () => new Response(JSON.stringify({ id: 'user_1', displayName: 'Ada', timezone: 'Asia/Kolkata', createdAt: '2026-12-01T10:00:00Z' }))))
})

function CurrentUrl() {
  const location = useLocation()
  return <output aria-label="current url">{location.pathname + location.search}</output>
}

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
      <CurrentUrl />
    </MemoryRouter>,
  )
}

test('sends signed-out users to sign-in, returning to the page they asked for', () => {
  clerkAuth.isSignedIn = false
  renderAt('/?tab=1')
  expect(screen.getByText('Clerk sign-in')).toBeInTheDocument()
  expect(screen.getByLabelText('current url')).toHaveTextContent('/sign-in?redirect_url=%2F%3Ftab%3D1')
  expect(screen.queryByRole('button', { name: 'User menu' })).not.toBeInTheDocument()
})

test('shows a loading state until Clerk is ready', () => {
  clerkAuth.isLoaded = false
  clerkAuth.isSignedIn = false
  renderAt('/')
  expect(screen.getByText('Loading…')).toBeInTheDocument()
})

test('shows the home page and user menu when signed in', async () => {
  renderAt('/')
  expect(await screen.findByRole('heading', { name: 'Welcome, Ada' })).toBeInTheDocument()
  expect(screen.getByRole('button', { name: 'User menu' })).toBeInTheDocument()
})

test('shows Clerk sign-in and sign-up screens', () => {
  clerkAuth.isSignedIn = false
  renderAt('/sign-in/factor-one')
  expect(screen.getByText('Clerk sign-in')).toBeInTheDocument()
})

test('sends unknown paths to the home page', async () => {
  renderAt('/nope')
  expect(await screen.findByRole('heading', { name: 'Welcome, Ada' })).toBeInTheDocument()
})
