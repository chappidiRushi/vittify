import type { CompanionTransportClient } from '../client/companionClient'
import type {
  BulkUpdateTransactionsRequest,
  CompanionAccountDto,
  CompanionBootstrapSettingsDto,
  CompanionBudgetDto,
  CompanionCardDto,
  CompanionCategoryDto,
  CompanionOverviewDto,
  CompanionShortcutDto,
  CompanionSubscriptionDto,
  CompanionTransactionDto,
  CreateCategoryRequest,
  GlobalSearchResponse,
  ListTransactionsRequest,
  ListTransactionsResponse,
  MutationResultDto,
  ParsedTransactionDraftDto,
  UpsertAccountRequest,
  UpsertBudgetRequest,
  UpsertCardRequest,
  UpsertSubscriptionRequest,
  UpsertTransactionRequest,
  WebCompanionPreferencesDto,
} from '../types/companion'

export function createCompanionApi(client: CompanionTransportClient) {
  return {
    getOverview: () =>
      client.requestEncrypted<Record<string, never>, CompanionOverviewDto>(
        'POST',
        '/api/v1/session/overview',
        {},
      ),

    globalSearch: (query: string) =>
      client.requestEncrypted<{ query: string }, GlobalSearchResponse>(
        'POST',
        '/api/v1/search/global',
        { query },
      ),

    getSettings: () =>
      client.requestEncrypted<Record<string, never>, CompanionBootstrapSettingsDto>(
        'POST',
        '/api/v1/settings/get',
        {},
      ),

    saveSettings: (prefs: WebCompanionPreferencesDto) =>
      client.requestEncrypted<WebCompanionPreferencesDto, CompanionBootstrapSettingsDto>(
        'POST',
        '/api/v1/settings/save',
        prefs,
      ),

    // Accounts
    listAccounts: () =>
      client.requestEncrypted<Record<string, never>, CompanionAccountDto[]>(
        'POST',
        '/api/v1/accounts/list',
        {},
      ),
    upsertAccount: (req: UpsertAccountRequest) =>
      client.requestEncrypted<UpsertAccountRequest, CompanionAccountDto>(
        'POST',
        '/api/v1/accounts/upsert',
        req,
      ),
    deleteAccount: (id: string) =>
      client.requestEncrypted<{ id: string }, MutationResultDto>(
        'POST',
        '/api/v1/accounts/delete',
        { id },
      ),

    // Cards
    listCards: () =>
      client.requestEncrypted<Record<string, never>, CompanionCardDto[]>(
        'POST',
        '/api/v1/cards/list',
        {},
      ),
    upsertCard: (req: UpsertCardRequest) =>
      client.requestEncrypted<UpsertCardRequest, CompanionCardDto>(
        'POST',
        '/api/v1/cards/upsert',
        req,
      ),
    deleteCard: (id: number) =>
      client.requestEncrypted<{ id: number }, MutationResultDto>(
        'POST',
        '/api/v1/cards/delete',
        { id },
      ),

    // Transactions & NLP
    listTransactions: (req: ListTransactionsRequest = {}) =>
      client.requestEncrypted<ListTransactionsRequest, ListTransactionsResponse>(
        'POST',
        '/api/v1/transactions/list',
        req,
      ),
    upsertTransaction: (req: UpsertTransactionRequest) =>
      client.requestEncrypted<UpsertTransactionRequest, CompanionTransactionDto>(
        'POST',
        '/api/v1/transactions/upsert',
        req,
      ),
    bulkUpdateTransactions: (req: BulkUpdateTransactionsRequest) =>
      client.requestEncrypted<BulkUpdateTransactionsRequest, MutationResultDto>(
        'POST',
        '/api/v1/transactions/bulk-update',
        req,
      ),
    bulkDeleteTransactions: (ids: number[]) =>
      client.requestEncrypted<{ ids: number[] }, MutationResultDto>(
        'POST',
        '/api/v1/transactions/bulk-delete',
        { ids },
      ),
    restoreTransactions: (ids: number[]) =>
      client.requestEncrypted<{ ids: number[] }, MutationResultDto>(
        'POST',
        '/api/v1/transactions/restore',
        { ids },
      ),
    parseNlpDraft: (input: string) =>
      client.requestEncrypted<{ input: string }, ParsedTransactionDraftDto>(
        'POST',
        '/api/v1/transactions/parse-nlp',
        { input },
      ),

    // Categories
    listCategories: () =>
      client.requestEncrypted<Record<string, never>, CompanionCategoryDto[]>(
        'POST',
        '/api/v1/categories/list',
        {},
      ),
    createCategory: (req: CreateCategoryRequest) =>
      client.requestEncrypted<CreateCategoryRequest, CompanionCategoryDto>(
        'POST',
        '/api/v1/categories/create',
        req,
      ),
    deleteCategory: (id: number) =>
      client.requestEncrypted<{ id: number }, MutationResultDto>(
        'POST',
        '/api/v1/categories/delete',
        { id },
      ),

    // Budgets
    listBudgets: () =>
      client.requestEncrypted<Record<string, never>, CompanionBudgetDto[]>(
        'POST',
        '/api/v1/budgets/list',
        {},
      ),
    upsertBudget: (req: UpsertBudgetRequest) =>
      client.requestEncrypted<UpsertBudgetRequest, CompanionBudgetDto>(
        'POST',
        '/api/v1/budgets/upsert',
        req,
      ),
    deleteBudget: (id: number) =>
      client.requestEncrypted<{ id: number }, MutationResultDto>(
        'POST',
        '/api/v1/budgets/delete',
        { id },
      ),

    // Subscriptions
    listSubscriptions: () =>
      client.requestEncrypted<Record<string, never>, CompanionSubscriptionDto[]>(
        'POST',
        '/api/v1/subscriptions/list',
        {},
      ),
    upsertSubscription: (req: UpsertSubscriptionRequest) =>
      client.requestEncrypted<UpsertSubscriptionRequest, CompanionSubscriptionDto>(
        'POST',
        '/api/v1/subscriptions/upsert',
        req,
      ),
    deleteSubscription: (id: number) =>
      client.requestEncrypted<{ id: number }, MutationResultDto>(
        'POST',
        '/api/v1/subscriptions/delete',
        { id },
      ),

    // Shortcuts
    listShortcuts: () =>
      client.requestEncrypted<Record<string, never>, CompanionShortcutDto[]>(
        'POST',
        '/api/v1/shortcuts/list',
        {},
      ),
    saveShortcuts: (items: CompanionShortcutDto[]) =>
      client.requestEncrypted<{ items: CompanionShortcutDto[] }, CompanionShortcutDto[]>(
        'POST',
        '/api/v1/shortcuts/save',
        { items },
      ),
  }
}

export type CompanionApi = ReturnType<typeof createCompanionApi>

function escapeCsvCell(raw: string | number | null | undefined): string {
  const s = String(raw ?? '')
  // Guard spreadsheets against CSV formula injection
  const safe = /^[=+\-@]/.test(s) ? `'${s}` : s
  if (/[",\n\r]/.test(safe)) {
    return `"${safe.replace(/"/g, '""')}"`
  }
  return safe
}

export function exportTransactionsCsv(items: CompanionTransactionDto[]): void {
  const headers = [
    'ID',
    'DateTime',
    'Type',
    'Merchant',
    'Category',
    'Subcategory',
    'Amount',
    'Currency',
    'Account',
    'Notes',
  ]
  const rows = items.map((t) =>
    [
      t.id,
      t.dateTimeIso,
      t.transactionType,
      t.merchantName,
      t.category,
      t.subcategory ?? '',
      t.amount,
      t.currency,
      t.fromAccount ?? t.accountId ?? '',
      t.description ?? '',
    ]
      .map(escapeCsvCell)
      .join(','),
  )
  const csv = [headers.join(','), ...rows].join('\r\n')
  const blob = new Blob([csv], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = `vittify-transactions-${new Date().toISOString().slice(0, 10)}.csv`
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}
