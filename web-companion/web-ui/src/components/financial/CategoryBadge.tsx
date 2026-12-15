import type { LucideIcon } from 'lucide-react'
import type { BadgeTone } from '../../theme/tokens'

interface CategoryBadgeProps {
  icon: LucideIcon
  tone?: BadgeTone
  size?: 'default' | 'compact'
  className?: string
}

/**
 * Figma CategoryBadge (44x44 14px squircle or 38x38 12px compact row badge).
 */
export function CategoryBadge({
  icon: Icon,
  tone = 'neutral',
  size = 'default',
  className = '',
}: CategoryBadgeProps) {
  const sizeClass =
    size === 'compact'
      ? 'h-[38px] w-[38px] rounded-[12px]'
      : 'h-[var(--size-badge)] w-[var(--size-badge)] rounded-[var(--radius-badge)]'

  const iconClass = size === 'compact' ? 'h-[18px] w-[18px]' : 'h-5 w-5'

  return (
    <span
      aria-hidden="true"
      style={{
        backgroundColor: `var(--badge-${tone}-bg)`,
        color: `var(--badge-${tone}-fg)`,
      }}
      className={`v-squircle inline-flex shrink-0 items-center justify-center ${sizeClass} ${className}`}
    >
      <Icon className={iconClass} />
    </span>
  )
}
