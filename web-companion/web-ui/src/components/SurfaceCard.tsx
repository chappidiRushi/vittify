import type { HTMLAttributes, ReactNode } from 'react'

export type SurfaceVariant = 'low' | 'container' | 'high'

interface SurfaceCardProps extends HTMLAttributes<HTMLDivElement> {
  variant?: SurfaceVariant
  children: ReactNode
}

const VARIANT_CLASSES: Record<SurfaceVariant, string> = {
  low: 'bg-[var(--surface-low)]',
  container: 'bg-[var(--surface-container)]',
  high: 'bg-[var(--surface-high)]',
}

/**
 * Reusable Material 3 Expressive squircle platter.
 */
export function SurfaceCard({
  variant = 'low',
  className = '',
  children,
  ...rest
}: SurfaceCardProps) {
  return (
    <div
      className={`v-surface-card rounded-[28px] p-6 ${VARIANT_CLASSES[variant]} ${className}`}
      {...rest}
    >
      {children}
    </div>
  )
}
