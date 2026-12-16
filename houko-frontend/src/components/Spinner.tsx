/** A centred spinner with a visible label, for loading states. */
export function Spinner({ label }: { label: string }) {
  return (
    <div role="status" className="flex flex-col items-center justify-center gap-3 py-16 text-sm text-muted-foreground">
      <span className="size-6 animate-spin rounded-full border-2 border-border border-t-primary" aria-hidden="true" />
      <p>{label}</p>
    </div>
  )
}
