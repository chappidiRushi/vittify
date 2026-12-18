/**
 * Vittify Web Companion — Design System Tokens
 * Sourced directly from Vittify_Web_Companion_—_Design_System.fig.
 */

export type ThemeId =
  | 'catppuccin-macchiato'
  | 'catppuccin-latte'
  | 'amoled-black'
  | 'rose-pine'
  | 'rose-pine-dawn'
  | 'nordic-slate'
  | 'forest-mint'
  | 'high-contrast'

export type ColorSchemeMode = 'dark' | 'light'

export type FontPairingId =
  | 'theme-default'
  | 'sn-pro'
  | 'plus-jakarta-sans'
  | 'inter'
  | 'atkinson-hyperlegible'

export type DensityPresetId = 'compact' | 'comfortable' | 'spacious'

export type BadgeTone =
  | 'blue'
  | 'green'
  | 'purple'
  | 'orange'
  | 'cyan'
  | 'red'
  | 'pink'
  | 'yellow'
  | 'neutral'

export type FinancialTone =
  | 'income'
  | 'expense'
  | 'transfer'
  | 'investment'
  | 'credit'
  | 'neutral'

export type StatusTone = 'mint' | 'lavender' | 'coral' | 'amber' | 'teal' | 'neutral'

export interface ThemePalette {
  surface: {
    canvas: string
    low: string
    container: string
    high: string
    highest: string
  }
  text: {
    primary: string
    secondary: string
    muted: string
    onAccent: string
  }
  accent: {
    primary: string
    secondary: string
    hover: string
  }
  border: {
    hairline: string
    focusRing: string
  }
  financial: {
    income: string
    expense: string
    transfer: string
    investment: string
    credit: string
  }
}

export interface ThemePresetDefinition {
  id: ThemeId
  name: string
  shortName: string
  scheme: ColorSchemeMode
  subtitle: string
  contrastBadge: string
  defaultFontId: Exclude<FontPairingId, 'theme-default'>
  palette: ThemePalette
}

export const FONT_PAIRINGS: Record<
  Exclude<FontPairingId, 'theme-default'>,
  { id: Exclude<FontPairingId, 'theme-default'>; label: string; family: string; cssStack: string }
> = {
  'sn-pro': {
    id: 'sn-pro',
    label: 'SN Pro + JetBrains Mono',
    family: 'SN Pro',
    cssStack: "'SN Pro', system-ui, -apple-system, BlinkMacSystemFont, 'Segoe UI', sans-serif",
  },
  'plus-jakarta-sans': {
    id: 'plus-jakarta-sans',
    label: 'Plus Jakarta Sans + JetBrains Mono',
    family: 'Plus Jakarta Sans',
    cssStack: "'Plus Jakarta Sans', system-ui, -apple-system, sans-serif",
  },
  inter: {
    id: 'inter',
    label: 'Inter + JetBrains Mono',
    family: 'Inter',
    cssStack: "'Inter', system-ui, -apple-system, sans-serif",
  },
  'atkinson-hyperlegible': {
    id: 'atkinson-hyperlegible',
    label: 'Atkinson Hyperlegible + JetBrains Mono',
    family: 'Atkinson Hyperlegible',
    cssStack: "'Atkinson Hyperlegible', system-ui, -apple-system, sans-serif",
  },
}

export const MONO_FONT_STACK = "'JetBrains Mono', ui-monospace, SFMono-Regular, Menlo, monospace"

