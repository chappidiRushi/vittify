import { useMemo, useState, type ReactNode } from 'react'
import {
  ArrowDownRight,
  ArrowLeft,
  ArrowUpRight,
  BarChart3,
  Calendar,
  ChevronDown,
  ChevronRight,
  ChevronUp,
  ExternalLink,
  Landmark,
  LineChart,
  PieChart,
  Plus,
  Receipt,
  Repeat,
  Store,
  TrendingUp,
} from 'lucide-react'
import { CategoryBadge } from '../components/financial/CategoryBadge'
import { MoneyText } from '../components/financial/MoneyText'
import { TransactionEditorModal } from '../components/modals/TransactionEditorModal'
import { EmptyState } from '../components/ui/EmptyState'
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
  useAllTransactionsQuery,
  useBudgetsQuery,
  useCategoriesQuery,
  useSubscriptionsQuery,
} from '../hooks/useCompanionQueries'
import type { AppDestination } from '../navigation/router'
import { useCompanion } from '../state/CompanionProvider'
import { useVittifyTheme } from '../theme/ThemeProvider'
import type {
  CompanionCategoryDto,
  CompanionTransactionDto,
} from '../types/companion'
import { resolveBankVisual } from '../utils/bankVisuals'
import {
  mapTransactionTypeToTone,
  resolveCategoryVisual,
  resolveSubcategoryChipVisual,
} from '../utils/categoryVisuals'
import { formatMoneyParts } from '../utils/money'

type TimePeriod =
  | 'THIS_MONTH'
  | 'LAST_MONTH'
  | 'LAST_30D'
  | 'LAST_90D'
  | 'THIS_YEAR'
  | 'ALL_TIME'
  | 'CUSTOM'
type FocusMode = 'EXPENSE' | 'INCOME' | 'INVESTMENT' | 'ALL'
type ChartMode = 'BAR' | 'TREND'

interface AnalyticsPageProps {
  onBack: () => void
  onNavigate: (dest: AppDestination) => void
}

const PERIOD_OPTIONS: Array<{ id: TimePeriod; label: string }> = [
  { id: 'THIS_MONTH', label: 'This Month' },
  { id: 'LAST_MONTH', label: 'Last Month' },
  { id: 'LAST_30D', label: '30 Days' },
  { id: 'LAST_90D', label: '90 Days' },
  { id: 'THIS_YEAR', label: 'This Year' },
  { id: 'ALL_TIME', label: 'All Time' },
  { id: 'CUSTOM', label: 'Custom Range' },
]

