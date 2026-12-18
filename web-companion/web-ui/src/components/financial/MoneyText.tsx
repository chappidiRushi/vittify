import type { FinancialTone } from '../../theme/tokens'
import { useVittifyTheme } from '../../theme/ThemeProvider'
import { FINANCIAL_TONE_META, formatMoneyParts } from '../../utils/money'

export interface MoneyTextProps {
  amount: string | number
  currency?: string
  tone?: FinancialTone
  size?: 'hero' | 'row' | 'compact'
  masked?: boolean
  showGlyph?: boolean
  className?: string
}

/**
 * Figma MoneyText: pairs semantic color with directional glyph, sign,
 * split currency/major/decimal typography, tabular-nums, and SR accessible label.
 */
export function MoneyText({
  amount,
  currency = 'INR',
  tone = 'neutral',
  size = 'row',
  masked: maskedOverride,
  showGlyph = true,
  className = '',
}: MoneyTextProps) {
  const { settings } = useVittifyTheme()
  const masked = maskedOverride ?? settings.privacyMask
  const meta = FINANCIAL_TONE_META[tone]
  const parts = formatMoneyParts(amount, currency, tone, masked)

  const toneColor = masked ? 'var(--text-muted)' : meta.colorVar
  const majorClass =
    size === 'hero'
      ? 'v-type-money-hero'
      : size === 'compact'
        ? 'font-mono font-bold tabular-nums text-[13px]'
        : 'v-type-money-row'
  const minorClass =
    size === 'hero'
      ? 'font-mono font-medium tabular-nums text-[0.72em]'
      : 'font-mono font-medium tabular-nums text-[0.78em]'
  const symbolClass =
    size === 'hero' ? 'font-sans font-medium text-[0.82em]' : 'font-sans font-medium text-[0.9em]'

  return (
    <span
      aria-label={parts.accessibleLabel}
      style={{ color: toneColor }}
      className={`inline-flex items-baseline gap-0.5 tabular-nums ${className}`}
    >
      {showGlyph && parts.glyph && !parts.sign && !masked && (
        <span aria-hidden="true" className="mr-0.5 font-sans text-[0.85em] font-bold">
          {parts.glyph}
        </span>
      )}
      {parts.sign && !masked && (
        <span aria-hidden="true" className="font-mono font-bold">
          {parts.sign}
        </span>
      )}
      <span aria-hidden="true" className={symbolClass}>
        {parts.symbol}
      </span>
      <span aria-hidden="true" className={majorClass}>
        {parts.major}
      </span>
      {parts.minor && !masked && (
        <span aria-hidden="true" className={`${minorClass} text-[var(--text-muted)]`}>
          {parts.minor}
        </span>
      )}
    </span>
  )
}
