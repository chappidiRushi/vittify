import { useMemo, useState, type FormEvent } from 'react'
import { Dropdown } from 'primereact/dropdown'
import { InputText } from 'primereact/inputtext'
import { Check, ChevronRight, CreditCard, Edit3, Landmark, Plus, Trash2 } from 'lucide-react'
import {
  useAccountsQuery,
  useCardsQuery,
  useCompanionMutations,
} from '../hooks/useCompanionQueries'
import { useCompanion } from '../state/CompanionProvider'
import type { CompanionAccountDto, CompanionCardDto } from '../types/companion'
import { resolveBankVisual } from '../utils/bankVisuals'
import { formatMoneyParts } from '../utils/money'
import { useVittifyTheme } from '../theme/ThemeProvider'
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
import { Switch } from '../components/ui/Switch'
import { VittifyButton } from '../components/ui/VittifyButton'

interface AccountsPageProps {
  onOpenDetail: (targetType: 'account' | 'card', id: string) => void
}

/**
 * Full Figma Accounts, Wallets & Cards CRUD wired to AccountBalanceRepository & CardRepository.
 */
export function AccountsPage({ onOpenDetail }: AccountsPageProps) {
  const { overview } = useCompanion()
  const { settings } = useVittifyTheme()
  const { data: accounts = [], isLoading: loadingAcc } = useAccountsQuery()
  const { data: cards = [], isLoading: loadingCards } = useCardsQuery()
  const { upsertAccount, deleteAccount, upsertCard, deleteCard } = useCompanionMutations()
  const { showToast } = useToast()
  const dialogHost = useVittifyDialogHost()

  const defaultCurrency = overview?.primaryCurrency ?? 'INR'

  // Account modal state
  const [accModalOpen, setAccModalOpen] = useState(false)
  const [editingAcc, setEditingAcc] = useState<CompanionAccountDto | null>(null)
  const [bankName, setBankName] = useState('')
  const [accountLast4, setAccountLast4] = useState('')
  const [accountName, setAccountName] = useState('')
  const [balance, setBalance] = useState('0.00')
  const [isWallet, setIsWallet] = useState(false)
  const [isCreditCard, setIsCreditCard] = useState(false)
  const [creditLimit, setCreditLimit] = useState('')

  // Card modal state
  const [cardModalOpen, setCardModalOpen] = useState(false)
  const [editingCard, setEditingCard] = useState<CompanionCardDto | null>(null)
  const [cardBank, setCardBank] = useState('')
  const [cardLast4, setCardLast4] = useState('')
  const [cardType, setCardType] = useState<'DEBIT' | 'CREDIT'>('DEBIT')
  const [cardLinkedAccLast4, setCardLinkedAccLast4] = useState('')
  const [cardNickname, setCardNickname] = useState('')
  const [cardActive, setCardActive] = useState(true)
  const [cardBalance, setCardBalance] = useState('')

  const totals = useMemo(() => {
    const liquid = accounts
      .filter((a) => !a.isCreditCard)
      .reduce((sum, a) => sum + (Number(a.balance) || 0), 0)
    const creditUsed = accounts
      .filter((a) => a.isCreditCard)
      .reduce((sum, a) => sum + (Number(a.balance) || 0), 0)
    const creditCap = accounts
      .filter((a) => a.isCreditCard && a.creditLimit)
      .reduce((sum, a) => sum + (Number(a.creditLimit) || 0), 0)
    const creditCount = cards.filter((c) => c.cardType === 'CREDIT').length
    const debitCount = cards.filter((c) => c.cardType === 'DEBIT').length
    return { liquid, creditUsed, creditCap, creditCount, debitCount }
  }, [accounts, cards])

  const openAccountModal = (acc?: CompanionAccountDto) => {
    if (acc) {
      setEditingAcc(acc)
      setBankName(acc.bankName)
      setAccountLast4(acc.accountLast4)
      setAccountName(acc.accountName ?? '')
      setBalance(acc.balance)
      setIsWallet(acc.isWallet)
      setIsCreditCard(acc.isCreditCard)
      setCreditLimit(acc.creditLimit ?? '')
    } else {
      setEditingAcc(null)
      setBankName('')
      setAccountLast4('')
      setAccountName('')
      setBalance('0.00')
      setIsWallet(false)
      setIsCreditCard(false)
      setCreditLimit('')
    }
    setAccModalOpen(true)
  }

  const openCardModal = (card?: CompanionCardDto) => {
    if (card) {
      setEditingCard(card)
      setCardBank(card.bankName)
      setCardLast4(card.cardLast4)
      setCardType(card.cardType === 'CREDIT' ? 'CREDIT' : 'DEBIT')
      setCardLinkedAccLast4(card.accountLast4 ?? '')
      setCardNickname(card.nickname ?? '')
      setCardActive(card.isActive)
      setCardBalance(card.lastBalance ?? '')
    } else {
      setEditingCard(null)
      setCardBank('')
      setCardLast4('')
      setCardType('DEBIT')
      setCardLinkedAccLast4(accounts[0]?.accountLast4 ?? '')
      setCardNickname('')
      setCardActive(true)
      setCardBalance('')
    }
    setCardModalOpen(true)
  }

  const handleSaveAccount = async (e: FormEvent) => {
    e.preventDefault()
    if (!bankName.trim() || !accountLast4.trim()) {
      showToast({ message: 'Bank name and last 4 digits are required.', tone: 'coral' })
      return
    }
    try {
      await upsertAccount.mutateAsync({
        id: editingAcc?.id ?? null,
        bankName: bankName.trim(),
        accountLast4: accountLast4.trim(),
        accountName: accountName.trim() || null,
        balance: balance.trim() || '0.00',
        currency: editingAcc?.currency ?? defaultCurrency,
        isWallet,
        isCreditCard,
        creditLimit: creditLimit.trim() || null,
      })
      showToast({
        message: editingAcc ? 'Account updated on phone.' : 'Account added on phone.',
        tone: 'mint',
      })
      setAccModalOpen(false)
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not save account.',
        tone: 'coral',
      })
    }
  }

  const handleSaveCard = async (e: FormEvent) => {
    e.preventDefault()
    if (!cardBank.trim() || !cardLast4.trim()) {
      showToast({ message: 'Bank name and card last 4 digits are required.', tone: 'coral' })
      return
    }
    try {
      await upsertCard.mutateAsync({
        id: editingCard?.id ?? null,
        bankName: cardBank.trim(),
        cardLast4: cardLast4.trim(),
        cardType,
        accountLast4: cardLinkedAccLast4.trim() || null,
        nickname: cardNickname.trim() || null,
        currency: editingCard?.currency ?? defaultCurrency,
        isActive: cardActive,
        lastBalance: cardBalance.trim() || null,
      })
      showToast({
        message: editingCard ? 'Card updated on phone.' : 'Card added on phone.',
        tone: 'mint',
      })
      setCardModalOpen(false)
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not save card.',
        tone: 'coral',
      })
    }
  }

  return (
    <div className="space-y-[var(--space-comfortable)]">
      {/* Header */}
      <SurfaceCard variant="low" radius="platter" padding="comfortable" className="flex flex-wrap items-center justify-between gap-4">
        <div className="flex items-center gap-3.5">
          <CategoryBadge icon={Landmark} tone="cyan" />
          <div>
            <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">Accounts, Wallets &amp; Cards</h1>
            <p className="v-type-compact m-0 text-[var(--text-secondary)]">
              Synced directly with your phone&apos;s AccountBalanceRepository &amp; CardRepository
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <VittifyButton variant="tonal" size="compact" icon={Plus} onClick={() => openCardModal()}>
            Add Card
          </VittifyButton>
          <VittifyButton variant="primary" size="compact" icon={Plus} onClick={() => openAccountModal()}>
            Add Account
          </VittifyButton>
        </div>
      </SurfaceCard>

      {/* Summary KPIs */}
      <div className="grid gap-[var(--space-comfortable)] sm:grid-cols-3">
        <SurfaceCard variant="low" radius="large" padding="comfortable" className="flex flex-col gap-2">
          <span className="v-type-keycap uppercase text-[var(--text-muted)]">
            TOTAL LIQUIDITY ({accounts.filter((a) => !a.isCreditCard).length} ACCOUNTS)
          </span>
          <div>
            <MoneyText
              amount={totals.liquid}
              currency={defaultCurrency}
              tone="income"
              size="row"
            />
          </div>
        </SurfaceCard>

        <SurfaceCard variant="low" radius="large" padding="comfortable" className="flex flex-col gap-2">
          <span className="v-type-keycap uppercase text-[var(--text-muted)]">CREDIT CARD BALANCES</span>
          <div className="flex flex-wrap items-baseline gap-2">
            <MoneyText
              amount={totals.creditUsed}
              currency={defaultCurrency}
              tone="credit"
              size="row"
            />
            {totals.creditCap > 0 && (
              <span className="v-type-caption font-mono text-[var(--text-muted)]">
                / {formatMoneyParts(totals.creditCap, defaultCurrency, 'neutral', settings.privacyMask).symbol}
                {formatMoneyParts(totals.creditCap, defaultCurrency, 'neutral', settings.privacyMask).major} limit
              </span>
            )}
          </div>
        </SurfaceCard>

        <SurfaceCard variant="low" radius="large" padding="comfortable" className="flex flex-col gap-2">
          <span className="v-type-keycap uppercase text-[var(--text-muted)]">TRACKED CARDS</span>
          <p className="v-type-title-card m-0 font-mono text-[var(--text-primary)]">
            {cards.length} Cards · {totals.creditCount} Credit · {totals.debitCount} Debit
          </p>
        </SurfaceCard>
      </div>

      {/* Main 2-column CRUD */}
      <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
        {/* Accounts & Wallets */}
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3.5 lg:col-span-6">
          <div className="flex items-center justify-between">
            <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
              Bank Accounts &amp; Wallets ({accounts.length})
            </h2>
          </div>

          {loadingAcc ? (
            <SkeletonRowList rows={3} />
          ) : accounts.length === 0 ? (
            <EmptyState
              icon={Landmark}
              title="No accounts added yet"
              description="Add your bank account or UPI wallet to track live balances across transactions."
              action={
                <VittifyButton variant="primary" size="compact" icon={Plus} onClick={() => openAccountModal()}>
                  Add Account
                </VittifyButton>
              }
            />
          ) : (
            <SegmentedList>
              {accounts.map((acc, idx) => {
                const bankVisual = resolveBankVisual(acc.bankName, {
                  isCreditCard: acc.isCreditCard,
                  isWallet: acc.isWallet,
                  iconName: acc.iconName,
                  accountName: acc.accountName,
                })
                return (
                  <SegmentedListItem
                    key={acc.id}
                    position={resolveListPosition(idx, accounts.length)}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3.5"
                  >
                    <button
                      type="button"
                      onClick={() => onOpenDetail('account', acc.id)}
                      className="flex min-w-0 flex-1 cursor-pointer items-center gap-3 border-0 bg-transparent p-0 text-left"
                    >
                      <CategoryBadge
                        icon={bankVisual.icon}
                        iconSrc={bankVisual.iconSrc}
                        accentColor={bankVisual.brandColor}
                        brandFill={bankVisual.brandFill}
                        tone={bankVisual.tone}
                        size="default"
                      />
                      <div className="min-w-0">
                        <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                          {acc.accountName || acc.bankName}
                        </p>
                        <p className="v-type-caption m-0 text-[var(--text-secondary)]">
                          {acc.bankName} · ••{acc.accountLast4} · {acc.currency}
                          {acc.creditLimit
                            ? ` · Limit ${formatMoneyParts(acc.creditLimit, acc.currency, 'neutral', settings.privacyMask).symbol}${formatMoneyParts(acc.creditLimit, acc.currency, 'neutral', settings.privacyMask).major}`
                            : ''}
                        </p>
                      </div>
                    </button>

                    <div className="flex items-center gap-2">
                      <MoneyText
                        amount={acc.balance}
                        currency={acc.currency}
                        tone={acc.isCreditCard ? 'credit' : 'neutral'}
                        size="row"
                        showGlyph={false}
                      />
                      <button
                        type="button"
                        aria-label={`Edit ${acc.accountName || acc.bankName}`}
                        onClick={() => openAccountModal(acc)}
                        className="inline-flex h-10 w-10 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-[var(--surface-high)] text-[var(--text-primary)] hover:bg-[var(--surface-highest)]"
                      >
                        <Edit3 className="h-4 w-4" aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        aria-label={`Delete ${acc.accountName || acc.bankName}`}
                        onClick={() =>
                          void deleteAccount.mutateAsync(acc.id).then(() =>
                            showToast({ message: 'Account deleted.', tone: 'mint' }),
                          )
                        }
                        className="inline-flex h-10 w-10 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] text-[var(--financial-expense)] hover:bg-[color-mix(in_oklab,var(--financial-expense)_26%,transparent)]"
                      >
                        <Trash2 className="h-4 w-4" aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        aria-label={`Open ${acc.accountName || acc.bankName} details`}
                        onClick={() => onOpenDetail('account', acc.id)}
                        className="inline-flex h-10 w-8 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-transparent text-[var(--text-muted)] hover:text-[var(--text-primary)]"
                      >
                        <ChevronRight className="h-4 w-4" aria-hidden="true" />
                      </button>
                    </div>
                  </SegmentedListItem>
                )
              })}
            </SegmentedList>
          )}
        </SurfaceCard>

        {/* Debit & Credit Cards */}
        <SurfaceCard variant="low" radius="platter" padding="comfortable" className="space-y-3.5 lg:col-span-6">
          <div className="flex items-center justify-between">
            <h2 className="v-type-title-card m-0 text-[var(--text-primary)]">
              Debit &amp; Credit Cards ({cards.length})
            </h2>
          </div>

          {loadingCards ? (
            <SkeletonRowList rows={3} />
          ) : cards.length === 0 ? (
            <EmptyState
              icon={CreditCard}
              title="No cards tracked yet"
              description="Link debit cards to bank accounts or track standalone credit cards."
              action={
                <VittifyButton variant="tonal" size="compact" icon={Plus} onClick={() => openCardModal()}>
                  Add Card
                </VittifyButton>
              }
            />
          ) : (
            <SegmentedList>
              {cards.map((card, idx) => {
                const bankVisual = resolveBankVisual(card.bankName, {
                  isCreditCard: card.cardType === 'CREDIT',
                })
                return (
                  <SegmentedListItem
                    key={card.id}
                    position={resolveListPosition(idx, cards.length)}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3.5"
                  >
                    <button
                      type="button"
                      onClick={() => onOpenDetail('card', String(card.id))}
                      className="flex min-w-0 flex-1 cursor-pointer items-center gap-3 border-0 bg-transparent p-0 text-left"
                    >
                      <CategoryBadge
                        icon={bankVisual.icon}
                        iconSrc={bankVisual.iconSrc}
                        accentColor={bankVisual.brandColor}
                        brandFill={bankVisual.brandFill}
                        tone={card.cardType === 'CREDIT' ? 'orange' : 'blue'}
                        size="default"
                      />
                      <div className="min-w-0">
                        <div className="flex items-center gap-2">
                          <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                            {card.nickname || `${card.bankName} ${card.cardType}`}
                          </p>
                          <StatusPill
                            label={card.isActive ? 'Active' : 'Paused'}
                            tone={card.isActive ? 'mint' : 'neutral'}
                          />
                        </div>
                        <p className="v-type-caption m-0 text-[var(--text-secondary)]">
                          {card.bankName} · ••{card.cardLast4}
                          {card.accountLast4 ? ` · Linked ••${card.accountLast4}` : ''}
                        </p>
                      </div>
                    </button>

                    <div className="flex items-center gap-2">
                      {card.lastBalance && (
                        <MoneyText
                          amount={card.lastBalance}
                          currency={card.currency}
                          tone={card.cardType === 'CREDIT' ? 'credit' : 'neutral'}
                          size="compact"
                          showGlyph={false}
                        />
                      )}
                      <button
                        type="button"
                        aria-label={`Edit card ${card.cardLast4}`}
                        onClick={() => openCardModal(card)}
                        className="inline-flex h-10 w-10 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-[var(--surface-high)] text-[var(--text-primary)] hover:bg-[var(--surface-highest)]"
                      >
                        <Edit3 className="h-4 w-4" aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        aria-label={`Delete card ${card.cardLast4}`}
                        onClick={() =>
                          void deleteCard.mutateAsync(card.id).then(() =>
                            showToast({ message: 'Card deleted.', tone: 'mint' }),
                          )
                        }
                        className="inline-flex h-10 w-10 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-[color-mix(in_oklab,var(--financial-expense)_16%,transparent)] text-[var(--financial-expense)] hover:bg-[color-mix(in_oklab,var(--financial-expense)_26%,transparent)]"
                      >
                        <Trash2 className="h-4 w-4" aria-hidden="true" />
                      </button>
                      <button
                        type="button"
                        aria-label={`Open card ${card.cardLast4} details`}
                        onClick={() => onOpenDetail('card', String(card.id))}
                        className="inline-flex h-10 w-8 cursor-pointer items-center justify-center rounded-[10px] border-0 bg-transparent text-[var(--text-muted)] hover:text-[var(--text-primary)]"
                      >
                        <ChevronRight className="h-4 w-4" aria-hidden="true" />
                      </button>
                    </div>
                  </SegmentedListItem>
                )
              })}
            </SegmentedList>
          )}
        </SurfaceCard>
      </div>

      {/* Add/Edit Account Dialog */}
      <VittifyDialog
        open={accModalOpen}
        onClose={() => setAccModalOpen(false)}
        title={editingAcc ? 'Edit Bank Account' : 'Add Bank Account'}
        maxWidthPx={500}
      >
        <form onSubmit={handleSaveAccount} className="space-y-4 overflow-y-auto p-6">
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="acc-bank" label="Bank / Wallet Name" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  autoFocus
                  value={bankName}
                  onChange={(e) => setBankName(e.target.value)}
                  placeholder="HDFC Bank"
                  className="vittify-input w-full"
                />
              )}
            </FormField>
            <FormField id="acc-last4" label="Last 4 Digits / Tag" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={accountLast4}
                  onChange={(e) => setAccountLast4(e.target.value)}
                  placeholder="4821"
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>

          <FormField id="acc-name" label="Display Name (optional)">
            {(a11y) => (
              <InputText
                {...a11y}
                value={accountName}
                onChange={(e) => setAccountName(e.target.value)}
                placeholder="Primary Savings"
                className="vittify-input w-full"
              />
            )}
          </FormField>

          <div className={`grid gap-3.5 ${isCreditCard ? 'sm:grid-cols-2' : 'grid-cols-1'}`}>
            <FormField id="acc-balance" label={`Current Balance (${defaultCurrency})`} required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="decimal"
                  value={balance}
                  onChange={(e) => setBalance(e.target.value)}
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
            {isCreditCard && (
              <FormField id="acc-limit" label="Credit Limit">
                {(a11y) => (
                  <InputText
                    {...a11y}
                    inputMode="decimal"
                    value={creditLimit}
                    onChange={(e) => setCreditLimit(e.target.value)}
                    placeholder="150000"
                    className="vittify-input w-full font-mono"
                  />
                )}
              </FormField>
            )}
          </div>

          <div className="v-squircle space-y-1 rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
            <Switch id="acc-is-wallet" label="Mobile / UPI Wallet" checked={isWallet} onChange={setIsWallet} />
            <Switch
              id="acc-is-credit"
              label="Credit Card Account"
              checked={isCreditCard}
              onChange={setIsCreditCard}
            />
          </div>

          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={() => setAccModalOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton type="submit" variant="primary" icon={Check} loading={upsertAccount.isPending}>
              {editingAcc ? 'Save Account' : 'Create Account'}
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      {/* Add/Edit Card Dialog */}
      <VittifyDialog
        open={cardModalOpen}
        onClose={() => setCardModalOpen(false)}
        title={editingCard ? 'Edit Card' : 'Add Card'}
        maxWidthPx={500}
      >
        <form onSubmit={handleSaveCard} className="space-y-4 overflow-y-auto p-6">
          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="card-bank" label="Bank / Issuer" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  autoFocus
                  value={cardBank}
                  onChange={(e) => setCardBank(e.target.value)}
                  placeholder="ICICI Bank"
                  className="vittify-input w-full"
                />
              )}
            </FormField>
            <FormField id="card-last4" label="Card Last 4" required>
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={cardLast4}
                  onChange={(e) => setCardLast4(e.target.value)}
                  placeholder="9104"
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>

          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="card-type" label="Card Type">
              {(a11y) => (
                <Dropdown
                  inputId={a11y.id}
                  value={cardType}
                  options={[
                    { label: 'Debit Card', value: 'DEBIT' },
                    { label: 'Credit Card', value: 'CREDIT' },
                  ]}
                  appendTo={dialogHost ?? 'self'}
                  onChange={(e) => setCardType(e.value as 'DEBIT' | 'CREDIT')}
                  className="vittify-select w-full"
                />
              )}
            </FormField>

            <FormField id="card-linked" label="Linked Account Last 4 (optional)">
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={cardLinkedAccLast4}
                  onChange={(e) => setCardLinkedAccLast4(e.target.value)}
                  placeholder="4821"
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>

          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="card-nick" label="Nickname (optional)">
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={cardNickname}
                  onChange={(e) => setCardNickname(e.target.value)}
                  placeholder="Coral Visa"
                  className="vittify-input w-full"
                />
              )}
            </FormField>

            <FormField id="card-bal" label="Last Known Balance (optional)">
              {(a11y) => (
                <InputText
                  {...a11y}
                  inputMode="decimal"
                  value={cardBalance}
                  onChange={(e) => setCardBalance(e.target.value)}
                  placeholder="18450.00"
                  className="vittify-input w-full font-mono"
                />
              )}
            </FormField>
          </div>

          <div className="v-squircle rounded-[var(--radius-input)] bg-[var(--surface-container)] px-4 py-1.5">
            <Switch id="card-active" label="Card Active" checked={cardActive} onChange={setCardActive} />
          </div>

          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={() => setCardModalOpen(false)}>
              Cancel
            </VittifyButton>
            <VittifyButton type="submit" variant="primary" icon={Check} loading={upsertCard.isPending}>
              {editingCard ? 'Save Card' : 'Create Card'}
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>
    </div>
  )
}
