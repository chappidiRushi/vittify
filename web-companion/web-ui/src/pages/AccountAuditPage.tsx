import { useMemo, useState } from 'react'
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  RefreshCw,
  ShieldCheck,
  Trash2,
  Wrench,
} from 'lucide-react'
import { useQueryClient } from '@tanstack/react-query'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { MoneyText } from '../components/financial/MoneyText'
import { TransactionEditorModal } from '../components/modals/TransactionEditorModal'
import { useToast } from '../components/overlays/ToastHost'
import {
  SegmentedList,
  SegmentedListItem,
  resolveListPosition,
} from '../components/ui/SegmentedList'
import { SkeletonBlock, SkeletonRowList } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'
import {
  useAccountsQuery,
  useCardsQuery,
  useCompanionMutations,
  useTransactionsQuery,
} from '../hooks/useCompanionQueries'
import type {
  CompanionAccountDto,
  CompanionCardDto,
  CompanionTransactionDto,
} from '../types/companion'
import { computeAccountAudit } from '../utils/accountAudit'
import { resolveBankVisual } from '../utils/bankVisuals'
import { resolveCategoryVisual } from '../utils/categoryVisuals'

interface AccountAuditPageProps {
  targetType: 'account' | 'card'
  targetId: string
  onBack: () => void
}

/**
 * Full-screen Balance Audit screen (port of Android's AccountAuditScreen + BalanceCalculator):
 * displays account health status, recorded vs tracked net flow breakdown,
 * suspected duplicates within 5 minutes, reconciliation actions, and full running-balance statement ledger.
 */
