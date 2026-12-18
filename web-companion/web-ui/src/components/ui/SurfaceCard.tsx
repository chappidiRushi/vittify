import type { HTMLAttributes, ReactNode } from 'react'

export type SurfaceVariant = 'canvas' | 'low' | 'container' | 'high' | 'highest'
export type SurfaceElevation = 'none' | 'subtle' | 'standard' | 'modal'
export type SurfaceRadius = 'input' | 'button' | 'large' | 'platter' | 'sheet'
export type SurfacePadding = 'none' | 'compact' | 'standard' | 'comfortable' | 'expressive'

export interface SurfaceCardProps extends HTMLAttributes<HTMLDivElement> {
  variant?: SurfaceVariant
  elevation?: SurfaceElevation
  radius?: SurfaceRadius
  padding?: SurfacePadding
  bordered?: boolean
  interactive?: boolean
  livePulse?: boolean
  children: ReactNode
}

const VARIANT_CLASSES: Record<SurfaceVariant, string> = {
  canvas: 'bg-[var(--surface-canvas)]',
  low: 'bg-[var(--surface-low)]',
  container: 'bg-[var(--surface-container)]',
  high: 'bg-[var(--surface-high)]',
  highest: 'bg-[var(--surface-highest)]',
}

const ELEVATION_CLASSES: Record<SurfaceElevation, string> = {
  none: '',
  subtle: 'shadow-[var(--shadow-subtle)]',
  standard: 'shadow-[var(--shadow-standard)]',
  modal: 'shadow-[var(--shadow-modal)]',
}

const RADIUS_CLASSES: Record<SurfaceRadius, string> = {
  input: 'rounded-[var(--radius-input)]',
  button: 'rounded-[var(--radius-button)]',
  large: 'rounded-[var(--radius-large)]',
  platter: 'rounded-[var(--radius-platter)]',
  sheet: 'rounded-[var(--radius-sheet)]',
}

const PADDING_CLASSES: Record<SurfacePadding, string> = {
  none: 'p-0',
  compact: 'p-[var(--space-compact)]',
  standard: 'p-[var(--space-standard)]',
  comfortable: 'p-[var(--space-comfortable)]',
  expressive: 'p-[var(--space-expressive)]',
}

/**
 * Unified Material 3 Expressive squircle platter (Surface + Hairline + Elevation).
 */
export function SurfaceCard({
  variant = 'low',
  elevation = 'none',
  radius = 'platter',
  padding = 'comfortable',
  bordered = true,
  interactive = false,
  livePulse = false,
  className = '',
  children,
  ...rest
}: SurfaceCardProps) {
  return (
    <div
      className={[
        'v-surface-card v-squircle',
        VARIANT_CLASSES[variant],
        ELEVATION_CLASSES[elevation],
        RADIUS_CLASSES[radius],
        PADDING_CLASSES[padding],
        bordered ? 'border border-[var(--border-hairline)]' : 'border-0',
        interactive ? 'v-tactile hover:bg-[var(--surface-high)] cursor-pointer' : '',
        livePulse ? 'v-live-pulse border-[var(--financial-income)]' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...rest}
    >
      {children}
    </div>
  )
}
