import type { FinancialTone } from '../theme/tokens'

export interface FinancialToneMeta {
  tone: FinancialTone
  label: string
  glyph: string
  sign: '' | '+' | '-'
  colorVar: string
  textColorFallbackVar: string
}

export const FINANCIAL_TONE_META: Record<FinancialTone, FinancialToneMeta> = {
  income: {
    tone: 'income',
    label: 'Income',
    glyph: '↑',
    sign: '+',
    colorVar: 'var(--financial-income)',
    textColorFallbackVar: 'var(--financial-income)',
  },
  expense: {
    tone: 'expense',
    label: 'Expense',
    glyph: '↓',
    sign: '-',
    colorVar: 'var(--financial-expense)',
    textColorFallbackVar: 'var(--financial-expense)',
  },
  transfer: {
    tone: 'transfer',
    label: 'Transfer',
    glyph: '⇄',
    sign: '',
    colorVar: 'var(--financial-transfer)',
    textColorFallbackVar: 'var(--financial-transfer)',
  },
  investment: {
    tone: 'investment',
    label: 'Investment',
    glyph: '↗',
    sign: '',
    colorVar: 'var(--financial-investment)',
    textColorFallbackVar: 'var(--financial-investment)',
  },
  credit: {
    tone: 'credit',
    label: 'Credit Card',
    glyph: '◈',
    sign: '',
    colorVar: 'var(--financial-credit)',
    textColorFallbackVar: 'var(--financial-credit)',
  },
  neutral: {
    tone: 'neutral',
    label: 'Balance',
    glyph: '',
    sign: '',
    colorVar: 'var(--text-primary)',
    textColorFallbackVar: 'var(--text-primary)',
  },
}

const CURRENCY_SYMBOLS: Record<string, string> = {
  INR: '₹',
  USD: '$',
  EUR: '€',
  GBP: '£',
  AED: 'د.إ',
  JPY: '¥',
  AUD: 'A$',
  CAD: 'C$',
  SGD: 'S$',
  NPR: 'रू',
  THB: '฿',
}

export function resolveCurrencySymbol(currencyCode = 'INR'): string {
  const upper = currencyCode.trim().toUpperCase()
  return CURRENCY_SYMBOLS[upper] ?? upper
}

export interface FormattedMoneyParts {
  symbol: string
  major: string
  minor: string
  glyph: string
  sign: '' | '+' | '-'
  accessibleLabel: string
}

/**
 * Formats decimal string or finite number into currency symbol, grouped major integer,
 * and 2-digit fractional parts while keeping semantic sign & directional glyph.
 */
export function formatMoneyParts(
  amount: string | number,
  currencyCode = 'INR',
  tone: FinancialTone = 'neutral',
  masked = false,
): FormattedMoneyParts {
  const meta = FINANCIAL_TONE_META[tone]
  const symbol = resolveCurrencySymbol(currencyCode)

  if (masked) {
    return {
      symbol,
      major: '••••••',
      minor: '',
      glyph: '',
      sign: '',
      accessibleLabel: `${meta.label} hidden while privacy mask is active`,
    }
  }

  const numeric = typeof amount === 'number' ? amount : Number(String(amount).replace(/,/g, '').trim())
  const safeAbs = Number.isFinite(numeric) ? Math.abs(numeric) : 0
  const isInr = currencyCode.trim().toUpperCase() === 'INR'
  const locale = isInr ? 'en-IN' : 'en-US'

  const formatted = new Intl.NumberFormat(locale, {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(safeAbs)

  const dotIdx = formatted.lastIndexOf('.')
  const major = dotIdx >= 0 ? formatted.slice(0, dotIdx) : formatted
  const minor = dotIdx >= 0 ? formatted.slice(dotIdx) : '.00'

  const sign =
    tone === 'neutral' && Number.isFinite(numeric) && numeric < 0
      ? '-'
      : meta.sign

  const readablePrefix = meta.tone === 'neutral' ? '' : `${meta.label} `
  const accessibleLabel = `${readablePrefix}${sign}${symbol}${major}${minor}`.trim()

  return {
    symbol,
    major,
    minor,
    glyph: meta.glyph,
    sign,
    accessibleLabel,
  }
}
