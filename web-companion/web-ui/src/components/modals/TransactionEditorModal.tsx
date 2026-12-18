import { useEffect, useState, type FormEvent } from 'react'
import { Dropdown } from 'primereact/dropdown'
import { InputText } from 'primereact/inputtext'
import { Check, ChevronRight, Sparkles } from 'lucide-react'
import {
  useAccountsQuery,
  useCategoriesQuery,
  useCompanionMutations,
} from '../../hooks/useCompanionQueries'
import { useCompanion } from '../../state/CompanionProvider'
import type { CompanionTransactionDto, TransactionTypeDto } from '../../types/companion'
import { resolveCategoryVisual } from '../../utils/categoryVisuals'
import { CategoryBadge } from '../financial/CategoryBadge'
import { useToast } from '../overlays/ToastHost'
import { useVittifyDialogHost, VittifyDialog } from '../overlays/VittifyDialog'
import { FormField } from '../ui/FormField'
import { VittifyButton } from '../ui/VittifyButton'
import { CategoryPickerModal } from './CategoryPickerModal'

interface TransactionEditorModalProps {
  open: boolean
  initialTransaction?: CompanionTransactionDto | null
  defaultAccountId?: string | null
  onClose: () => void
}

const TX_TYPES: Array<{ value: TransactionTypeDto; label: string }> = [
  { value: 'EXPENSE', label: 'Expense' },
  { value: 'INCOME', label: 'Income' },
  { value: 'TRANSFER', label: 'Transfer' },
  { value: 'INVESTMENT', label: 'Investment' },
  { value: 'CREDIT', label: 'Credit' },
]

