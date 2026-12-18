import type { ReactNode } from 'react'

export interface FormFieldA11yProps {
  id: string
  'aria-describedby'?: string
  'aria-invalid'?: boolean
}

interface FormFieldProps {
  id: string
  label: string
  required?: boolean
  hint?: string
  error?: string
  children: (a11yProps: FormFieldA11yProps) => ReactNode
}

/**
 * Figma FormField wrapper placing labels and hints above controls via aria-describedby,
 * and announcing validation errors via role="alert".
 */
export function FormField({ id, label, required = false, hint, error, children }: FormFieldProps) {
  const hintId = hint ? `${id}-hint` : undefined
  const errorId = error ? `${id}-error` : undefined
  const describedBy = [hintId, errorId].filter(Boolean).join(' ') || undefined

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="v-type-pill block text-[var(--text-secondary)]">
        {label}
        {required && (
          <span className="ml-1 text-[var(--financial-expense)]" aria-hidden="true">
            *
          </span>
        )}
      </label>
      {hint && (
        <p id={hintId} className="v-type-caption m-0 text-[var(--text-muted)]">
          {hint}
        </p>
      )}
      {children({
        id,
        'aria-describedby': describedBy,
        'aria-invalid': error ? true : undefined,
      })}
      {error && (
        <p id={errorId} role="alert" className="v-type-caption m-0 font-semibold text-[var(--financial-expense)]">
          {error}
        </p>
      )}
    </div>
  )
}
