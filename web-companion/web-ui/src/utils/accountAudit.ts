import type { CompanionTransactionDto } from '../types/companion'

export type TransferDirection = 'SOURCE' | 'DESTINATION' | 'NONE'

export interface DuplicateGroup {
  key: string
  merchantName: string
  amount: number
  currency: string
  transactions: CompanionTransactionDto[]
}

export interface AuditLedgerRow {
  tx: CompanionTransactionDto
  direction: TransferDirection
  effect: number
  runningBalance: number
  hasMissingTransactionsBefore: boolean
  balanceAfterSnapshot: number | null
}

export interface AccountAuditSummary {
  initialBalance: number
  recordedBalance: number
  expectedBalance: number
  discrepancy: number
  isHealthy: boolean
  flaggedMissingCount: number
  totalIncome: number
  totalExpenses: number
  totalTransfersIn: number
  totalTransfersOut: number
  transactionCount: number
  duplicateGroups: DuplicateGroup[]
  ledgerRows: AuditLedgerRow[]
}

function roundMoney(n: number): number {
  return Math.round(n * 100) / 100
}

function parseAmountAbs(raw: string | number | null | undefined): number {
  if (typeof raw === 'number') return Number.isFinite(raw) ? Math.abs(raw) : 0
  if (!raw) return 0
  const num = Number.parseFloat(String(raw).replace(/,/g, '').trim())
  return Number.isFinite(num) ? Math.abs(num) : 0
}

function parseAmountSigned(raw: string | number | null | undefined): number | null {
  if (typeof raw === 'number') return Number.isFinite(raw) ? raw : null
  if (!raw) return null
  const num = Number.parseFloat(String(raw).replace(/,/g, '').trim())
  return Number.isFinite(num) ? num : null
}

function isBalanceMarker(type: string): boolean {
  const t = type?.toUpperCase()
  return t === 'BALANCE_UPDATE' || t === 'INITIAL_BALANCE'
}

function isAccountMatch(last4: string, candidate?: string | null): boolean {
  if (!candidate) return false
  const cleanL4 = last4.replace(/\D/g, '')
  const cleanCand = candidate.replace(/\D/g, '')
  if (cleanL4 && cleanCand) {
    return cleanCand.endsWith(cleanL4) || cleanL4.endsWith(cleanCand)
  }
  return candidate.trim().toLowerCase() === last4.trim().toLowerCase()
}

export function resolveTransferDirection(
  params: {
    accountLast4?: string | null
    bankName?: string | null
    accountName?: string | null
  },
  tx: CompanionTransactionDto,
): TransferDirection {
  const cleanLast4 = (params.accountLast4 ?? '').trim()
  if (cleanLast4) {
    const srcByLast4 = isAccountMatch(cleanLast4, tx.fromAccount)
    const dstByLast4 = isAccountMatch(cleanLast4, tx.toAccount)
    if (srcByLast4 || dstByLast4) {
      if (srcByLast4 && !dstByLast4) return 'SOURCE'
      if (dstByLast4 && !srcByLast4) return 'DESTINATION'
      return 'NONE'
    }
  }

  const bank = (params.bankName ?? '').trim().toLowerCase()
  const name = (params.accountName ?? '').trim().toLowerCase()
  const from = (tx.fromAccount ?? '').trim().toLowerCase()
  const to = (tx.toAccount ?? '').trim().toLowerCase()

  const isSource = Boolean(from && ((bank && from === bank) || (name && from === name)))
  const isDest = Boolean(to && ((bank && to === bank) || (name && to === name)))

  if (isSource && !isDest) return 'SOURCE'
  if (isDest && !isSource) return 'DESTINATION'
  return 'NONE'
}

export function computeBalanceEffect(
  amount: number,
  transactionType: string,
  isCreditCard: boolean,
  direction: TransferDirection,
): number {
  const t = transactionType?.toUpperCase()
  if (t === 'BALANCE_UPDATE') return 0
  if (t === 'INITIAL_BALANCE') return amount

  if (t === 'TRANSFER') {
    if (direction === 'SOURCE') return isCreditCard ? amount : -amount
    if (direction === 'DESTINATION') return isCreditCard ? -amount : amount
    return 0
  }

  if (isCreditCard) {
    if (t === 'EXPENSE' || t === 'INVESTMENT' || t === 'CREDIT') return amount
    if (t === 'INCOME') return -amount
    return 0
  }

  if (t === 'INCOME' || t === 'CREDIT') return amount
  if (t === 'EXPENSE' || t === 'INVESTMENT') return -amount
  return 0
}

/**
 * Mirrors Android BalanceCalculator.findDuplicateTransactions:
 * matches identical amount, currency, merchant name (case-insensitive),
 * transaction type, and compatible account context within 5 minutes.
 */
