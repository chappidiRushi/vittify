import { useEffect, useMemo, useState } from 'react'
import { Dropdown } from 'primereact/dropdown'
import { InputText } from 'primereact/inputtext'
import { Download, Plus, Receipt, Search } from 'lucide-react'
import { exportTransactionsCsv } from '../api/companionApi'
import {
  useAccountsQuery,
  useCategoriesQuery,
  useCompanionMutations,
  useTransactionsQuery,
} from '../hooks/useCompanionQueries'
import type { CompanionTransactionDto } from '../types/companion'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { formatMoneyParts } from '../utils/money'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { TransactionCardList } from '../components/financial/TransactionCardList'
import { BulkEditModal } from '../components/modals/BulkEditModal'
import { TransactionEditorModal } from '../components/modals/TransactionEditorModal'
import { useToast } from '../components/overlays/ToastHost'
import { BulkActionBar } from '../components/ui/BulkActionBar'
import { EmptyState } from '../components/ui/EmptyState'
import { KeycapHint } from '../components/ui/KeycapHint'
import { SkeletonRowList } from '../components/ui/Skeleton'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'

const TYPE_CHIPS: Array<{ id: string; label: string }> = [
  { id: 'ALL', label: 'All' },
  { id: 'EXPENSE', label: 'Expense' },
  { id: 'INCOME', label: 'Income' },
  { id: 'TRANSFER', label: 'Transfer' },
  { id: 'INVESTMENT', label: 'Investment' },
  { id: 'CREDIT', label: 'Credit' },
]

interface TransactionsPageProps {
  initialEditTxId?: number
  initialCategory?: string
  onConsumeEditParam?: () => void
}

/**
 * Full M3 Expressive Transactions Card-List Ledger with page-level Select All,
 * BulkActionBar, edit-on-click / select-in-selection-mode, CSV export, and Undo soft-delete restore.
 */
