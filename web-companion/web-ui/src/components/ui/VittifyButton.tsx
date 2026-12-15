import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { Loader2, type LucideIcon } from 'lucide-react'
import { KeycapHint } from './KeycapHint'

export type VittifyButtonVariant = 'primary' | 'tonal' | 'outlined' | 'destructive' | 'ghost'
export type VittifyButtonSize = 'compact' | 'medium' | 'hero'

export interface VittifyButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: VittifyButtonVariant
  size?: VittifyButtonSize
  icon?: LucideIcon
  trailingKeycap?: string
  loading?: boolean
  fullWidth?: boolean
  children: ReactNode
}

const VARIANT_CLASSES: Record<VittifyButtonVariant, string> = {
  primary:
    'bg-[var(--accent-primary)] text-[var(--text-on-accent)] border border-transparent hover:bg-[var(--accent-primary-hover)]',
  tonal:
    'bg-[var(--surface-high)] text-[var(--text-primary)] border border-transparent hover:bg-[var(--surface-highest)]',
  outlined:
    'bg-transparent text-[var(--text-primary)] border border-[var(--border-hairline)] hover:bg-[var(--surface-high)]',
  destructive:
    'bg-[var(--financial-expense)] text-[var(--text-on-accent)] border border-transparent hover:opacity-90',
  ghost:
    'bg-transparent text-[var(--text-secondary)] border border-transparent hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]',
}

const SIZE_CLASSES: Record<VittifyButtonSize, string> = {
  compact: 'min-h-[44px] sm:min-h-[40px] px-3.5 text-xs',
  medium: 'min-h-[var(--size-btn-medium)] px-4.5 text-sm',
  hero: 'min-h-[52px] px-5 text-base',
}

/**
 * Figma Button component (Primary | Tonal | Outlined | Destructive | Ghost)
 * enforcing >=44-48px WCAG target sizes, loading state, and tactile motion.
 */
export function VittifyButton({
  variant = 'primary',
  size = 'medium',
  icon: Icon,
  trailingKeycap,
  loading = false,
  disabled = false,
  fullWidth = false,
  type = 'button',
  className = '',
  children,
  ...rest
}: VittifyButtonProps) {
  const isDisabled = disabled || loading

  return (
    <button
      type={type}
      disabled={isDisabled}
      aria-busy={loading || undefined}
      className={[
        'v-tactile v-squircle inline-flex cursor-pointer items-center justify-center gap-2 rounded-[var(--radius-button)] font-bold select-none',
        'disabled:cursor-not-allowed disabled:opacity-50',
        VARIANT_CLASSES[variant],
        SIZE_CLASSES[size],
        fullWidth ? 'w-full' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...rest}
    >
      {loading ? (
        <Loader2 className="h-4 w-4 shrink-0 animate-spin" aria-hidden="true" />
      ) : (
        Icon && <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
      )}
      <span>{children}</span>
      {trailingKeycap && (
        <KeycapHint keys={trailingKeycap} inverted={variant === 'primary' || variant === 'destructive'} />
      )}
    </button>
  )
}
