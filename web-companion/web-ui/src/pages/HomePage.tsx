import { useEffect, useState, type FormEvent } from 'react'
import { InputText } from 'primereact/inputtext'
import {
  ArrowRight,
  CreditCard,
  Landmark,
  PieChart,
  Receipt,
  Sparkles,
  SlidersHorizontal,
  Zap,
} from 'lucide-react'
import {
  useAccountsQuery,
  useBudgetsQuery,
  useCardsQuery,
  useCompanionMutations,
  useSubscriptionsQuery,
  useTransactionsQuery,
} from '../hooks/useCompanionQueries'
import type { AppDestination } from '../navigation/router'
import { useCompanion } from '../state/CompanionProvider'
import type { CompanionTransactionDto, ParsedTransactionDraftDto } from '../types/companion'
import { resolveBankVisual } from '../utils/bankVisuals'
import {
  mapTransactionTypeToTone,
  resolveCategoryVisual,
  resolveSubcategoryChipVisual,
} from '../utils/categoryVisuals'
import {
  IN_APP_SHORTCUTS,
  loadActiveInAppShortcutIds,
  saveActiveInAppShortcutIds,
  type InAppShortcutDef,
  type InAppShortcutId,
} from '../utils/inAppShortcuts'
import { formatMoneyParts } from '../utils/money'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { MoneyText } from '../components/financial/MoneyText'
import { TransactionEditorModal } from '../components/modals/TransactionEditorModal'
import { KeyboardCheatsheetModal } from '../components/overlays/KeyboardCheatsheetModal'
import { useToast } from '../components/overlays/ToastHost'
import { VittifyDialog } from '../components/overlays/VittifyDialog'
import { KeycapHint } from '../components/ui/KeycapHint'
import { SegmentedList, SegmentedListItem, resolveListPosition } from '../components/ui/SegmentedList'
import { SkeletonBlock, SkeletonRowList } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { Switch } from '../components/ui/Switch'
import { VittifyButton } from '../components/ui/VittifyButton'

interface HomePageProps {
  onNavigate: (dest: AppDestination) => void
}

/**
 * Full Figma Home Dashboard (Tactile M3 Bento + NLP Quick Add + Android-style In-App Shortcuts).
 */