export function TransactionsPage({
  initialEditTxId,
  initialCategory,
  onConsumeEditParam,
}: TransactionsPageProps) {
  const { settings } = useVittifyTheme()
  const { showToast } = useToast()

  const [query, setQuery] = useState('')
  const [typeFilter, setTypeFilter] = useState('ALL')
  const [accountFilter, setAccountFilter] = useState('ALL')
  const [categoryFilter, setCategoryFilter] = useState(initialCategory || 'ALL')

  useEffect(() => {
    if (initialCategory) {
      setCategoryFilter(initialCategory)
    }
  }, [initialCategory])

  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [editorTx, setEditorTx] = useState<CompanionTransactionDto | null>(null)
  const [editorOpen, setEditorOpen] = useState(false)
  const [bulkEditOpen, setBulkEditOpen] = useState(false)

  const { data: accounts = [] } = useAccountsQuery()
  const { data: categories = [] } = useCategoriesQuery()
  const { data: txResponse, isLoading } = useTransactionsQuery({
    query: query.trim() || null,
    type: typeFilter === 'ALL' ? null : typeFilter,
    accountId: accountFilter === 'ALL' ? null : accountFilter,
    category: categoryFilter === 'ALL' ? null : categoryFilter,
    limit: 500,
    offset: 0,
  })

  const { bulkDeleteTransactions, restoreTransactions } = useCompanionMutations()
  const items = txResponse?.items ?? []

  // Open deep-linked transaction editor (e.g. from Ctrl+K Command Palette)
  useEffect(() => {
    if (!initialEditTxId || items.length === 0) return
    const target = items.find((tx) => tx.id === initialEditTxId)
    if (target) {
      setEditorTx(target)
      setEditorOpen(true)
      onConsumeEditParam?.()
    }
  }, [initialEditTxId, items, onConsumeEditParam])

  // Clear selection on Esc
  useEffect(() => {
    if (selectedIds.length === 0) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !bulkEditOpen && !editorOpen) {
        setSelectedIds([])
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [bulkEditOpen, editorOpen, selectedIds.length])

  const selectedSet = useMemo(() => new Set(selectedIds), [selectedIds])

  const selectedSumLabel = useMemo(() => {
    if (selectedIds.length === 0) return undefined
    const total = items
      .filter((t) => selectedSet.has(t.id))
      .reduce((acc, t) => acc + (Number(t.amount) || 0), 0)
    const parts = formatMoneyParts(total, items[0]?.currency ?? 'INR', 'neutral', settings.privacyMask)
    return `${parts.symbol}${parts.major}${parts.minor}`
  }, [items, selectedIds.length, selectedSet, settings.privacyMask])

  const toggleSelect = (id: number) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id],
    )
  }

  const handleSelectPage = (pageIds: number[], selectAll: boolean) => {
    setSelectedIds((prev) => {
      const next = new Set(prev)
      for (const id of pageIds) {
        if (selectAll) {
          next.add(id)
        } else {
          next.delete(id)
        }
      }
      return Array.from(next)
    })
  }

  const handleDeleteIds = async (ids: number[], label: string) => {
    if (ids.length === 0) return
    try {
      await bulkDeleteTransactions.mutateAsync(ids)
      setSelectedIds((prev) => prev.filter((id) => !ids.includes(id)))
      showToast({
        message: label,
        tone: 'mint',
        undoLabel: 'Undo',
        onUndo: () => {
          void restoreTransactions.mutateAsync(ids).then(() => {
            showToast({ message: 'Restored deleted transaction(s).', tone: 'lavender' })
          })
        },
      })
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Delete failed.',
        tone: 'coral',
      })
    }
  }

  const accountOptions = [
    { label: 'Account: All', value: 'ALL' },
    ...accounts.map((a) => ({
      label: `${a.accountName || a.bankName} (••${a.accountLast4})`,
      value: a.id,
    })),
  ]

  const categoryOptions = [
    { label: 'Category: All', value: 'ALL' },
    ...categories.map((c) => ({ label: c.name, value: c.name })),
  ]

  return (
    <div className="space-y-[var(--space-comfortable)]">
      {/* Header & Controls */}
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="flex items-center gap-3.5">
            <CategoryBadge icon={Receipt} tone="red" />
            <div>
              <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">Transactions Ledger</h1>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                {(txResponse?.totalCount ?? items.length).toLocaleString('en-IN')} matching entries
                {' · '}Tap any card to edit, or check items for bulk actions
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <VittifyButton
              variant="outlined"
              size="compact"
              icon={Download}
              disabled={items.length === 0}
              onClick={() => exportTransactionsCsv(items)}
            >
              Export CSV
            </VittifyButton>
            <VittifyButton
              variant="primary"
              size="compact"
              icon={Plus}
              trailingKeycap="N"
              onClick={() => {
                setEditorTx(null)
                setEditorOpen(true)
              }}
            >
              Add Transaction
            </VittifyButton>
          </div>
        </div>

        {/* Filter Chips & Search */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Transaction type filters">
            {TYPE_CHIPS.map((chip) => {
              const active = typeFilter === chip.id
              return (
                <button
                  key={chip.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => setTypeFilter(chip.id)}
                  className={[
                    'v-tactile min-h-10 cursor-pointer rounded-full border px-3.5 text-xs font-bold transition-colors',
                    active
                      ? 'border-[var(--accent-primary)] bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                      : 'border-[var(--border-hairline)] bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)]',
                  ].join(' ')}
                >
                  {chip.label}
                </button>
              )
            })}
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <div className="relative min-w-[200px]">
              <Search
                className="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
                aria-hidden="true"
              />
              <InputText
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Filter merchant or note..."
                aria-label="Filter transactions"
                className="vittify-input !min-h-10 !pl-9 !text-xs"
              />
            </div>

            <Dropdown
              value={accountFilter}
              options={accountOptions}
              onChange={(e) => setAccountFilter(String(e.value ?? 'ALL'))}
              aria-label="Filter by account"
              className="vittify-select !min-h-10 text-xs"
            />

            <Dropdown
              value={categoryFilter}
              options={categoryOptions}
              onChange={(e) => setCategoryFilter(String(e.value ?? 'ALL'))}
              aria-label="Filter by category"
              className="vittify-select !min-h-10 text-xs"
            />
          </div>
        </div>
      </SurfaceCard>

      <BulkActionBar
        selectedCount={selectedIds.length}
        summaryLabel={selectedSumLabel}
        onBulkEdit={() => setBulkEditOpen(true)}
        onBulkDelete={() =>
          void handleDeleteIds(selectedIds, `${selectedIds.length} transactions moved to archive`)
        }
        onClear={() => setSelectedIds([])}
      />

      {isLoading ? (
        <SkeletonRowList rows={6} />
      ) : items.length === 0 ? (
        <EmptyState
          icon={Receipt}
          title="No transactions match this filter"
          description="Try clearing search/type filters, or click Add Transaction (N) to log a new entry directly on your phone."
          badge={<KeycapHint keys="N" />}
          action={
            <VittifyButton
              variant="primary"
              icon={Plus}
              onClick={() => {
                setEditorTx(null)
                setEditorOpen(true)
              }}
            >
              Add Transaction
            </VittifyButton>
          }
        />
      ) : (
        <TransactionCardList
          items={items}
          accounts={accounts}
          selectedIds={selectedIds}
          onToggleSelect={toggleSelect}
          onSelectPage={handleSelectPage}
          onEdit={(tx) => {
            setEditorTx(tx)
            setEditorOpen(true)
          }}
          onDelete={(tx) => void handleDeleteIds([tx.id], `Deleted "${tx.merchantName}"`)}
        />
      )}

      <TransactionEditorModal
        open={editorOpen}
        initialTransaction={editorTx}
        onClose={() => {
          setEditorOpen(false)
          setEditorTx(null)
        }}
      />

      <BulkEditModal
        open={bulkEditOpen}
        selectedIds={selectedIds}
        onClose={() => setBulkEditOpen(false)}
        onApplied={() => setSelectedIds([])}
      />
    </div>
  )
}
