import type { LucideIcon } from 'lucide-react'

export type StatusTone = 'mint' | 'lavender' | 'amber' | 'coral' | 'teal' | 'neutral'

interface StatusPillProps {
  icon: LucideIcon
  label: string
  tone?: StatusTone
  className?: string
}

const TONE_CLASSES: Record<StatusTone, string> = {
  mint: 'bg-[var(--accent-mint)]/15 text-[var(--accent-mint)]',
  lavender: 'bg-[var(--accent-lavender)]/15 text-[var(--accent-lavender)]',
  amber: 'bg-[var(--accent-amber)]/15 text-[var(--accent-amber)]',
  coral: 'bg-[var(--accent-coral)]/15 text-[var(--accent-coral)]',
  teal: 'bg-[var(--accent-teal)]/15 text-[var(--accent-teal)]',
  neutral: 'bg-[var(--surface-high)] text-[var(--text-secondary)]',
}

/**
 * Semantic status pill pairing icon and visible label text.
 */
export function StatusPill({
  icon: Icon,
  label,
  tone = 'neutral',
  className = '',
}: StatusPillProps) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-3.5 py-1 text-xs font-bold ${TONE_CLASSES[tone]} ${className}`}
    >
      <Icon className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
      <span>{label}</span>
    </span>
  )
}
