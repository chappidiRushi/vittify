import { useEffect, useId, useRef } from 'react'
import { Check, Minus } from 'lucide-react'

interface CheckboxProps {
  id?: string
  checked: boolean
  indeterminate?: boolean
  disabled?: boolean
  onChange: (checked: boolean) => void
  label?: string
  'aria-label'?: string
  className?: string
}

/**
 * Figma SelectionControls Checkbox (Unchecked | Checked | Indeterminate)
 * backed by a native <input type="checkbox"> for keyboard & screen-reader parity.
 */
export function Checkbox({
  id,
  checked,
  indeterminate = false,
  disabled = false,
  onChange,
  label,
  'aria-label': ariaLabel,
  className = '',
}: CheckboxProps) {
  const generatedId = useId()
  const inputId = id ?? generatedId
  const inputRef = useRef<HTMLInputElement | null>(null)

  useEffect(() => {
    if (inputRef.current) {
      inputRef.current.indeterminate = indeterminate
    }
  }, [indeterminate])

  const active = checked || indeterminate

  return (
    <label
      htmlFor={inputId}
      className={[
        'inline-flex min-h-[44px] min-w-[44px] cursor-pointer items-center gap-2.5 select-none',
        disabled ? 'cursor-not-allowed opacity-50' : '',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      <span className="relative inline-flex h-[44px] w-[44px] shrink-0 items-center justify-center">
        <input
          ref={inputRef}
          id={inputId}
          type="checkbox"
          checked={checked}
          disabled={disabled}
          aria-label={!label ? ariaLabel : undefined}
          onChange={(e) => onChange(e.target.checked)}
          className="peer absolute inset-0 m-0 h-full w-full cursor-pointer opacity-0"
        />
        <span
          aria-hidden="true"
          className={[
            'v-squircle pointer-events-none flex h-[22px] w-[22px] items-center justify-center rounded-[7px] border-2 transition-colors',
            'peer-focus-visible:outline peer-focus-visible:outline-[2px] peer-focus-visible:outline-offset-2 peer-focus-visible:outline-[var(--border-focus-ring)]',
            active
              ? 'border-[var(--accent-primary)] bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
              : 'border-[var(--text-secondary)] bg-transparent text-transparent',
          ].join(' ')}
        >
          {indeterminate ? (
            <Minus className="h-3.5 w-3.5 stroke-[3]" />
          ) : checked ? (
            <Check className="h-3.5 w-3.5 stroke-[3]" />
          ) : null}
        </span>
      </span>
      {label && <span className="v-type-title-row text-[var(--text-primary)]">{label}</span>}
    </label>
  )
}
