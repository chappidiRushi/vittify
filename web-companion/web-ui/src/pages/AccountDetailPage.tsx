import { useEffect, useMemo, useState } from 'react'
import { ArrowLeft, CreditCard, Plus, Receipt } from 'lucide-react'
import {
  useAccountsQuery,
  useCardsQuery,
  useCompanionMutations,
  useTransactionsQuery,
} from '../hooks/useCompanionQueries'
import type { CompanionAccountDto, CompanionCardDto, CompanionTransactionDto } from '../types/companion'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { resolveBankVisual } from '../utils/bankVisuals'
import { formatMoneyParts } from '../utils/money'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { MoneyText } from '../components/financial/MoneyText'
import { TransactionCardList } from '../components/financial/TransactionCardList'
import { BulkEditModal } from '../components/modals/BulkEditModal'
import { TransactionEditorModal } from '../components/modals/TransactionEditorModal'
import { useToast } from '../components/overlays/ToastHost'
import { BulkActionBar } from '../components/ui/BulkActionBar'
import { SkeletonRowList } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'

interface AccountDetailPageProps {
  targetType: 'account' | 'card'
  targetId: string
  onBack: () => void
  onManageAccounts: () => void
}

type DateRangeId = '30D' | '90D' | 'ALL'

const RANGE_OPTIONS: Array<{ id: DateRangeId; label: string; days: number | null }> = [
  { id: '30D', label: 'Last 30 days', days: 30 },
  { id: '90D', label: 'Last 90 days', days: 90 },
  { id: 'ALL', label: 'All time', days: null },
]

/**
 * Full-page Account / Card Detail view (mirroring Android's AccountDetailScreen):
 * displays bank logo, balance, credit utilization, linked cards, date range KPIs,
 * and full selectable TransactionCardList.
 */
