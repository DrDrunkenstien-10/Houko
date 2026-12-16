/** The Houko mark (public/favicon.svg's artwork, inverted in dark mode so it stays visible) and wordmark. */
export function Logo() {
  return (
    <span className="flex items-center gap-2.5">
      <svg viewBox="0 0 512 512" className="size-8" aria-hidden="true">
        <rect width="512" height="512" rx="96" fill="var(--foreground)" />
        <path d="M160 128v256M352 128v256M160 256h192" stroke="var(--background)" strokeWidth="56" strokeLinecap="round" />
      </svg>
      <span className="text-lg font-semibold tracking-tight">Houko</span>
    </span>
  )
}
