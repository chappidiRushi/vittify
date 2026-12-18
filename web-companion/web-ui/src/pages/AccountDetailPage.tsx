import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react'
import { InputText } from 'primereact/inputtext'
import {
  ArrowLeft,
  ChevronRight,
  CreditCard,
  Edit3,
  MoreVertical,
  Receipt,
  ShieldCheck,
  Trash2,
  Wallet,
} from 'lucide-react'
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
import { VittifyDialog } from '../components/overlays/VittifyDialog'
import { BulkActionBar } from '../components/ui/BulkActionBar'
import { FormField } from '../components/ui/FormField'
import { SkeletonRowList } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { Switch } from '../components/ui/Switch'
import { VittifyButton } from '../components/ui/VittifyButton'

interface AccountDetailPageProps {
  targetType: 'account' | 'card'
  targetId: string
  onBack: () => void
  onOpenAudit: () => void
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
 * three-dot Account Options (Update Balance, Edit Account, Audit Balance, Delete),
 * and full selectable TransactionCardList.
 */
export function AccountDetailPage({
  targetType,
  targetId,
  onBack,
  onOpenAudit,
}: AccountDetailPageProps) {
  const { settings } = useVittifyTheme()
  const { showToast } = useToast()
  const { data: accounts = [], isLoading: loadingAcc } = useAccountsQuery()
  const { data: cards = [], isLoading: loadingCards } = useCardsQuery()
  const {
    upsertAccount,
    deleteAccount,
    upsertCard,
    deleteCard,
    upsertTransaction,
    bulkDeleteTransactions,
    restoreTransactions,
  } = useCompanionMutations()

  const [range, setRange] = useState<DateRangeId>('ALL')
  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [editorOpen, setEditorOpen] = useState(false)
  const [editingTx, setEditingTx] = useState<CompanionTransactionDto | null>(null)
  const [bulkEditOpen, setBulkEditOpen] = useState(false)

  // Account Options three-dot menu + modals
  const [optionsOpen, setOptionsOpen] = useState(false)
  const optionsMenuRef = useRef<HTMLDivElement | null>(null)
  const [updateBalanceOpen, setUpdateBalanceOpen] = useState(false)
  const [editAccountOpen, setEditAccountOpen] = useState(false)
  const [deleteConfirmOpen, setDeleteConfirmOpen] = useState(false)

  // Update Balance dialog state
  const [newBalanceInput, setNewBalanceInput] = useState('')
  const [recordAdjustmentTx, setRecordAdjustmentTx] = useState(false)

  // Edit Account / Card dialog state
  const [editBankName, setEditBankName] = useState('')
  const [editLast4, setEditLast4] = useState('')
  const [editAccountName, setEditAccountName] = useState('')
  const [editBalance, setEditBalance] = useState('0.00')
  const [editIsWallet, setEditIsWallet] = useState(false)
  const [editIsCreditCard, setEditIsCreditCard] = useState(false)
  const [editCreditLimit, setEditCreditLimit] = useState('')
  const [editCardActive, setEditCardActive] = useState(true)
  const [editCardLinkedAccLast4, setEditCardLinkedAccLast4] = useState('')

  useEffect(() => {
    if (!optionsOpen) return
    const handlePointerDown = (e: PointerEvent) => {
      if (optionsMenuRef.current && !optionsMenuRef.current.contains(e.target as Node)) {
        setOptionsOpen(false)
      }
    }
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setOptionsOpen(false)
    }
    window.addEventListener('pointerdown', handlePointerDown)
    window.addEventListener('keydown', handleKeyDown)
    return () => {
      window.removeEventListener('pointerdown', handlePointerDown)
      window.removeEventListener('keydown', handleKeyDown)
    }
  }, [optionsOpen])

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

