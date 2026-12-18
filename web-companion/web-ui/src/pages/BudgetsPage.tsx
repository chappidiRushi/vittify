import { useMemo, useState, type FormEvent } from 'react'
import { Dropdown } from 'primereact/dropdown'
import { InputText } from 'primereact/inputtext'
import { CalendarClock, Check, ChevronRight, Edit3, FolderPlus, PieChart, Plus, Trash2 } from 'lucide-react'
import {
  useBudgetsQuery,
  useCategoriesQuery,
  useCompanionMutations,
  useSubscriptionsQuery,
} from '../hooks/useCompanionQueries'
import { useCompanion } from '../state/CompanionProvider'
import type { CompanionBudgetDto, CompanionCategoryDto, CompanionSubscriptionDto } from '../types/companion'
import { useVittifyTheme } from '../theme/ThemeProvider'
import { resolveCategoryVisual, resolveSubcategoryChipVisual } from '../utils/categoryVisuals'
import { formatMoneyParts } from '../utils/money'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { MoneyText } from '../components/financial/MoneyText'
import { useToast } from '../components/overlays/ToastHost'
import { useVittifyDialogHost, VittifyDialog } from '../components/overlays/VittifyDialog'
import { EmptyState } from '../components/ui/EmptyState'
import { FormField } from '../components/ui/FormField'
import { SegmentedList, SegmentedListItem, resolveListPosition } from '../components/ui/SegmentedList'
import { SkeletonRowList } from '../components/ui/Skeleton'
import { StatusPill } from '../components/ui/StatusPill'
import { SurfaceCard } from '../components/ui/SurfaceCard'
import { VittifyButton } from '../components/ui/VittifyButton'

/**
 * Full Figma Budgets, Recurring Subscriptions & Category Manager (15:501 & 15:695).
 */
