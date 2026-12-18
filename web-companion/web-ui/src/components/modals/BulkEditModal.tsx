import { useEffect, useState, type FormEvent } from 'react'
import { Dropdown } from 'primereact/dropdown'
import { InputText } from 'primereact/inputtext'
import { ChevronRight } from 'lucide-react'
import {
  useAccountsQuery,
  useCategoriesQuery,
  useCompanionMutations,
} from '../../hooks/useCompanionQueries'
import { resolveCategoryVisual } from '../../utils/categoryVisuals'
import { CategoryBadge } from '../financial/CategoryBadge'
import { useToast } from '../overlays/ToastHost'
import { useVittifyDialogHost, VittifyDialog } from '../overlays/VittifyDialog'
import { FormField } from '../ui/FormField'
import { VittifyButton } from '../ui/VittifyButton'
import { CategoryPickerModal } from './CategoryPickerModal'

interface BulkEditModalProps {
  open: boolean
  selectedIds: number[]
  onClose: () => void
  onApplied: () => void
}

const KEEP_SENTINEL = '__KEEP__'

/**
 * Figma Overlays/BulkEditModal: applies only changed fields across selected rows.
 */
export function BulkEditModal({
  open,
  selectedIds,
  onClose,
  onApplied,
}: BulkEditModalProps) {
  const { data: categories = [] } = useCategoriesQuery()
  const { data: accounts = [] } = useAccountsQuery()
  const { bulkUpdateTransactions } = useCompanionMutations()
  const { showToast } = useToast()
  const dialogHost = useVittifyDialogHost()

  const [category, setCategory] = useState('')
  const [subcategory, setSubcategory] = useState('')
  const [catPickerOpen, setCatPickerOpen] = useState(false)
  const [transactionType, setTransactionType] = useState(KEEP_SENTINEL)
  const [accountId, setAccountId] = useState(KEEP_SENTINEL)
  const [appendNoteTag, setAppendNoteTag] = useState('')

  useEffect(() => {
    if (open) {
      setCategory('')
      setSubcategory('')
      setCatPickerOpen(false)
      setTransactionType(KEEP_SENTINEL)
      setAccountId(KEEP_SENTINEL)
      setAppendNoteTag('')
    }
  }, [open])

  const typeOptions = [
    { label: 'Keep existing type', value: KEEP_SENTINEL },
    { label: 'Expense', value: 'EXPENSE' },
    { label: 'Income', value: 'INCOME' },
    { label: 'Transfer', value: 'TRANSFER' },
    { label: 'Investment', value: 'INVESTMENT' },
    { label: 'Credit', value: 'CREDIT' },
  ]

  const accountOptions = [
    { label: 'Keep existing account', value: KEEP_SENTINEL },
    ...accounts.map((a) => ({
      label: `${a.accountName || a.bankName} (••${a.accountLast4})`,
      value: a.id,
    })),
  ]

  const visual = resolveCategoryVisual(category || 'Miscellaneous', undefined, {
    subcategory,
  })

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    const nextType = transactionType === KEEP_SENTINEL ? '' : transactionType
    const nextAccount = accountId === KEEP_SENTINEL ? '' : accountId
    if (!category && !subcategory && !nextType && !nextAccount && !appendNoteTag.trim()) {
      onClose()
      return
    }
    try {
      const res = await bulkUpdateTransactions.mutateAsync({
        ids: selectedIds,
        category: category || null,
        subcategory: subcategory || null,
        transactionType: nextType || null,
        accountId: nextAccount || null,
        appendNoteTag: appendNoteTag.trim() || null,
      })
      showToast({
        message: `${res.affectedCount} transactions updated on phone.`,
        tone: 'mint',
      })
      onApplied()
      onClose()
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Bulk edit failed.',
        tone: 'coral',
      })
    }
  }

  return (
    <>
      <VittifyDialog
        open={open}
        onClose={onClose}
        title={`Bulk Edit ${selectedIds.length} Transactions`}
        description="Only changed fields are applied across selected rows."
        maxWidthPx={480}
      >
        <form onSubmit={handleSubmit} className="space-y-4 p-6">
          <div className="space-y-1.5">
            <span className="v-type-pill block text-[var(--text-secondary)]">
              Category &amp; Subcategory
            </span>
            <button
              type="button"
              onClick={() => setCatPickerOpen(true)}
              className="v-tactile v-squircle flex min-h-[52px] w-full cursor-pointer items-center justify-between gap-3 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-high)] px-3.5 py-2 text-left hover:border-[var(--accent-primary)]"
            >
              <div className="flex min-w-0 items-center gap-2.5">
                {category && (
                  <CategoryBadge
                    icon={visual.icon}
                    iconSrc={visual.iconSrc}
                    accentColor={visual.hexColor}
                    brandFill={visual.brandFill}
                    tone={visual.tone}
                    size="xs"
                  />
                )}
                <span className="truncate text-sm font-semibold text-[var(--text-primary)]">
                  {category
                    ? subcategory
                      ? `${category} · ${subcategory}`
                      : category
                    : 'Keep existing category'}
                </span>
              </div>
              <ChevronRight className="h-4 w-4 shrink-0 text-[var(--text-muted)]" aria-hidden="true" />
            </button>
          </div>

          <FormField id="bulk-type" label="Transaction Type">
            {(a11y) => (
              <Dropdown
                inputId={a11y.id}
                value={transactionType}
                options={typeOptions}
                appendTo={dialogHost ?? 'self'}
                onChange={(e) => setTransactionType(String(e.value ?? KEEP_SENTINEL))}
                className="vittify-select w-full"
              />
            )}
          </FormField>

          <FormField id="bulk-account" label="Account">
            {(a11y) => (
              <Dropdown
                inputId={a11y.id}
                value={accountId}
                options={accountOptions}
                appendTo={dialogHost ?? 'self'}
                onChange={(e) => setAccountId(String(e.value ?? KEEP_SENTINEL))}
                className="vittify-select w-full"
              />
            )}
          </FormField>

          <FormField id="bulk-note-tag" label="Append Note Tag">
            {(a11y) => (
              <InputText
                {...a11y}
                value={appendNoteTag}
                onChange={(e) => setAppendNoteTag(e.target.value)}
                placeholder="#weekend-run"
                className="vittify-input w-full"
              />
            )}
          </FormField>

          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={onClose}>
              Cancel
            </VittifyButton>
            <VittifyButton
              type="submit"
              variant="primary"
              loading={bulkUpdateTransactions.isPending}
            >
              Apply to {selectedIds.length} Rows
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      <CategoryPickerModal
        open={catPickerOpen}
        categories={categories}
        selectedCategory={category}
        selectedSubcategory={subcategory}
        allowClear
        onSelect={(cat, sub) => {
          setCategory(cat)
          setSubcategory(sub)
        }}
        onClose={() => setCatPickerOpen(false)}
      />
    </>
  )
}