export function AccountDetailPage({
  targetType,
  targetId,
  onBack,
  onManageAccounts,
}: AccountDetailPageProps) {
  const { settings } = useVittifyTheme()
  const { showToast } = useToast()
  const { data: accounts = [], isLoading: loadingAcc } = useAccountsQuery()
  const { data: cards = [], isLoading: loadingCards } = useCardsQuery()
  const { bulkDeleteTransactions, restoreTransactions } = useCompanionMutations()

  const [range, setRange] = useState<DateRangeId>('ALL')
  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [editorOpen, setEditorOpen] = useState(false)
  const [editingTx, setEditingTx] = useState<CompanionTransactionDto | null>(null)
  const [bulkEditOpen, setBulkEditOpen] = useState(false)

  const targetAccount: CompanionAccountDto | null = useMemo(() => {
    if (targetType === 'account') {
      return accounts.find((a) => a.id === targetId) ?? null
    }
    const card = cards.find((c) => String(c.id) === targetId)
    if (!card) return null
    return (
      accounts.find(
        (acc) =>
          acc.bankName.toLowerCase() === card.bankName.toLowerCase() &&
          ((card.accountLast4 && acc.accountLast4 === card.accountLast4) ||
            acc.accountLast4 === card.cardLast4),
      ) ?? null
    )
  }, [accounts, cards, targetId, targetType])

  const targetCard: CompanionCardDto | null = useMemo(() => {
    if (targetType !== 'card') return null
    return cards.find((c) => String(c.id) === targetId) ?? null
  }, [cards, targetId, targetType])

  const linkedCards = useMemo(() => {
    if (!targetAccount) return targetCard ? [targetCard] : []
    return cards.filter(
      (c) =>
        c.bankName.toLowerCase() === targetAccount.bankName.toLowerCase() &&
        ((c.accountLast4 && c.accountLast4 === targetAccount.accountLast4) ||
          c.cardLast4 === targetAccount.accountLast4),
    )
  }, [cards, targetAccount, targetCard])

  const { data: txData, isLoading: loadingTx } = useTransactionsQuery({
    accountId: targetAccount?.id ?? null,
    limit: 500,
    offset: 0,
  })

  const filteredTx = useMemo(() => {
    const raw = txData?.items ?? []
    const scoped =
      targetType === 'card' && targetCard && !targetAccount
        ? raw.filter((tx) => {
            const from = (tx.fromAccount ?? '').toLowerCase()
            const to = (tx.toAccount ?? '').toLowerCase()
            const bank = targetCard.bankName.toLowerCase()
            return (
              from.includes(targetCard.cardLast4.toLowerCase()) ||
              to.includes(targetCard.cardLast4.toLowerCase()) ||
              from === bank ||
              to === bank
            )
          })
        : raw

    const opt = RANGE_OPTIONS.find((r) => r.id === range)
    if (!opt?.days) return scoped
    const cutoff = Date.now() - opt.days * 86_400_000
    return scoped.filter((tx) => {
      const ts = Date.parse(tx.dateTimeIso)
      return Number.isNaN(ts) ? true : ts >= cutoff
    })
  }, [range, targetAccount, targetCard, targetType, txData?.items])

  const stats = useMemo(() => {
    let inflow = 0
    let outflow = 0
    for (const tx of filteredTx) {
      const n = Number(tx.amount) || 0
      if (tx.transactionType === 'INCOME') inflow += n
      else if (tx.transactionType === 'EXPENSE' || tx.transactionType === 'CREDIT') outflow += n
    }
    return { inflow, outflow, count: filteredTx.length }
  }, [filteredTx])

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
    const total = filteredTx
      .filter((t) => selectedSet.has(t.id))
      .reduce((acc, t) => acc + (Number(t.amount) || 0), 0)
    const parts = formatMoneyParts(total, targetAccount?.currency ?? 'INR', 'neutral', settings.privacyMask)
    return `${parts.symbol}${parts.major}${parts.minor}`
  }, [filteredTx, selectedIds.length, selectedSet, settings.privacyMask, targetAccount?.currency])

  const toggleSelect = (id: number) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id],
    )
  }

  const handleSelectPage = (pageIds: number[], selectAll: boolean) => {
    setSelectedIds((prev) => {
      const next = new Set(prev)
      for (const id of pageIds) {
        if (selectAll) next.add(id)
        else next.delete(id)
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

  const isLoadingMeta = (targetType === 'account' && loadingAcc) || (targetType === 'card' && loadingCards)
  if (!isLoadingMeta && !targetAccount && !targetCard) {
    return (
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-4">
        <VittifyButton variant="tonal" size="compact" icon={ArrowLeft} onClick={onBack}>
          Back
        </VittifyButton>
        <p className="v-type-body m-0 text-[var(--text-secondary)]">
          That account or card could not be found on your phone.
        </p>
      </SurfaceCard>
    )
  }

  const bankName = targetAccount?.bankName ?? targetCard?.bankName ?? 'Account'
  const title =
    targetCard
      ? targetCard.nickname || `${targetCard.bankName} ${targetCard.cardType} Card`
      : targetAccount?.accountName || bankName
  const last4 = targetCard?.cardLast4 ?? targetAccount?.accountLast4 ?? ''
  const currency = targetAccount?.currency ?? targetCard?.currency ?? 'INR'
  const balance =
    targetCard?.lastBalance ?? targetAccount?.balance ?? '0.00'
  const isCredit = targetAccount?.isCreditCard || targetCard?.cardType === 'CREDIT'
  const isWallet = Boolean(targetAccount?.isWallet)
  const bankVisual = resolveBankVisual(bankName, {
    isCreditCard: isCredit,
    isWallet,
    iconName: targetAccount?.iconName,
    accountName: targetAccount?.accountName,
  })
  const creditLimit = targetAccount?.creditLimit ? Number(targetAccount.creditLimit) : 0
  const utilizationPct =
    isCredit && creditLimit > 0
      ? Math.min(100, Math.round(((Number(balance) || 0) / creditLimit) * 100))
      : null

  return (
    <div className="space-y-[var(--space-comfortable)]">
      {/* Top Hero Header */}
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-3">
            <VittifyButton variant="tonal" size="compact" icon={ArrowLeft} onClick={onBack}>
              Back
            </VittifyButton>
            <CategoryBadge
              icon={bankVisual.icon}
              iconSrc={bankVisual.iconSrc}
              accentColor={bankVisual.brandColor}
              brandFill={bankVisual.brandFill}
              tone={bankVisual.tone}
              size="lg"
            />
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">{title}</h1>
                <StatusPill
                  label={
                    targetCard
                      ? `${targetCard.cardType} Card`
                      : isCredit
                        ? 'Credit Card'
                        : isWallet
                          ? 'Wallet'
                          : 'Bank Account'
                  }
                  tone={isCredit ? 'amber' : 'mint'}
                />
              </div>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                {bankName} · ••{last4} · {currency}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <VittifyButton variant="outlined" size="compact" onClick={onManageAccounts}>
              Manage Accounts
            </VittifyButton>
            <VittifyButton
              variant="primary"
              size="compact"
              icon={Plus}
              onClick={() => {
                setEditingTx(null)
                setEditorOpen(true)
              }}
            >
              Add Transaction
            </VittifyButton>
          </div>
        </div>

        {/* Balance + Inflow/Outflow/Utilization */}
        <div className="grid gap-3.5 sm:grid-cols-4">
          <div className="v-squircle rounded-[var(--radius-large)] bg-[var(--surface-container)] p-4 sm:col-span-2">
            <span className="v-type-keycap block uppercase text-[var(--text-muted)]">
              {isCredit ? 'CURRENT OUTSTANDING' : 'AVAILABLE BALANCE'}
            </span>
            <div className="mt-1.5">
              <MoneyText
                amount={balance}
                currency={currency}
                tone={isCredit ? 'credit' : 'income'}
                size="hero"
                showGlyph={false}
              />
            </div>
            {utilizationPct !== null && targetAccount?.creditLimit && (
              <div className="mt-3 space-y-1.5">
                <div className="flex items-center justify-between text-xs">
                  <span className="text-[var(--text-secondary)]">Credit Limit Utilization</span>
                  <span className="font-mono text-[var(--text-primary)]">
                    {utilizationPct}% of{' '}
                    {formatMoneyParts(targetAccount.creditLimit, currency, 'neutral', settings.privacyMask).symbol}
                    {settings.privacyMask
                      ? '••••'
                      : formatMoneyParts(targetAccount.creditLimit, currency, 'neutral', false).major}
                  </span>
                </div>
                <div className="h-2 overflow-hidden rounded-full bg-[var(--surface-high)]">
                  <div
                    style={{ width: `${utilizationPct}%` }}
                    className="h-full rounded-full bg-[var(--financial-credit)]"
                  />
                </div>
              </div>
            )}
          </div>

          <div className="v-squircle flex flex-col justify-center gap-1.5 rounded-[var(--radius-large)] bg-[var(--surface-container)] p-4">
            <span className="v-type-keycap uppercase text-[var(--text-muted)]">
              INFLOW ({stats.count} TXNS)
            </span>
            <MoneyText amount={stats.inflow} currency={currency} tone="income" size="row" />
          </div>

          <div className="v-squircle flex flex-col justify-center gap-1.5 rounded-[var(--radius-large)] bg-[var(--surface-container)] p-4">
            <span className="v-type-keycap uppercase text-[var(--text-muted)]">OUTFLOW</span>
            <MoneyText amount={stats.outflow} currency={currency} tone="expense" size="row" />
          </div>
        </div>

        {/* Linked Cards + Date Range Controls */}
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Account date range">
            {RANGE_OPTIONS.map((opt) => {
              const active = range === opt.id
              return (
                <button
                  key={opt.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => setRange(opt.id)}
                  className={[
                    'v-tactile min-h-10 cursor-pointer rounded-full border px-3.5 text-xs font-bold transition-colors',
                    active
                      ? 'border-[var(--accent-primary)] bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                      : 'border-[var(--border-hairline)] bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)]',
                  ].join(' ')}
                >
                  {opt.label}
                </button>
              )
            })}
          </div>

          {linkedCards.length > 0 && (
            <div className="flex flex-wrap items-center gap-2">
              <span className="v-type-caption text-[var(--text-muted)]">Linked cards:</span>
              {linkedCards.map((c) => (
                <span
                  key={c.id}
                  className="v-squircle inline-flex items-center gap-1.5 rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 py-1 text-xs font-semibold text-[var(--text-primary)]"
                >
                  <CreditCard className="h-3.5 w-3.5 text-[var(--accent-primary)]" aria-hidden="true" />
                  <span>
                    {c.nickname || c.cardType} ••{c.cardLast4}
                  </span>
                </span>
              ))}
            </div>
          )}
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

      {loadingTx ? (
        <SkeletonRowList rows={6} />
      ) : filteredTx.length === 0 ? (
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="text-center">
          <Receipt className="mx-auto h-7 w-7 text-[var(--text-muted)]" aria-hidden="true" />
          <p className="v-type-compact m-0 mt-2 text-[var(--text-secondary)]">
            No transactions recorded for ••{last4} in this period.
          </p>
        </SurfaceCard>
      ) : (
        <TransactionCardList
          items={filteredTx}
          accounts={accounts}
          selectedIds={selectedIds}
          onToggleSelect={toggleSelect}
          onSelectPage={handleSelectPage}
          onEdit={(tx) => {
            setEditingTx(tx)
            setEditorOpen(true)
          }}
          onDelete={(tx) => void handleDeleteIds([tx.id], `Deleted "${tx.merchantName}"`)}
        />
      )}

      <TransactionEditorModal
        open={editorOpen}
        initialTransaction={editingTx}
        defaultAccountId={targetAccount?.id ?? null}
        onClose={() => {
          setEditorOpen(false)
          setEditingTx(null)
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
