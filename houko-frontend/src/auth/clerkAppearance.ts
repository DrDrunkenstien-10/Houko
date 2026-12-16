import type { ClerkProviderProps } from '@clerk/react'

/**
 * Clerk's components keep Clerk's default colours; the app's colour tokens in src/index.css are set to
 * match them. Only layout-level settings are overridden here.
 */
export const clerkAppearance: ClerkProviderProps['appearance'] = {
  cssLayerName: 'clerk',
  variables: {
    fontFamily: 'inherit',
    borderRadius: '0.625rem',
  },
}