export function HomePage({ onNavigate }: HomePageProps) {
  const { overview, wsStatus, isRefreshingOverview } = useCompanion()
  const { settings, togglePrivacyMask } = useVittifyTheme()
  const { showToast } = useToast()

  const { data: accounts = [] } = useAccountsQuery()
  const { data: cards = [] } = useCardsQuery()
  const { data: txData, isLoading: loadingTx } = useTransactionsQuery({ limit: 5, offset: 0 })
  const { data: budgets = [] } = useBudgetsQuery()
  const { data: subscriptions = [] } = useSubscriptionsQuery()
  const { parseNlp, upsertTransaction } = useCompanionMutations()

  const [nlpText, setNlpText] = useState('')
  const [parsedDraft, setParsedDraft] = useState<ParsedTransactionDraftDto | null>(null)
  const [editingTx, setEditingTx] = useState<CompanionTransactionDto | null>(null)
  const [quickAddOpen, setQuickAddOpen] = useState(false)
  const [cheatsheetOpen, setCheatsheetOpen] = useState(false)
  const [customizeShortcutsOpen, setCustomizeShortcutsOpen] = useState(false)
  const [activeShortcutIds, setActiveShortcutIds] = useState<InAppShortcutId[]>(
    loadActiveInAppShortcutIds,
  )

  const currency = overview?.primaryCurrency ?? 'INR'
  const recentTx = txData?.items ?? []

  // Debounced NLP preview while typing
  useEffect(() => {
    const clean = nlpText.trim()
    if (clean.length < 3) {
      setParsedDraft(null)
      return
    }
    const timer = window.setTimeout(() => {
      void parseNlp
        .mutateAsync(clean)
        .then(setParsedDraft)
        .catch(() => {})
    }, 320)
    return () => window.clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [nlpText])

  const handleSaveQuickAdd = async (e: FormEvent) => {
    e.preventDefault()
    const clean = nlpText.trim()
    if (!clean) return

    try {
      const draft = parsedDraft ?? (await parseNlp.mutateAsync(clean))
      const amountNum = Number(draft.amount.replace(/,/g, '').trim())
      if (!Number.isFinite(amountNum) || amountNum <= 0) {
        showToast({ message: 'Include an amount, e.g. "Coffee 240 via HDFC".', tone: 'amber' })
        return
      }
      await upsertTransaction.mutateAsync({
        amount: amountNum.toFixed(2),
        merchantName: draft.merchantName || clean,
        category: draft.category || 'Miscellaneous',
        subcategory: draft.subcategory || null,
        transactionType: draft.transactionType || 'EXPENSE',
        dateTimeIso: draft.dateTimeIso || null,
        description: draft.description || null,
        currency,
        accountId: draft.accountId ?? accounts[0]?.id ?? null,
      })
      setNlpText('')
      setParsedDraft(null)
      showToast({ message: `Saved ${draft.merchantName || clean} to your phone.`, tone: 'mint' })
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not save quick add.',
        tone: 'coral',
      })
    }
  }

  const handleLaunchShortcut = (sc: InAppShortcutDef) => {
    switch (sc.id) {
      case 'QUICK_ADD':
        setQuickAddOpen(true)
        break
      case 'ANALYTICS':
        onNavigate({ route: 'analytics' })
        break
      case 'TRANSACTIONS':
        onNavigate({ route: 'transactions' })
        break
      case 'ACCOUNTS':
        onNavigate({ route: 'accounts' })
        break
      case 'BUDGETS':
      case 'CATEGORIES':
        onNavigate({ route: 'budgets' })
        break
      case 'APPEARANCE':
      case 'SETTINGS':
        onNavigate({ route: 'settings' })
        break
      case 'PRIVACY_MASK':
        togglePrivacyMask()
        showToast({
          message: settings.privacyMask ? 'Amounts revealed' : 'Privacy mask enabled',
          tone: 'neutral',
          durationMs: 2200,
        })
        break
      case 'KEY_GUIDE':
        setCheatsheetOpen(true)
        break
    }
  }

  const toggleShortcutPin = (id: InAppShortcutId, checked: boolean) => {
    const next = checked
      ? Array.from(new Set([...activeShortcutIds, id]))
      : activeShortcutIds.filter((item) => item !== id)
    setActiveShortcutIds(next)
    saveActiveInAppShortcutIds(next)
  }

  const enabledShortcuts = IN_APP_SHORTCUTS.filter((s) => activeShortcutIds.includes(s.id))

  // 7-day pulse scaling
  const dailyBars = overview?.dailySpendLast7 ?? []
  const maxDaily = Math.max(
    1,
    ...dailyBars.map((d) => Number(d.amount) || 0),
  )
  const peakBar = dailyBars.reduce<typeof dailyBars[number] | null>(
    (best, cur) => (!best || Number(cur.amount) > Number(best.amount) ? cur : best),
    null,
  )

  const upcomingSub = subscriptions.find((s) => s.state === 'ACTIVE')

  const accountsById = new Map(accounts.map((a) => [a.id, a]))

  return (
    <div className="space-y-[var(--space-comfortable)]">
      {/* Inline NLP Quick Add Strip (single clean focus ring on parent container) */}
      <SurfaceCard
        variant="low"
        radius="large"
        padding="standard"
        className="space-y-3 transition-colors focus-within:border-[var(--accent-primary)] focus-within:ring-1 focus-within:ring-[var(--accent-primary)]"
      >
        <form onSubmit={handleSaveQuickAdd} className="flex flex-wrap items-center gap-3">
          <div className="flex min-w-[220px] flex-1 items-center gap-2.5">
            <Sparkles className="h-[18px] w-[18px] shrink-0 text-[var(--accent-primary)]" aria-hidden="true" />
            <label htmlFor="home-nlp-quick-add" className="v-visually-hidden">
              Quick Add transaction in plain English
            </label>
            <InputText
              id="home-nlp-quick-add"
              value={nlpText}
              onChange={(e) => setNlpText(e.target.value)}
              placeholder='Quick Add: type "Coffee 240 via HDFC"...'
              className="v-quick-add-input w-full border-0 bg-transparent p-0 text-[15px] font-semibold text-[var(--text-primary)] shadow-none placeholder:text-[var(--text-muted)] focus:shadow-none"
            />
          </div>

          {parsedDraft && (
            <div className="flex flex-wrap items-center gap-1.5" aria-live="polite">
              <StatusPill
                label={parsedDraft.transactionType}
                tone={parsedDraft.transactionType === 'INCOME' ? 'mint' : 'coral'}
              />
              {parsedDraft.amount && (
                <StatusPill
                  label={`${formatMoneyParts(parsedDraft.amount, currency, 'neutral', settings.privacyMask).symbol}${parsedDraft.amount}`}
                  tone="neutral"
                />
              )}
              <StatusPill label={parsedDraft.category} tone="amber" />
              {parsedDraft.bankName && <StatusPill label={parsedDraft.bankName} tone="teal" />}
            </div>
          )}

          <VittifyButton
            type="submit"
            variant="primary"
            size="compact"
            trailingKeycap="Enter"
            loading={upsertTransaction.isPending}
            disabled={!nlpText.trim()}
          >
            Save
          </VittifyButton>
        </form>
      </SurfaceCard>

      {/* Row 1: Net Worth Hero + 7-Day Spend Pulse */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
        <SurfaceCard
          variant="low"
          elevation="subtle"
          radius="platter"
          padding="comfortable"
          interactive
          livePulse={wsStatus === 'live'}
          role="button"
          tabIndex={0}
          aria-label="Net Worth overview. Open detailed Financial Insights & Category Breakdown"
          onClick={() => onNavigate({ route: 'analytics' })}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault()
              onNavigate({ route: 'analytics' })
            }
          }}
          className="space-y-4 lg:col-span-7 hover:border-[color-mix(in_oklab,var(--accent-primary)_42%,var(--border-hairline))]"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
              NET WORTH · {overview?.deviceName ?? 'ALL ACCOUNTS'}
            </span>
            <div className="flex flex-wrap items-center gap-1.5">
              <StatusPill
                label={`${overview?.monthSavingsRatePct ?? 0}% saved this month`}
                tone="mint"
              />
              <StatusPill
                icon={ArrowRight}
                label="Insights"
                tone="lavender"
              />
            </div>
          </div>

          {!overview && isRefreshingOverview ? (
            <SkeletonBlock className="h-24 w-full" />
          ) : (
            <>
              <div className="flex flex-wrap items-baseline justify-between gap-4">
                <MoneyText
                  amount={overview?.totalLiquidity ?? '0.00'}
                  currency={currency}
                  tone="neutral"
                  size="hero"
                  showGlyph={false}
                />
                <span className="v-type-caption text-[var(--text-muted)]">
                  {overview?.accountCount ?? 0} accounts · {overview?.cardCount ?? 0} cards
                </span>
              </div>

              <div className="grid gap-[var(--space-compact)] sm:grid-cols-3">
                <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] p-3.5">
                  <span className="v-type-caption block text-[var(--text-muted)]">Month Income</span>
                  <div className="mt-1">
                    <MoneyText
                      amount={overview?.monthIncome ?? '0.00'}
                      currency={currency}
                      tone="income"
                      size="compact"
                    />
                  </div>
                </div>

                <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] p-3.5">
                  <span className="v-type-caption block text-[var(--text-muted)]">Month Spend</span>
                  <div className="mt-1">
                    <MoneyText
                      amount={overview?.monthExpense ?? '0.00'}
                      currency={currency}
                      tone="expense"
                      size="compact"
                    />
                  </div>
                </div>

                <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] p-3.5">
                  <span className="v-type-caption block text-[var(--text-muted)]">Savings Rate</span>
                  <p className="v-type-title-card m-0 mt-1 font-mono tabular-nums text-[var(--accent-primary)]">
                    {overview?.monthSavingsRatePct ?? 0}%
                  </p>
                </div>
              </div>
            </>
          )}
        </SurfaceCard>

        <SurfaceCard
          variant="low"
          elevation="subtle"
          radius="platter"
          padding="comfortable"
          className="flex flex-col justify-between gap-3 lg:col-span-5"
        >
          <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
            7-DAY SPEND PULSE
          </span>

          <div
            className="flex h-32 items-end justify-between gap-2.5 pt-2"
            role="img"
            aria-label="Daily spending over the last 7 days"
          >
            {dailyBars.map((bar) => {
              const value = Number(bar.amount) || 0
              const heightPct = Math.max(12, Math.round((value / maxDaily) * 100))
              const isPeak = peakBar?.dateIso === bar.dateIso && value > 0
              return (
                <div key={bar.dateIso} className="flex flex-1 flex-col items-center gap-1.5">
                  <div className="flex h-24 w-full items-end justify-center">
                    <div
                      title={`${bar.label}: ${formatMoneyParts(bar.amount, currency, 'expense', settings.privacyMask).accessibleLabel}`}
                      style={{ height: `${heightPct}%` }}
                      className={[
                        'v-squircle w-full max-w-9 rounded-[10px] transition-all',
                        isPeak
                          ? 'bg-[var(--accent-primary)]'
                          : value > 0
                            ? 'bg-[var(--surface-highest)]'
                            : 'bg-[var(--surface-container)]',
                      ].join(' ')}
                    />
                  </div>
                  <span className="v-type-caption font-mono text-[var(--text-muted)]">
                    {bar.label}
                  </span>
                </div>
              )
            })}
          </div>

          <p className="v-type-caption m-0 text-[var(--text-secondary)]">
            {peakBar && Number(peakBar.amount) > 0
              ? `Peak ${peakBar.label}: ${formatMoneyParts(peakBar.amount, currency, 'neutral', settings.privacyMask).symbol}${formatMoneyParts(peakBar.amount, currency, 'neutral', settings.privacyMask).major}`
              : 'No outflows recorded in the past 7 days'}
            {overview?.topCategoriesThisMonth?.length
              ? ` · ${overview.topCategoriesThisMonth
                  .slice(0, 2)
                  .map((c) => `${c.category} ${c.percentage}%`)
                  .join(' · ')}`
              : ''}
          </p>
        </SurfaceCard>
      </div>

      {/* Row 2: Accounts & Cards Strip (Full Bank Logos + Full-Page Navigation) + Android-style Quick Shortcuts */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3 lg:col-span-7">
          <div className="flex items-center justify-between gap-2">
            <h1 className="v-type-title-card m-0 flex items-center gap-2 text-[var(--text-primary)]">
              <Landmark className="h-4 w-4 text-[var(--financial-investment)]" aria-hidden="true" />
              <span>Accounts &amp; Cards</span>
              <KeycapHint keys="G A" />
            </h1>
            <button
              type="button"
              onClick={() => onNavigate({ route: 'accounts' })}
              className="inline-flex min-h-10 cursor-pointer items-center gap-1 border-0 bg-transparent text-xs font-semibold text-[var(--accent-primary)] hover:underline"
            >
              <span>Manage all</span>
              <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
            </button>
          </div>

          {accounts.length === 0 && cards.length === 0 ? (
            <p className="v-type-compact m-0 py-3 text-[var(--text-muted)]">
              No bank accounts yet. Open Accounts &amp; Cards to add one.
            </p>
          ) : (
            <div className="grid gap-3 sm:grid-cols-2">
              {[
                ...accounts.filter((a) => a.isCreditCard),
                ...accounts.filter((a) => !a.isCreditCard),
              ].map((acc) => {
                const bankVisual = resolveBankVisual(acc.bankName, {
                  isCreditCard: acc.isCreditCard,
                  isWallet: acc.isWallet,
                  iconName: acc.iconName,
                  accountName: acc.accountName,
                })
                return (
                  <button
                    key={acc.id}
                    type="button"
                    onClick={() =>
                      onNavigate({ route: 'account-detail', targetType: 'account', targetId: acc.id })
                    }
                    className="v-tactile v-squircle flex cursor-pointer items-center justify-between gap-3 rounded-[var(--radius-large)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3.5 text-left hover:border-[color-mix(in_oklab,var(--accent-primary)_38%,var(--border-hairline))] hover:bg-[var(--surface-high)]"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <CategoryBadge
                        icon={bankVisual.icon}
                        iconSrc={bankVisual.iconSrc}
                        accentColor={bankVisual.brandColor}
                        brandFill={bankVisual.brandFill}
                        tone={bankVisual.tone}
                        size="compact"
                      />
                      <div className="min-w-0">
                        <span className="v-type-title-row block truncate text-[var(--text-primary)]">
                          {acc.accountName || acc.bankName}
                        </span>
                        <span className="v-type-caption block text-[var(--text-muted)]">
                          ••{acc.accountLast4} · {acc.isCreditCard ? 'Credit' : acc.isWallet ? 'Wallet' : 'Bank'}
                        </span>
                      </div>
                    </div>
                    <MoneyText
                      amount={acc.balance}
                      currency={acc.currency}
                      tone={acc.isCreditCard ? 'credit' : 'neutral'}
                      size="compact"
                    />
                  </button>
                )
              })}

              {cards.map((card) => {
                const bankVisual = resolveBankVisual(card.bankName, {
                  isCreditCard: card.cardType === 'CREDIT',
                })
                return (
                  <button
                    key={`card-${card.id}`}
                    type="button"
                    onClick={() =>
                      onNavigate({
                        route: 'account-detail',
                        targetType: 'card',
                        targetId: String(card.id),
                      })
                    }
                    className="v-tactile v-squircle flex cursor-pointer items-center justify-between gap-3 rounded-[var(--radius-large)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3.5 text-left hover:border-[color-mix(in_oklab,var(--accent-primary)_38%,var(--border-hairline))] hover:bg-[var(--surface-high)]"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <CategoryBadge
                        icon={bankVisual.icon}
                        iconSrc={bankVisual.iconSrc}
                        accentColor={bankVisual.brandColor}
                        brandFill={bankVisual.brandFill}
                        tone={card.cardType === 'CREDIT' ? 'orange' : 'blue'}
                        size="compact"
                      />
                      <div className="min-w-0">
                        <span className="v-type-title-row block truncate text-[var(--text-primary)]">
                          {card.nickname || `${card.bankName} ${card.cardType}`}
                        </span>
                        <span className="v-type-caption block text-[var(--text-muted)]">
                          ••{card.cardLast4} · {card.cardType === 'CREDIT' ? 'Credit Card' : 'Debit Card'}
                        </span>
                      </div>
                    </div>
                    {card.lastBalance && (
                      <MoneyText
                        amount={card.lastBalance}
                        currency={card.currency}
                        tone={card.cardType === 'CREDIT' ? 'credit' : 'neutral'}
                        size="compact"
                      />
                    )}
                  </button>
                )
              })}
            </div>
          )}
        </SurfaceCard>

        {/* Android-Style Quick Shortcuts Grid */}
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3 lg:col-span-5">
          <div className="flex items-center justify-between gap-2">
            <h2 className="v-type-title-card m-0 flex items-center gap-2 text-[var(--text-primary)]">
              <Zap className="h-4 w-4 text-[var(--financial-credit)]" aria-hidden="true" />
              <span>Quick Shortcuts</span>
              <KeycapHint keys="G S" />
            </h2>
            <div className="flex items-center gap-1.5">
              <button
                type="button"
                aria-label="Customize Quick Shortcuts"
                onClick={() => setCustomizeShortcutsOpen(true)}
                className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]"
              >
                <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />
              </button>
              <button
                type="button"
                onClick={() => onNavigate({ route: 'shortcuts' })}
                className="inline-flex min-h-10 cursor-pointer items-center gap-1 border-0 bg-transparent text-xs font-semibold text-[var(--accent-primary)] hover:underline"
              >
                <span>All</span>
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </button>
            </div>
          </div>

          {enabledShortcuts.length === 0 ? (
            <div className="v-squircle flex items-center justify-between gap-3 rounded-[var(--radius-input)] bg-[var(--surface-container)] p-3.5">
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                No shortcuts pinned. Choose app shortcuts to display here.
              </p>
              <VittifyButton
                variant="tonal"
                size="compact"
                onClick={() => setCustomizeShortcutsOpen(true)}
              >
                Customize
              </VittifyButton>
            </div>
          ) : (
            <div className="grid grid-cols-4 gap-2">
              {enabledShortcuts.map((sc) => (
                <button
                  key={sc.id}
                  type="button"
                  onClick={() => handleLaunchShortcut(sc)}
                  title={sc.chord ? `${sc.title} (${sc.chord})` : sc.title}
                  className="v-tactile v-squircle flex cursor-pointer flex-col items-center gap-1.5 rounded-[var(--radius-input)] border border-transparent bg-[var(--surface-container)] px-1.5 py-2.5 text-center transition-colors hover:border-[color-mix(in_oklab,var(--accent-primary)_38%,var(--border-hairline))] hover:bg-[var(--surface-high)]"
                >
                  <CategoryBadge icon={sc.icon} tone={sc.tone} size="compact" />
                  <span className="v-type-caption block w-full truncate font-semibold text-[var(--text-primary)]">
                    {sc.title}
                  </span>
                </button>
              ))}
            </div>
          )}
        </SurfaceCard>
      </div>

      {/* Row 3: Recent Transactions (Card List) + Budgets & Subscriptions */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3 lg:col-span-7">
          <div className="flex items-center justify-between gap-2">
            <h2 className="v-type-title-card m-0 flex items-center gap-2 text-[var(--text-primary)]">
              <Receipt className="h-4 w-4 text-[var(--financial-expense)]" aria-hidden="true" />
              <span>Recent Transactions</span>
            </h2>
            <button
              type="button"
              onClick={() => onNavigate({ route: 'transactions' })}
              className="inline-flex min-h-10 cursor-pointer items-center gap-1.5 border-0 bg-transparent text-xs font-semibold text-[var(--accent-primary)] hover:underline"
            >
              <span>Open Ledger</span>
              <KeycapHint keys="G T" />
            </button>
          </div>

          {loadingTx ? (
            <SkeletonRowList rows={3} />
          ) : recentTx.length === 0 ? (
            <p className="v-type-compact m-0 py-4 text-[var(--text-muted)]">
              Your spending timeline is ready. Add a transaction above or open the Ledger.
            </p>
          ) : (
            <SegmentedList>
              {recentTx.map((tx, idx) => {
                const visual = resolveCategoryVisual(tx.category, tx.transactionType, {
                  subcategory: tx.subcategory,
                  merchantName: tx.merchantName,
                })
                const subVisual = tx.subcategory
                  ? resolveSubcategoryChipVisual(tx.subcategory, tx.category)
                  : null
                const linkedAcc = tx.accountId ? accountsById.get(tx.accountId) : undefined
                const bankVisual = linkedAcc
                  ? resolveBankVisual(linkedAcc.bankName, {
                      isCreditCard: linkedAcc.isCreditCard,
                      isWallet: linkedAcc.isWallet,
                      iconName: linkedAcc.iconName,
                    })
                  : null
                return (
                  <SegmentedListItem
                    key={tx.id}
                    position={resolveListPosition(idx, recentTx.length)}
                    className="px-4 py-3"
                  >
                    <button
                      type="button"
                      onClick={() => setEditingTx(tx)}
                      className="flex w-full cursor-pointer items-center justify-between gap-3 border-0 bg-transparent p-0 text-left"
                    >
                      <div className="flex min-w-0 items-center gap-3">
                        <CategoryBadge
                          icon={visual.icon}
                          iconSrc={visual.iconSrc}
                          accentColor={visual.hexColor}
                          brandFill={visual.brandFill}
                          tone={visual.tone}
                          size="compact"
                        />
                        <div className="min-w-0 space-y-0.5">
                          <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                            {tx.merchantName}
                          </p>
                          <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-[var(--text-secondary)]">
                            <span>{tx.category}</span>
                            {tx.subcategory && subVisual && (
                              <span className="inline-flex items-center gap-1 rounded-full bg-[var(--surface-low)] px-2 py-0.5 font-medium text-[var(--text-primary)]">
                                {subVisual.iconSrc && (
                                  <img
                                    src={subVisual.iconSrc}
                                    alt=""
                                    className="h-3 w-3 rounded-[2px] object-contain"
                                  />
                                )}
                                <span>{tx.subcategory}</span>
                              </span>
                            )}
                            {linkedAcc && bankVisual?.iconSrc && (
                              <span className="inline-flex items-center gap-1 text-[var(--text-muted)]">
                                <img
                                  src={bankVisual.iconSrc}
                                  alt=""
                                  className="h-3.5 w-3.5 rounded-full bg-white object-cover"
                                />
                                <span>••{linkedAcc.accountLast4}</span>
                              </span>
                            )}
                            {!linkedAcc && tx.fromAccount && (
                              <span className="text-[var(--text-muted)]">· ••{tx.fromAccount}</span>
                            )}
                            <span className="text-[var(--text-muted)]">· {tx.dateTimeIso.slice(0, 10)}</span>
                          </div>
                        </div>
                      </div>
                      <MoneyText
                        amount={tx.amount}
                        currency={tx.currency}
                        tone={mapTransactionTypeToTone(tx.transactionType)}
                        size="row"
                      />
                    </button>
                  </SegmentedListItem>
                )
              })}
            </SegmentedList>
          )}
        </SurfaceCard>

        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3.5 lg:col-span-5">
          <div className="flex items-center justify-between gap-2">
            <h2 className="v-type-title-card m-0 flex items-center gap-2 text-[var(--text-primary)]">
              <PieChart className="h-4 w-4 text-[var(--accent-primary)]" aria-hidden="true" />
              <span>Budgets &amp; Subscriptions</span>
            </h2>
            <button
              type="button"
              onClick={() => onNavigate({ route: 'budgets' })}
              className="inline-flex min-h-10 cursor-pointer items-center gap-1.5 border-0 bg-transparent text-xs font-semibold text-[var(--accent-primary)] hover:underline"
            >
              <span>Manage</span>
              <KeycapHint keys="G B" />
            </button>
          </div>

          {budgets.length === 0 ? (
            <p className="v-type-compact m-0 text-[var(--text-muted)]">
              No monthly budget caps configured yet.
            </p>
          ) : (
            <div className="space-y-3">
              {budgets.slice(0, 2).map((b) => {
                const spentNum = Number(b.spent) || 0
                const limitNum = Number(b.amount) || 0
                const actualPct = limitNum > 0
                  ? Math.round((spentNum / limitNum) * 100)
                  : Math.round(b.percentUsed * 100)
                const barWidth = Math.min(100, Math.max(0, actualPct))
                const spentParts = formatMoneyParts(b.spent, b.currency, 'neutral', settings.privacyMask)
                const limitParts = formatMoneyParts(b.amount, b.currency, 'neutral', settings.privacyMask)
                return (
                  <div key={b.id} className="space-y-1.5">
                    <div className="flex items-center justify-between gap-2 text-xs">
                      <span className="font-semibold text-[var(--text-primary)]">{b.name}</span>
                      <span className="font-mono text-[var(--text-secondary)]">
                        {spentParts.symbol}{spentParts.major} / {limitParts.symbol}{limitParts.major} ({actualPct}%)
                      </span>
                    </div>
                    <div className="h-2 overflow-hidden rounded-full bg-[var(--surface-high)]">
                      <div
                        style={{
                          width: `${barWidth}%`,
                          backgroundColor: b.isOverBudget
                            ? 'var(--financial-expense)'
                            : b.color || 'var(--financial-income)',
                        }}
                        className="h-full rounded-full"
                      />
                    </div>
                  </div>
                )
              })}
            </div>
          )}

          <div className="v-squircle flex items-start gap-3 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3">
            <CreditCard className="mt-0.5 h-4 w-4 shrink-0 text-[var(--accent-primary)]" aria-hidden="true" />
            {upcomingSub ? (
              <div className="min-w-0">
                <p className="v-type-pill m-0 truncate text-[var(--text-primary)]">
                  Upcoming: {upcomingSub.merchantName} ·{' '}
                  {formatMoneyParts(upcomingSub.amount, upcomingSub.currency, 'neutral', settings.privacyMask).symbol}
                  {formatMoneyParts(upcomingSub.amount, upcomingSub.currency, 'neutral', settings.privacyMask).major}
                  {formatMoneyParts(upcomingSub.amount, upcomingSub.currency, 'neutral', settings.privacyMask).minor}
                </p>
                <p className="v-type-caption m-0 text-[var(--text-muted)]">
                  {upcomingSub.nextPaymentDateIso
                    ? `Due ${upcomingSub.nextPaymentDateIso}`
                    : 'Recurring mandate'}
                  {upcomingSub.bankName ? ` · ${upcomingSub.bankName}` : ''}
                </p>
              </div>
            ) : (
              <p className="v-type-caption m-0 text-[var(--text-muted)]">
                {overview?.activeSubscriptionCount ?? 0} active recurring subscriptions tracked.
              </p>
            )}
          </div>
        </SurfaceCard>
      </div>

      {/* Customize Quick Shortcuts Dialog */}
      <VittifyDialog
        open={customizeShortcutsOpen}
        onClose={() => setCustomizeShortcutsOpen(false)}
        title="Customize Quick Shortcuts"
        description="Toggle which in-app destinations and actions appear on your Home dashboard."
        maxWidthPx={480}
      >
        <div className="space-y-3 overflow-y-auto p-6">
          <SegmentedList>
            {IN_APP_SHORTCUTS.map((sc, idx) => (
              <SegmentedListItem
                key={sc.id}
                position={resolveListPosition(idx, IN_APP_SHORTCUTS.length)}
                className="flex items-center justify-between gap-3 px-4 py-2.5"
              >
                <div className="flex min-w-0 items-center gap-3">
                  <CategoryBadge icon={sc.icon} tone={sc.tone} size="compact" />
                  <div className="min-w-0">
                    <p className="v-type-title-row m-0 text-[var(--text-primary)]">{sc.title}</p>
                    <p className="v-type-caption m-0 truncate text-[var(--text-muted)]">
                      {sc.description}
                    </p>
                  </div>
                </div>
                <Switch
                  id={`home-sc-${sc.id}`}
                  label=""
                  aria-label={`Show ${sc.title} on Home`}
                  checked={activeShortcutIds.includes(sc.id)}
                  onChange={(checked) => toggleShortcutPin(sc.id, checked)}
                />
              </SegmentedListItem>
            ))}
          </SegmentedList>
          <div className="flex justify-end pt-1">
            <VittifyButton variant="primary" size="compact" onClick={() => setCustomizeShortcutsOpen(false)}>
              Done
            </VittifyButton>
          </div>
        </div>
      </VittifyDialog>

      <TransactionEditorModal
        open={editingTx !== null}
        initialTransaction={editingTx}
        onClose={() => setEditingTx(null)}
      />

      <TransactionEditorModal
        open={quickAddOpen}
        onClose={() => setQuickAddOpen(false)}
      />

      <KeyboardCheatsheetModal
        open={cheatsheetOpen}
        onClose={() => setCheatsheetOpen(false)}
      />
    </div>
  )
}