  const allScopedTx = useMemo(() => {
    const raw = txData?.items ?? []
    if (targetType === 'card' && targetCard && !targetAccount) {
      return raw.filter((tx) => {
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
    }
    return raw
  }, [targetAccount, targetCard, targetType, txData?.items])

  const filteredTx = useMemo(() => {
    const opt = RANGE_OPTIONS.find((r) => r.id === range)
    if (!opt?.days) return allScopedTx
    const cutoff = Date.now() - opt.days * 86_400_000
    return allScopedTx.filter((tx) => {
      const ts = Date.parse(tx.dateTimeIso)
      return Number.isNaN(ts) ? true : ts >= cutoff
    })
  }, [allScopedTx, range])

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

          <div ref={optionsMenuRef} className="relative">
            <button
              type="button"
              aria-label="Account options"
              aria-haspopup="menu"
              aria-expanded={optionsOpen}
              onClick={() => setOptionsOpen((open) => !open)}
              className="v-tactile inline-flex h-11 w-11 cursor-pointer items-center justify-center rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] text-[var(--text-primary)] transition-colors hover:bg-[var(--surface-high)]"
            >
              <MoreVertical className="h-5 w-5" aria-hidden="true" />
            </button>

            {optionsOpen && (
              <div
                role="menu"
                aria-label="Account options"
                className="v-squircle absolute right-0 z-30 mt-2 w-60 rounded-[var(--radius-platter)] border border-[var(--border-hairline)] bg-[var(--surface-highest)] p-2 shadow-[var(--shadow-modal)]"
              >
                <div className="px-3 py-1.5">
                  <span className="v-type-keycap block uppercase tracking-wider text-[var(--text-muted)]">
                    ACCOUNT OPTIONS
                  </span>
                </div>

                <button
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setOptionsOpen(false)
                    setNewBalanceInput(String(balance ?? '0.00'))
                    setRecordAdjustmentTx(false)
                    setUpdateBalanceOpen(true)
                  }}
                  className="v-tactile flex w-full cursor-pointer items-center justify-between gap-2 rounded-[var(--radius-input)] border-0 bg-transparent px-3 py-2.5 text-left text-sm font-semibold text-[var(--text-primary)] hover:bg-[var(--surface-high)]"
                >
                  <span className="flex items-center gap-2.5">
                    <Wallet className="h-4 w-4 text-[var(--accent-primary)]" aria-hidden="true" />
                    Update Balance
                  </span>
                  <ChevronRight className="h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
                </button>

                <button
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setOptionsOpen(false)
                    if (targetAccount) {
                      setEditBankName(targetAccount.bankName)
                      setEditLast4(targetAccount.accountLast4)
                      setEditAccountName(targetAccount.accountName ?? '')
                      setEditBalance(targetAccount.balance)
                      setEditIsWallet(targetAccount.isWallet)
                      setEditIsCreditCard(targetAccount.isCreditCard)
                      setEditCreditLimit(targetAccount.creditLimit ?? '')
                    } else if (targetCard) {
                      setEditBankName(targetCard.bankName)
                      setEditLast4(targetCard.cardLast4)
                      setEditAccountName(targetCard.nickname ?? '')
                      setEditBalance(targetCard.lastBalance ?? '')
                      setEditIsCreditCard(targetCard.cardType === 'CREDIT')
                      setEditCardActive(targetCard.isActive)
                      setEditCardLinkedAccLast4(targetCard.accountLast4 ?? '')
                    }
                    setEditAccountOpen(true)
                  }}
                  className="v-tactile flex w-full cursor-pointer items-center justify-between gap-2 rounded-[var(--radius-input)] border-0 bg-transparent px-3 py-2.5 text-left text-sm font-semibold text-[var(--text-primary)] hover:bg-[var(--surface-high)]"
                >
                  <span className="flex items-center gap-2.5">
                    <Edit3 className="h-4 w-4 text-[var(--accent-primary)]" aria-hidden="true" />
                    {targetAccount ? 'Edit Account' : 'Edit Card'}
                  </span>
                  <ChevronRight className="h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
                </button>

