import { useId } from 'react'

interface VittifyMarkProps {
  size?: number
  className?: string
  title?: string
}

/**
 * Brand/VittifyMark matching Figma 4:5 (coral squircle + crisp Rupee emblem).
 */
export function VittifyMark({ size = 36, className = '', title }: VittifyMarkProps) {
  const gradId = useId()
  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 64 64"
      fill="none"
      className={`shrink-0 ${className}`}
      role={title ? 'img' : undefined}
      aria-label={title}
      aria-hidden={title ? undefined : true}
    >
      {title && <title>{title}</title>}
      <defs>
        <linearGradient id={gradId} x1="0" y1="0" x2="64" y2="64" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#FF6B50" />
          <stop offset="100%" stopColor="#E04828" />
        </linearGradient>
      </defs>
      <rect width="64" height="64" rx="20" fill={`url(#${gradId})`} />
      <path d="M 22 18 L 42 18" stroke="#FFFFFF" strokeWidth="4.5" strokeLinecap="round" />
      <path d="M 22 26 L 42 26" stroke="#FFFFFF" strokeWidth="4.5" strokeLinecap="round" />
      <path
        d="M 27 18 L 27 26 C 38 26 38 36 27 36"
        stroke="#FFFFFF"
        strokeWidth="4.5"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
      <path d="M 27 36 L 40 48" stroke="#FFFFFF" strokeWidth="4.5" strokeLinecap="round" />
    </svg>
  )
}
