import type { HTMLAttributes, ReactNode } from 'react'

export type ListItemPosition = 'top' | 'middle' | 'bottom' | 'single'

const POSITION_RADII: Record<ListItemPosition, string> = {
  top: 'rounded-t-[var(--radius-large)] rounded-b-[var(--radius-xs)]',
  middle: 'rounded-[var(--radius-xs)]',
  bottom: 'rounded-t-[var(--radius-xs)] rounded-b-[var(--radius-large)]',
  single: 'rounded-[var(--radius-large)]',
}

export function resolveListPosition(index: number, count: number): ListItemPosition {
  if (count <= 1) return 'single'
  if (index === 0) return 'top'
  if (index === count - 1) return 'bottom'
  return 'middle'
}

interface SegmentedListProps extends HTMLAttributes<HTMLUListElement> {
  children: ReactNode
}

/**
 * Figma 3. Squircle Geometry & Segmented Lists (3px segmented gaps).
 */
export function SegmentedList({ className = '', children, ...rest }: SegmentedListProps) {
  return (
    <ul
      role="list"
      className={`m-0 flex list-none flex-col gap-[var(--space-segmented-gap)] p-0 ${className}`}
      {...rest}
    >
      {children}
    </ul>
  )
}

interface SegmentedListItemProps extends HTMLAttributes<HTMLLIElement> {
  position: ListItemPosition
  variant?: 'container' | 'high' | 'low'
  selected?: boolean
  livePulse?: boolean
  children: ReactNode
}

const ITEM_BG = {
  low: 'bg-[var(--surface-low)]',
  container: 'bg-[var(--surface-container)]',
  high: 'bg-[var(--surface-high)]',
}

export function SegmentedListItem({
  position,
  variant = 'container',
  selected = false,
  livePulse = false,
  className = '',
  children,
  ...rest
}: SegmentedListItemProps) {
  return (
    <li
      className={[
        'v-surface-card v-squircle border transition-colors',
        POSITION_RADII[position],
        selected
          ? 'border-[var(--accent-primary)] bg-[color-mix(in_oklab,var(--accent-primary)_10%,var(--surface-high))]'
          : livePulse
            ? 'v-live-pulse border-[var(--financial-income)] bg-[color-mix(in_oklab,var(--financial-income)_10%,var(--surface-container))]'
            : `border-[var(--border-hairline)] ${ITEM_BG[variant]}`,
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...rest}
    >
      {children}
    </li>
  )
}
