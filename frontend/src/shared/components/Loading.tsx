export function Loading({ label = 'Loading' }: { label?: string }) {
  return (
    <div className="flex items-center justify-center gap-3 p-8 text-sm text-black/60">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-teal border-t-transparent" />
      {label}
    </div>
  )
}
