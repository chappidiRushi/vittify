import { useId } from 'react'

interface SwitchProps {
  id?: string
  checked: boolean
  disabled?: boolean
  onChange: (checked: boolean) => void
  label?: string
  description?: string
  'aria-label'?: string
  className?: string
}

/**
 * Figma SelectionControls Switch (52x32 pill) with >=48px vertical touch envelope.
 */
export function Switch({
  id,
  checked,
  disabled = false,
  onChange,
  label,
  description,
  'aria-label': ariaLabel,
  className = '',
}: SwitchProps) {
  const generatedId = useId()
  const controlId = id ?? generatedId

  const switchButton = (
    <button
      id={controlId}
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={!label ? ariaLabel : undefined}
      disabled={disabled}
      onClick={() => onChange(!checked)}
      className={[
        'v-tactile relative inline-flex h-[32px] w-[52px] shrink-0 cursor-pointer items-center rounded-full border-0 p-1 transition-colors',
        'disabled:cursor-not-allowed disabled:opacity-50',
        checked ? 'bg-[var(--accent-primary)]' : 'bg-[var(--surface-highest)]',
      ].join(' ')}
    >
      <span
        aria-hidden="true"
        className={[
          'h-6 w-6 rounded-full transition-transform',
          checked
            ? 'translate-x-5 bg-[var(--text-on-accent)]'
            : 'translate-x-0 bg-[var(--text-secondary)]',
        ].join(' ')}
      />
    </button>
  )

  if (!label) {
    return (
      <span className={`inline-flex min-h-[var(--size-min-touch)] items-center ${className}`}>
        {switchButton}
      </span>
    )
  }

  return (
    <div
      className={`flex min-h-[var(--size-min-touch)] items-center justify-between gap-4 ${className}`}
    >
      <label htmlFor={controlId} className="cursor-pointer select-none">
        <span className="v-type-title-row block text-[var(--text-primary)]">{label}</span>
        {description && (
          <span className="v-type-caption mt-0.5 block text-[var(--text-secondary)]">
            {description}
          </span>
        )}
      </label>
      {switchButton}
    </div>
  )
}
