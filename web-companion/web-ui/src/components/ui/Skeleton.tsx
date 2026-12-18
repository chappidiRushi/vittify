/**
 * Structural skeletons matching Figma DataTable/TransactionRow State=Skeleton.
 */

export function SkeletonBlock({
  className = '',
  rounded = 'md',
}: {
  className?: string
  rounded?: 'sm' | 'md' | 'lg' | 'full'
}) {
  const radius =
    rounded === 'full'
      ? 'rounded-full'
      : rounded === 'lg'
        ? 'rounded-[var(--radius-large)]'
        : rounded === 'sm'
          ? 'rounded-[6px]'
          : 'rounded-[10px]'

  return (
    <div
      aria-hidden="true"
      className={`v-skeleton-shimmer bg-[var(--surface-highest)] ${radius} ${className}`}
    />
  )
}

export function SkeletonRowList({ rows = 4 }: { rows?: number }) {
  return (
    <div aria-hidden="true" className="flex flex-col gap-[var(--space-segmented-gap)]">
      {Array.from({ length: rows }, (_, idx) => (
        <div
          key={idx}
          className="flex h-16 items-center justify-between rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-4"
        >
          <div className="flex items-center gap-3">
            <SkeletonBlock className="h-9 w-9" />
            <div className="space-y-1.5">
              <SkeletonBlock className="h-3 w-40" rounded="sm" />
              <SkeletonBlock className="h-2.5 w-24" rounded="sm" />
            </div>
          </div>
          <SkeletonBlock className="h-3.5 w-20" rounded="sm" />
        </div>
      ))}
    </div>
  )
}