function toLocalDateInputValue(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function parseDateInputStart(value: string): Date | null {
  if (!value) return null
  const [y, m, d] = value.split('-').map(Number)
  if (!y || !m || !d) return null
  return new Date(y, m - 1, d, 0, 0, 0, 0)
}

function parseDateInputEnd(value: string): Date | null {
  if (!value) return null
  const [y, m, d] = value.split('-').map(Number)
  if (!y || !m || !d) return null
  return new Date(y, m - 1, d, 23, 59, 59, 999)
}

const FOCUS_OPTIONS: Array<{ id: FocusMode; label: string }> = [
  { id: 'EXPENSE', label: 'Spending' },
  { id: 'INCOME', label: 'Income' },
  { id: 'INVESTMENT', label: 'Investments' },
  { id: 'ALL', label: 'All Flows' },
]

const FALLBACK_CHART_PALETTE = [
  '#E07A5F',
  '#3D85C6',
  '#10B981',
  '#8B5CF6',
  '#F59E0B',
  '#EC4899',
  '#06B6D4',
  '#6366F1',
  '#84CC16',
  '#F97316',
]

function parseAmount(raw: string | number | null | undefined): number {
  if (typeof raw === 'number') return Number.isFinite(raw) ? Math.abs(raw) : 0
  if (!raw) return 0
  const cleaned = String(raw).replace(/,/g, '').trim()
  const num = Number.parseFloat(cleaned)
  return Number.isFinite(num) ? Math.abs(num) : 0
}

function getPeriodBounds(
  period: TimePeriod,
  customFrom: string,
  customTo: string,
  now = new Date(),
): {
  start: Date | null
  end: Date | null
  prevStart: Date | null
  prevEnd: Date | null
  label: string
  daySpan: number
} {
  const endOfToday = new Date(now.getFullYear(), now.getMonth(), now.getDate(), 23, 59, 59, 999)

  if (period === 'THIS_MONTH') {
    const start = new Date(now.getFullYear(), now.getMonth(), 1, 0, 0, 0, 0)
    const prevStart = new Date(now.getFullYear(), now.getMonth() - 1, 1, 0, 0, 0, 0)
    const prevEnd = new Date(
      now.getFullYear(),
      now.getMonth() - 1,
      Math.min(now.getDate(), new Date(now.getFullYear(), now.getMonth(), 0).getDate()),
      23,
      59,
      59,
      999,
    )
    return {
      start,
      end: endOfToday,
      prevStart,
      prevEnd,
      label: now.toLocaleDateString(undefined, { month: 'long', year: 'numeric' }),
      daySpan: Math.max(1, now.getDate()),
    }
  }

  if (period === 'LAST_MONTH') {
    const start = new Date(now.getFullYear(), now.getMonth() - 1, 1, 0, 0, 0, 0)
    const end = new Date(now.getFullYear(), now.getMonth(), 0, 23, 59, 59, 999)
    const prevStart = new Date(now.getFullYear(), now.getMonth() - 2, 1, 0, 0, 0, 0)
    const prevEnd = new Date(now.getFullYear(), now.getMonth() - 1, 0, 23, 59, 59, 999)
    return {
      start,
      end,
      prevStart,
      prevEnd,
      label: start.toLocaleDateString(undefined, { month: 'long', year: 'numeric' }),
      daySpan: Math.max(1, end.getDate()),
    }
  }

  if (period === 'LAST_30D') {
    const start = new Date(endOfToday)
    start.setDate(start.getDate() - 29)
    start.setHours(0, 0, 0, 0)
    const prevEnd = new Date(start.getTime() - 1)
    const prevStart = new Date(prevEnd)
    prevStart.setDate(prevStart.getDate() - 29)
    prevStart.setHours(0, 0, 0, 0)
    return { start, end: endOfToday, prevStart, prevEnd, label: 'Last 30 days', daySpan: 30 }
  }

  if (period === 'LAST_90D') {
    const start = new Date(endOfToday)
    start.setDate(start.getDate() - 89)
    start.setHours(0, 0, 0, 0)
    const prevEnd = new Date(start.getTime() - 1)
    const prevStart = new Date(prevEnd)
    prevStart.setDate(prevStart.getDate() - 89)
    prevStart.setHours(0, 0, 0, 0)
    return { start, end: endOfToday, prevStart, prevEnd, label: 'Last 90 days', daySpan: 90 }
  }

  if (period === 'THIS_YEAR') {
    const start = new Date(now.getFullYear(), 0, 1, 0, 0, 0, 0)
    const prevStart = new Date(now.getFullYear() - 1, 0, 1, 0, 0, 0, 0)
    const prevEnd = new Date(now.getFullYear() - 1, now.getMonth(), now.getDate(), 23, 59, 59, 999)
    const daySpan = Math.max(1, Math.ceil((endOfToday.getTime() - start.getTime()) / 86_400_000))
    return {
      start,
      end: endOfToday,
      prevStart,
      prevEnd,
      label: `${now.getFullYear()} Year-to-Date`,
      daySpan,
    }
  }

  if (period === 'CUSTOM') {
    const rawStart = parseDateInputStart(customFrom)
    const rawEnd = parseDateInputEnd(customTo)
    let start = rawStart ?? new Date(now.getFullYear(), now.getMonth(), 1, 0, 0, 0, 0)
    let end = rawEnd ?? endOfToday
    if (start.getTime() > end.getTime()) {
      const swappedStart = new Date(end.getFullYear(), end.getMonth(), end.getDate(), 0, 0, 0, 0)
      const swappedEnd = new Date(
        start.getFullYear(),
        start.getMonth(),
        start.getDate(),
        23,
        59,
        59,
        999,
      )
      start = swappedStart
      end = swappedEnd
    }
    const spanMs = Math.max(86_400_000, end.getTime() - start.getTime() + 1)
    const prevEnd = new Date(start.getTime() - 1)
    const prevStart = new Date(start.getTime() - spanMs)
    const daySpan = Math.max(1, Math.round(spanMs / 86_400_000))
    const fmt = (d: Date) =>
      d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', year: 'numeric' })
    return {
      start,
      end,
      prevStart,
      prevEnd,
      label: `${fmt(start)} – ${fmt(end)}`,
      daySpan,
    }
  }

  return {
    start: null,
    end: null,
    prevStart: null,
    prevEnd: null,
    label: 'Complete history',
    daySpan: 365,
  }
}

function formatCompactAxis(value: number, currency: string, masked: boolean): string {
  if (masked) return '•••'
  if (value === 0) return '0'
  const parts = formatMoneyParts(0, currency, 'neutral', false)
  const sym = parts.symbol
  if (value >= 100_000) {
    return `${sym}${(value / 1000).toFixed(0)}k`
  }
  if (value >= 1_000) {
    return `${sym}${(value / 1000).toFixed(value >= 10_000 ? 0 : 1)}k`
  }
  return `${sym}${Math.round(value)}`
}

interface SubcategoryAgg {
  name: string
  amount: number
  count: number
  sharePct: number
  iconName?: string | null
  hexColor?: string | null
}

interface CategoryAgg {
  name: string
  amount: number
  count: number
  sharePct: number
  color: string
  iconName?: string | null
  subcategories: SubcategoryAgg[]
}

interface TimelineBucket {
  key: string
  label: string
  fullLabel: string
  income: number
  expense: number
  investment: number
  count: number
}

/**
 * Full Financial Insights & Breakdown screen launched from Home's Net Worth platter
 * or the Insights rail item. Provides interactive animated Cashflow charts,
 * Category Donut + Subcategory drill-down, Top Merchants, Account Flows & Weekday patterns.
 */
export function AnalyticsPage({ onBack, onNavigate }: AnalyticsPageProps) {
  const { overview, wsStatus } = useCompanion()
  const { settings } = useVittifyTheme()
  const currency = overview?.primaryCurrency || 'INR'

  const [period, setPeriod] = useState<TimePeriod>('THIS_MONTH')
  const [customFrom, setCustomFrom] = useState(() => {
    const now = new Date()
    return toLocalDateInputValue(new Date(now.getFullYear(), now.getMonth(), 1))
  })
  const [customTo, setCustomTo] = useState(() => toLocalDateInputValue(new Date()))
  const [focus, setFocus] = useState<FocusMode>('EXPENSE')
  const [chartMode, setChartMode] = useState<ChartMode>('BAR')
  const [trendCollapsed, setTrendCollapsed] = useState(false)
  const [expandedCategory, setExpandedCategory] = useState<string | null>(null)
  const [activeSliceCategory, setActiveSliceCategory] = useState<string | null>(null)
  const [hoveredBucketIdx, setHoveredBucketIdx] = useState<number | null>(null)
  const [addTxOpen, setAddTxOpen] = useState(false)

  const { data: allTxData, isLoading: loadingTx } = useAllTransactionsQuery(true)
  const { data: categories = [] } = useCategoriesQuery()
  const { data: accounts = [] } = useAccountsQuery()
  const { data: budgets = [] } = useBudgetsQuery()
  const { data: subscriptions = [] } = useSubscriptionsQuery()

  const allTransactions = allTxData?.items ?? []

  const categoryMetaMap = useMemo(() => {
    const map = new Map<string, CompanionCategoryDto>()
    for (const c of categories) {
      map.set(c.name.trim().toLowerCase(), c)
    }
    return map
  }, [categories])

  const periodBounds = useMemo(
    () => getPeriodBounds(period, customFrom, customTo),
    [period, customFrom, customTo],
  )

  const { periodTxs, prevTxs } = useMemo(() => {
    const current: CompanionTransactionDto[] = []
    const previous: CompanionTransactionDto[] = []
    const startMs = periodBounds.start?.getTime() ?? null
    const endMs = periodBounds.end?.getTime() ?? null
    const prevStartMs = periodBounds.prevStart?.getTime() ?? null
    const prevEndMs = periodBounds.prevEnd?.getTime() ?? null

    for (const tx of allTransactions) {
      const ts = new Date(tx.dateTimeIso).getTime()
      if (!Number.isFinite(ts)) continue
      const inCurrent =
        (startMs === null || ts >= startMs) && (endMs === null || ts <= endMs)
      if (inCurrent) {
        current.push(tx)
      } else if (
        prevStartMs !== null &&
        prevEndMs !== null &&
        ts >= prevStartMs &&
        ts <= prevEndMs
      ) {
        previous.push(tx)
      }
    }
    return { periodTxs: current, prevTxs: previous }
  }, [allTransactions, periodBounds])

  const kpis = useMemo(() => {
    let income = 0
    let expense = 0
    let investment = 0
    let transfer = 0

    for (const tx of periodTxs) {
      const amt = parseAmount(tx.amount)
      const type = tx.transactionType?.toUpperCase()
      if (type === 'INCOME') income += amt
      else if (type === 'EXPENSE') expense += amt
      else if (type === 'INVESTMENT') investment += amt
      else if (type === 'TRANSFER') transfer += amt
    }

    let prevIncome = 0
    let prevExpense = 0
    for (const tx of prevTxs) {
      const amt = parseAmount(tx.amount)
      const type = tx.transactionType?.toUpperCase()
      if (type === 'INCOME') prevIncome += amt
      else if (type === 'EXPENSE') prevExpense += amt
    }

    const netSavings = income - expense
    const savingsRatePct =
      income > 0 ? Math.max(-99, Math.min(100, Math.round(((income - expense) / income) * 100))) : 0

    const expenseDeltaPct =
      prevExpense > 0 ? Math.round(((expense - prevExpense) / prevExpense) * 100) : null
    const incomeDeltaPct =
      prevIncome > 0 ? Math.round(((income - prevIncome) / prevIncome) * 100) : null

    const daySpan =
      period === 'ALL_TIME'
        ? Math.max(1, Math.min(365, periodTxs.length))
        : periodBounds.daySpan

    const avgDailySpend = expense / daySpan

    return {
      income,
      expense,
      investment,
      transfer,
      netSavings,
      savingsRatePct,
      expenseDeltaPct,
      incomeDeltaPct,
      avgDailySpend,
      txCount: periodTxs.length,
    }
  }, [period, periodBounds.daySpan, periodTxs, prevTxs])

  // Transactions filtered by current FocusMode (Spending / Income / Investment / All)
  const focusTxs = useMemo(() => {
    if (focus === 'ALL') return periodTxs
    return periodTxs.filter((tx) => tx.transactionType?.toUpperCase() === focus)
  }, [focus, periodTxs])

  const focusTotal = useMemo(
    () => focusTxs.reduce((sum, tx) => sum + parseAmount(tx.amount), 0),
    [focusTxs],
  )

  // Category -> Subcategory hierarchy
  const categoryBreakdown = useMemo<CategoryAgg[]>(() => {
    const catMap = new Map<
      string,
      {
        name: string
        amount: number
        count: number
        subs: Map<string, { name: string; amount: number; count: number }>
      }
    >()

    for (const tx of focusTxs) {
      const catName = (tx.category || 'Other').trim() || 'Other'
      const subName = (tx.subcategory || '').trim() || 'General'
      const amt = parseAmount(tx.amount)

      let entry = catMap.get(catName)
      if (!entry) {
        entry = { name: catName, amount: 0, count: 0, subs: new Map() }
        catMap.set(catName, entry)
      }
      entry.amount += amt
      entry.count += 1

      let sub = entry.subs.get(subName)
      if (!sub) {
        sub = { name: subName, amount: 0, count: 0 }
        entry.subs.set(subName, sub)
      }
      sub.amount += amt
      sub.count += 1
    }

    const sorted = Array.from(catMap.values()).sort((a, b) => b.amount - a.amount)

    return sorted.map((cat, idx) => {
      const dto = categoryMetaMap.get(cat.name.toLowerCase())
      const visual = resolveCategoryVisual(cat.name, focus === 'ALL' ? undefined : focus, {
        iconName: dto?.iconName,
        hexColor: dto?.color,
      })
      const color =
        visual.hexColor && /^#[0-9a-fA-F]{6}$/.test(visual.hexColor)
          ? visual.hexColor
          : FALLBACK_CHART_PALETTE[idx % FALLBACK_CHART_PALETTE.length]

      const subs = Array.from(cat.subs.values())
        .sort((a, b) => b.amount - a.amount)
        .map<SubcategoryAgg>((s) => {
          const subDto = dto?.subcategories?.find(
            (sc) => sc.name.trim().toLowerCase() === s.name.toLowerCase(),
          )
          return {
            name: s.name,
            amount: s.amount,
            count: s.count,
            sharePct: cat.amount > 0 ? (s.amount / cat.amount) * 100 : 0,
            iconName: subDto?.iconName,
            hexColor: subDto?.color ?? color,
          }
        })

      return {
        name: cat.name,
        amount: cat.amount,
        count: cat.count,
        sharePct: focusTotal > 0 ? (cat.amount / focusTotal) * 100 : 0,
        color,
        iconName: dto?.iconName,
        subcategories: subs,
      }
    })
  }, [categoryMetaMap, focus, focusTotal, focusTxs])

  // Cashflow Timeline Buckets (day / week / month depending on Period & custom span)
  const timelineBuckets = useMemo<TimelineBucket[]>(() => {
    const now = new Date()
    const buckets: TimelineBucket[] = []
    const bucketMap = new Map<string, TimelineBucket>()

    const useDailyBuckets =
      period === 'THIS_MONTH' ||
      period === 'LAST_MONTH' ||
      period === 'LAST_30D' ||
      (period === 'CUSTOM' && periodBounds.daySpan <= 45)

    if (useDailyBuckets) {
      let start: Date
      let days: number

      if (period === 'THIS_MONTH') {
        start = new Date(now.getFullYear(), now.getMonth(), 1)
        days = Math.max(1, now.getDate())
      } else if (period === 'LAST_MONTH' && periodBounds.start && periodBounds.end) {
        start = periodBounds.start
        days = periodBounds.end.getDate()
      } else if (period === 'CUSTOM' && periodBounds.start) {
        start = periodBounds.start
        days = Math.max(1, periodBounds.daySpan)
      } else {
        start = new Date(now.getFullYear(), now.getMonth(), now.getDate() - 29)
        days = 30
      }

      for (let i = 0; i < days; i++) {
        const d = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i)
        const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
        const bucket: TimelineBucket = {
          key,
          label:
            period === 'CUSTOM'
              ? d.toLocaleDateString(undefined, { month: 'short', day: 'numeric' })
              : String(d.getDate()),
          fullLabel: d.toLocaleDateString(undefined, {
            weekday: 'short',
            month: 'short',
            day: 'numeric',
          }),
          income: 0,
          expense: 0,
          investment: 0,
          count: 0,
        }
        buckets.push(bucket)
        bucketMap.set(key, bucket)
      }

      for (const tx of periodTxs) {
        const d = new Date(tx.dateTimeIso)
        if (!Number.isFinite(d.getTime())) continue
        const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
        const b = bucketMap.get(key)
        if (!b) continue
        const amt = parseAmount(tx.amount)
        const t = tx.transactionType?.toUpperCase()
        if (t === 'INCOME') b.income += amt
        else if (t === 'EXPENSE') b.expense += amt
        else if (t === 'INVESTMENT') b.investment += amt
        b.count += 1
      }
      return buckets
    }

    if (period === 'LAST_90D' || (period === 'CUSTOM' && periodBounds.daySpan <= 180)) {
      const spanDays = period === 'LAST_90D' ? 90 : periodBounds.daySpan
      const weeks = Math.max(2, Math.ceil(spanDays / 7))
      const start =
        period === 'CUSTOM' && periodBounds.start
          ? periodBounds.start
          : new Date(now.getFullYear(), now.getMonth(), now.getDate() - 90)
      for (let w = 0; w < weeks; w++) {
        const wStart = new Date(start.getFullYear(), start.getMonth(), start.getDate() + w * 7)
        const key = `w-${w}`
        const bucket: TimelineBucket = {
          key,
          label: wStart.toLocaleDateString(undefined, { month: 'short', day: 'numeric' }),
          fullLabel: `Week of ${wStart.toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}`,
          income: 0,
          expense: 0,
          investment: 0,
          count: 0,
        }
        buckets.push(bucket)
      }

      for (const tx of periodTxs) {
        const d = new Date(tx.dateTimeIso)
        if (!Number.isFinite(d.getTime())) continue
        const diffDays = Math.floor((d.getTime() - start.getTime()) / 86_400_000)
        const idx = Math.max(0, Math.min(weeks - 1, Math.floor(diffDays / 7)))
        const b = buckets[idx]
        if (!b) continue
        const amt = parseAmount(tx.amount)
        const t = tx.transactionType?.toUpperCase()
        if (t === 'INCOME') b.income += amt
        else if (t === 'EXPENSE') b.expense += amt
        else if (t === 'INVESTMENT') b.investment += amt
        b.count += 1
      }
      return buckets
    }

    // Monthly buckets for THIS_YEAR / ALL_TIME / long CUSTOM ranges
    for (const tx of periodTxs) {
      const d = new Date(tx.dateTimeIso)
      if (!Number.isFinite(d.getTime())) continue
      const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
      let b = bucketMap.get(key)
      if (!b) {
        b = {
          key,
          label: d.toLocaleDateString(undefined, { month: 'short', year: '2-digit' }),
          fullLabel: d.toLocaleDateString(undefined, { month: 'long', year: 'numeric' }),
          income: 0,
          expense: 0,
          investment: 0,
          count: 0,
        }
        bucketMap.set(key, b)
      }
      const amt = parseAmount(tx.amount)
      const t = tx.transactionType?.toUpperCase()
      if (t === 'INCOME') b.income += amt
      else if (t === 'EXPENSE') b.expense += amt
      else if (t === 'INVESTMENT') b.investment += amt
      b.count += 1
    }

    return Array.from(bucketMap.values())
      .sort((a, b) => a.key.localeCompare(b.key))
      .slice(-18)
  }, [period, periodBounds, periodTxs])

  // Top Merchants in Focus Mode
  const topMerchants = useMemo(() => {
    const map = new Map<
      string,
      { name: string; amount: number; count: number; category: string; subcategory?: string | null; txType: string }
    >()
    for (const tx of focusTxs) {
      const name = (tx.merchantName || tx.category || 'Unknown').trim() || 'Unknown'
      const key = name.toLowerCase()
      const amt = parseAmount(tx.amount)
      let row = map.get(key)
      if (!row) {
        row = {
          name,
          amount: 0,
          count: 0,
          category: tx.category || 'Other',
          subcategory: tx.subcategory,
          txType: tx.transactionType || 'EXPENSE',
        }
        map.set(key, row)
      }
      row.amount += amt
      row.count += 1
    }
    return Array.from(map.values())
      .sort((a, b) => b.amount - a.amount)
      .slice(0, 8)
  }, [focusTxs])

  // Account Flows in selected period
  const accountFlows = useMemo(() => {
    const map = new Map<string, { inflow: number; outflow: number; count: number }>()
    for (const tx of periodTxs) {
      if (!tx.accountId) continue
      let flow = map.get(tx.accountId)
      if (!flow) {
        flow = { inflow: 0, outflow: 0, count: 0 }
        map.set(tx.accountId, flow)
      }
      const amt = parseAmount(tx.amount)
      const t = tx.transactionType?.toUpperCase()
      if (t === 'INCOME' || t === 'CREDIT') flow.inflow += amt
      else if (t === 'EXPENSE' || t === 'INVESTMENT') flow.outflow += amt
      flow.count += 1
    }

    return accounts
      .map((acc) => {
        const flow = map.get(acc.id) ?? { inflow: 0, outflow: 0, count: 0 }
        return { account: acc, ...flow }
      })
      .sort((a, b) => b.outflow + b.inflow - (a.outflow + a.inflow))
      .slice(0, 6)
  }, [accounts, periodTxs])

  // Weekday Spending Rhythm (Mon -> Sun)
  const weekdayBars = useMemo(() => {
    const order = [1, 2, 3, 4, 5, 6, 0] // Mon..Sun
    const names = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat']
    const totals = new Array<number>(7).fill(0)
    const counts = new Array<number>(7).fill(0)

    for (const tx of focusTxs) {
      const d = new Date(tx.dateTimeIso)
      if (!Number.isFinite(d.getTime())) continue
      const dow = d.getDay()
      totals[dow] += parseAmount(tx.amount)
      counts[dow] += 1
    }

    const mapped = order.map((dow) => ({
      dow,
      label: names[dow],
      amount: totals[dow],
      count: counts[dow],
    }))
    const max = Math.max(1, ...mapped.map((m) => m.amount))
    const peakDow = mapped.reduce((best, cur) => (cur.amount > best.amount ? cur : best), mapped[0])
    return { items: mapped, max, peakLabel: peakDow.amount > 0 ? peakDow.label : '—' }
  }, [focusTxs])

  // Donut Geometry
  const donutSlices = useMemo(() => {
    const top = categoryBreakdown.slice(0, 7)
    const rest = categoryBreakdown.slice(7)
    const items =
      rest.length > 0
        ? [
            ...top,
            {
              name: `Other (${rest.length})`,
              amount: rest.reduce((s, r) => s + r.amount, 0),
              count: rest.reduce((s, r) => s + r.count, 0),
              sharePct: rest.reduce((s, r) => s + r.sharePct, 0),
              color: '#94A3B8',
              subcategories: [],
            } satisfies CategoryAgg,
          ]
        : top

    const total = Math.max(
      0.001,
      items.reduce((s, i) => s + i.amount, 0),
    )
    const radius = 64
    const circumference = 2 * Math.PI * radius
    let cumulativeFraction = 0

    return items.map((item, idx) => {
      const fraction = item.amount / total
      const gap = items.length > 1 ? 3 : 0
      const segLength = Math.max(2, fraction * circumference - gap)
      const dashOffset = -cumulativeFraction * circumference
      cumulativeFraction += fraction
      return {
        ...item,
        index: idx,
        radius,
        circumference,
        segLength,
        dashOffset,
      }
    })
  }, [categoryBreakdown])

  const activeSlice = useMemo(() => {
    if (!activeSliceCategory) return null
    return categoryBreakdown.find((c) => c.name === activeSliceCategory) ?? null
  }, [activeSliceCategory, categoryBreakdown])

  const chartMax = useMemo(() => {
    const maxVal = timelineBuckets.reduce(
      (m, b) => Math.max(m, b.income, b.expense),
      0,
    )
    return maxVal > 0 ? maxVal : 1
  }, [timelineBuckets])

  const hoveredBucket =
    hoveredBucketIdx !== null ? timelineBuckets[hoveredBucketIdx] ?? null : null

  // SVG Smooth Trend Chart paths (ViewBox 640 x 210)
  const svgChart = useMemo(() => {
    const W = 640
    const H = 200
    const padX = 16
    const padTop = 18
    const padBottom = 16
    const innerW = W - padX * 2
    const innerH = H - padTop - padBottom
    const n = timelineBuckets.length

    if (n === 0) return { W, H, incomeLine: '', expenseLine: '', incomeArea: '', expenseArea: '', points: [] as Array<{ x: number; yInc: number; yExp: number }> }

    const points = timelineBuckets.map((b, i) => {
      const x = n === 1 ? padX + innerW / 2 : padX + (i / (n - 1)) * innerW
      const yInc = padTop + innerH - (b.income / chartMax) * innerH
      const yExp = padTop + innerH - (b.expense / chartMax) * innerH
      return { x, yInc, yExp }
    })

    const buildLine = (coords: Array<{ x: number; y: number }>) => {
      if (coords.length === 0) return ''
      if (coords.length === 1) return `M ${coords[0].x} ${coords[0].y}`
      let d = `M ${coords[0].x.toFixed(1)} ${coords[0].y.toFixed(1)}`
      for (let i = 1; i < coords.length; i++) {
        const prev = coords[i - 1]
        const cur = coords[i]
        const cx = ((prev.x + cur.x) / 2).toFixed(1)
        d += ` C ${cx} ${prev.y.toFixed(1)}, ${cx} ${cur.y.toFixed(1)}, ${cur.x.toFixed(1)} ${cur.y.toFixed(1)}`
      }
      return d
    }

    const incCoords = points.map((p) => ({ x: p.x, y: p.yInc }))
    const expCoords = points.map((p) => ({ x: p.x, y: p.yExp }))
    const incomeLine = buildLine(incCoords)
    const expenseLine = buildLine(expCoords)
    const baseY = (padTop + innerH).toFixed(1)
    const firstX = points[0].x.toFixed(1)
    const lastX = points[points.length - 1].x.toFixed(1)

    return {
      W,
      H,
      incomeLine,
      expenseLine,
      incomeArea: `${incomeLine} L ${lastX} ${baseY} L ${firstX} ${baseY} Z`,
      expenseArea: `${expenseLine} L ${lastX} ${baseY} L ${firstX} ${baseY} Z`,
      points,
    }
  }, [chartMax, timelineBuckets])

  const activeBudgetsOver = budgets.filter((b) => b.isOverBudget).length
  const activeSubs = subscriptions.filter((s) => s.state === 'ACTIVE')

  const focusTone =
    focus === 'INCOME'
      ? 'income'
      : focus === 'INVESTMENT'
        ? 'investment'
        : focus === 'ALL'
          ? 'neutral'
          : 'expense'

  return (
    <div className="space-y-[var(--space-comfortable)] pb-10">
      {/* Header & Controls */}
      <div className="v-animate-enter flex flex-wrap items-start justify-between gap-4">
        <div className="flex items-start gap-3">
          <VittifyButton
            variant="tonal"
            size="compact"
            icon={ArrowLeft}
            onClick={onBack}
            aria-label="Back to Home"
          >
            Back
          </VittifyButton>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h1 className="v-type-h1 m-0 text-[var(--text-primary)]">
                Financial Insights
              </h1>
              <StatusPill
                label={periodBounds.label}
                tone="lavender"
                icon={Calendar}
              />
              {wsStatus === 'live' && (
                <StatusPill label="Live synced" tone="mint" live />
              )}
            </div>
            <p className="v-type-caption m-0 mt-1 text-[var(--text-secondary)]">
              Detailed income, category spending, subcategory drill-downs, merchants &amp; account flows across{' '}
              <strong className="font-semibold text-[var(--text-primary)]">
                {periodTxs.length.toLocaleString()}
              </strong>{' '}
              transactions.
            </p>
          </div>
        </div>

        <VittifyButton
          variant="primary"
          size="compact"
          icon={Plus}
          trailingKeycap="Alt+N"
          onClick={() => setAddTxOpen(true)}
        >
          Add Transaction
        </VittifyButton>
      </div>

      {/* Period & Focus Filter Strip */}
      <SurfaceCard
        variant="low"
        radius="large"
        padding="compact"
        className="v-animate-enter space-y-3"
      >
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Time period">
            {PERIOD_OPTIONS.map((opt) => {
              const active = period === opt.id
              return (
                <button
                  key={opt.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => {
                    setPeriod(opt.id)
                    setHoveredBucketIdx(null)
                    setActiveSliceCategory(null)
                    setExpandedCategory(null)
                  }}
                  className={[
                    'v-tactile min-h-9 cursor-pointer rounded-full px-3.5 text-xs font-semibold transition-colors',
                    active
                      ? 'bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                      : 'bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]',
                  ].join(' ')}
                >
                  {opt.label}
                </button>
              )
            })}
          </div>

          <div className="flex flex-wrap items-center gap-1.5" role="group" aria-label="Breakdown focus">
            {FOCUS_OPTIONS.map((opt) => {
              const active = focus === opt.id
              return (
                <button
                  key={opt.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => {
                    setFocus(opt.id)
                    setActiveSliceCategory(null)
                    setExpandedCategory(null)
                  }}
                  className={[
                    'v-tactile min-h-9 cursor-pointer rounded-full px-3.5 text-xs font-semibold transition-colors',
                    active
                      ? 'bg-[var(--surface-highest)] text-[var(--text-primary)] ring-1 ring-[var(--accent-primary)]'
                      : 'bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)]',
                  ].join(' ')}
                >
                  {opt.label}
                </button>
              )
            })}
          </div>
        </div>

        {period === 'CUSTOM' && (
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--border-hairline)] pt-2.5">
            <div className="flex flex-wrap items-center gap-3">
              <label className="flex items-center gap-2 text-xs font-semibold text-[var(--text-secondary)]">
                <span>From</span>
                <input
                  type="date"
                  value={customFrom}
                  max={toLocalDateInputValue(new Date())}
                  onChange={(e) => {
                    if (e.target.value) setCustomFrom(e.target.value)
                  }}
                  className="min-h-9 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 text-xs font-semibold text-[var(--text-primary)] focus:border-[var(--accent-primary)] focus:ring-1 focus:ring-[var(--accent-primary)] focus:outline-none"
                />
              </label>

              <label className="flex items-center gap-2 text-xs font-semibold text-[var(--text-secondary)]">
                <span>To</span>
                <input
                  type="date"
                  value={customTo}
                  max={toLocalDateInputValue(new Date())}
                  onChange={(e) => {
                    if (e.target.value) setCustomTo(e.target.value)
                  }}
                  className="min-h-9 rounded-[var(--radius-input)] border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 text-xs font-semibold text-[var(--text-primary)] focus:border-[var(--accent-primary)] focus:ring-1 focus:ring-[var(--accent-primary)] focus:outline-none"
                />
              </label>
            </div>

            <div className="flex flex-wrap items-center gap-1.5">
              {[
                { label: 'Last 7d', days: 6 },
                { label: 'Last 14d', days: 13 },
                { label: 'Last 6M', days: 179 },
              ].map((preset) => (
                <button
                  key={preset.label}
                  type="button"
                  onClick={() => {
                    const end = new Date()
                    const start = new Date()
                    start.setDate(end.getDate() - preset.days)
                    setCustomFrom(toLocalDateInputValue(start))
                    setCustomTo(toLocalDateInputValue(end))
                  }}
                  className="v-tactile min-h-8 cursor-pointer rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 text-[11px] font-semibold text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]"
                >
                  {preset.label}
                </button>
              ))}
              <StatusPill label={`${periodBounds.daySpan} days`} tone="lavender" />
            </div>
          </div>
        )}
      </SurfaceCard>

      {loadingTx && allTransactions.length === 0 ? (
        <div className="space-y-4">
          <div className="grid gap-[var(--space-compact)] sm:grid-cols-2 lg:grid-cols-4">
            {[0, 1, 2, 3].map((idx) => (
              <SkeletonBlock key={idx} className="h-28 w-full" rounded="lg" />
            ))}
          </div>
          <SkeletonBlock className="h-72 w-full" rounded="lg" />
          <SkeletonRowList rows={6} />
        </div>
      ) : (
        <>
          {/* KPI Summary Strip */}
          <div className="grid gap-[var(--space-compact)] sm:grid-cols-2 lg:grid-cols-4">
            <KpiPlatter
              label="Total Income"
              deltaPct={kpis.incomeDeltaPct}
              deltaInvertGood={false}
              footer={`${periodTxs.filter((t) => t.transactionType === 'INCOME').length} inflows`}
              delayMs={0}
            >
              <MoneyText amount={kpis.income} currency={currency} tone="income" size="row" />
            </KpiPlatter>

            <KpiPlatter
              label="Total Spending"
              deltaPct={kpis.expenseDeltaPct}
              deltaInvertGood={true}
              footer={`${periodTxs.filter((t) => t.transactionType === 'EXPENSE').length} outflows`}
              delayMs={45}
            >
              <MoneyText amount={kpis.expense} currency={currency} tone="expense" size="row" />
            </KpiPlatter>

            <KpiPlatter
              label="Net Cashflow"
              footer={`Savings rate: ${kpis.savingsRatePct}%`}
              badge={
                <StatusPill
                  label={`${kpis.savingsRatePct}% saved`}
                  tone={kpis.netSavings >= 0 ? 'mint' : 'coral'}
                />
              }
              delayMs={90}
            >
              <MoneyText
                amount={Math.abs(kpis.netSavings)}
                currency={currency}
                tone={kpis.netSavings >= 0 ? 'income' : 'expense'}
                size="row"
              />
            </KpiPlatter>

            <KpiPlatter
              label="Net Worth & Daily Avg"
              footer={
                <span className="inline-flex items-center gap-1">
                  Avg spend/day:{' '}
                  <MoneyText
                    amount={kpis.avgDailySpend}
                    currency={currency}
                    tone="neutral"
                    size="compact"
                    showGlyph={false}
                  />
                </span>
              }
              badge={
                kpis.investment > 0 ? (
                  <StatusPill label="Investing" tone="teal" icon={TrendingUp} />
                ) : undefined
              }
              delayMs={135}
            >
              <MoneyText
                amount={overview?.totalLiquidity ?? '0'}
                currency={currency}
                tone="neutral"
                size="row"
                showGlyph={false}
              />
            </KpiPlatter>
          </div>

          {/* Interactive Animated Cashflow & Trend Chart */}
          <SurfaceCard
            variant="low"
            elevation="subtle"
            radius="platter"
            padding="comfortable"
            className="v-animate-enter space-y-4"
            style={{ animationDelay: '100ms' }}
          >
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                  CASHFLOW TIMELINE
                </span>
                <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                  Income vs Spending Trend
                </h2>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <div className="flex items-center gap-3 text-xs font-medium text-[var(--text-secondary)]">
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-[var(--financial-income)]" />
                    Income
                  </span>
                  <span className="inline-flex items-center gap-1.5">
                    <span className="h-2.5 w-2.5 rounded-full bg-[var(--financial-expense)]" />
                    Spending
                  </span>
                </div>

                {!trendCollapsed && (
                  <div
                    className="flex items-center gap-1 rounded-full bg-[var(--surface-container)] p-1"
                    role="group"
                    aria-label="Chart visualization mode"
                  >
                    <button
                      type="button"
                      aria-pressed={chartMode === 'BAR'}
                      onClick={() => setChartMode('BAR')}
                      className={[
                        'v-tactile inline-flex min-h-8 cursor-pointer items-center gap-1.5 rounded-full px-3 text-xs font-semibold transition-colors',
                        chartMode === 'BAR'
                          ? 'bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                          : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)]',
                      ].join(' ')}
                    >
                      <BarChart3 className="h-3.5 w-3.5" aria-hidden="true" />
                      Bars
                    </button>
                    <button
                      type="button"
                      aria-pressed={chartMode === 'TREND'}
                      onClick={() => setChartMode('TREND')}
                      className={[
                        'v-tactile inline-flex min-h-8 cursor-pointer items-center gap-1.5 rounded-full px-3 text-xs font-semibold transition-colors',
                        chartMode === 'TREND'
                          ? 'bg-[var(--accent-primary)] text-[var(--text-on-accent)]'
                          : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)]',
                      ].join(' ')}
                    >
                      <LineChart className="h-3.5 w-3.5" aria-hidden="true" />
                      Area Curve
                    </button>
                  </div>
                )}

                <button
                  type="button"
                  aria-expanded={!trendCollapsed}
                  aria-controls="cashflow-trend-body"
                  onClick={() => setTrendCollapsed((c) => !c)}
                  className="v-tactile inline-flex min-h-9 cursor-pointer items-center gap-1.5 rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 text-xs font-semibold text-[var(--text-secondary)] transition-colors hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]"
                >
                  {trendCollapsed ? (
                    <>
                      <span>Expand</span>
                      <ChevronDown className="h-3.5 w-3.5" aria-hidden="true" />
                    </>
                  ) : (
                    <>
                      <span>Collapse</span>
                      <ChevronUp className="h-3.5 w-3.5" aria-hidden="true" />
                    </>
                  )}
                </button>
              </div>
            </div>

            {!trendCollapsed && (
              <div id="cashflow-trend-body" className="space-y-4">
                {/* Interactive Hover / Selected Readout Strip */}
            <div className="flex flex-wrap items-center justify-between gap-2 rounded-[var(--radius-input)] bg-[var(--surface-container)] px-3.5 py-2.5">
              {hoveredBucket ? (
                <>
                  <span className="text-xs font-semibold text-[var(--text-primary)]">
                    {hoveredBucket.fullLabel} · {hoveredBucket.count} txns
                  </span>
                  <div className="flex flex-wrap items-center gap-4">
                    <span className="inline-flex items-center gap-1.5 text-xs text-[var(--text-secondary)]">
                      In:
                      <MoneyText
                        amount={hoveredBucket.income}
                        currency={currency}
                        tone="income"
                        size="compact"
                      />
                    </span>
                    <span className="inline-flex items-center gap-1.5 text-xs text-[var(--text-secondary)]">
                      Out:
                      <MoneyText
                        amount={hoveredBucket.expense}
                        currency={currency}
                        tone="expense"
                        size="compact"
                      />
                    </span>
                  </div>
                </>
              ) : (
                <>
                  <span className="text-xs text-[var(--text-muted)]">
                    Hover or focus any point to inspect exact income &amp; spending for that interval
                  </span>
                  <span className="v-type-caption font-mono text-[var(--text-secondary)]">
                    Peak bucket: {formatCompactAxis(chartMax, currency, settings.privacyMask)}
                  </span>
                </>
              )}
            </div>

            {timelineBuckets.length === 0 ? (
              <p className="v-type-body m-0 py-8 text-center text-[var(--text-muted)]">
                No transactions in this period yet.
              </p>
            ) : chartMode === 'BAR' ? (
              <div
                key={`bars-${period}`}
                className="flex h-52 items-end gap-1.5 overflow-x-auto pt-4 pb-1"
                role="img"
                aria-label="Income versus Spending grouped bar chart"
              >
                {timelineBuckets.map((bucket, idx) => {
                  const incPct =
                    bucket.income > 0 ? Math.max(4, Math.round((bucket.income / chartMax) * 100)) : 0
                  const expPct =
                    bucket.expense > 0 ? Math.max(4, Math.round((bucket.expense / chartMax) * 100)) : 0
                  const isHovered = hoveredBucketIdx === idx
                  const showLabel =
                    timelineBuckets.length <= 14 ||
                    idx % Math.ceil(timelineBuckets.length / 10) === 0 ||
                    idx === timelineBuckets.length - 1

                  return (
                    <button
                      key={bucket.key}
                      type="button"
                      onMouseEnter={() => setHoveredBucketIdx(idx)}
                      onFocus={() => setHoveredBucketIdx(idx)}
                      onMouseLeave={() => setHoveredBucketIdx(null)}
                      aria-label={`${bucket.fullLabel}: Income ${Math.round(bucket.income)}, Spending ${Math.round(bucket.expense)}`}
                      className={[
                        'group flex min-w-[18px] flex-1 cursor-pointer flex-col items-center gap-1.5 rounded-[var(--radius-small)] border-0 bg-transparent p-1 transition-colors',
                        isHovered ? 'bg-[var(--surface-high)]' : '',
                      ].join(' ')}
                    >
                      <div className="flex h-36 w-full items-end justify-center gap-0.5">
                        <div
                          className="v-animate-bar w-1/2 max-w-[12px] rounded-t-[4px] bg-[var(--financial-income)] transition-opacity group-hover:opacity-100"
                          style={{
                            height: `${incPct}%`,
                            minHeight: bucket.income > 0 ? '4px' : '2px',
                            opacity: bucket.income > 0 ? 0.9 : 0.16,
                            animationDelay: `${Math.min(idx * 18, 280)}ms`,
                          }}
                        />
                        <div
                          className="v-animate-bar w-1/2 max-w-[12px] rounded-t-[4px] bg-[var(--financial-expense)] transition-opacity group-hover:opacity-100"
                          style={{
                            height: `${expPct}%`,
                            minHeight: bucket.expense > 0 ? '4px' : '2px',
                            opacity: bucket.expense > 0 ? 0.92 : 0.16,
                            animationDelay: `${Math.min(idx * 18 + 30, 320)}ms`,
                          }}
                        />
                      </div>
                      <span
                        className={[
                          'h-4 text-[10px] font-medium whitespace-nowrap',
                          isHovered
                            ? 'font-bold text-[var(--text-primary)]'
                            : showLabel
                              ? 'text-[var(--text-muted)]'
                              : 'opacity-0',
                        ].join(' ')}
                      >
                        {bucket.label}
                      </span>
                    </button>
                  )
                })}
              </div>
            ) : (
              <div key={`trend-${period}`} className="w-full overflow-hidden">
                <svg
                  viewBox={`0 0 ${svgChart.W} ${svgChart.H}`}
                  className="h-52 w-full overflow-visible"
                  role="img"
                  aria-label="Income versus Spending smooth area curve"
                >
                  <defs>
                    <linearGradient id="v-income-grad" x1="0" x2="0" y1="0" y2="1">
                      <stop offset="0%" stopColor="var(--financial-income)" stopOpacity="0.28" />
                      <stop offset="100%" stopColor="var(--financial-income)" stopOpacity="0.01" />
                    </linearGradient>
                    <linearGradient id="v-expense-grad" x1="0" x2="0" y1="0" y2="1">
                      <stop offset="0%" stopColor="var(--financial-expense)" stopOpacity="0.28" />
                      <stop offset="100%" stopColor="var(--financial-expense)" stopOpacity="0.01" />
                    </linearGradient>
                  </defs>

                  {/* Horizontal guide lines */}
                  {[0.25, 0.5, 0.75, 1].map((frac) => {
                    const y = 18 + (svgChart.H - 34) * (1 - frac)
                    return (
                      <line
                        key={frac}
                        x1={16}
                        x2={svgChart.W - 16}
                        y1={y}
                        y2={y}
                        stroke="var(--border-hairline)"
                        strokeDasharray="4 4"
                      />
                    )
                  })}

                  <path d={svgChart.incomeArea} fill="url(#v-income-grad)" />
                  <path d={svgChart.expenseArea} fill="url(#v-expense-grad)" />

                  <path
                    d={svgChart.incomeLine}
                    fill="none"
                    stroke="var(--financial-income)"
                    strokeWidth="2.75"
                    strokeLinecap="round"
                    className="v-animate-stroke"
                    style={{ strokeDasharray: 2000 }}
                  />
                  <path
                    d={svgChart.expenseLine}
                    fill="none"
                    stroke="var(--financial-expense)"
                    strokeWidth="2.75"
                    strokeLinecap="round"
                    className="v-animate-stroke"
                    style={{ strokeDasharray: 2000, animationDelay: '80ms' }}
                  />

                  {svgChart.points.map((pt, idx) => {
                    const active = hoveredBucketIdx === idx
                    const hitW =
                      svgChart.points.length > 1
                        ? (svgChart.W - 32) / (svgChart.points.length - 1)
                        : svgChart.W
                    return (
                      <g
                        key={idx}
                        onMouseEnter={() => setHoveredBucketIdx(idx)}
                        onMouseLeave={() => setHoveredBucketIdx(null)}
                        className="cursor-pointer"
                      >
                        {active && (
                          <line
                            x1={pt.x}
                            x2={pt.x}
                            y1={14}
                            y2={svgChart.H - 12}
                            stroke="var(--accent-primary)"
                            strokeWidth="1.5"
                            strokeDasharray="3 3"
                          />
                        )}
                        <circle
                          cx={pt.x}
                          cy={pt.yInc}
                          r={active ? 5 : 2.5}
                          fill="var(--financial-income)"
                        />
                        <circle
                          cx={pt.x}
                          cy={pt.yExp}
                          r={active ? 5 : 2.5}
                          fill="var(--financial-expense)"
                        />
                        <rect
                          x={pt.x - hitW / 2}
                          y={0}
                          width={Math.max(10, hitW)}
                          height={svgChart.H}
                          fill="transparent"
                        />
                      </g>
                    )
                  })}
                </svg>

                <div className="mt-1 flex items-center justify-between px-2 text-[11px] text-[var(--text-muted)]">
                  <span>{timelineBuckets[0]?.label}</span>
                  {timelineBuckets.length > 2 && (
                    <span>{timelineBuckets[Math.floor(timelineBuckets.length / 2)]?.label}</span>
                  )}
                  <span>{timelineBuckets[timelineBuckets.length - 1]?.label}</span>
                </div>
              </div>
            )}
              </div>
            )}
          </SurfaceCard>

          {/* Category Mix (Full Width) + Detailed Breakdown (Below) */}
          {categoryBreakdown.length === 0 ? (
            <EmptyState
              icon={PieChart}
              title={`No ${focus === 'ALL' ? '' : focus.toLowerCase() + ' '}transactions in ${periodBounds.label}`}
              description="Try switching the time range above or choosing another flow focus."
            />
          ) : (
            <div className="space-y-[var(--space-comfortable)]">
              {/* Interactive Animated SVG Donut — Full Width */}
              <SurfaceCard
                variant="low"
                elevation="subtle"
                radius="platter"
                padding="comfortable"
                className="v-animate-enter space-y-5"
                style={{ animationDelay: '150ms' }}
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                      CATEGORY MIX
                    </span>
                    <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                      Where your money goes
                    </h2>
                  </div>
                  <div className="flex items-center gap-2">
                    <StatusPill
                      label={`${categoryBreakdown.length} categories`}
                      tone="lavender"
                    />
                    <StatusPill
                      label={`${focusTxs.length.toLocaleString()} txns`}
                      tone="neutral"
                    />
                  </div>
                </div>

                <div className="grid items-center gap-6 md:grid-cols-12">
                  {/* Spacious Donut Visualization */}
                  <div className="flex items-center justify-center md:col-span-5">
                    <div className="relative flex h-64 w-64 items-center justify-center sm:h-72 sm:w-72">
                      <svg
                        key={`donut-${period}-${focus}`}
                        viewBox="0 0 180 180"
                        className="h-full w-full -rotate-90"
                        role="img"
                        aria-label="Category breakdown donut chart"
                      >
                        <circle
                          cx="90"
                          cy="90"
                          r="64"
                          fill="none"
                          stroke="var(--surface-high)"
                          strokeWidth="22"
                        />
                        {donutSlices.map((slice) => {
                          const isSelected = activeSliceCategory === slice.name
                          const dimmed =
                            activeSliceCategory !== null && activeSliceCategory !== slice.name
                          return (
                            <circle
                              key={slice.name}
                              cx="90"
                              cy="90"
                              r={slice.radius}
                              fill="none"
                              stroke={slice.color}
                              strokeWidth={isSelected ? 26 : 22}
                              strokeLinecap="butt"
                              strokeDasharray={`${slice.segLength} ${slice.circumference}`}
                              strokeDashoffset={slice.dashOffset}
                              onMouseEnter={() => setActiveSliceCategory(slice.name)}
                              onMouseLeave={() => setActiveSliceCategory(null)}
                              onClick={() => {
                                if (!slice.name.startsWith('Other (')) {
                                  setExpandedCategory((cur) =>
                                    cur === slice.name ? null : slice.name,
                                  )
                                }
                              }}
                              className="cursor-pointer transition-all duration-300"
                              style={{ opacity: dimmed ? 0.32 : 1 }}
                            />
                          )
                        })}
                      </svg>

                      {/* Center Focal Readout */}
                      <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center px-10 text-center">
                        {activeSlice ? (
                          <>
                            <span className="v-type-caption line-clamp-1 font-semibold text-[var(--text-primary)]">
                              {activeSlice.name}
                            </span>
                            <div className="mt-0.5">
                              <MoneyText
                                amount={activeSlice.amount}
                                currency={currency}
                                tone={focusTone}
                                size="row"
                                showGlyph={false}
                              />
                            </div>
                            <span className="v-type-caption font-mono text-[var(--accent-primary)]">
                              {activeSlice.sharePct.toFixed(1)}% · {activeSlice.count} txns
                            </span>
                          </>
                        ) : (
                          <>
                            <span className="v-type-caption text-[var(--text-muted)]">
                              {FOCUS_OPTIONS.find((f) => f.id === focus)?.label}
                            </span>
                            <div className="mt-0.5">
                              <MoneyText
                                amount={focusTotal}
                                currency={currency}
                                tone={focusTone}
                                size="row"
                                showGlyph={false}
                              />
                            </div>
                            <span className="v-type-caption text-[var(--text-muted)]">
                              {focusTxs.length} txns
                            </span>
                          </>
                        )}
                      </div>
                    </div>
                  </div>

                  {/* Multi-Column Category Share Legend Cards */}
                  <div className="grid gap-2.5 sm:grid-cols-2 md:col-span-7">
                    {donutSlices.map((slice) => {
                      const active = activeSliceCategory === slice.name
                      const isOther = slice.name.startsWith('Other (')
                      const vis = !isOther
                        ? resolveCategoryVisual(slice.name, focus === 'ALL' ? undefined : focus, {
                            iconName: slice.iconName,
                            hexColor: slice.color,
                          })
                        : null

                      return (
                        <button
                          key={slice.name}
                          type="button"
                          onMouseEnter={() => setActiveSliceCategory(slice.name)}
                          onMouseLeave={() => setActiveSliceCategory(null)}
                          onClick={() => {
                            if (!isOther) {
                              setExpandedCategory((cur) =>
                                cur === slice.name ? null : slice.name,
                              )
                            }
                          }}
                          className={[
                            'v-tactile flex w-full cursor-pointer flex-col gap-2 rounded-[var(--radius-input)] border p-3 text-left transition-colors',
                            active
                              ? 'border-[var(--accent-primary)] bg-[var(--surface-high)]'
                              : 'border-[var(--border-hairline)] bg-[var(--surface-container)] hover:bg-[var(--surface-high)]',
                          ].join(' ')}
                        >
                          <div className="flex items-center justify-between gap-2">
                            <div className="flex min-w-0 items-center gap-2">
                              {vis ? (
                                <CategoryBadge
                                  icon={vis.icon}
                                  iconSrc={vis.iconSrc}
                                  accentColor={slice.color}
                                  brandFill={vis.brandFill}
                                  tone={vis.tone}
                                  size="xs"
                                />
                              ) : (
                                <span
                                  className="h-3 w-3 shrink-0 rounded-full"
                                  style={{ backgroundColor: slice.color }}
                                />
                              )}
                              <span className="truncate text-xs font-bold text-[var(--text-primary)]">
                                {slice.name}
                              </span>
                            </div>
                            <span className="shrink-0 font-mono text-xs font-bold text-[var(--text-secondary)]">
                              {slice.sharePct.toFixed(1)}%
                            </span>
                          </div>

                          <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--surface-high)]">
                            <div
                              className="v-animate-bar-x h-full rounded-full"
                              style={{
                                width: `${Math.max(4, Math.round(slice.sharePct))}%`,
                                backgroundColor: slice.color,
                              }}
                            />
                          </div>

                          <div className="flex items-center justify-between text-[11px] text-[var(--text-muted)]">
                            <span>{slice.count} txns</span>
                            <MoneyText
                              amount={slice.amount}
                              currency={currency}
                              tone={focusTone}
                              size="compact"
                              showGlyph={false}
                            />
                          </div>
                        </button>
                      )
                    })}
                  </div>
                </div>
              </SurfaceCard>

              {/* Expandable Category & Subcategory Breakdown List — Full Width Below Category Mix */}
              <SurfaceCard
                variant="low"
                elevation="subtle"
                radius="platter"
                padding="comfortable"
                className="v-animate-enter space-y-3"
                style={{ animationDelay: '180ms' }}
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                      DETAILED BREAKDOWN
                    </span>
                    <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                      Categories &amp; Subcategories
                    </h2>
                  </div>
                  <span className="v-type-caption text-[var(--text-muted)]">
                    Click any category to expand subcategories
                  </span>
                </div>

                <SegmentedList>
                  {categoryBreakdown.map((cat, idx) => {
                    const isExpanded = expandedCategory === cat.name
                    const isHighlighted = activeSliceCategory === cat.name
                    const visual = resolveCategoryVisual(
                      cat.name,
                      focus === 'ALL' ? undefined : focus,
                      { iconName: cat.iconName, hexColor: cat.color },
                    )

                    return (
                      <SegmentedListItem
                        key={cat.name}
                        position={resolveListPosition(idx, categoryBreakdown.length)}
                        selected={isHighlighted || isExpanded}
                        onMouseEnter={() => setActiveSliceCategory(cat.name)}
                        onMouseLeave={() => setActiveSliceCategory(null)}
                        className="overflow-hidden"
                      >
                        <button
                          type="button"
                          aria-expanded={isExpanded}
                          onClick={() =>
                            setExpandedCategory((cur) => (cur === cat.name ? null : cat.name))
                          }
                          className="v-tactile flex w-full cursor-pointer items-center justify-between gap-3 border-0 bg-transparent px-4 py-3 text-left"
                        >
                          <div className="flex min-w-0 flex-1 items-center gap-3">
                            <CategoryBadge
                              icon={visual.icon}
                              iconSrc={visual.iconSrc}
                              accentColor={cat.color}
                              brandFill={visual.brandFill}
                              tone={visual.tone}
                              size="compact"
                            />
                            <div className="min-w-0 flex-1 space-y-1.5">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className="truncate text-[14px] font-bold text-[var(--text-primary)]">
                                  {cat.name}
                                </span>
                                <span className="v-type-caption text-[var(--text-muted)]">
                                  {cat.count} txns
                                  {cat.subcategories.length > 0 &&
                                    ` · ${cat.subcategories.length} sub`}
                                </span>
                              </div>
                              <div className="h-1.5 w-full overflow-hidden rounded-full bg-[var(--surface-high)]">
                                <div
                                  className="v-animate-bar-x h-full rounded-full"
                                  style={{
                                    width: `${Math.max(3, Math.round(cat.sharePct))}%`,
                                    backgroundColor: cat.color,
                                  }}
                                />
                              </div>
                            </div>
                          </div>

                          <div className="flex shrink-0 items-center gap-2.5 text-right">
                            <div>
                              <MoneyText
                                amount={cat.amount}
                                currency={currency}
                                tone={focusTone}
                                size="row"
                                showGlyph={false}
                              />
                              <span className="v-type-caption block font-mono text-[var(--text-muted)]">
                                {cat.sharePct.toFixed(1)}%
                              </span>
                            </div>
                            {isExpanded ? (
                              <ChevronDown className="h-4 w-4 text-[var(--text-muted)]" />
                            ) : (
                              <ChevronRight className="h-4 w-4 text-[var(--text-muted)]" />
                            )}
                          </div>
                        </button>

                        {isExpanded && (
                          <div className="border-t border-[var(--border-hairline)] bg-[var(--surface-low)] px-4 py-3 space-y-2.5">
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <span className="v-type-caption font-semibold text-[var(--text-secondary)]">
                                Subcategories inside {cat.name}
                              </span>
                              <button
                                type="button"
                                onClick={() =>
                                  onNavigate({ route: 'transactions', category: cat.name })
                                }
                                className="v-tactile inline-flex cursor-pointer items-center gap-1 rounded-full border-0 bg-[var(--surface-container)] px-2.5 py-1 text-[11px] font-semibold text-[var(--accent-primary)] hover:bg-[var(--surface-high)]"
                              >
                                View in Ledger
                                <ExternalLink className="h-3 w-3" aria-hidden="true" />
                              </button>
                            </div>

                            <div className="grid gap-2 md:grid-cols-2">
                              {cat.subcategories.map((sub) => {
                                const subVis = resolveSubcategoryChipVisual(
                                  sub.name,
                                  cat.name,
                                  sub.iconName,
                                  sub.hexColor ?? cat.color,
                                )
                                return (
                                  <div
                                    key={sub.name}
                                    className="flex items-center justify-between gap-3 rounded-[var(--radius-input)] bg-[var(--surface-container)] px-3 py-2"
                                  >
                                    <div className="flex min-w-0 flex-1 items-center gap-2.5">
                                      <CategoryBadge
                                        icon={subVis.icon}
                                        iconSrc={subVis.iconSrc}
                                        accentColor={subVis.hexColor ?? cat.color}
                                        brandFill={subVis.brandFill}
                                        tone={subVis.tone}
                                        size="xs"
                                      />
                                      <div className="min-w-0 flex-1">
                                        <div className="flex items-center justify-between gap-2">
                                          <span className="truncate text-xs font-semibold text-[var(--text-primary)]">
                                            {sub.name}
                                          </span>
                                          <span className="text-[11px] text-[var(--text-muted)]">
                                            {sub.count} txns
                                          </span>
                                        </div>
                                        <div className="mt-1 h-1 w-full overflow-hidden rounded-full bg-[var(--surface-high)]">
                                          <div
                                            className="v-animate-bar-x h-full rounded-full"
                                            style={{
                                              width: `${Math.max(4, Math.round(sub.sharePct))}%`,
                                              backgroundColor: cat.color,
                                            }}
                                          />
                                        </div>
                                      </div>
                                    </div>

                                    <div className="shrink-0 text-right">
                                      <MoneyText
                                        amount={sub.amount}
                                        currency={currency}
                                        tone={focusTone}
                                        size="compact"
                                        showGlyph={false}
                                      />
                                      <span className="block font-mono text-[10px] text-[var(--text-muted)]">
                                        {sub.sharePct.toFixed(0)}%
                                      </span>
                                    </div>
                                  </div>
                                )
                              })}
                            </div>
                          </div>
                        )}
                      </SegmentedListItem>
                    )
                  })}
                </SegmentedList>
              </SurfaceCard>
            </div>
          )}

          {/* Bottom Row: Top Merchants, Account Flows, Weekday Rhythm + Plans */}
          <div className="grid gap-[var(--space-comfortable)] lg:grid-cols-12">
            {/* Top Merchants */}
            <SurfaceCard
              variant="low"
              elevation="subtle"
              radius="platter"
              padding="comfortable"
              className="v-animate-enter space-y-3 lg:col-span-5"
              style={{ animationDelay: '220ms' }}
            >
              <div className="flex items-center justify-between gap-2">
                <div>
                  <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                    TOP MERCHANTS
                  </span>
                  <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                    Most Frequent Destinations
                  </h2>
                </div>
                <Store className="h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
              </div>

              {topMerchants.length === 0 ? (
                <p className="v-type-caption m-0 py-6 text-center text-[var(--text-muted)]">
                  No merchant data for this filter.
                </p>
              ) : (
                <SegmentedList>
                  {topMerchants.map((m, idx) => {
                    const vis = resolveCategoryVisual(m.category, m.txType, {
                      subcategory: m.subcategory,
                      merchantName: m.name,
                    })
                    const maxM = topMerchants[0].amount || 1
                    const pct = Math.max(4, Math.round((m.amount / maxM) * 100))
                    return (
                      <SegmentedListItem
                        key={m.name}
                        position={resolveListPosition(idx, topMerchants.length)}
                        className="px-3.5 py-2.5"
                      >
                        <div className="flex items-center justify-between gap-3">
                          <div className="flex min-w-0 flex-1 items-center gap-2.5">
                            <CategoryBadge
                              icon={vis.icon}
                              iconSrc={vis.iconSrc}
                              accentColor={vis.hexColor}
                              brandFill={vis.brandFill}
                              tone={vis.tone}
                              size="compact"
                            />
                            <div className="min-w-0 flex-1 space-y-1">
                              <div className="flex items-center justify-between gap-2">
                                <span className="truncate text-[13px] font-bold text-[var(--text-primary)]">
                                  {m.name}
                                </span>
                                <span className="shrink-0 text-[11px] text-[var(--text-muted)]">
                                  {m.count}×
                                </span>
                              </div>
                              <div className="h-1 w-full overflow-hidden rounded-full bg-[var(--surface-high)]">
                                <div
                                  className="v-animate-bar-x h-full rounded-full bg-[var(--accent-primary)]"
                                  style={{ width: `${pct}%` }}
                                />
                              </div>
                            </div>
                          </div>
                          <MoneyText
                            amount={m.amount}
                            currency={currency}
                            tone={mapTransactionTypeToTone(m.txType)}
                            size="compact"
                            showGlyph={false}
                          />
                        </div>
                      </SegmentedListItem>
                    )
                  })}
                </SegmentedList>
              )}
            </SurfaceCard>

            {/* Account & Card Cashflow */}
            <SurfaceCard
              variant="low"
              elevation="subtle"
              radius="platter"
              padding="comfortable"
              className="v-animate-enter space-y-3 lg:col-span-4"
              style={{ animationDelay: '260ms' }}
            >
              <div className="flex items-center justify-between gap-2">
                <div>
                  <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                    ACCOUNT FLOWS
                  </span>
                  <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                    Inflow &amp; Outflow by Bank
                  </h2>
                </div>
                <Landmark className="h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
              </div>

              {accountFlows.length === 0 ? (
                <p className="v-type-caption m-0 py-6 text-center text-[var(--text-muted)]">
                  No accounts linked yet.
                </p>
              ) : (
                <SegmentedList>
                  {accountFlows.map(({ account, inflow, outflow, count }, idx) => {
                    const bankVis = resolveBankVisual(account.bankName, {
                      isCreditCard: account.isCreditCard,
                      isWallet: account.isWallet,
                      iconName: account.iconName,
                      accountName: account.accountName,
                    })
                    return (
                      <SegmentedListItem
                        key={account.id}
                        position={resolveListPosition(idx, accountFlows.length)}
                      >
                        <button
                          type="button"
                          onClick={() =>
                            onNavigate({
                              route: 'account-detail',
                              targetType: 'account',
                              targetId: account.id,
                            })
                          }
                          className="v-tactile flex w-full cursor-pointer items-center justify-between gap-3 border-0 bg-transparent px-3.5 py-2.5 text-left"
                        >
                          <div className="flex min-w-0 items-center gap-2.5">
                            <CategoryBadge
                              icon={bankVis.icon}
                              iconSrc={bankVis.iconSrc}
                              accentColor={bankVis.brandColor}
                              brandFill={bankVis.brandFill}
                              tone={bankVis.tone}
                              size="compact"
                            />
                            <div className="min-w-0">
                              <span className="block truncate text-[13px] font-bold text-[var(--text-primary)]">
                                {account.accountName || account.bankName}
                              </span>
                              <span className="v-type-caption block text-[var(--text-muted)]">
                                {count} txns · •••• {account.accountLast4}
                              </span>
                            </div>
                          </div>

                          <div className="shrink-0 text-right space-y-0.5">
                            {inflow > 0 && (
                              <div>
                                <MoneyText
                                  amount={inflow}
                                  currency={account.currency || currency}
                                  tone="income"
                                  size="compact"
                                />
                              </div>
                            )}
                            <div>
                              <MoneyText
                                amount={outflow}
                                currency={account.currency || currency}
                                tone="expense"
                                size="compact"
                              />
                            </div>
                          </div>
                        </button>
                      </SegmentedListItem>
                    )
                  })}
                </SegmentedList>
              )}
            </SurfaceCard>

            {/* Weekday Rhythm + Budgets & Subscriptions Snapshot */}
            <div className="flex flex-col gap-[var(--space-comfortable)] lg:col-span-3">
              <SurfaceCard
                variant="low"
                elevation="subtle"
                radius="platter"
                padding="comfortable"
                className="v-animate-enter flex-1 space-y-3"
                style={{ animationDelay: '300ms' }}
              >
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                      WEEKDAY RHYTHM
                    </span>
                    <h2 className="v-type-title-card m-0 mt-0.5 text-[var(--text-primary)]">
                      Peak: {weekdayBars.peakLabel}
                    </h2>
                  </div>
                </div>

                <div
                  className="flex h-36 items-end justify-between gap-2 pt-3"
                  role="img"
                  aria-label="Spending distribution by day of week"
                >
                  {weekdayBars.items.map((w, idx) => {
                    const pct =
                      w.amount > 0 ? Math.max(8, Math.round((w.amount / weekdayBars.max) * 100)) : 4
                    const isPeak = w.label === weekdayBars.peakLabel && w.amount > 0
                    return (
                      <div key={w.label} className="flex flex-1 flex-col items-center gap-1.5">
                        <div className="flex h-24 w-full items-end">
                          <div
                            title={`${w.label}: ${Math.round(w.amount)} (${w.count} txns)`}
                            className={[
                              'v-animate-bar w-full rounded-t-[6px]',
                              isPeak
                                ? 'bg-[var(--accent-primary)]'
                                : 'bg-[color-mix(in_oklab,var(--accent-primary)_42%,var(--surface-high))]',
                            ].join(' ')}
                            style={{
                              height: `${pct}%`,
                              animationDelay: `${idx * 40}ms`,
                            }}
                          />
                        </div>
                        <span
                          className={[
                            'text-[11px] font-semibold',
                            isPeak ? 'text-[var(--accent-primary)]' : 'text-[var(--text-muted)]',
                          ].join(' ')}
                        >
                          {w.label}
                        </span>
                      </div>
                    )
                  })}
                </div>
              </SurfaceCard>

              <SurfaceCard
                variant="low"
                elevation="subtle"
                radius="platter"
                padding="comfortable"
                interactive
                role="button"
                tabIndex={0}
                onClick={() => onNavigate({ route: 'budgets' })}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' || e.key === ' ') {
                    e.preventDefault()
                    onNavigate({ route: 'budgets' })
                  }
                }}
                className="v-animate-enter space-y-2.5"
                style={{ animationDelay: '340ms' }}
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="v-type-keycap uppercase tracking-wider text-[var(--text-muted)]">
                    PLANS &amp; RECURRING
                  </span>
                  <ChevronRight className="h-4 w-4 text-[var(--text-muted)]" aria-hidden="true" />
                </div>

                <div className="grid grid-cols-2 gap-2.5">
                  <div className="rounded-[var(--radius-input)] bg-[var(--surface-container)] p-2.5">
                    <div className="flex items-center gap-1.5 text-[11px] text-[var(--text-muted)]">
                      <Receipt className="h-3.5 w-3.5" aria-hidden="true" />
                      Budgets
                    </div>
                    <p className="m-0 mt-1 text-sm font-bold text-[var(--text-primary)]">
                      {budgets.length} active
                    </p>
                    <span className="text-[11px] text-[var(--text-muted)]">
                      {activeBudgetsOver > 0 ? `${activeBudgetsOver} over` : 'On track'}
                    </span>
                  </div>

                  <div className="rounded-[var(--radius-input)] bg-[var(--surface-container)] p-2.5">
                    <div className="flex items-center gap-1.5 text-[11px] text-[var(--text-muted)]">
                      <Repeat className="h-3.5 w-3.5" aria-hidden="true" />
                      Recurring
                    </div>
                    <p className="m-0 mt-1 text-sm font-bold text-[var(--text-primary)]">
                      {activeSubs.length} plans
                    </p>
                    <MoneyText
                      amount={overview?.monthlySubscriptionTotal ?? '0'}
                      currency={currency}
                      tone="expense"
                      size="compact"
                      showGlyph={false}
                    />
                  </div>
                </div>
              </SurfaceCard>
            </div>
          </div>
        </>
      )}

      <TransactionEditorModal
        open={addTxOpen}
        onClose={() => setAddTxOpen(false)}
      />
    </div>
  )
}

