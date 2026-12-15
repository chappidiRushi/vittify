import { describe, expect, it } from 'vitest'
import {
  buildCssVariablesForConfig,
  pickAccessibleForeground,
  THEME_PRESET_LIST,
} from './tokens'

describe('Design System Tokens', () => {
  it('defines all 8 Figma theme presets with complete surfaces and financial roles', () => {
    expect(THEME_PRESET_LIST).toHaveLength(8)
    for (const preset of THEME_PRESET_LIST) {
      const vars = buildCssVariablesForConfig({
        themeId: preset.id,
        fontPairing: 'theme-default',
        density: 'comfortable',
      })
      expect(vars['--surface-canvas']).toBe(preset.palette.surface.canvas)
      expect(vars['--accent-primary']).toBe(preset.palette.accent.primary)
      expect(vars['--financial-income']).toBe(preset.palette.financial.income)
      expect(vars['--financial-expense']).toBe(preset.palette.financial.expense)
      expect(vars['--radius-platter']).toBe('28px')
      expect(vars['--space-segmented-gap']).toBe('3px')
    }
  })

  it('scales spacing and squircle radii for compact and spacious density presets', () => {
    const compact = buildCssVariablesForConfig({
      themeId: 'catppuccin-macchiato',
      fontPairing: 'sn-pro',
      density: 'compact',
    })
    const spacious = buildCssVariablesForConfig({
      themeId: 'catppuccin-macchiato',
      fontPairing: 'sn-pro',
      density: 'spacious',
    })
    expect(compact['--radius-platter']).toBe('23.8px')
    expect(spacious['--radius-platter']).toBe('30.8px')
    expect(compact['--space-segmented-gap']).toBe('3px')
  })

  it('computes high-contrast foreground when custom accent hue is applied', () => {
    expect(pickAccessibleForeground('#FFD60A')).toBe('#0B0B0F')
    expect(pickAccessibleForeground('#5E43D6')).toBe('#FFFFFF')

    const custom = buildCssVariablesForConfig({
      themeId: 'catppuccin-latte',
      fontPairing: 'inter',
      density: 'comfortable',
      customAccentHex: '#ffd60a',
    })
    expect(custom['--accent-primary']).toBe('#FFD60A')
    expect(custom['--text-on-accent']).toBe('#0B0B0F')
  })
})
