import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import './index.css'
import App from './App.tsx'
import { ClerkWithRouter } from './auth/ClerkWithRouter.tsx'

const publishableKey = import.meta.env.VITE_CLERK_PUBLISHABLE_KEY
if (!publishableKey) {
  throw new Error('VITE_CLERK_PUBLISHABLE_KEY is not set. Copy .env.example to .env.local and add your Clerk key.')
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <ClerkWithRouter publishableKey={publishableKey}>
        <App />
      </ClerkWithRouter>
    </BrowserRouter>
  </StrictMode>,
)