function KpiPlatter({
  label,
  deltaPct,
  deltaInvertGood,
  footer,
  badge,
  delayMs = 0,
  children,
}: {
  label: string
  deltaPct?: number | null
  deltaInvertGood?: boolean
  footer: ReactNode
  badge?: ReactNode
  delayMs?: number
  children: ReactNode
}) {
  const showDelta = deltaPct !== null && deltaPct !== undefined && deltaPct !== 0
  const isPositiveChange = (deltaPct ?? 0) > 0
  const isGood = deltaInvertGood ? !isPositiveChange : isPositiveChange

  return (
    <SurfaceCard
      variant="low"
      elevation="subtle"
      radius="large"
      padding="standard"
      className="v-animate-enter space-y-2"
      style={{ animationDelay: `${delayMs}ms` }}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="v-type-caption font-semibold text-[var(--text-muted)]">{label}</span>
        {badge ??
          (showDelta && (
            <StatusPill
              icon={isPositiveChange ? ArrowUpRight : ArrowDownRight}
              label={`${isPositiveChange ? '+' : ''}${deltaPct}%`}
              tone={isGood ? 'mint' : 'coral'}
            />
          ))}
      </div>
      <div>{children}</div>
      <div className="v-type-caption text-[var(--text-muted)]">{footer}</div>
    </SurfaceCard>
  )
}
