import { Edit3, Trash2 } from 'lucide-react'
import { VittifyButton } from './VittifyButton'

interface BulkActionBarProps {
  selectedCount: number
  summaryLabel?: string
  onBulkEdit?: () => void
  onBulkDelete?: () => void
  onClear: () => void
  className?: string
}

/**
 * Figma DataTable/BulkActionBar (9:168) for multi-row operations with Esc dismissal.
 */
export function BulkActionBar({
  selectedCount,
  summaryLabel,
  onBulkEdit,
  onBulkDelete,
  onClear,
  className = '',
}: BulkActionBarProps) {
  if (selectedCount <= 0) return null

  return (
    <div
      role="region"
      aria-label="Bulk selection actions"
      className={[
        'v-squircle flex flex-wrap items-center justify-between gap-3 rounded-[var(--radius-button)] border border-[color-mix(in_oklab,var(--accent-primary)_45%,transparent)] bg-[var(--surface-highest)] px-4 py-2.5 shadow-[var(--shadow-standard)]',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      <p className="v-type-title-row m-0 text-[var(--text-primary)]">
        {selectedCount} selected
        {summaryLabel && (
          <span className="ml-2 font-mono text-[var(--text-secondary)]">· {summaryLabel}</span>
        )}
      </p>

      <div className="flex flex-wrap items-center gap-2">
        {onBulkEdit && (
          <VittifyButton variant="primary" size="compact" icon={Edit3} onClick={onBulkEdit}>
            Bulk Edit
          </VittifyButton>
        )}
        {onBulkDelete && (
          <button
            type="button"
            onClick={onBulkDelete}
            className="v-tactile v-squircle inline-flex min-h-[44px] cursor-pointer items-center gap-1.5 rounded-[var(--radius-badge)] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_20%,transparent)] px-3.5 text-xs font-bold text-[var(--financial-expense)] sm:min-h-[38px]"
          >
            <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
            <span>Delete</span>
          </button>
        )}
        <VittifyButton variant="tonal" size="compact" onClick={onClear} aria-label="Clear selection">
          <span className="font-mono text-[11px]">Esc</span>
        </VittifyButton>
      </div>
    </div>
  )
}
