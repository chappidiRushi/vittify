import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCompanion } from '../state/CompanionProvider'
import type {
  BulkUpdateTransactionsRequest,
  CompanionShortcutDto,
  CreateCategoryRequest,
  ListTransactionsRequest,
  UpsertAccountRequest,
  UpsertBudgetRequest,
  UpsertCardRequest,
  UpsertSubscriptionRequest,
  UpsertTransactionRequest,
} from '../types/companion'

export function useAccountsQuery() {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'accounts'],
    queryFn: () => api.listAccounts(),
    enabled: phase === 'connected',
  })
}

export function useCardsQuery() {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'cards'],
    queryFn: () => api.listCards(),
    enabled: phase === 'connected',
  })
}

export function useTransactionsQuery(filters: ListTransactionsRequest) {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'transactions', filters],
    queryFn: () => api.listTransactions(filters),
    enabled: phase === 'connected',
  })
}

/**
 * Fetches full transaction history across 500-item pages for accurate Analytics breakdowns.
 */
export function useAllTransactionsQuery(enabled = true) {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'transactions', 'all'],
    queryFn: async () => {
      const pageSize = 500
      const first = await api.listTransactions({ limit: pageSize, offset: 0 })
      const all = [...first.items]
      let offset = pageSize
      while (offset < first.totalCount) {
        const next = await api.listTransactions({ limit: pageSize, offset })
        if (next.items.length === 0) break
        all.push(...next.items)
        offset += pageSize
      }
      return { items: all, totalCount: first.totalCount }
    },
    enabled: phase === 'connected' && enabled,
    staleTime: 60_000,
  })
}

export function useCategoriesQuery() {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'categories'],
    queryFn: () => api.listCategories(),
    enabled: phase === 'connected',
  })
}

export function useBudgetsQuery() {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'budgets'],
    queryFn: () => api.listBudgets(),
    enabled: phase === 'connected',
  })
}

export function useSubscriptionsQuery() {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'subscriptions'],
    queryFn: () => api.listSubscriptions(),
    enabled: phase === 'connected',
  })
}

export function useShortcutsQuery() {
  const { api, phase } = useCompanion()
  return useQuery({
    queryKey: ['companion', 'shortcuts'],
    queryFn: () => api.listShortcuts(),
    enabled: phase === 'connected',
  })
}

export function useCompanionMutations() {
  const { api } = useCompanion()
  const qc = useQueryClient()

  const invalidateAllFinance = () => {
    void qc.invalidateQueries({ queryKey: ['companion', 'overview'] })
    void qc.invalidateQueries({ queryKey: ['companion', 'accounts'] })
    void qc.invalidateQueries({ queryKey: ['companion', 'cards'] })
    void qc.invalidateQueries({ queryKey: ['companion', 'transactions'] })
    void qc.invalidateQueries({ queryKey: ['companion', 'budgets'] })
    void qc.invalidateQueries({ queryKey: ['companion', 'subscriptions'] })
    void qc.invalidateQueries({ queryKey: ['companion', 'categories'] })
  }

  const upsertAccount = useMutation({
    mutationFn: (req: UpsertAccountRequest) => api.upsertAccount(req),
    onSuccess: invalidateAllFinance,
  })

  const deleteAccount = useMutation({
    mutationFn: (id: string) => api.deleteAccount(id),
    onSuccess: invalidateAllFinance,
  })

  const upsertCard = useMutation({
    mutationFn: (req: UpsertCardRequest) => api.upsertCard(req),
    onSuccess: invalidateAllFinance,
  })

  const deleteCard = useMutation({
    mutationFn: (id: number) => api.deleteCard(id),
    onSuccess: invalidateAllFinance,
  })

  const upsertTransaction = useMutation({
    mutationFn: (req: UpsertTransactionRequest) => api.upsertTransaction(req),
    onSuccess: invalidateAllFinance,
  })

  const bulkUpdateTransactions = useMutation({
    mutationFn: (req: BulkUpdateTransactionsRequest) => api.bulkUpdateTransactions(req),
    onSuccess: invalidateAllFinance,
  })

  const bulkDeleteTransactions = useMutation({
    mutationFn: (ids: number[]) => api.bulkDeleteTransactions(ids),
    onSuccess: invalidateAllFinance,
  })

  const restoreTransactions = useMutation({
    mutationFn: (ids: number[]) => api.restoreTransactions(ids),
    onSuccess: invalidateAllFinance,
  })

  const parseNlp = useMutation({
    mutationFn: (input: string) => api.parseNlpDraft(input),
  })

  const createCategory = useMutation({
    mutationFn: (req: CreateCategoryRequest) => api.createCategory(req),
    onSuccess: invalidateAllFinance,
  })

  const deleteCategory = useMutation({
    mutationFn: (id: number) => api.deleteCategory(id),
    onSuccess: invalidateAllFinance,
  })

  const upsertBudget = useMutation({
    mutationFn: (req: UpsertBudgetRequest) => api.upsertBudget(req),
    onSuccess: invalidateAllFinance,
  })

  const deleteBudget = useMutation({
    mutationFn: (id: number) => api.deleteBudget(id),
    onSuccess: invalidateAllFinance,
  })

  const upsertSubscription = useMutation({
    mutationFn: (req: UpsertSubscriptionRequest) => api.upsertSubscription(req),
    onSuccess: invalidateAllFinance,
  })

  const deleteSubscription = useMutation({
    mutationFn: (id: number) => api.deleteSubscription(id),
    onSuccess: invalidateAllFinance,
  })

  const saveShortcuts = useMutation({
    mutationFn: (items: CompanionShortcutDto[]) => api.saveShortcuts(items),
    onSuccess: () => void qc.invalidateQueries({ queryKey: ['companion', 'shortcuts'] }),
  })

  return {
    upsertAccount,
    deleteAccount,
    upsertCard,
    deleteCard,
    upsertTransaction,
    bulkUpdateTransactions,
    bulkDeleteTransactions,
    restoreTransactions,
    parseNlp,
    createCategory,
    deleteCategory,
    upsertBudget,
    deleteBudget,
    upsertSubscription,
    deleteSubscription,
    saveShortcuts,
  }
}