export function BudgetsPage() {
  const { overview } = useCompanion()
  const { data: budgets = [], isLoading: loadingBudgets } = useBudgetsQuery()
  const { data: subscriptions = [], isLoading: loadingSubs } = useSubscriptionsQuery()
  const { data: categories = [] } = useCategoriesQuery()
  const {
    upsertBudget,
    deleteBudget,
    upsertSubscription,
    deleteSubscription,
    createCategory,
    deleteCategory,
  } = useCompanionMutations()
  const { showToast } = useToast()
  const { settings } = useVittifyTheme()
  const dialogHost = useVittifyDialogHost()

  const currency = overview?.primaryCurrency ?? 'INR'
  const now = new Date()

  // Budget Modal
  const [budgetModalOpen, setBudgetModalOpen] = useState(false)
  const [editingBudget, setEditingBudget] = useState<CompanionBudgetDto | null>(null)
  const [bName, setBName] = useState('')
  const [bAmount, setBAmount] = useState('')
  const [bYear, setBYear] = useState(now.getFullYear())
  const [bMonth, setBMonth] = useState(now.getMonth() + 1)
  const [bColor, setBColor] = useState('#34D399')

  // Subscription Modal
  const [subModalOpen, setSubModalOpen] = useState(false)
  const [editingSub, setEditingSub] = useState<CompanionSubscriptionDto | null>(null)
  const [sMerchant, setSMerchant] = useState('')
  const [sAmount, setSAmount] = useState('')
  const [sNextDate, setSNextDate] = useState('')
  const [sCycle, setSCycle] = useState('MONTHLY')
  const [sBank, setSBank] = useState('')
  const [sState, setSState] = useState<'ACTIVE' | 'HIDDEN'>('ACTIVE')

  // Category Modal
  const [catModalOpen, setCatModalOpen] = useState(false)
  const [cName, setCName] = useState('')
  const [cType, setCType] = useState<'EXPENSE' | 'INCOME'>('EXPENSE')
  const [cColor, setCColor] = useState('#B79EFF')
  const [inspectCategory, setInspectCategory] = useState<CompanionCategoryDto | null>(null)

  const summary = useMemo(() => {
    const cap = budgets.reduce((s, b) => s + (Number(b.amount) || 0), 0)
    const spent = budgets.reduce((s, b) => s + (Number(b.spent) || 0), 0)
    const activeSubs = subscriptions.filter((s) => s.state === 'ACTIVE')
    const subTotal = activeSubs.reduce((s, x) => s + (Number(x.amount) || 0), 0)
    return { cap, spent, activeCount: activeSubs.length, subTotal }
  }, [budgets, subscriptions])

  const openBudgetModal = (b?: CompanionBudgetDto) => {
    if (b) {
      setEditingBudget(b)
      setBName(b.name)
      setBAmount(b.amount)
      setBYear(b.year)
      setBMonth(b.month)
      setBColor(b.color)
    } else {
      setEditingBudget(null)
      setBName('')
      setBAmount('')
      setBYear(now.getFullYear())
      setBMonth(now.getMonth() + 1)
      setBColor('#34D399')
    }
    setBudgetModalOpen(true)
  }

  const openSubModal = (sub?: CompanionSubscriptionDto) => {
    if (sub) {
      setEditingSub(sub)
      setSMerchant(sub.merchantName)
      setSAmount(sub.amount)
      setSNextDate(sub.nextPaymentDateIso ?? '')
      setSCycle(sub.billingCycle ?? 'MONTHLY')
      setSBank(sub.bankName ?? '')
      setSState(sub.state === 'HIDDEN' ? 'HIDDEN' : 'ACTIVE')
    } else {
      setEditingSub(null)
      setSMerchant('')
      setSAmount('')
      setSNextDate(new Date().toISOString().slice(0, 10))
      setSCycle('MONTHLY')
      setSBank('')
      setSState('ACTIVE')
    }
    setSubModalOpen(true)
  }

  const handleSaveBudget = async (e: FormEvent) => {
    e.preventDefault()
    if (!bName.trim() || !bAmount.trim()) {
      showToast({ message: 'Budget name and limit are required.', tone: 'coral' })
      return
    }
    try {
      await upsertBudget.mutateAsync({
        id: editingBudget?.id ?? null,
        name: bName.trim(),
        amount: bAmount.trim(),
        currency: editingBudget?.currency ?? currency,
        year: bYear,
        month: bMonth,
        color: bColor,
      })
      showToast({
        message: editingBudget ? 'Budget updated on phone.' : 'Budget created on phone.',
        tone: 'mint',
      })
      setBudgetModalOpen(false)
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not save budget.',
        tone: 'coral',
      })
    }
  }

  const handleSaveSub = async (e: FormEvent) => {
    e.preventDefault()
    if (!sMerchant.trim() || !sAmount.trim()) {
      showToast({ message: 'Merchant and amount are required.', tone: 'coral' })
      return
    }
    try {
      await upsertSubscription.mutateAsync({
        id: editingSub?.id ?? null,
        merchantName: sMerchant.trim(),
        amount: sAmount.trim(),
        currency: editingSub?.currency ?? currency,
        nextPaymentDateIso: sNextDate.trim() || null,
        bankName: sBank.trim() || null,
        billingCycle: sCycle,
        state: sState,
      })
      showToast({
        message: editingSub ? 'Subscription updated on phone.' : 'Subscription created on phone.',
        tone: 'mint',
      })
      setSubModalOpen(false)
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not save subscription.',
        tone: 'coral',
      })
    }
  }

  const handleSaveCategory = async (e: FormEvent) => {
    e.preventDefault()
    if (!cName.trim()) return
    try {
      await createCategory.mutateAsync({
        name: cName.trim(),
        categoryType: cType,
        color: cColor,
      })
      showToast({ message: `Category "${cName.trim()}" added on phone.`, tone: 'mint' })
      setCName('')
      setCatModalOpen(false)
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not create category.',
        tone: 'coral',
      })
    }
  }

  return (
    <div className="space-y-[var(--space-comfortable)]">
      {/* Header */}
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3.5">
          <CategoryBadge icon={PieChart} tone="green" />
          <div>
            <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">
              Budgets, Subscriptions &amp; Categories
            </h1>
            <p className="v-type-compact m-0 text-[var(--text-secondary)]">
              Manage monthly caps, upcoming recurring mandates, and category organization
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <VittifyButton variant="tonal" size="compact" icon={FolderPlus} onClick={() => setCatModalOpen(true)}>
            New Category
          </VittifyButton>
          <VittifyButton variant="tonal" size="compact" icon={Plus} onClick={() => openSubModal()}>
            Add Subscription
          </VittifyButton>
          <VittifyButton variant="primary" size="compact" icon={Plus} onClick={() => openBudgetModal()}>
            Add Budget
          </VittifyButton>
        </div>
      </SurfaceCard>

      {/* KPI Strip */}
      <div className="grid gap-[var(--space-comfortable)] sm:grid-cols-3">
        <SurfaceCard variant="low" radius="large" padding="comfortable" className="flex flex-col gap-2">
          <span className="v-type-keycap uppercase text-[var(--text-muted)]">MONTHLY BUDGET CAP</span>
          <MoneyText amount={summary.cap} currency={currency} tone="neutral" size="row" showGlyph={false} />
        </SurfaceCard>
        <SurfaceCard variant="low" radius="large" padding="comfortable" className="flex flex-col gap-2">
          <span className="v-type-keycap uppercase text-[var(--text-muted)]">SPENT SO FAR</span>
          <MoneyText amount={summary.spent} currency={currency} tone="expense" size="row" />
        </SurfaceCard>
        <SurfaceCard variant="low" radius="large" padding="comfortable" className="flex flex-col gap-2">
          <span className="v-type-keycap uppercase text-[var(--text-muted)]">
            RECURRING SUBSCRIPTIONS ({summary.activeCount} ACTIVE)
          </span>
          <MoneyText amount={summary.subTotal} currency={currency} tone="credit" size="row" showGlyph={false} />
        </SurfaceCard>
      </div>

      {/* Budgets & Subscriptions 2-Col */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3.5 lg:col-span-6">
          <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
            Category &amp; Monthly Budgets ({budgets.length})
          </h2>
          {loadingBudgets ? (
            <SkeletonRowList rows={3} />
          ) : budgets.length === 0 ? (
            <EmptyState
              icon={PieChart}
              title="No budgets created yet"
              description="Set monthly spending limits and track category usage automatically."
              action={
                <VittifyButton variant="primary" size="compact" icon={Plus} onClick={() => openBudgetModal()}>
                  Add Budget
                </VittifyButton>
              }
            />
          ) : (
            <SegmentedList>
              {budgets.map((b, idx) => {
                const spentNum = Number(b.spent) || 0
                const limitNum = Number(b.amount) || 0
                const actualPct = limitNum > 0
                  ? Math.round((spentNum / limitNum) * 100)
                  : Math.round(b.percentUsed * 100)
                const barWidth = Math.min(100, Math.max(0, actualPct))
                const spentParts = formatMoneyParts(b.spent, b.currency, 'neutral', settings.privacyMask)
                const limitParts = formatMoneyParts(b.amount, b.currency, 'neutral', settings.privacyMask)
                return (
                  <SegmentedListItem
                    key={b.id}
                    position={resolveListPosition(idx, budgets.length)}
                    className="space-y-2.5 px-4 py-3.5"
                  >
                    <div className="flex items-center justify-between gap-3">
                      <div className="min-w-0">
                        <p className="v-type-title-row m-0 text-[var(--text-primary)]">{b.name}</p>
                        <p className="v-type-caption m-0 text-[var(--text-muted)]">
                          {b.year}-{String(b.month).padStart(2, '0')} · {b.daysRemaining}d left ·{' '}
                          {spentParts.symbol}{spentParts.major} / {limitParts.symbol}{limitParts.major} ({actualPct}%)
                        </p>
                      </div>
                      <div className="flex items-center gap-1.5">
                        {b.isOverBudget && <StatusPill label="Over" tone="coral" />}
                        <button
                          type="button"
                          aria-label={`Edit budget ${b.name}`}
                          onClick={() => openBudgetModal(b)}
                          className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[var(--surface-high)] text-[var(--text-primary)]"
                        >
                          <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                        <button
                          type="button"
                          aria-label={`Delete budget ${b.name}`}
                          onClick={() =>
                            void deleteBudget.mutateAsync(b.id).then(() =>
                              showToast({ message: 'Budget deleted.', tone: 'mint' }),
                            )
                          }
                          className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] text-[var(--financial-expense)]"
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                      </div>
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
                  </SegmentedListItem>
                )
              })}
            </SegmentedList>
          )}
        </SurfaceCard>

        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3.5 lg:col-span-6">
          <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
            Upcoming &amp; Recurring Subscriptions ({subscriptions.length})
          </h2>
          {loadingSubs ? (
            <SkeletonRowList rows={3} />
          ) : subscriptions.length === 0 ? (
            <EmptyState
              icon={CalendarClock}
              title="No recurring subscriptions"
              description="Track streaming plans, internet bills, and UPI e-mandates from one view."
              action={
                <VittifyButton variant="tonal" size="compact" icon={Plus} onClick={() => openSubModal()}>
                  Add Subscription
                </VittifyButton>
              }
            />
          ) : (
            <SegmentedList>
              {subscriptions.map((sub, idx) => (
                <SegmentedListItem
                  key={sub.id}
                  position={resolveListPosition(idx, subscriptions.length)}
                  className="flex flex-wrap items-center justify-between gap-3 px-4 py-3.5"
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2">
                      <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                        {sub.merchantName}
                      </p>
                      <StatusPill
                        label={sub.state}
                        tone={sub.state === 'ACTIVE' ? 'mint' : 'neutral'}
                      />
                    </div>
                    <p className="v-type-caption m-0 text-[var(--text-muted)]">
                      {sub.nextPaymentDateIso ? `Next: ${sub.nextPaymentDateIso}` : 'No due date'}
                      {sub.billingCycle ? ` · ${sub.billingCycle}` : ''}
                      {sub.bankName ? ` · ${sub.bankName}` : ''}
                    </p>
                  </div>

                  <div className="flex items-center gap-2">
                    <MoneyText
                      amount={sub.amount}
                      currency={sub.currency}
                      tone="expense"
                      size="compact"
                    />
                    <button
                      type="button"
                      aria-label={`Edit ${sub.merchantName}`}
                      onClick={() => openSubModal(sub)}
                      className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[var(--surface-high)] text-[var(--text-primary)]"
                    >
                      <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                    <button
                      type="button"
                      aria-label={`Delete ${sub.merchantName}`}
                      onClick={() =>
                        void deleteSubscription.mutateAsync(sub.id).then(() =>
                          showToast({ message: 'Subscription deleted.', tone: 'mint' }),
                        )
                      }
                      className="inline-flex h-9 w-9 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] text-[var(--financial-expense)]"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  </div>
                </SegmentedListItem>
              ))}
            </SegmentedList>
          )}
        </SurfaceCard>
      </div>

      {/* Category Manager */}
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3.5">
        <div className="flex items-center justify-between gap-2">
          <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
            Categories &amp; Subcategories ({categories.length})
          </h2>
          <StatusPill label="9 Vittify Badge Tones" tone="lavender" />
        </div>

        <div className="grid gap-3 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4">
          {categories.map((cat) => {
            const visual = resolveCategoryVisual(cat.name, undefined, {
              iconName: cat.iconName,
              hexColor: cat.color,
            })
            return (
              <div
                key={cat.id}
                className="v-squircle flex items-center justify-between gap-2.5 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-2.5 transition-colors hover:border-[color-mix(in_oklab,var(--accent-primary)_40%,var(--border-hairline))] hover:bg-[var(--surface-high)]"
              >
                <button
                  type="button"
                  onClick={() => setInspectCategory(cat)}
                  className="flex min-w-0 flex-1 cursor-pointer items-center gap-2.5 border-0 bg-transparent p-0.5 text-left"
                >
                  <CategoryBadge
                    icon={visual.icon}
                    iconSrc={visual.iconSrc}
                    accentColor={cat.color || visual.hexColor}
                    brandFill={visual.brandFill}
                    tone={visual.tone}
                    size="compact"
                  />
                  <div className="min-w-0 flex-1">
                    <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">{cat.name}</p>
                    <p className="v-type-caption m-0 text-[var(--text-muted)]">
                      {cat.categoryType} · {cat.subcategories.length} subs
                    </p>
                  </div>
                  <ChevronRight className="h-3.5 w-3.5 shrink-0 text-[var(--text-muted)]" aria-hidden="true" />
                </button>
                {!cat.isSystem && (
                  <button
                    type="button"
                    aria-label={`Delete category ${cat.name}`}
                    onClick={() =>
                      void deleteCategory.mutateAsync(cat.id).then(() =>
                        showToast({ message: `Deleted category "${cat.name}".`, tone: 'mint' }),
                      )
                    }
                    className="inline-flex h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-[8px] border-0 bg-transparent text-[var(--financial-expense)] hover:bg-[var(--surface-high)]"
                  >
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                  </button>
                )}
              </div>
            )
          })}
        </div>
      </SurfaceCard>

      {/* Budget Modal */}
      <VittifyDialog
        open={budgetModalOpen}
        onClose={() => setBudgetModalOpen(false)}
        title={editingBudget ? 'Edit Budget' : 'Create Budget'}
        maxWidthPx={480}
      >
        <form onSubmit={handleSaveBudget} className="space-y-4 p-6">
          <FormField id="b-name" label="Budget Name" required>
            {(a11y) => (
              <InputText
                {...a11y}
                autoFocus
                value={bName}
                onChange={(e) => setBName(e.target.value)}
                placeholder="Monthly Essentials"
                className="vittify-input w-full"
              />
            )}
          </FormField>
          <div className="grid gap-3.5 sm:grid-cols-3">
            <FormField id="b-amt" label={`Limit (${currency})`} required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="decimal"
                  value={bAmount}
                  onChange={(e) => setBAmount(e.target.value)}
                  placeholder="25000"
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
            <FormField id="b-month" label="Month">
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="numeric"
                  value={String(bMonth)}
                  onChange={(e) => setBMonth(Number(e.target.value) || 1)}
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
            <FormField id="b-year" label="Year">
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="numeric"
                  value={String(bYear)}
                  onChange={(e) => setBYear(Number(e.target.value) || now.getFullYear())}
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>
          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={() => setBudgetModalOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton type="submit" variant="primary" icon={Check} loading={upsertBudget.isPending}>
              {editingBudget ? 'Save Budget' : 'Create Budget'}
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      {/* Subscription Modal */}
      <VittifyDialog
        open={subModalOpen}
        onClose={() => setSubModalOpen(false)}
        title={editingSub ? 'Edit Subscription' : 'Add Subscription'}
        maxWidthPx={480}
      >
        <form onSubmit={handleSaveSub} className="space-y-4 p-6">
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="s-merch" label="Merchant / Service" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  autoFocus
                  value={sMerchant}
                  onChange={(e) => setSMerchant(e.target.value)}
                  placeholder="Netflix 4K"
                  className="vittify-input w-full"
                />
              )}
            </FormField>
            <FormField id="s-amt" label={`Amount (${currency})`} required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="decimal"
                  value={sAmount}
                  onChange={(e) => setSAmount(e.target.value)}
                  placeholder="649"
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="s-date" label="Next Payment Date">
              {(a11y) => (
                <input
                  {...a11y}
                  type="date"
                  value={sNextDate}
                  onChange={(e) => setSNextDate(e.target.value)}
                  className="vittify-input p-inputtext w-full"
                />
              )}
            </FormField>
            <FormField id="s-cycle" label="Billing Cycle">
              {(a11y) => (
                <Dropdown
                  inputId={a11y.id}
                  value={sCycle}
                  options={[
                    { label: 'Monthly', value: 'MONTHLY' },
                    { label: 'Yearly', value: 'YEARLY' },
                    { label: 'Weekly', value: 'WEEKLY' },
                  ]}
                  appendTo={dialogHost ?? 'self'}
                  onChange={(e) => setSCycle(String(e.value))}
                  className="vittify-select w-full"
                />
              )}
            </FormField>
          </div>
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="s-bank" label="Bank / Card (optional)">
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={sBank}
                  onChange={(e) => setSBank(e.target.value)}
                  placeholder="ICICI Coral"
                  className="vittify-input w-full"
                />
              )}
            </FormField>
            <FormField id="s-state" label="Status">
              {(a11y) => (
                <Dropdown
                  inputId={a11y.id}
                  value={sState}
                  options={[
                    { label: 'Active', value: 'ACTIVE' },
                    { label: 'Hidden', value: 'HIDDEN' },
                  ]}
                  appendTo={dialogHost ?? 'self'}
                  onChange={(e) => setSState(e.value as 'ACTIVE' | 'HIDDEN')}
                  className="vittify-select w-full"
                />
              )}
            </FormField>
          </div>
          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={() => setSubModalOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton type="submit" variant="primary" icon={Check} loading={upsertSubscription.isPending}>
              {editingSub ? 'Save Subscription' : 'Create Subscription'}
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      {/* New Category Dialog */}
      <VittifyDialog
        open={catModalOpen}
        onClose={() => setCatModalOpen(false)}
        title="New Category"
        maxWidthPx={440}
      >
        <form onSubmit={handleSaveCategory} className="space-y-4 p-6">
          <FormField id="cat-name" label="Category Name" required>
            {(a11y) => (
              <InputText
                {...a11y}
                autoFocus
                value={cName}
                onChange={(e) => setCName(e.target.value)}
                placeholder="Pets, Hobbies..."
                className="vittify-input w-full"
              />
            )}
          </FormField>
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="cat-type" label="Category Type">
              {(a11y) => (
                <Dropdown
                  inputId={a11y.id}
                  value={cType}
                  options={[
                    { label: 'Expense', value: 'EXPENSE' },
                    { label: 'Income', value: 'INCOME' },
                  ]}
                  appendTo={dialogHost ?? 'self'}
                  onChange={(e) => setCType(e.value as 'EXPENSE' | 'INCOME')}
                  className="vittify-select w-full"
                />
              )}
            </FormField>
            <FormField id="cat-color" label={`Badge Accent (${cColor.toUpperCase()})`}>
              {(a11y) => (
                <div className="flex items-center gap-2">
                  <input
                    {...a11y}
                    type="color"
                    value={cColor}
                    onChange={(e) => setCColor(e.target.value)}
                    className="h-[52px] w-14 shrink-0 cursor-pointer rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-high)] p-1"
                  />
                  <div className="flex flex-wrap gap-1.5">
                    {['#FC8019', '#0066CC', '#893BBE', '#34D399', '#FF4081', '#FBBF24'].map((hex) => (
                      <button
                        key={hex}
                        type="button"
                        aria-label={`Select color ${hex}`}
                        onClick={() => setCColor(hex)}
                        style={{ backgroundColor: hex }}
                        className={[
                          'h-6 w-6 cursor-pointer rounded-full border-2',
                          cColor.toUpperCase() === hex ? 'border-[var(--text-primary)]' : 'border-transparent',
                        ].join(' ')}
                      />
                    ))}
                  </div>
                </div>
              )}
            </FormField>
          </div>
          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={() => setCatModalOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton type="submit" variant="primary" icon={Check} loading={createCategory.isPending}>
              Create Category
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      {/* Inspect Category Subcategories Dialog */}
      <VittifyDialog
        open={inspectCategory !== null}
        onClose={() => setInspectCategory(null)}
        title={inspectCategory?.name ?? 'Category'}
        description={
          inspectCategory
            ? `${inspectCategory.categoryType} · ${inspectCategory.subcategories.length} subcategories${inspectCategory.description ? ` · ${inspectCategory.description}` : ''}`
            : undefined
        }
        maxWidthPx={540}
      >
        {inspectCategory && (
          <div className="space-y-4 overflow-y-auto p-6">
            {inspectCategory.subcategories.length === 0 ? (
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                No subcategories defined under {inspectCategory.name}.
              </p>
            ) : (
              <div className="flex flex-wrap gap-2">
                {inspectCategory.subcategories.map((sub) => {
                  const subVisual = resolveSubcategoryChipVisual(
                    sub.name,
                    inspectCategory.name,
                    sub.iconName,
                    sub.color,
                  )
                  return (
                    <div
                      key={sub.id}
                      className="v-squircle inline-flex items-center gap-2 rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 py-1.5"
                    >
                      <CategoryBadge
                        icon={subVisual.icon}
                        iconSrc={subVisual.iconSrc}
                        accentColor={sub.color || subVisual.hexColor}
                        brandFill={subVisual.brandFill}
                        tone={subVisual.tone}
                        size="xs"
                      />
                      <span className="v-type-pill text-[var(--text-primary)]">{sub.name}</span>
                    </div>
                  )
                })}
              </div>
            )}
            <div className="flex justify-end">
              <VittifyButton variant="tonal" size="compact" onClick={() => setInspectCategory(null)}>
                Close
              </VittifyButton>
            </div>
          </div>
        )}
      </VittifyDialog>
    </div>
  )
}
