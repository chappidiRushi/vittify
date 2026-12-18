interface KeycapHintProps {
  keys: string
  inverted?: boolean
  className?: string
}

/**
 * Figma KeycapHint (Mono/Keycap badge e.g. Ctrl+K, G H, N, Esc).
 */
export function KeycapHint({ keys, inverted = false, className = '' }: KeycapHintProps) {
  return (
    <kbd
      aria-hidden="true"
      className={[
        'v-keycap v-type-keycap inline-flex items-center justify-center rounded-[6px] px-1.5 py-0.5 leading-none select-none',
        inverted
          ? 'bg-[color-mix(in_oklab,var(--text-on-accent)_16%,transparent)] text-[var(--text-on-accent)]'
          : 'bg-[var(--surface-highest)] text-[var(--text-secondary)]',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      {keys}
    </kbd>
  )
}
