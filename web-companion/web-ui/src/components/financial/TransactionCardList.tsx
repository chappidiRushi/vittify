import { useMemo, useState } from 'react'
import { ChevronLeft, ChevronRight, Edit3, Trash2 } from 'lucide-react'
import type { CompanionAccountDto, CompanionTransactionDto } from '../../types/companion'
import { resolveBankVisual } from '../../utils/bankVisuals'
import {
  mapTransactionTypeToTone,
  resolveCategoryVisual,
  resolveSubcategoryChipVisual,
} from '../../utils/categoryVisuals'
import { Checkbox } from '../ui/Checkbox'
import { CategoryBadge } from './CategoryBadge'
import { MoneyText } from './MoneyText'

interface TransactionCardListProps {
  items: CompanionTransactionDto[]
  accounts?: CompanionAccountDto[]
  selectedIds: number[]
  onToggleSelect: (id: number) => void
  onSelectPage: (pageIds: number[], selectAll: boolean) => void
  onEdit: (tx: CompanionTransactionDto) => void
  onDelete?: (tx: CompanionTransactionDto) => void
  pageSize?: number
}

function formatReadableDate(iso: string): string {
  const parsed = Date.parse(iso)
  if (Number.isNaN(parsed)) return iso.slice(0, 10)
  return new Intl.DateTimeFormat('en-IN', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
  }).format(new Date(parsed))
}

/**
 * M3 Expressive card-list replacing monotonous DataTable rows:
 * - When nothing is selected: clicking a card opens the Edit modal.
 * - When >=1 item is selected: clicking a card toggles select / deselect.
 * - Distinct Category, Subcategory, and Bank brand icons on every card.
 */