function toLocalDateTimeInput(iso?: string | null): string {
  if (!iso) {
    const now = new Date()
    const pad = (n: number) => String(n).padStart(2, '0')
    return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}T${pad(now.getHours())}:${pad(now.getMinutes())}`
  }
  return iso.slice(0, 16)
}

export function TransactionEditorModal({
  open,
  initialTransaction,
  defaultAccountId,
  onClose,
}: TransactionEditorModalProps) {
  const { overview } = useCompanion()
  const { data: accounts = [] } = useAccountsQuery()
  const { data: categories = [] } = useCategoriesQuery()
  const { upsertTransaction, parseNlp } = useCompanionMutations()
  const { showToast } = useToast()
  const dialogHost = useVittifyDialogHost()

  const isEdit = Boolean(initialTransaction?.id)
  const defaultCurrency = overview?.primaryCurrency ?? 'INR'

  const [nlpInput, setNlpInput] = useState('')
  const [txType, setTxType] = useState<TransactionTypeDto>('EXPENSE')
  const [amount, setAmount] = useState('')
  const [merchantName, setMerchantName] = useState('')
  const [category, setCategory] = useState('Miscellaneous')
  const [subcategory, setSubcategory] = useState('')
  const [catPickerOpen, setCatPickerOpen] = useState(false)
  const [accountId, setAccountId] = useState<string>('')
  const [toAccountId, setToAccountId] = useState<string>('')
  const [dateTimeLocal, setDateTimeLocal] = useState(() => toLocalDateTimeInput())
  const [description, setDescription] = useState('')
  const [errors, setErrors] = useState<{ amount?: string; merchantName?: string }>({})
  const [submitError, setSubmitError] = useState<string | null>(null)

  useEffect(() => {
    if (!open) return
    setSubmitError(null)
    setErrors({})
    setNlpInput('')
    setCatPickerOpen(false)

    if (initialTransaction) {
      setTxType(initialTransaction.transactionType)
      setAmount(initialTransaction.amount)
      setMerchantName(initialTransaction.merchantName)
      setCategory(initialTransaction.category || 'Miscellaneous')
      setSubcategory(initialTransaction.subcategory ?? '')
      setAccountId(initialTransaction.accountId ?? '')
      setToAccountId('')
      setDateTimeLocal(toLocalDateTimeInput(initialTransaction.dateTimeIso))
      setDescription(initialTransaction.description ?? '')
    } else {
      setTxType('EXPENSE')
      setAmount('')
      setMerchantName('')
      setCategory('Miscellaneous')
      setSubcategory('')
      setAccountId(defaultAccountId ?? accounts[0]?.id ?? '')
      setToAccountId('')
      setDateTimeLocal(toLocalDateTimeInput())
      setDescription('')
    }
  }, [accounts, defaultAccountId, initialTransaction, open])

  const accountOptions = [
    { label: 'Unlinked / Cash', value: 'UNLINKED' },
    ...accounts.map((acc) => ({
      label: `${acc.accountName || acc.bankName} (••${acc.accountLast4})`,
      value: acc.id,
    })),
  ]

  const matchedCatObj = categories.find(
    (c) => c.name.toLowerCase() === category.trim().toLowerCase(),
  )
  const matchedSubObj = matchedCatObj?.subcategories.find(
    (s) => s.name.toLowerCase() === subcategory.trim().toLowerCase(),
  )
  const selectedVisual = resolveCategoryVisual(category || 'Miscellaneous', txType, {
    subcategory,
    iconName: matchedSubObj?.iconName ?? matchedCatObj?.iconName,
    hexColor: matchedSubObj?.color ?? matchedCatObj?.color,
  })

  const handleParseNlp = async () => {
    const clean = nlpInput.trim()
    if (!clean) return
    try {
      const draft = await parseNlp.mutateAsync(clean)
      if (draft.amount) setAmount(draft.amount)
      if (draft.merchantName) setMerchantName(draft.merchantName)
      if (draft.transactionType) setTxType(draft.transactionType)
      if (draft.category) setCategory(draft.category)
      if (draft.subcategory) setSubcategory(draft.subcategory)
      if (draft.accountId) setAccountId(draft.accountId)
      if (draft.description) setDescription(draft.description)
      if (draft.dateTimeIso) setDateTimeLocal(toLocalDateTimeInput(draft.dateTimeIso))
      showToast({ message: 'Parsed fields from phrase using on-device NLP.', tone: 'mint' })
    } catch (err) {
      showToast({
        message: err instanceof Error ? err.message : 'Could not parse phrase.',
        tone: 'coral',
      })
    }
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    const nextErrors: typeof errors = {}
    const num = Number(amount.replace(/,/g, '').trim())
    if (!amount.trim() || !Number.isFinite(num) || num <= 0) {
      nextErrors.amount = 'Enter a positive amount.'
    }
    if (!merchantName.trim()) {
      nextErrors.merchantName = 'Enter a merchant or title.'
    }
    setErrors(nextErrors)
    if (Object.keys(nextErrors).length > 0) return

    setSubmitError(null)
    try {
      await upsertTransaction.mutateAsync({
        id: initialTransaction?.id ?? null,
        amount: amount.replace(/,/g, '').trim(),
        merchantName: merchantName.trim(),
        category: category || 'Miscellaneous',
        subcategory: subcategory.trim() || null,
        transactionType: txType,
        dateTimeIso: dateTimeLocal.length === 16 ? `${dateTimeLocal}:00` : dateTimeLocal,
        description: description.trim() || null,
        currency: initialTransaction?.currency ?? defaultCurrency,
        accountId: accountId && accountId !== 'UNLINKED' ? accountId : null,
        toAccountId: txType === 'TRANSFER' && toAccountId && toAccountId !== 'UNLINKED' ? toAccountId : null,
      })
      showToast({
        message: isEdit ? 'Transaction updated on phone.' : 'Transaction added to phone.',
        tone: 'mint',
      })
      onClose()
    } catch (err) {
      setSubmitError(err instanceof Error ? err.message : 'Could not save transaction.')
    }
  }

  return (
    <>
      <VittifyDialog
        open={open}
        onClose={onClose}
        title={isEdit ? 'Edit Transaction' : 'New Transaction'}
        description={
          isEdit
            ? 'Updates transaction and recalculates linked account balances on your phone.'
            : 'Add manually or type a natural phrase to auto-fill with Vittify NLP.'
        }
        maxWidthPx={560}
      >
        <form onSubmit={handleSubmit} className="space-y-4 overflow-y-auto p-6">
          {!isEdit && (
            <div className="v-squircle space-y-2 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] p-3">
              <div className="flex items-center gap-1.5 text-xs font-semibold text-[var(--accent-primary)]">
                <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
                <span>NLP Auto-Fill (On-Device)</span>
              </div>
              <div className="flex gap-2">
                <InputText
                  value={nlpInput}
                  onChange={(e) => setNlpInput(e.target.value)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter' && !e.nativeEvent.isComposing) {
                      e.preventDefault()
                      void handleParseNlp()
                    }
                  }}
                  placeholder="e.g. Coffee 240 via HDFC"
                  aria-label="NLP quick-fill phrase"
                  className="vittify-input w-full"
                />
                <VittifyButton
                  variant="tonal"
                  size="compact"
                  loading={parseNlp.isPending}
                  onClick={() => void handleParseNlp()}
                >
                  Parse
                </VittifyButton>
              </div>
            </div>
          )}

          {/* Transaction Type Pills */}
          <div role="group" aria-label="Transaction type" className="flex flex-wrap gap-1.5">
            {TX_TYPES.map((t) => {
              const active = txType === t.value
              return (
                <button
                  key={t.value}
                  type="button"
                  aria-pressed={active}
                  onClick={() => setTxType(t.value)}
                  className={[
                    'v-tactile min-h-10 cursor-pointer rounded-full border px-3.5 text-xs font-bold transition-colors',
                    active
                      ? 'border-[var(--accent-primary)] bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                      : 'border-[var(--border-hairline)] bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)]',
                  ].join(' ')}
                >
                  {t.label}
                </button>
              )
            })}
          </div>

          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="tx-amount" label={`Amount (${defaultCurrency})`} required error={errors.amount}>
              {(a11y) => (
                <InputText
                  {...a11y}
                  autoFocus
                  inputMode="decimal"
                  value={amount}
                  onChange={(e) => setAmount(e.target.value)}
                  placeholder="450.00"
                  className="vittify-input w-full font-mono font-bold"
                />
              )}
            </FormField>

            <FormField id="tx-merchant" label="Merchant / Title" required error={errors.merchantName}>
              {(a11y) => (
                <InputText
                  {...a11y}
                  value={merchantName}
                  onChange={(e) => setMerchantName(e.target.value)}
                  placeholder="Swiggy Instamart"
                  className="vittify-input w-full"
                />
              )}
            </FormField>
          </div>

          {/* Android-Style Category & Subcategory Picker Trigger */}
          <div className="space-y-1.5">
            <span className="v-type-pill block text-[var(--text-secondary)]">
              Category &amp; Subcategory
            </span>
            <button
              type="button"
              onClick={() => setCatPickerOpen(true)}
              aria-label="Choose category and subcategory"
              className="v-tactile v-squircle flex min-h-[56px] w-full cursor-pointer items-center justify-between gap-3 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-high)] px-3.5 py-2 text-left transition-colors hover:border-[var(--accent-primary)]"
            >
              <div className="flex min-w-0 items-center gap-3">
                <CategoryBadge
                  icon={selectedVisual.icon}
                  iconSrc={selectedVisual.iconSrc}
                  accentColor={selectedVisual.hexColor}
                  brandFill={selectedVisual.brandFill}
                  tone={selectedVisual.tone}
                  size="compact"
                />
                <div className="min-w-0">
                  <p className="v-type-title-row m-0 truncate text-[var(--text-primary)]">
                    {category || 'Miscellaneous'}
                  </p>
                  <p className="v-type-caption m-0 truncate text-[var(--text-secondary)]">
                    {subcategory ? subcategory : 'Tap to browse categories & subcategories'}
                  </p>
                </div>
              </div>
              <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[var(--surface-container)] px-2.5 py-1 text-xs font-semibold text-[var(--accent-primary)]">
                <span>Pick</span>
                <ChevronRight className="h-3.5 w-3.5" aria-hidden="true" />
              </span>
            </button>
          </div>

          <div className="grid gap-3.5 sm:grid-cols-2">
            <FormField id="tx-account" label={txType === 'TRANSFER' ? 'From Account' : 'Account'}>
              {(a11y) => (
                <Dropdown
                  inputId={a11y.id}
                  value={accountId || 'UNLINKED'}
                  options={accountOptions}
                  appendTo={dialogHost ?? 'self'}
                  onChange={(e) => setAccountId(String(e.value ?? 'UNLINKED'))}
                  className="vittify-select w-full"
                />
              )}
            </FormField>

            {txType === 'TRANSFER' ? (
              <FormField id="tx-to-account" label="To Account">
                {(a11y) => (
                  <Dropdown
                    inputId={a11y.id}
                    value={toAccountId || 'UNLINKED'}
                    options={accountOptions}
                    appendTo={dialogHost ?? 'self'}
                    onChange={(e) => setToAccountId(String(e.value ?? 'UNLINKED'))}
                    className="vittify-select w-full"
                  />
                )}
              </FormField>
            ) : (
              <FormField id="tx-date" label="Date & Time">
                {(a11y) => (
                  <input
                    {...a11y}
                    type="datetime-local"
                    value={dateTimeLocal}
                    onChange={(e) => setDateTimeLocal(e.target.value)}
                    className="vittify-input p-inputtext w-full"
                  />
                )}
              </FormField>
            )}
          </div>

          <FormField id="tx-notes" label="Notes (optional)">
            {(a11y) => (
              <InputText
                {...a11y}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="#weekend-run or memo..."
                className="vittify-input w-full"
              />
            )}
          </FormField>

          {submitError && (
            <p role="alert" className="v-type-compact m-0 font-semibold text-[var(--financial-expense)]">
              {submitError}
            </p>
          )}

          <div className="flex justify-end gap-2.5 pt-2">
            <VittifyButton variant="tonal" onClick={onClose}>
              Cancel
            </VittifyButton>
            <VittifyButton
              type="submit"
              variant="primary"
              icon={Check}
              loading={upsertTransaction.isPending}
            >
              {isEdit ? 'Save Changes' : 'Save Transaction'}
            </VittifyButton>
          </div>
        </form>
      </VittifyDialog>

      <CategoryPickerModal
        open={catPickerOpen}
        categories={categories}
        selectedCategory={category}
        selectedSubcategory={subcategory}
        onSelect={(catName, subName) => {
          setCategory(catName)
          setSubcategory(subName)
        }}
        onClose={() => setCatPickerOpen(false)}
      />
    </>
  )
}