                <button
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setOptionsOpen(false)
                    onOpenAudit()
                  }}
                  className="v-tactile flex w-full cursor-pointer items-center justify-between gap-2 rounded-[var(--radius-input)] border-0 bg-transparent px-3 py-2.5 text-left text-sm font-semibold text-[var(--text-primary)] hover:bg-[var(--surface-high)]"
                >
                  <span className="flex items-center gap-2.5">
                    <ShieldCheck className="h-4 w-4 text-[var(--financial-income)]" aria-hidden="true" />
                    Audit Balance
                  </span>
                  <ChevronRight className="h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
                </button>

                <div className="my-1 border-t border-[var(--border-hairline)]" />

                <button
                  type="button"
                  role="menuitem"
                  onClick={() => {
                    setOptionsOpen(false)
                    setDeleteConfirmOpen(true)
                  }}
                  className="v-tactile flex w-full cursor-pointer items-center justify-between gap-2 rounded-[var(--radius-input)] border-0 bg-transparent px-3 py-2.5 text-left text-sm font-semibold text-[var(--financial-expense)] hover:bg-[color-mix(in_oklab,var(--financial-expense)_12%,transparent)]"
                >
                  <span className="flex items-center gap-2.5">
                    <Trash2 className="h-4 w-4" aria-hidden="true" />
                    {targetAccount ? 'Delete Account' : 'Delete Card'}
                  </span>
                  <ChevronRight className="h-4 w-4 opacity-70" aria-hidden="true" />
                </button>
              </div>
            )}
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

      {/* Ported Account Option 1: Update Balance */}
      <VittifyDialog
        open={updateBalanceOpen}
        onClose={() => setUpdateBalanceOpen(false)}
        title="Update Balance"
        description={`${title} · ••${last4}`}
        maxWidthPx={460}
      >
        <form
          onSubmit={async (e: FormEvent) => {
            e.preventDefault()
            const parsed = Number.parseFloat(newBalanceInput.replace(/,/g, '').trim())
            if (!Number.isFinite(parsed)) {
              showToast({ message: 'Enter a valid numeric balance.', tone: 'coral' })
              return
            }
            const formatted = parsed.toFixed(2)
            const prevNum = Number.parseFloat(String(balance).replace(/,/g, '')) || 0
            const delta = parsed - prevNum

            try {
              if (targetAccount) {
                await upsertAccount.mutateAsync({
                  id: targetAccount.id,
                  bankName: targetAccount.bankName,
                  accountLast4: targetAccount.accountLast4,
                  accountName: targetAccount.accountName ?? null,
                  balance: formatted,
                  currency: targetAccount.currency,
                  isCreditCard: targetAccount.isCreditCard,
                  isWallet: targetAccount.isWallet,
                  creditLimit: targetAccount.creditLimit ?? null,
                })
              } else if (targetCard) {
                await upsertCard.mutateAsync({
                  id: targetCard.id,
                  bankName: targetCard.bankName,
                  cardLast4: targetCard.cardLast4,
                  cardType: targetCard.cardType === 'CREDIT' ? 'CREDIT' : 'DEBIT',
                  accountLast4: targetCard.accountLast4 ?? null,
                  nickname: targetCard.nickname ?? null,
                  currency: targetCard.currency,
                  isActive: targetCard.isActive,
                  lastBalance: formatted,
                })
              }

              if (recordAdjustmentTx && Math.abs(delta) >= 0.01) {
                const positiveEffect = isCredit ? delta < 0 : delta >= 0
                await upsertTransaction.mutateAsync({
                  amount: Math.abs(delta).toFixed(2),
                  merchantName: 'Balance Adjustment',
                  category: 'Adjustment',
                  transactionType: positiveEffect ? 'INCOME' : 'EXPENSE',
                  description: `Manual balance update from ${prevNum.toFixed(2)} to ${formatted}`,
                  currency,
                  accountId: targetAccount?.id ?? null,
                })
              }

              showToast({ message: 'Balance updated on phone.', tone: 'mint' })
              setUpdateBalanceOpen(false)
            } catch (err) {
              showToast({
                message: err instanceof Error ? err.message : 'Could not update balance.',
                tone: 'coral',
              })
            }
          }}
          className="space-y-4 p-6"
        >
          <div className="v-squircle flex items-center justify-between rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-3">
            <span className="v-type-caption font-semibold text-[var(--text-secondary)]">
              Current Recorded
            </span>
            <MoneyText
              amount={balance}
              currency={currency}
              tone={isCredit ? 'credit' : 'income'}
              size="row"
              showGlyph={false}
            />
          </div>

          <FormField
            id="update-bal-input"
            label={isCredit ? `New Outstanding Balance (${currency})` : `New Available Balance (${currency})`}
            required
          >
            {(a11y) => (
              <InputText
                {...a11y}
                autoFocus
                inputMode="decimal"
                value={newBalanceInput}
                onChange={(e) => setNewBalanceInput(e.target.value)}
                className="vittify-input w-full font-mono text-base"
              />
            )}
          </FormField>

          {(() => {
            const nextNum = Number.parseFloat(newBalanceInput.replace(/,/g, '').trim())
            const prevNum = Number.parseFloat(String(balance).replace(/,/g, '')) || 0
            if (!Number.isFinite(nextNum) || Math.abs(nextNum - prevNum) < 0.01) return null
            const delta = nextNum - prevNum
            return (
              <div className="flex items-center justify-between rounded-[var(--radius-input)] bg-[var(--surface-container)] px-3.5 py-2 text-xs">
                <span className="text-[var(--text-secondary)]">Change from current</span>
                <MoneyText
                  amount={Math.abs(delta)}
                  currency={currency}
                  tone={delta >= 0 ? 'income' : 'expense'}
                  size="compact"
                />
              </div>
            )
          })()}

          <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
            <Switch
              id="update-bal-record-tx"
              label="Also record a balance adjustment transaction"
              checked={recordAdjustmentTx}
              onChange={setRecordAdjustmentTx}
            />
          </div>

          <div className="flex justify-end gap-2.5 pt-1">
            <VittifyButton variant="tonal" onClick={() => setUpdateBalanceOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton
              type="submit"
              variant="primary"
              loading={upsertAccount.isPending || upsertCard.isPending || upsertTransaction.isPending}
            >
              Update Balance
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      {/* Ported Account Option 2: Edit Account / Card */}
      <VittifyDialog
        open={editAccountOpen}
        onClose={() => setEditAccountOpen(false)}
        title={targetAccount ? 'Edit Account' : 'Edit Card'}
        description={`${bankName} · ••${last4}`}
        maxWidthPx={500}
      >
        <form
          onSubmit={async (e: FormEvent) => {
            e.preventDefault()
            if (!editBankName.trim() || !editLast4.trim()) {
              showToast({ message: 'Bank name and last 4 digits are required.', tone: 'coral' })
              return
            }
            try {
              if (targetAccount) {
                await upsertAccount.mutateAsync({
                  id: targetAccount.id,
                  bankName: editBankName.trim(),
                  accountLast4: editLast4.trim(),
                  accountName: editAccountName.trim() || null,
                  balance: editBalance.trim() || '0.00',
                  currency: targetAccount.currency,
                  isWallet: editIsWallet,
                  isCreditCard: editIsCreditCard,
                  creditLimit: editCreditLimit.trim() || null,
                })
                showToast({ message: 'Account updated on phone.', tone: 'mint' })
              } else if (targetCard) {
                await upsertCard.mutateAsync({
                  id: targetCard.id,
                  bankName: editBankName.trim(),
                  cardLast4: editLast4.trim(),
                  cardType: editIsCreditCard ? 'CREDIT' : 'DEBIT',
                  accountLast4: editCardLinkedAccLast4.trim() || null,
                  nickname: editAccountName.trim() || null,
                  currency: targetCard.currency,
                  isActive: editCardActive,
                  lastBalance: editBalance.trim() || null,
                })
                showToast({ message: 'Card updated on phone.', tone: 'mint' })
              }
              setEditAccountOpen(false)
            } catch (err) {
              showToast({
                message: err instanceof Error ? err.message : 'Could not save changes.',
                tone: 'coral',
              })
            }
          }}
          className="space-y-4 overflow-y-auto p-6"
        >
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="edit-acc-bank" label="Bank / Provider Name" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  autoFocus
                  value={editBankName}
                  onChange={(e) => setEditBankName(e.target.value)}
                  className="vittify-input w-full"
                />
              )}
            </FormField>
            <FormField id="edit-acc-last4" label="Last 4 Digits / Tag" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={editLast4}
                  onChange={(e) => setEditLast4(e.target.value)}
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>

          <FormField
            id="edit-acc-name"
            label={targetAccount ? 'Display Name (optional)' : 'Card Nickname (optional)'}
          >
            {(a11y) => (
              <InputText
                {...a11y}
                value={editAccountName}
                onChange={(e) => setEditAccountName(e.target.value)}
                placeholder={targetAccount ? 'Primary Savings' : 'Travel Card'}
                className="vittify-input w-full"
              />
            )}
          </FormField>

          <div
            className={`grid gap-3.5 ${
              (targetAccount && editIsCreditCard) || !targetAccount ? 'sm:grid-cols-2' : 'grid-cols-1'
            }`}
          >
            <FormField id="edit-acc-balance" label={`Current Balance (${currency})`} required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="decimal"
                  value={editBalance}
                  onChange={(e) => setEditBalance(e.target.value)}
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>

            {targetAccount && editIsCreditCard && (
              <FormField id="edit-acc-limit" label="Credit Limit">
                {(a11y) => (
                  <InputText
                    {...a11y}
                    inputMode="decimal"
                    value={editCreditLimit}
                    onChange={(e) => setEditCreditLimit(e.target.value)}
                    placeholder="150000"
                    className="vittify-input w-full font-mono"
                  />
                )}
              </FormField>
            )}

            {!targetAccount && targetCard && (
              <FormField id="edit-card-acc-last4" label="Linked Account Last 4">
                {(a11y) => (
                  <InputText
                    {...a11y}
                    value={editCardLinkedAccLast4}
                    onChange={(e) => setEditCardLinkedAccLast4(e.target.value)}
                    className="vittify-input w-full font-mono"
                  />
                )}
              </FormField>
            )}
          </div>

          <div className="v-squircle space-y-1 rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
            {targetAccount ? (
              <>
                <Switch
                  id="edit-acc-wallet"
                  label="Mobile / UPI Wallet"
                  checked={editIsWallet}
                  onChange={setEditIsWallet}
                />
                <Switch
                  id="edit-acc-credit"
                  label="Credit Card Account"
                  checked={editIsCreditCard}
                  onChange={setEditIsCreditCard}
                />
              </>
            ) : (
              <>
                <Switch
                  id="edit-card-credit"
                  label="Credit Card"
                  checked={editIsCreditCard}
                  onChange={setEditIsCreditCard}
                />
                <Switch
                  id="edit-card-active"
                  label="Active Card"
                  checked={editCardActive}
                  onChange={setEditCardActive}
                />
              </>
            )}
          </div>

          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={() => setEditAccountOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton
              type="submit"
              variant="primary"
              loading={upsertAccount.isPending || upsertCard.isPending}
            >
              Save Changes
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      {/* Delete Confirmation */}
      <VittifyDialog
        open={deleteConfirmOpen}
        onClose={() => setDeleteConfirmOpen(false)}
        title={targetAccount ? 'Delete Account?' : 'Delete Card?'}
        description={`Remove "${title}" (••${last4}) from your phone?`}
        maxWidthPx={440}
      >
        <div className="space-y-4 p-6">
          <p className="v-type-body m-0 text-[var(--text-secondary)]">
            This removes the account balance record from your phone. Existing transactions remain in
            your ledger.
          </p>
          <div className="flex justify-end gap-2.5">
            <VittifyButton variant="tonal" onClick={() => setDeleteConfirmOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton
              variant="destructive"
              loading={deleteAccount.isPending || deleteCard.isPending}
              onClick={async () => {
                try {
                  if (targetAccount) {
                    await deleteAccount.mutateAsync(targetAccount.id)
                  } else if (targetCard) {
                    await deleteCard.mutateAsync(targetCard.id)
                  }
                  showToast({ message: `Deleted "${title}".`, tone: 'mint' })
                  setDeleteConfirmOpen(false)
                  onBack()
                } catch (err) {
                  showToast({
                    message: err instanceof Error ? err.message : 'Delete failed.',
                    tone: 'coral',
                  })
                }
              }}
            >
              Delete
            </VittifyButton>
          </div>
        </div>
      </VittifyDialog>
    </div>
  )
}