export const THEME_PRESETS: Record<ThemeId, ThemePresetDefinition> = {
  'catppuccin-macchiato': {
    id: 'catppuccin-macchiato',
    name: 'Catppuccin Macchiato',
    shortName: 'Macchiato',
    scheme: 'dark',
    subtitle: 'Default Dark',
    contrastBadge: '15.2:1 AAA',
    defaultFontId: 'sn-pro',
    palette: {
      surface: {
        canvas: '#0B0B0F',
        low: '#12121A',
        container: '#181824',
        high: '#222232',
        highest: '#2D2D42',
      },
      text: {
        primary: '#F4F4F8',
        secondary: '#B0B0C6',
        muted: '#9898B0',
        onAccent: '#0B0B0F',
      },
      accent: {
        primary: '#B79EFF',
        secondary: '#2DD4BF',
        hover: '#C6B2FF',
      },
      border: {
        hairline: 'rgba(255, 255, 255, 0.10)',
        focusRing: '#B79EFF',
      },
      financial: {
        income: '#34D399',
        expense: '#FF7A7A',
        transfer: '#B79EFF',
        investment: '#2DD4BF',
        credit: '#FBBF24',
      },
    },
  },
  'catppuccin-latte': {
    id: 'catppuccin-latte',
    name: 'Catppuccin Latte',
    shortName: 'Latte',
    scheme: 'light',
    subtitle: 'Porcelain Light',
    contrastBadge: '14.8:1 AAA',
    defaultFontId: 'sn-pro',
    palette: {
      surface: {
        canvas: '#F6F7FB',
        low: '#FFFFFF',
        container: '#EEF0F7',
        high: '#E3E6F0',
        highest: '#D5DAE8',
      },
      text: {
        primary: '#181826',
        secondary: '#4B4E68',
        muted: '#666A86',
        onAccent: '#FFFFFF',
      },
      accent: {
        primary: '#5E43D6',
        secondary: '#0F766E',
        hover: '#4E35BE',
      },
      border: {
        hairline: 'rgba(24, 24, 38, 0.10)',
        focusRing: '#5E43D6',
      },
      financial: {
        income: '#15803D',
        expense: '#C92A3E',
        transfer: '#6A1B9A',
        investment: '#0F766E',
        credit: '#B45309',
      },
    },
  },
  'amoled-black': {
    id: 'amoled-black',
    name: 'AMOLED Black',
    shortName: 'AMOLED',
    scheme: 'dark',
    subtitle: 'True Black',
    contrastBadge: '21.0:1 AAA',
    defaultFontId: 'sn-pro',
    palette: {
      surface: {
        canvas: '#000000',
        low: '#0A0A0E',
        container: '#121218',
        high: '#1C1C26',
        highest: '#262634',
      },
      text: {
        primary: '#FFFFFF',
        secondary: '#B8B8CE',
        muted: '#9494AE',
        onAccent: '#000000',
      },
      accent: {
        primary: '#B79EFF',
        secondary: '#2DD4BF',
        hover: '#C6B2FF',
      },
      border: {
        hairline: 'rgba(255, 255, 255, 0.12)',
        focusRing: '#B79EFF',
      },
      financial: {
        income: '#34D399',
        expense: '#FF7A7A',
        transfer: '#C4A7E7',
        investment: '#2DD4BF',
        credit: '#FBBF24',
      },
    },
  },
  'rose-pine': {
    id: 'rose-pine',
    name: 'Rosé Pine',
    shortName: 'Rosé Pine',
    scheme: 'dark',
    subtitle: 'Editorial Dark',
    contrastBadge: '12.6:1 AAA',
    defaultFontId: 'plus-jakarta-sans',
    palette: {
      surface: {
        canvas: '#191724',
        low: '#1F1D2E',
        container: '#26233A',
        high: '#312E47',
        highest: '#403D52',
      },
      text: {
        primary: '#E0DEF4',
        secondary: '#B8B4D4',
        muted: '#908CAA',
        onAccent: '#191724',
      },
      accent: {
        primary: '#C4A7E7',
        secondary: '#9CCFD8',
        hover: '#D2B9F0',
      },
      border: {
        hairline: 'rgba(224, 222, 244, 0.12)',
        focusRing: '#C4A7E7',
      },
      financial: {
        income: '#9CCFD8',
        expense: '#EB6F92',
        transfer: '#C4A7E7',
        investment: '#569F9F',
        credit: '#F6C177',
      },
    },
  },
  'rose-pine-dawn': {
    id: 'rose-pine-dawn',
    name: 'Rosé Pine Dawn',
    shortName: 'Dawn',
    scheme: 'light',
    subtitle: 'Warm Light',
    contrastBadge: '7.1:1 AAA',
    defaultFontId: 'plus-jakarta-sans',
    palette: {
      surface: {
        canvas: '#FAF4ED',
        low: '#FFFAF3',
        container: '#F2E9E1',
        high: '#EAE0D6',
        highest: '#DFD3C6',
      },
      text: {
        primary: '#575279',
        secondary: '#6E6A86',
        muted: '#797593',
        onAccent: '#FFFAF3',
      },
      accent: {
        primary: '#785CA0',
        secondary: '#286983',
        hover: '#664C8B',
      },
      border: {
        hairline: 'rgba(87, 82, 121, 0.12)',
        focusRing: '#785CA0',
      },
      financial: {
        income: '#286983',
        expense: '#B44365',
        transfer: '#785CA0',
        investment: '#2E7D6B',
        credit: '#B36B12',
      },
    },
  },
  'nordic-slate': {
    id: 'nordic-slate',
    name: 'Nordic Slate',
    shortName: 'Nordic',
    scheme: 'dark',
    subtitle: 'Minimal Dark',
    contrastBadge: '15.4:1 AAA',
    defaultFontId: 'inter',
    palette: {
      surface: {
        canvas: '#0F141B',
        low: '#161D27',
        container: '#1E2734',
        high: '#273242',
        highest: '#324054',
      },
      text: {
        primary: '#F1F5F9',
        secondary: '#CBD5E1',
        muted: '#94A3B8',
        onAccent: '#0F141B',
      },
      accent: {
        primary: '#7DD3FC',
        secondary: '#2DD4BF',
        hover: '#9CE0FE',
      },
      border: {
        hairline: 'rgba(241, 245, 249, 0.11)',
        focusRing: '#7DD3FC',
      },
      financial: {
        income: '#4ADE80',
        expense: '#FB7185',
        transfer: '#A78BFA',
        investment: '#2DD4BF',
        credit: '#FBBF24',
      },
    },
  },
  'forest-mint': {
    id: 'forest-mint',
    name: 'Forest Mint',
    shortName: 'Forest',
    scheme: 'light',
    subtitle: 'Calm Light',
    contrastBadge: '13.9:1 AAA',
    defaultFontId: 'inter',
    palette: {
      surface: {
        canvas: '#F3F8F5',
        low: '#FFFFFF',
        container: '#E7F0EA',
        high: '#D8E7DD',
        highest: '#C7DCD0',
      },
      text: {
        primary: '#112218',
        secondary: '#345241',
        muted: '#51715E',
        onAccent: '#FFFFFF',
      },
      accent: {
        primary: '#15803D',
        secondary: '#0F766E',
        hover: '#126932',
      },
      border: {
        hairline: 'rgba(17, 34, 24, 0.11)',
        focusRing: '#15803D',
      },
      financial: {
        income: '#15803D',
        expense: '#B91C1C',
        transfer: '#6D28D9',
        investment: '#0F766E',
        credit: '#B45309',
      },
    },
  },
  'high-contrast': {
    id: 'high-contrast',
    name: 'High Contrast',
    shortName: 'WCAG AAA',
    scheme: 'dark',
    subtitle: 'Maximum Contrast',
    contrastBadge: '21.0:1 AAA',
    defaultFontId: 'atkinson-hyperlegible',
    palette: {
      surface: {
        canvas: '#000000',
        low: '#0D0D0D',
        container: '#171717',
        high: '#262626',
        highest: '#363636',
      },
      text: {
        primary: '#FFFFFF',
        secondary: '#F3F4F6',
        muted: '#D1D5DB',
        onAccent: '#000000',
      },
      accent: {
        primary: '#FFD60A',
        secondary: '#5CE1E6',
        hover: '#FFE142',
      },
      border: {
        hairline: 'rgba(255, 255, 255, 0.28)',
        focusRing: '#FFD60A',
      },
      financial: {
        income: '#5CE1E6',
        expense: '#FF758F',
        transfer: '#D8B4FE',
        investment: '#6EE7B7',
        credit: '#FCD34D',
      },
    },
  },
}

