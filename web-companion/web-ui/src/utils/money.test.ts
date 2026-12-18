import { describe, expect, it } from 'vitest'
import { formatMoneyParts, resolveCurrencySymbol } from './money'

describe('Money Formatting & Accessibility', () => {
  it('formats INR using Indian grouping and directional semantic glyphs', () => {
    const income = formatMoneyParts('85000', 'INR', 'income', false)
    expect(income.symbol).toBe('₹')
    expect(income.major).toBe('85,000')
    expect(income.minor).toBe('.00')
    expect(income.glyph).toBe('↑')
    expect(income.sign).toBe('+')
    expect(income.accessibleLabel).toBe('Income +₹85,000.00')

    const expense = formatMoneyParts('1240.5', 'INR', 'expense', false)
    expect(expense.glyph).toBe('↓')
    expect(expense.sign).toBe('-')
    expect(expense.major).toBe('1,240')
    expect(expense.minor).toBe('.50')
  })

  it('masks digits cleanly when privacy mask is enabled', () => {
    const masked = formatMoneyParts('142850.40', 'INR', 'neutral', true)
    expect(masked.major).toBe('••••••')
    expect(masked.minor).toBe('')
    expect(masked.accessibleLabel).toContain('hidden')
  })

  it('resolves common currency symbols and unknown codes gracefully', () => {
    expect(resolveCurrencySymbol('USD')).toBe('$')
    expect(resolveCurrencySymbol('EUR')).toBe('€')
    expect(resolveCurrencySymbol('CHF')).toBe('CHF')
  })
})
