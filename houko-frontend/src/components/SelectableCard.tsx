/** Shown on a card while its checkbox is checked (`group-has-checked`). Static, so built once. */
const checkMark = (
  <svg
    viewBox="0 0 20 20"
    fill="currentColor"
    aria-hidden="true"
    className="size-5 shrink-0 text-primary opacity-0 transition-opacity group-has-checked:opacity-100"
  >
    <path
      fillRule="evenodd"
      d="M16.7 5.3a1 1 0 0 1 0 1.4l-8 8a1 1 0 0 1-1.4 0l-4-4a1 1 0 1 1 1.4-1.4L8 12.6l7.3-7.3a1 1 0 0 1 1.4 0Z"
      clipRule="evenodd"
    />
  </svg>
)

/** A card that works as a checkbox: a real (visually hidden) input inside a label, so it stays accessible. */
export function SelectableCard({ label, checked, onChange }: { label: string; checked: boolean; onChange: () => void }) {
  return (
    <label className="group flex cursor-pointer items-center justify-between gap-2 rounded-xl border border-border bg-surface p-4 shadow-sm transition-colors hover:border-muted-foreground has-checked:border-primary has-checked:ring-1 has-checked:ring-primary has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary">
      <input type="checkbox" className="sr-only" checked={checked} onChange={onChange} />
      <span className="font-medium">{label}</span>
      {checkMark}
    </label>
  )
}