export function findDuplicateTransactions(transactions: CompanionTransactionDto[]): DuplicateGroup[] {
  const candidates = transactions.filter((t) => !isBalanceMarker(t.transactionType))
  const groups: DuplicateGroup[] = []
  const seen = new Set<number>()

  for (let i = 0; i < candidates.length; i++) {
    const a = candidates[i]
    if (seen.has(a.id)) continue

    const amtA = roundMoney(parseAmountAbs(a.amount))
    const tsA = Date.parse(a.dateTimeIso)
    if (!Number.isFinite(tsA)) continue

    const matches = [a]
    for (let j = i + 1; j < candidates.length; j++) {
      const b = candidates[j]
      if (seen.has(b.id)) continue
      const amtB = roundMoney(parseAmountAbs(b.amount))
      const tsB = Date.parse(b.dateTimeIso)
      if (!Number.isFinite(tsB)) continue

      const sameAmount = amtA === amtB
      const sameCurrency = a.currency.trim().toUpperCase() === b.currency.trim().toUpperCase()
      const sameMerchant =
        a.merchantName.trim().toLowerCase() === b.merchantName.trim().toLowerCase()
      const sameType = a.transactionType.toUpperCase() === b.transactionType.toUpperCase()
      const within5Min = Math.abs(tsA - tsB) <= 5 * 60_000

      if (sameAmount && sameCurrency && sameMerchant && sameType && within5Min) {
        matches.push(b)
        seen.add(b.id)
      }
    }

    if (matches.length > 1) {
      seen.add(a.id)
      groups.push({
        key: `${a.merchantName}_${amtA}_${a.id}`,
        merchantName: a.merchantName || a.category || 'Transaction',
        amount: amtA,
        currency: a.currency,
        transactions: matches,
      })
    }
  }

  return groups
}

/**
 * Always calculates strictly from INITIAL_BALANCE forward.
 * Checks each transaction's recorded `balanceAfter` solely to flag suspected missing
 * transactions prior to that entry.
 */
export function computeAccountAudit(params: {
  recordedBalance: string | number
  isCreditCard: boolean
  accountLast4?: string | null
  bankName?: string | null
  accountName?: string | null
  transactions: CompanionTransactionDto[]
}): AccountAuditSummary {
  const chronological = [...params.transactions].sort((a, b) => {
    const aInit = a.transactionType?.toUpperCase() === 'INITIAL_BALANCE' ? 0 : 1
    const bInit = b.transactionType?.toUpperCase() === 'INITIAL_BALANCE' ? 0 : 1
    if (aInit !== bInit) return aInit - bInit
    const timeDiff = Date.parse(a.dateTimeIso) - Date.parse(b.dateTimeIso)
    if (Number.isFinite(timeDiff) && timeDiff !== 0) return timeDiff
    return a.id - b.id
  })

  let initialBalance = 0
  let totalIncome = 0
  let totalExpenses = 0
  let totalTransfersIn = 0
  let totalTransfersOut = 0
  let running = 0
  let flaggedMissingCount = 0

  const ledgerRows: AuditLedgerRow[] = chronological.map((tx) => {
    const t = tx.transactionType?.toUpperCase()
    const rawSigned = parseAmountSigned(tx.amount) ?? 0
    const amt = t === 'INITIAL_BALANCE' ? rawSigned : Math.abs(rawSigned)
    const dir =
      t === 'TRANSFER'
        ? resolveTransferDirection(
            {
              accountLast4: params.accountLast4,
              bankName: params.bankName,
              accountName: params.accountName,
            },
            tx,
          )
        : 'NONE'

    if (t === 'INITIAL_BALANCE') {
      initialBalance += amt
    } else if (params.isCreditCard) {
      if (t === 'INCOME') totalIncome += amt
      else if (t === 'EXPENSE' || t === 'INVESTMENT' || t === 'CREDIT') totalExpenses += amt
    } else {
      if (t === 'INCOME' || t === 'CREDIT') totalIncome += amt
      else if (t === 'EXPENSE' || t === 'INVESTMENT') totalExpenses += amt
    }

    if (t === 'TRANSFER') {
      if (dir === 'DESTINATION') totalTransfersIn += amt
      else if (dir === 'SOURCE') totalTransfersOut += amt
    }

    const effect = computeBalanceEffect(amt, t, params.isCreditCard, dir)
    running = roundMoney(running + effect)

    const balAfterParsed = parseAmountSigned(tx.balanceAfter)
    const shouldVerify =
      !isBalanceMarker(t) && balAfterParsed !== null && dir !== 'DESTINATION'
    const hasMissingBefore =
      shouldVerify && Math.abs(running - (balAfterParsed as number)) >= 0.01

    if (hasMissingBefore) {
      flaggedMissingCount += 1
    }

    return {
      tx,
      direction: dir,
      effect,
      runningBalance: running,
      hasMissingTransactionsBefore: hasMissingBefore,
      balanceAfterSnapshot: hasMissingBefore ? balAfterParsed : null,
    }
  })

  const recordedBalance = roundMoney(parseAmountSigned(params.recordedBalance) ?? 0)
  const expectedBalance = roundMoney(running)
  const discrepancy = roundMoney(expectedBalance - recordedBalance)

  return {
    initialBalance: roundMoney(initialBalance),
    recordedBalance,
    expectedBalance,
    discrepancy,
    isHealthy: Math.abs(discrepancy) < 0.01 && flaggedMissingCount === 0,
    flaggedMissingCount,
    totalIncome: roundMoney(totalIncome),
    totalExpenses: roundMoney(totalExpenses),
    totalTransfersIn: roundMoney(totalTransfersIn),
    totalTransfersOut: roundMoney(totalTransfersOut),
    transactionCount: chronological.length,
    duplicateGroups: findDuplicateTransactions(chronological),
    ledgerRows: [...ledgerRows].reverse(),
  }
}
