import type { ReactNode } from 'react'
import type { LucideIcon } from 'lucide-react'
import { SurfaceCard } from './SurfaceCard'

interface EmptyStateProps {
  icon: LucideIcon
  title: string
  description: string
  badge?: ReactNode
  action?: ReactNode
  className?: string
}

/**
 * Calm, human empty / ready state platter following Vittify voice guidelines.
 */
export function EmptyState({
  icon: Icon,
  title,
  description,
  badge,
  action,
  className = '',
}: EmptyStateProps) {
  return (
    <SurfaceCard
      variant="low"
      radius="platter"
      padding="expressive"
      className={`flex flex-col items-start gap-4 ${className}`}
    >
      <div className="flex w-full flex-wrap items-center justify-between gap-3">
        <div className="v-squircle flex h-12 w-12 items-center justify-center rounded-[var(--radius-badge)] bg-[var(--surface-high)] text-[var(--accent-primary)]">
          <Icon className="h-6 w-6" aria-hidden="true" />
        </div>
        {badge}
      </div>
      <div className="max-w-xl space-y-1.5">
        <h2 className="v-type-h2 m-0 text-[var(--text-primary)]">{title}</h2>
        <p className="v-type-body m-0 text-[var(--text-secondary)]">{description}</p>
      </div>
      {action && <div className="pt-1">{action}</div>}
    </SurfaceCard>
  )
}