export function TransactionCardList({
  items,
  accounts = [],
  selectedIds,
  onToggleSelect,
  onSelectPage,
  onEdit,
  onDelete,
  pageSize = 25,
}: TransactionCardListProps) {
  const [page, setPage] = useState(0)

  const totalPages = Math.max(1, Math.ceil(items.length / pageSize))
  const safePage = Math.min(page, totalPages - 1)
  const pageStart = safePage * pageSize
  const pageItems = useMemo(
    () => items.slice(pageStart, pageStart + pageSize),
    [items, pageSize, pageStart],
  )

  const accountsById = useMemo(
    () => new Map(accounts.map((acc) => [acc.id, acc])),
    [accounts],
  )

  const selectedSet = useMemo(() => new Set(selectedIds), [selectedIds])
  const selectionMode = selectedIds.length > 0
  const pageIds = useMemo(() => pageItems.map((i) => i.id), [pageItems])
  const allOnPageSelected =
    pageItems.length > 0 && pageItems.every((tx) => selectedSet.has(tx.id))
  const someOnPageSelected =
    pageItems.some((tx) => selectedSet.has(tx.id)) && !allOnPageSelected

  return (
    <div className="space-y-3">
      {/* Page selection & hint header */}
      <div className="v-squircle flex flex-wrap items-center justify-between gap-2 rounded-[var(--radius-large)] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3.5 py-2">
        <div className="flex items-center gap-2">
          <Checkbox
            checked={allOnPageSelected}
            indeterminate={someOnPageSelected}
            onChange={(checked) => onSelectPage(pageIds, checked)}
            label={`Select page (${pageItems.length})`}
            aria-label={`Select all ${pageItems.length} transactions on this page`}
          />
          <span className="hidden text-xs text-[var(--text-muted)] sm:inline">
            {selectionMode
              ? 'Selection mode: click any card to select or deselect'
              : 'Click any card to edit · check boxes for bulk actions'}
          </span>
        </div>

        <span className="v-type-caption font-mono text-[var(--text-secondary)]">
          {items.length > 0
            ? `${pageStart + 1}–${Math.min(pageStart + pageItems.length, items.length)} of ${items.length.toLocaleString('en-IN')}`
            : '0 entries'}
        </span>
      </div>

      {/* Expressive Card List */}
      <ul role="list" className="m-0 flex list-none flex-col gap-2.5 p-0">
        {pageItems.map((tx) => {
          const selected = selectedSet.has(tx.id)
          const visual = resolveCategoryVisual(tx.category, tx.transactionType, {
            subcategory: tx.subcategory,
            merchantName: tx.merchantName,
          })
          const subVisual = tx.subcategory
            ? resolveSubcategoryChipVisual(tx.subcategory, tx.category)
            : null
          const linkedAcc = tx.accountId ? accountsById.get(tx.accountId) : undefined
          const bankLabel = linkedAcc?.bankName || tx.fromAccount || ''
          const bankLast4 = linkedAcc?.accountLast4
          const bankVisual = bankLabel
            ? resolveBankVisual(bankLabel, {
                isCreditCard: linkedAcc?.isCreditCard,
                isWallet: linkedAcc?.isWallet,
                iconName: linkedAcc?.iconName,
              })
            : null

          return (
            <li key={tx.id}>
              <div
                role="button"
                tabIndex={0}
                aria-pressed={selectionMode ? selected : undefined}
                onClick={() => {
                  if (selectionMode) {
                    onToggleSelect(tx.id)
                  } else {
                    onEdit(tx)
                  }
                }}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault()
                    if (selectionMode) {
                      onToggleSelect(tx.id)
                    } else {
                      onEdit(tx)
                    }
                  }
                }}
                className={[
                  'v-surface-card v-squircle group flex cursor-pointer items-center justify-between gap-3 rounded-[var(--radius-large)] border px-3.5 py-3 shadow-[var(--shadow-subtle)] transition-colors sm:px-4',
                  selected
                    ? 'border-[var(--accent-primary)] bg-[color-mix(in_oklab,var(--accent-primary)_12%,var(--surface-container))]'
                    : 'border-[var(--border-hairline)] bg-[var(--surface-low)] hover:border-[color-mix(in_oklab,var(--accent-primary)_38%,var(--border-hairline))] hover:bg-[var(--surface-container)]',
                ].join(' ')}
              >
                <div className="flex min-w-0 flex-1 items-center gap-2.5 sm:gap-3">
                  <div
                    onClick={(e) => e.stopPropagation()}
                    onKeyDown={(e) => e.stopPropagation()}
                    className="shrink-0"
                  >
                    <Checkbox
                      checked={selected}
                      onChange={() => onToggleSelect(tx.id)}
                      aria-label={`Select ${tx.merchantName}`}
                    />
                  </div>

                  <CategoryBadge
                    icon={visual.icon}
                    iconSrc={visual.iconSrc}
                    accentColor={visual.hexColor}
                    brandFill={visual.brandFill}
                    tone={visual.tone}
                    size="default"
                  />

                  <div className="min-w-0 flex-1 space-y-1">
                    <div className="flex flex-wrap items-baseline gap-2">
                      <span className="v-type-title-row truncate font-bold text-[var(--text-primary)]">
                        {tx.merchantName}
                      </span>
                      {tx.description && (
                        <span className="v-type-caption truncate rounded-full bg-[var(--surface-container)] px-2 py-0.5 text-[var(--text-muted)]">
                          {tx.description}
                        </span>
                      )}
                    </div>

                    <div className="flex flex-wrap items-center gap-1.5">
                      <span className="inline-flex items-center gap-1 rounded-full bg-[var(--surface-container)] px-2 py-0.5 text-[11px] font-medium text-[var(--text-secondary)]">
                        <span>{tx.category}</span>
                      </span>

                      {tx.subcategory && subVisual && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-[color-mix(in_oklab,var(--accent-primary)_10%,var(--surface-container))] px-2 py-0.5 text-[11px] font-semibold text-[var(--text-primary)]">
                          {subVisual.iconSrc && (
                            <img
                              src={subVisual.iconSrc}
                              alt=""
                              className="h-3.5 w-3.5 rounded-[3px] object-contain"
                            />
                          )}
                          <span>{tx.subcategory}</span>
                        </span>
                      )}

                      {bankVisual && bankLabel && (
                        <span className="inline-flex items-center gap-1 rounded-full bg-[var(--surface-container)] px-2 py-0.5 text-[11px] font-medium text-[var(--text-secondary)]">
                          {bankVisual.iconSrc && (
                            <img
                              src={bankVisual.iconSrc}
                              alt=""
                              className="h-3.5 w-3.5 rounded-full bg-white object-cover"
                            />
                          )}
                          <span>
                            {linkedAcc?.bankName || bankLabel}
                            {bankLast4 ? ` ••${bankLast4}` : ''}
                          </span>
                        </span>
                      )}

                      <span className="v-type-caption text-[var(--text-muted)]">
                        {formatReadableDate(tx.dateTimeIso)}
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex shrink-0 items-center gap-2">
                  <MoneyText
                    amount={tx.amount}
                    currency={tx.currency}
                    tone={mapTransactionTypeToTone(tx.transactionType)}
                    size="row"
                  />

                  <div
                    className="hidden items-center gap-1 sm:flex"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <button
                      type="button"
                      aria-label={`Edit ${tx.merchantName}`}
                      onClick={() => onEdit(tx)}
                      className="v-tactile inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[var(--surface-high)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                    >
                      <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    {onDelete && (
                      <button
                        type="button"
                        aria-label={`Delete ${tx.merchantName}`}
                        onClick={() => onDelete(tx)}
                        className="v-tactile inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] text-[var(--financial-expense)]"
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                      </button>
                    )}
                  </div>
                </div>
              </div>
            </li>
          )
        })}
      </ul>

      {/* Theme-Consistent Pagination Bar */}
      {totalPages > 1 && (
        <div className="v-squircle flex flex-wrap items-center justify-between gap-3 rounded-[var(--radius-large)] border border-[var(--border-hairline)] bg-[var(--surface-low)] px-4 py-2.5">
          <span className="v-type-caption font-mono text-[var(--text-secondary)]">
            Page {safePage + 1} of {totalPages}
          </span>
          <div className="flex items-center gap-1.5">
            <button
              type="button"
              disabled={safePage === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              aria-label="Previous page"
              className="v-tactile inline-flex h-9 cursor-pointer items-center gap-1 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 text-xs font-semibold text-[var(--text-primary)] disabled:cursor-not-allowed disabled:opacity-40"
            >
              <ChevronLeft className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Prev</span>
            </button>
            <button
              type="button"
              disabled={safePage >= totalPages - 1}
              onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
              aria-label="Next page"
              className="v-tactile inline-flex h-9 cursor-pointer items-center gap-1 rounded-[10px] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 text-xs font-semibold text-[var(--text-primary)] disabled:cursor-not-allowed disabled:opacity-40"
            >
              <span>Next</span>
              <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>
        </div>
      )}
    </div>
  )
}