export const THEME_PRESET_LIST: ThemePresetDefinition[] = Object.values(THEME_PRESETS)

export const DENSITY_PRESETS: Record<
  DensityPresetId,
  { id: DensityPresetId; label: string; description: string; spacingScale: number; radiusScale: number }
> = {
  compact: {
    id: 'compact',
    label: 'Compact',
    description: 'Tighter padding (0.85x) & sharper squircles (0.85x)',
    spacingScale: 0.85,
    radiusScale: 0.85,
  },
  comfortable: {
    id: 'comfortable',
    label: 'Comfortable',
    description: '28px platter radii · 1.0x spacing (Figma Default)',
    spacingScale: 1,
    radiusScale: 1,
  },
  spacious: {
    id: 'spacious',
    label: 'Spacious',
    description: 'Airier cards (1.15x spacing) & softer corners (1.1x)',
    spacingScale: 1.15,
    radiusScale: 1.1,
  },
}

export const BADGE_TONE_TOKENS: Record<
  BadgeTone,
  { darkBg: string; darkFg: string; lightBg: string; lightFg: string }
> = {
  blue: { darkBg: '#002C89', darkFg: '#7DC4E4', lightBg: '#DBEAFE', lightFg: '#1D4ED8' },
  green: { darkBg: '#03512C', darkFg: '#34D399', lightBg: '#DCFCE7', lightFg: '#15803D' },
  purple: { darkBg: '#3C3249', darkFg: '#B79EFF', lightBg: '#EDE9FE', lightFg: '#5E43D6' },
  orange: { darkBg: '#723504', darkFg: '#FBBF24', lightBg: '#FFEDD5', lightFg: '#B45309' },
  cyan: { darkBg: '#003F56', darkFg: '#2DD4BF', lightBg: '#CCFBF1', lightFg: '#0F766E' },
  red: { darkBg: '#8A0050', darkFg: '#FF7A7A', lightBg: '#FFE4E6', lightFg: '#C92A3E' },
  pink: { darkBg: '#3F001A', darkFg: '#F472B6', lightBg: '#FCE7F3', lightFg: '#BE185D' },
  yellow: { darkBg: '#674003', darkFg: '#FACC15', lightBg: '#FEF9C3', lightFg: '#A16207' },
  neutral: { darkBg: '#2D2D42', darkFg: '#B0B0C6', lightBg: '#E3E6F0', lightFg: '#4B4E68' },
}