export function AccountAuditPage({
  targetType,
  targetId,
  onBack,
}: AccountAuditPageProps) {
  const qc = useQueryClient()
  const { showToast } = useToast()
  const { data: accounts = [], isLoading: loadingAcc } = useAccountsQuery()
  const { data: cards = [], isLoading: loadingCards } = useCardsQuery()
  const {
    upsertAccount,
    upsertCard,
    upsertTransaction,
    bulkDeleteTransactions,
    restoreTransactions,
  } = useCompanionMutations()

  const [fixing, setFixing] = useState(false)
  const [refreshing, setRefreshing] = useState(false)
  const [ledgerLimit, setLedgerLimit] = useState(50)
  const [editingTx, setEditingTx] = useState<CompanionTransactionDto | null>(null)
  const [editorOpen, setEditorOpen] = useState(false)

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

  const { data: txData, isLoading: loadingTx } = useTransactionsQuery({
    accountId: targetAccount?.id ?? null,
    limit: 500,
    offset: 0,
  })

  const scopedTransactions = useMemo(() => {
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

  const bankName = targetAccount?.bankName ?? targetCard?.bankName ?? 'Account'
  const title =
    targetCard
      ? targetCard.nickname || `${targetCard.bankName} ${targetCard.cardType} Card`
      : targetAccount?.accountName || bankName
  const last4 = targetCard?.cardLast4 ?? targetAccount?.accountLast4 ?? ''
  const currency = targetAccount?.currency ?? targetCard?.currency ?? 'INR'
  const recordedBalance = targetCard?.lastBalance ?? targetAccount?.balance ?? '0.00'
  const isCredit = Boolean(targetAccount?.isCreditCard || targetCard?.cardType === 'CREDIT')
  const isWallet = Boolean(targetAccount?.isWallet)

  const bankVisual = resolveBankVisual(bankName, {
    isCreditCard: isCredit,
    isWallet,
    iconName: targetAccount?.iconName,
    accountName: targetAccount?.accountName,
  })

  const audit = useMemo(
    () =>
      computeAccountAudit({
        recordedBalance,
        isCreditCard: isCredit,
        accountLast4: targetAccount?.accountLast4 ?? targetCard?.cardLast4,
        bankName: targetAccount?.bankName ?? targetCard?.bankName,
        accountName: targetAccount?.accountName ?? targetCard?.nickname,
        transactions: scopedTransactions,
      }),
    [isCredit, recordedBalance, scopedTransactions, targetAccount, targetCard],
  )

  const hasDiscrepancy = Math.abs(audit.discrepancy) >= 0.01
  const isHealthy = audit.isHealthy && audit.duplicateGroups.length === 0

  const handleRecalculate = async () => {
    setRefreshing(true)
    try {
      await Promise.all([
        qc.invalidateQueries({ queryKey: ['companion', 'accounts'] }),
        qc.invalidateQueries({ queryKey: ['companion', 'cards'] }),
        qc.invalidateQueries({ queryKey: ['companion', 'transactions'] }),
      ])
      showToast({ message: 'Audit recalculated from phone ledger.', tone: 'lavender' })
    } finally {
      setRefreshing(false)
    }
  }

  const handleSyncToExpected = async () => {
    setFixing(true)
    try {
      const targetBal = audit.expectedBalance.toFixed(2)
      if (targetAccount) {
        await upsertAccount.mutateAsync({
          id: targetAccount.id,
          bankName: targetAccount.bankName,
          accountLast4: targetAccount.accountLast4,
          accountName: targetAccount.accountName ?? null,
          balance: targetBal,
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
          lastBalance: targetBal,
        })
      }
      showToast({ message: 'Recorded balance synced with tracked transactions.', tone: 'mint' })
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Failed to sync balance.',
        tone: 'coral',
      })
    } finally {
      setFixing(false)
    }
  }

  const handleRecordMissingGapAdjustment = async () => {
    const gap = -audit.discrepancy
    if (Math.abs(gap) < 0.01) return
    setFixing(true)
    try {
      const positive = isCredit ? gap < 0 : gap >= 0
      await upsertTransaction.mutateAsync({
        amount: Math.abs(gap).toFixed(2),
        merchantName: 'Balance Adjustment',
        category: 'Adjustment',
        transactionType: positive ? 'INCOME' : 'EXPENSE',
        description: 'Created from Web Companion Balance Audit',
        currency,
        accountId: targetAccount?.id ?? null,
      })
      showToast({ message: 'Balance adjustment transaction added.', tone: 'mint' })
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not add adjustment transaction.',
        tone: 'coral',
      })
    } finally {
      setFixing(false)
    }
  }

  const handleDeleteTx = async (tx: CompanionTransactionDto) => {
    try {
      await bulkDeleteTransactions.mutateAsync([tx.id])
      showToast({
        message: `Removed "${tx.merchantName}"`,
        tone: 'mint',
        undoLabel: 'Undo',
        onUndo: () => {
          void restoreTransactions.mutateAsync([tx.id]).then(() => {
            showToast({ message: 'Restored deleted transaction.', tone: 'lavender' })
          })
        },
      })
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Failed to remove transaction.',
        tone: 'coral',
      })
    }
  }

  const isLoadingMeta =
    (targetType === 'account' && loadingAcc) || (targetType === 'card' && loadingCards)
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

  return (
    <div className="space-y-[var(--space-comfortable)] pb-10">
      {/* Top Full-Page Audit Header */}
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="v-animate-enter space-y-4">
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
                <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">Balance Audit</h1>
                <StatusPill
                  icon={ShieldCheck}
                  label={isHealthy ? 'Verified' : 'Needs Review'}
                  tone={isHealthy ? 'mint' : 'amber'}
                />
              </div>
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                {title} · {bankName} · ••{last4} · {audit.transactionCount} tracked transactions
              </p>
            </div>
          </div>

          <VittifyButton
            variant="tonal"
            size="compact"
            icon={RefreshCw}
            loading={refreshing}
            onClick={() => void handleRecalculate()}
          >
            Recalculate
          </VittifyButton>
        </div>

        {/* Health Status Banner */}
        <div
          className={[
            'v-squircle flex flex-wrap items-start justify-between gap-3 rounded-[var(--radius-large)] border p-4',
            isHealthy
              ? 'border-[color-mix(in_oklab,var(--financial-income)_40%,transparent)] bg-[color-mix(in_oklab,var(--financial-income)_10%,var(--surface-container))]'
              : 'border-[color-mix(in_oklab,var(--financial-credit)_45%,transparent)] bg-[color-mix(in_oklab,var(--financial-credit)_10%,var(--surface-container))]',
          ].join(' ')}
        >
          <div className="flex items-start gap-3">
            {isHealthy ? (
              <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-[var(--financial-income)]" />
            ) : (
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-[var(--financial-credit)]" />
            )}
            <div className="space-y-1">
              <p className="m-0 text-sm font-bold text-[var(--text-primary)]">
                {isHealthy
                  ? 'Account Healthy'
                  : hasDiscrepancy
                    ? 'Balance Discrepancy Found'
                    : audit.flaggedMissingCount > 0
                      ? `${audit.flaggedMissingCount} Balance Mismatch(es) Flagged`
                      : `${audit.duplicateGroups.length} Suspected Duplicate Group(s) Found`}
              </p>
              <p className="v-type-caption m-0 text-[var(--text-secondary)]">
                {isHealthy ? (
                  'Calculated balance from Initial Balance matches your recorded balance and every SMS snapshot.'
                ) : hasDiscrepancy ? (
                  <>
                    Expected balance from Initial Balance differs from your recorded balance by{' '}
                    <strong className="font-semibold text-[var(--text-primary)]">
                      <MoneyText
                        amount={Math.abs(audit.discrepancy)}
                        currency={currency}
                        tone="credit"
                        size="compact"
                        showGlyph={false}
                      />
                    </strong>
                    .
                  </>
                ) : audit.flaggedMissingCount > 0 ? (
                  `Looks like some transactions are missing before ${audit.flaggedMissingCount} SMS-verified transaction(s) highlighted in the ledger below.`
                ) : (
                  'Suspected duplicate entries are highlighted below.'
                )}
              </p>
            </div>
          </div>
        </div>
      </SurfaceCard>

      {loadingTx ? (
        <div className="space-y-4">
          <SkeletonBlock className="h-44 w-full" rounded="lg" />
          <SkeletonRowList rows={6} />
        </div>
      ) : (
        <>
          {/* Balance Breakdown Platter */}
          <SurfaceCard
            variant="low"
            radius="platter"
            padding="comfortable"
            className="v-animate-enter space-y-3"
          >
            <span className="v-type-keycap block uppercase tracking-wider text-[var(--text-muted)]">
              BALANCE BREAKDOWN
            </span>

            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <AuditMetricCard
                label="Initial Balance"
                amount={Math.abs(audit.initialBalance)}
                currency={currency}
                tone="neutral"
                prefix={audit.initialBalance < 0 ? '-' : ''}
              />
              <AuditMetricCard
                label={isCredit ? 'Expected Debt' : 'Expected Balance'}
                amount={Math.abs(audit.expectedBalance)}
                currency={currency}
                tone={audit.expectedBalance >= 0 ? 'income' : 'expense'}
                prefix={audit.expectedBalance < 0 ? '-' : ''}
              />
              <AuditMetricCard
                label={isCredit ? 'Recorded Debt' : 'Recorded Balance'}
                amount={audit.recordedBalance}
                currency={currency}
                tone={isCredit ? 'credit' : 'neutral'}
              />
              <AuditMetricCard
                label={isCredit ? 'Repayments / Credits' : 'Total Income & Credits'}
                amount={audit.totalIncome}
                currency={currency}
                tone="income"
              />
              <AuditMetricCard
                label={isCredit ? 'Card Charges & Spend' : 'Total Spending'}
                amount={audit.totalExpenses}
                currency={currency}
                tone="expense"
              />
              {(audit.totalTransfersIn > 0 || audit.totalTransfersOut > 0) && (
                <>
                  <AuditMetricCard
                    label="Transfers In"
                    amount={audit.totalTransfersIn}
                    currency={currency}
                    tone="transfer"
                  />
                  <AuditMetricCard
                    label="Transfers Out"
                    amount={audit.totalTransfersOut}
                    currency={currency}
                    tone="transfer"
                  />
                </>
              )}
            </div>

            {hasDiscrepancy && (
              <div className="flex flex-wrap items-center gap-2.5 border-t border-[var(--border-hairline)] pt-3">
                <VittifyButton
                  variant="primary"
                  size="compact"
                  icon={RefreshCw}
                  loading={fixing}
                  onClick={() => void handleSyncToExpected()}
                >
                  Sync Recorded Balance to Expected
                </VittifyButton>
                <VittifyButton
                  variant="tonal"
                  size="compact"
                  icon={Wrench}
                  loading={fixing}
                  onClick={() => void handleRecordMissingGapAdjustment()}
                >
                  Add Balance Adjustment
                </VittifyButton>
              </div>
            )}
          </SurfaceCard>

          {/* Suspected Duplicates */}
          {audit.duplicateGroups.length > 0 && (
            <SurfaceCard
              variant="low"
              radius="platter"
              padding="comfortable"
              className="v-animate-enter space-y-3"
            >
              <div className="flex items-center justify-between gap-2">
                <div>
                  <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                    SUSPECTED DUPLICATES
                  </span>
                  <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                    Identical Entries Within 5 Minutes
                  </h2>
                </div>
                <StatusPill label={`${audit.duplicateGroups.length} group(s)`} tone="coral" />
              </div>

              <div className="grid gap-3 lg:grid-cols-2">
                {audit.duplicateGroups.map((group) => (
                  <SurfaceCard
                    key={group.key}
                    variant="container"
                    radius="large"
                    padding="standard"
                    className="space-y-2.5"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-sm font-bold text-[var(--text-primary)]">
                        {group.merchantName} ({group.transactions.length}×)
                      </span>
                      <MoneyText
                        amount={group.amount}
                        currency={group.currency}
                        tone="expense"
                        size="row"
                        showGlyph={false}
                      />
                    </div>
                    <div className="space-y-1.5">
                      {group.transactions.map((tx, idx) => (
                        <div
                          key={tx.id}
                          className="flex items-center justify-between gap-2 rounded-[var(--radius-input)] bg-[var(--surface-low)] px-3 py-2 text-xs"
                        >
                          <div className="min-w-0">
                            <span className="font-semibold text-[var(--text-primary)]">
                              {new Date(tx.dateTimeIso).toLocaleString()}
                            </span>
                            <span className="ml-2 text-[11px] text-[var(--text-muted)]">
                              #{tx.id} {idx === 0 ? '· Original' : '· Suspect'}
                            </span>
                          </div>
                          <button
                            type="button"
                            onClick={() => void handleDeleteTx(tx)}
                            aria-label={`Delete duplicate ${tx.merchantName}`}
                            className="v-tactile inline-flex cursor-pointer items-center gap-1 rounded-full border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] px-3 py-1 text-[11px] font-semibold text-[var(--financial-expense)] hover:opacity-85"
                          >
                            <Trash2 className="h-3 w-3" aria-hidden="true" />
                            Delete
                          </button>
                        </div>
                      ))}
                    </div>
                  </SurfaceCard>
                ))}
              </div>
            </SurfaceCard>
          )}

          {/* Running Balance Statement Ledger */}
          <SurfaceCard
            variant="low"
            radius="platter"
            padding="comfortable"
            className="v-animate-enter space-y-3"
          >
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                  STATEMENT LEDGER
                </span>
                <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                  Chronological Running Balance
                </h2>
              </div>
              <span className="v-type-caption text-[var(--text-muted)]">
                Showing {Math.min(ledgerLimit, audit.ledgerRows.length)} of {audit.ledgerRows.length} entries
              </span>
            </div>

            {audit.ledgerRows.length === 0 ? (
              <p className="v-type-body m-0 py-8 text-center text-[var(--text-muted)]">
                No transactions recorded for ••{last4}.
              </p>
            ) : (
              <>
                <SegmentedList>
                  {audit.ledgerRows.slice(0, ledgerLimit).map((row, idx, arr) => {
                    const vis = resolveCategoryVisual(row.tx.category, row.tx.transactionType, {
                      subcategory: row.tx.subcategory,
                      merchantName: row.tx.merchantName,
                    })
                    return (
                      <SegmentedListItem
                        key={row.tx.id}
                        position={resolveListPosition(idx, arr.length)}
                        className="flex flex-col gap-2 px-4 py-3"
                      >
                        <div className="flex items-center justify-between gap-3">
                          <button
                            type="button"
                            onClick={() => {
                              setEditingTx(row.tx)
                              setEditorOpen(true)
                            }}
                            className="v-tactile flex min-w-0 flex-1 cursor-pointer items-center gap-3 border-0 bg-transparent p-0 text-left"
                          >
                            <CategoryBadge
                              icon={vis.icon}
                              iconSrc={vis.iconSrc}
                              accentColor={vis.hexColor}
                              brandFill={vis.brandFill}
                              tone={vis.tone}
                              size="compact"
                            />
                            <div className="min-w-0 flex-1">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className="truncate text-sm font-bold text-[var(--text-primary)]">
                                  {row.tx.merchantName}
                                </span>
                                <span className="v-type-caption text-[var(--text-muted)]">
                                  {row.tx.category}
                                  {row.tx.subcategory ? ` › ${row.tx.subcategory}` : ''}
                                </span>
                              </div>
                              <span className="v-type-caption block text-[var(--text-muted)]">
                                {new Date(row.tx.dateTimeIso).toLocaleString()} ·{' '}
                                {row.tx.transactionType === 'INITIAL_BALANCE'
                                  ? 'Initial Balance'
                                  : row.tx.transactionType}
                              </span>
                            </div>
                          </button>

                          <div className="flex shrink-0 items-center gap-3 text-right">
                            <div>
                              <MoneyText
                                amount={Math.abs(row.effect)}
                                currency={row.tx.currency || currency}
                                tone={row.effect >= 0 ? 'income' : 'expense'}
                                size="row"
                              />
                              <div className="text-[11px] font-mono text-[var(--text-muted)]">
                                Running Bal:{' '}
                                <MoneyText
                                  amount={row.runningBalance}
                                  currency={currency}
                                  tone="neutral"
                                  size="compact"
                                  showGlyph={false}
                                />
                              </div>
                            </div>

                            <button
                              type="button"
                              onClick={() => void handleDeleteTx(row.tx)}
                              aria-label={`Delete ${row.tx.merchantName}`}
                              className="v-tactile inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-full border-0 bg-transparent text-[var(--text-muted)] hover:bg-[color-mix(in_oklab,var(--financial-expense)_14%,transparent)] hover:text-[var(--financial-expense)]"
                            >
                              <Trash2 className="h-4 w-4" aria-hidden="true" />
                            </button>
                          </div>
                        </div>

                        {row.hasMissingTransactionsBefore && (
                          <div className="v-squircle flex flex-wrap items-center gap-2 rounded-[var(--radius-input)] bg-[color-mix(in_oklab,var(--financial-credit)_14%,transparent)] px-3 py-2 text-xs font-semibold text-[var(--financial-credit)]">
                            <AlertTriangle className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                            <span>
                              Looks like some transactions are missing before this transaction
                            </span>
                            {row.balanceAfterSnapshot !== null && (
                              <span className="font-mono text-[11px] text-[var(--text-secondary)]">
                                (Calculated:{' '}
                                <MoneyText
                                  amount={row.runningBalance}
                                  currency={currency}
                                  tone="neutral"
                                  size="compact"
                                  showGlyph={false}
                                />{' '}
                                vs Bank:{' '}
                                <MoneyText
                                  amount={row.balanceAfterSnapshot}
                                  currency={currency}
                                  tone="credit"
                                  size="compact"
                                  showGlyph={false}
                                />
                                )
                              </span>
                            )}
                          </div>
                        )}
                      </SegmentedListItem>
                    )
                  })}
                </SegmentedList>

                {audit.ledgerRows.length > ledgerLimit && (
                  <div className="pt-2">
                    <VittifyButton
                      variant="tonal"
                      size="compact"
                      fullWidth
                      onClick={() => setLedgerLimit((l) => l + 100)}
                    >
                      Load 100 more ledger entries ({audit.ledgerRows.length - ledgerLimit} remaining)
                    </VittifyButton>
                  </div>
                )}
              </>
            )}
          </SurfaceCard>
        </>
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
    </div>
  )
}

function AuditMetricCard({
  label,
  amount,
  currency,
  tone,
  prefix,
}: {
  label: string
  amount: number
  currency: string
  tone: 'income' | 'expense' | 'credit' | 'transfer' | 'neutral'
  prefix?: string
}) {
  return (
    <div className="v-squircle flex flex-col gap-1.5 rounded-[var(--radius-large)] bg-[var(--surface-container)] p-4">
      <span className="v-type-caption font-semibold text-[var(--text-muted)]">{label}</span>
      <span className="inline-flex items-baseline gap-0.5">
        {prefix && (
          <span className="font-mono text-base font-bold text-[var(--text-secondary)]">
            {prefix}
          </span>
        )}
        <MoneyText amount={amount} currency={currency} tone={tone} size="row" showGlyph={false} />
      </span>
    </div>
  )
}
