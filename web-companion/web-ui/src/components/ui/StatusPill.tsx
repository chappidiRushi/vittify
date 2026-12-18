import type { LucideIcon } from 'lucide-react'
import type { StatusTone } from '../../theme/tokens'

export type { StatusTone }

interface StatusPillProps {
  icon?: LucideIcon
  label: string
  tone?: StatusTone
  live?: boolean
  className?: string
}

const TONE_CLASSES: Record<StatusTone, string> = {
  mint: 'bg-[color-mix(in_oklab,var(--financial-income)_16%,transparent)] text-[var(--financial-income)]',
  lavender: 'bg-[color-mix(in_oklab,var(--accent-primary)_16%,transparent)] text-[var(--accent-primary)]',
  coral: 'bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] text-[var(--financial-expense)]',
  amber: 'bg-[color-mix(in_oklab,var(--financial-credit)_16%,transparent)] text-[var(--financial-credit)]',
  teal: 'bg-[color-mix(in_oklab,var(--financial-investment)_16%,transparent)] text-[var(--financial-investment)]',
  neutral: 'bg-[var(--surface-high)] text-[var(--text-secondary)]',
}

/**
 * Figma StatusPill (Tone = Mint | Lavender | Coral | Amber | Teal | Neutral).
 */
export function StatusPill({
  icon: Icon,
  label,
  tone = 'neutral',
  live = false,
  className = '',
}: StatusPillProps) {
  return (
    <span
      role={live ? 'status' : undefined}
      className={[
        'v-status-pill v-type-pill inline-flex items-center gap-1.5 rounded-full px-3 py-1 select-none',
        TONE_CLASSES[tone],
        live ? 'v-live-pulse' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      {Icon && <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />}
      <span>{label}</span>
    </span>
  )
}