export const SPACING_BASE_PX = {
  none: 0,
  segmentedGap: 3,
  micro: 4,
  tight: 8,
  compact: 12,
  standard: 16,
  comfortable: 20,
  section: 24,
  expressive: 28,
  hero: 32,
  huge: 48,
} as const

export const RADII_BASE_PX = {
  xs: 4,
  small: 8,
  badge: 14,
  input: 16,
  button: 18,
  large: 24,
  platter: 28,
  sheet: 32,
  pill: 9999,
} as const

export const SIZES_PX = {
  minTouch: 48,
  btnCompact: 40,
  btnMedium: 48,
  inputHeight: 52,
  badge: 44,
  railCollapsed: 76,
  railExpanded: 240,
} as const

const HEX_COLOR_RE = /^#([0-9a-fA-F]{6})$/

export function isValidHexColor(value: string | null | undefined): value is string {
  return typeof value === 'string' && HEX_COLOR_RE.test(value.trim())
}

function relativeLuminance(hex: string): number {
  const clean = hex.replace('#', '')
  const channels = [0, 2, 4].map((idx) => {
    const srgb = parseInt(clean.slice(idx, idx + 2), 16) / 255
    return srgb <= 0.03928 ? srgb / 12.92 : ((srgb + 0.055) / 1.055) ** 2.4
  })
  return 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2]
}

