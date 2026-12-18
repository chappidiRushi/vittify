import { useState } from 'react'
import type { LucideIcon } from 'lucide-react'
import type { BadgeTone } from '../../theme/tokens'

interface CategoryBadgeProps {
  icon: LucideIcon
  iconSrc?: string | null
  accentColor?: string | null
  brandFill?: boolean
  tone?: BadgeTone
  size?: 'xs' | 'compact' | 'default' | 'lg'
  className?: string
}

const SIZE_CLASSES: Record<NonNullable<CategoryBadgeProps['size']>, string> = {
  xs: 'h-6 w-6 rounded-[7px]',
  compact: 'h-[38px] w-[38px] rounded-[12px]',
  default: 'h-[var(--size-badge)] w-[var(--size-badge)] rounded-[var(--radius-badge)]',
  lg: 'h-12 w-12 rounded-[16px]',
}

const ICON_CLASSES: Record<NonNullable<CategoryBadgeProps['size']>, string> = {
  xs: 'h-3.5 w-3.5',
  compact: 'h-[18px] w-[18px]',
  default: 'h-5 w-5',
  lg: 'h-6 w-6',
}

/**
 * Unified Category / Subcategory / Bank badge matching Android's VittifyCategoryBadge:
 * renders crisp Android artwork when iconSrc resolves, with tinted Lucide fallback.
 */
export function CategoryBadge({
  icon: Icon,
  iconSrc,
  accentColor,
  brandFill = false,
  tone = 'neutral',
  size = 'default',
  className = '',
}: CategoryBadgeProps) {
  const [imgFailed, setImgFailed] = useState(false)
  const showImg = Boolean(iconSrc) && !imgFailed

  const validHex = accentColor && /^#[0-9a-fA-F]{6}$/.test(accentColor.trim())
    ? accentColor.trim()
    : null

  const bgStyle = showImg && brandFill
    ? '#FFFFFF'
    : validHex
      ? `color-mix(in oklab, ${validHex} 18%, var(--surface-high))`
      : `var(--badge-${tone}-bg)`

  const fgStyle = validHex ?? `var(--badge-${tone}-fg)`

  return (
    <span
      aria-hidden="true"
      style={{
        backgroundColor: bgStyle,
        color: fgStyle,
      }}
      className={`v-squircle inline-flex shrink-0 items-center justify-center overflow-hidden ${SIZE_CLASSES[size]} ${className}`}
    >
      {showImg && iconSrc ? (
        <img
          src={iconSrc}
          alt=""
          loading="lazy"
          onError={() => setImgFailed(true)}
          className={
            brandFill
              ? 'h-full w-full object-cover'
              : 'h-[72%] w-[72%] object-contain'
          }
        />
      ) : (
        <Icon className={ICON_CLASSES[size]} />
      )}
    </span>
  )
}