export function pickAccessibleForeground(bgHex: string): '#0B0B0F' | '#FFFFFF' {
  const lumBg = relativeLuminance(bgHex)
  const contrastDark = (lumBg + 0.05) / (relativeLuminance('#0B0B0F') + 0.05)
  const contrastLight = (relativeLuminance('#FFFFFF') + 0.05) / (lumBg + 0.05)
  return contrastDark >= contrastLight ? '#0B0B0F' : '#FFFFFF'
}

export function buildCssVariablesForConfig(options: {
  themeId: ThemeId
  fontPairing: FontPairingId
  density: DensityPresetId
  customAccentHex?: string | null
}): Record<string, string> {
  const preset = THEME_PRESETS[options.themeId] ?? THEME_PRESETS['catppuccin-macchiato']
  const density = DENSITY_PRESETS[options.density] ?? DENSITY_PRESETS.comfortable
  const resolvedFontId =
    options.fontPairing === 'theme-default' ? preset.defaultFontId : options.fontPairing
  const fontMeta = FONT_PAIRINGS[resolvedFontId]

  const hasCustomAccent = isValidHexColor(options.customAccentHex)
  const primaryAccent = hasCustomAccent ? options.customAccentHex!.toUpperCase() : preset.palette.accent.primary
  const onAccent = hasCustomAccent
    ? pickAccessibleForeground(primaryAccent)
    : preset.palette.text.onAccent
  const focusRing = hasCustomAccent ? primaryAccent : preset.palette.border.focusRing
  const accentHover = hasCustomAccent
    ? `color-mix(in oklab, ${primaryAccent} 88%, ${preset.scheme === 'dark' ? '#FFFFFF' : '#000000'})`
    : preset.palette.accent.hover

  const px = (base: number, scale: number) => `${Math.round(base * scale * 10) / 10}px`
  const badgeVars: Record<string, string> = {}
  for (const [tone, pair] of Object.entries(BADGE_TONE_TOKENS)) {
    badgeVars[`--badge-${tone}-bg`] = preset.scheme === 'dark' ? pair.darkBg : pair.lightBg
    badgeVars[`--badge-${tone}-fg`] = preset.scheme === 'dark' ? pair.darkFg : pair.lightFg
  }

  return {
    // Core Surfaces
    '--surface-canvas': preset.palette.surface.canvas,
    '--surface-low': preset.palette.surface.low,
    '--surface-container': preset.palette.surface.container,
    '--surface-high': preset.palette.surface.high,
    '--surface-highest': preset.palette.surface.highest,

    // Text
    '--text-primary': preset.palette.text.primary,
    '--text-secondary': preset.palette.text.secondary,
    '--text-muted': preset.palette.text.muted,
    '--text-on-accent': onAccent,

    // Accents & Borders
    '--accent-primary': primaryAccent,
    '--accent-primary-hover': accentHover,
    '--accent-secondary': preset.palette.accent.secondary,
    '--border-hairline': preset.palette.border.hairline,
    '--border-focus-ring': focusRing,
    '--divider-subtle': preset.palette.border.hairline,

    // Financial Roles
    '--financial-income': preset.palette.financial.income,
    '--financial-expense': preset.palette.financial.expense,
    '--financial-transfer': preset.palette.financial.transfer,
    '--financial-investment': preset.palette.financial.investment,
    '--financial-credit': preset.palette.financial.credit,

    // Legacy / Compatibility Accent Aliases
    '--accent-lavender': primaryAccent,
    '--accent-mint': preset.palette.financial.income,
    '--accent-coral': preset.palette.financial.expense,
    '--accent-amber': preset.palette.financial.credit,
    '--accent-teal': preset.palette.financial.investment,

    // Typography
    '--font-sans': fontMeta.cssStack,
    '--font-mono': MONO_FONT_STACK,

    // Spacing Tokens
    '--space-none': '0px',
    '--space-segmented-gap': `${SPACING_BASE_PX.segmentedGap}px`,
    '--space-micro': px(SPACING_BASE_PX.micro, density.spacingScale),
    '--space-tight': px(SPACING_BASE_PX.tight, density.spacingScale),
    '--space-compact': px(SPACING_BASE_PX.compact, density.spacingScale),
    '--space-standard': px(SPACING_BASE_PX.standard, density.spacingScale),
    '--space-comfortable': px(SPACING_BASE_PX.comfortable, density.spacingScale),
    '--space-section': px(SPACING_BASE_PX.section, density.spacingScale),
    '--space-expressive': px(SPACING_BASE_PX.expressive, density.spacingScale),
    '--space-hero': px(SPACING_BASE_PX.hero, density.spacingScale),
    '--space-huge': px(SPACING_BASE_PX.huge, density.spacingScale),

    // Radius Tokens
    '--radius-xs': px(RADII_BASE_PX.xs, density.radiusScale),
    '--radius-small': px(RADII_BASE_PX.small, density.radiusScale),
    '--radius-badge': px(RADII_BASE_PX.badge, density.radiusScale),
    '--radius-input': px(RADII_BASE_PX.input, density.radiusScale),
    '--radius-button': px(RADII_BASE_PX.button, density.radiusScale),
    '--radius-large': px(RADII_BASE_PX.large, density.radiusScale),
    '--radius-platter': px(RADII_BASE_PX.platter, density.radiusScale),
    '--radius-sheet': px(RADII_BASE_PX.sheet, density.radiusScale),
    '--radius-pill': `${RADII_BASE_PX.pill}px`,

    // Sizes
    '--size-min-touch': `${SIZES_PX.minTouch}px`,
    '--size-btn-compact': `${SIZES_PX.btnCompact}px`,
    '--size-btn-medium': `${SIZES_PX.btnMedium}px`,
    '--size-input-height': `${SIZES_PX.inputHeight}px`,
    '--size-badge': `${SIZES_PX.badge}px`,
    '--size-rail-collapsed': `${SIZES_PX.railCollapsed}px`,
    '--size-rail-expanded': `${SIZES_PX.railExpanded}px`,

    // Elevation & Glow
    '--shadow-subtle':
      preset.scheme === 'dark'
        ? '0 2px 6px rgba(0, 0, 0, 0.24)'
        : '0 2px 8px rgba(15, 23, 42, 0.06)',
    '--shadow-standard':
      preset.scheme === 'dark'
        ? '0 6px 18px rgba(0, 0, 0, 0.34)'
        : '0 6px 20px rgba(15, 23, 42, 0.08)',
    '--shadow-modal':
      preset.scheme === 'dark'
        ? '0 18px 44px -4px rgba(0, 0, 0, 0.56)'
        : '0 18px 44px -4px rgba(15, 23, 42, 0.16)',
    '--glow-live-ws': `0 0 12px 1px color-mix(in oklab, ${preset.palette.financial.income} 28%, transparent)`,

    // Scrollbars
    '--scrollbar-track': preset.palette.surface.low,
    '--scrollbar-thumb': preset.palette.surface.highest,

    // PrimeReact 10.9.9 Variable Bridge
    '--surface-ground': preset.palette.surface.canvas,
    '--surface-section': preset.palette.surface.low,
    '--surface-card': preset.palette.surface.low,
    '--surface-overlay': preset.palette.surface.container,
    '--surface-border': preset.palette.border.hairline,
    '--surface-hover': preset.palette.surface.high,
    '--text-color': preset.palette.text.primary,
    '--text-color-secondary': preset.palette.text.secondary,
    '--primary-color': primaryAccent,
    '--primary-color-text': onAccent,
    '--highlight-bg': `color-mix(in oklab, ${primaryAccent} 16%, transparent)`,
    '--highlight-text-color': primaryAccent,
    '--focus-ring': `0 0 0 3px ${focusRing}`,

    ...badgeVars,
  }
}
