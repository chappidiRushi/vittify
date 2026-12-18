# Vittify Web Companion (`web-ui`) — Engineering & Design Guide

**Vittify Web Companion** is the local Wi-Fi, end-to-end encrypted React workspace served directly from the user's Android phone (`http://<phone-ip>:<port>`). It brings Vittify's **Material 3 Expressive** warmth and a high-craft **Command Deck** desktop workflow together in one modular, 100% flexible web architecture.

> **Design System Source of Truth (Figma):** `Vittify Web Companion — Design System` (`fileKey: xYQ34oi6nKtKfDtJPHgH8W`)

---

## 1. Product Aesthetic & UI Law

- **Anti-Generic Bento + Command Deck Blend:** Crisp, tactile squircle surfaces (`24px–28px` platters, `16px–18px` inputs/buttons), `0.5px–1px` subtle hairlines, tonal elevation (`canvas → low → container → high → highest`), oversized `tabular-nums` currency figures, and unobtrusive keycap hints (`Ctrl+K`, `G H`, `N`).
- **Tonal Surfaces Over Heavy Blur:** Never apply `backdrop-filter: blur()` or expensive offscreen blur passes to cards, scrolling lists, or tables. Rely on crisp solid tonal surfaces and clean hairlines.
- **Financial Clarity First:** Every monetary figure pairs semantic color with directional glyphs (`↑` Income, `↓` Expense, `⇄` Transfer, `↗` Investment, `◷` Credit), explicit signs, and `tabular-nums` alignment.
- **No Unsolicited Decorative Noise:** Expressiveness highlights hierarchy, selection, live sync, or feedback—surrounded by calm surfaces.

---

## 2. Tech Stack & Browser Security Boundaries

- **Core Stack:** React 19, TypeScript, Vite, Tailwind CSS v4, **PrimeReact `10.9.9`** (strictly MIT-licensed — **never** upgrade to v11 which introduces `@primeui/license-manager`), TanStack Query, `lucide-react`.
- **LAN HTTP Crypto (`@noble/*`):** Because the phone serves the SPA over `http://<phone-ip>:<port>` (not a secure HTTPS context), `window.crypto.subtle` is unavailable in browsers. All E2EE cryptography (ECDH P-256, PBKDF2-HMAC-SHA256, HKDF-SHA256, AES-256-GCM) **must** use `@noble/curves`, `@noble/hashes`, and `@noble/ciphers`.
- **In-Memory Session Security:** Keep pairing secrets, ECDH session keys, and `sessionId` strictly in React memory (`CompanionProvider`). Never write credentials or unencrypted financial data to `localStorage` or `IndexedDB`.
- **Precision Types:** Keep `BigDecimal` amounts as decimal strings in JSON envelopes and display with `MoneyText`; store timestamps as ISO-8601 strings (`updatedAtIso`).
- **Asset Bundling:** `npm run build` compiles static assets directly into `web-companion/src/main/assets/web/` so Android builds require no Node toolchain.

---

## 3. Two-Tier Settings & Theme Sync Architecture

Settings in Vittify Web are strictly split into **Phone-Synced App Preferences** and **Web-Saved Companion Settings** (persisted on the Android phone and fetched immediately upon browser login/handshake):

### A. App-Inherited / Phone-Synced Settings (Reused from Android)
- **`syncPhoneTheme` (Default: `true`):**
  - When **ON**, the Web Companion automatically inherits **only `Mode` (Light / Dark / AMOLED) + `Accent Color`** from Android's `UserPreferencesRepository`, updating live over WebSocket when changed on the phone.
  - Web density, font family, and layout scales remain independently customizable even when theme sync is active.
- **Reused App Data & Preferences:** Primary currency, categories & subcategories, bank accounts, debit/credit cards, transactions, budgets, subscriptions, and couple view filter.

### B. Web-Only Settings (Stored on Phone, Fetched on Browser Login)
Web-specific preferences are stored on the phone behind `WebCompanionGateway` and fetched on session verification so any desktop browser logging in restores the user's workspace seamlessly:
- `syncPhoneTheme`: `boolean` (default `true`)
- `webThemePreset`: `'catppuccin-macchiato' | 'catppuccin-latte' | 'amoled' | 'rose-pine' | 'rose-pine-dawn' | 'nordic-slate' | 'forest-mint' | 'high-contrast' | 'dynamic'`
- `dynamicSeedColor`: `string | null` (custom user-picked seed color for future Dynamic Theme builder)
- `fontPreset`: `'theme-default' | 'sn-pro' | 'plus-jakarta' | 'inter' | 'atkinson-hyperlegible'` (paired per theme by default, overridable by user)
- `density`: `'comfortable' | 'compact'`
- `cornerRadiusScale`, `paddingScale`, `shadowScale`: `number` (default `1.0`)
- `navRailCollapsed`: `boolean`
- `privacyMasked`: `boolean`
- `idleLockMinutes`: `number`
- `customShortcuts`: pinned 1-click transaction templates / quick activities

---

## 4. Design Tokens, Themes & Typography

All styling resolves through semantic CSS custom properties bound to the active `[data-theme]` & `[data-font]` root attributes:

### Surface & Semantic Variables
- **Surfaces:** `--surface-canvas`, `--surface-low`, `--surface-container`, `--surface-high`, `--surface-highest`, `--divider-subtle`
- **Text:** `--text-primary`, `--text-secondary`, `--text-muted`, `--primary-color-text`
- **Accents & Focus:** `--accent-primary`, `--accent-teal`, `--accent-lavender`, `--accent-mint`, `--accent-coral`, `--accent-amber`, `--focus-ring`
- **Financial Roles:** `--financial-income`, `--financial-expense`, `--financial-transfer`, `--financial-investment`, `--financial-credit`
- **Radii & Spacing:** `--radius-xs (4px)`, `--radius-small (8px)`, `--radius-badge (14px)`, `--radius-input (16px)`, `--radius-button (18px)`, `--radius-large (24px)`, `--radius-platter (28px)`, `--radius-sheet (32px)`, `--radius-pill (9999px)`; `--space-segmented-gap (3px)` + `4px` base scale (`4..48px`).

### Built-In Themes & Font Pairings (AA/AAA Contrast Verified)
| Theme | Mode | Default Sans | Contrast Target |
| :--- | :--- | :--- | :--- |
| **Catppuccin Macchiato** | Dark (Default) | `SN Pro` | WCAG AAA (`> 14:1`) |
| **Catppuccin Latte** | Light (Porcelain) | `SN Pro` | WCAG AAA (`> 14:1`) |
| **AMOLED Black** | True Black (`#000`) | `SN Pro` | WCAG AAA (`21:1`) |
| **Rosé Pine** | Editorial Dark | `Plus Jakarta Sans` | WCAG AAA (`> 12:1`) |
| **Rosé Pine Dawn** | Warm Light | `Plus Jakarta Sans` | WCAG AAA (`> 7:1`) |
| **Nordic Slate** | Minimal Dark | `Inter` | WCAG AAA (`> 15:1`) |
| **Forest Mint** | Calm Light | `Inter` | WCAG AAA (`> 13:1`) |
| **High Contrast** | Accessibility AAA | `Atkinson Hyperlegible` | WCAG AAA (`21:1`) |

- **Numeric Typography:** `JetBrains Mono` with `font-variant-numeric: tabular-nums` for amounts, balances, and keycaps. **Important:** Always render currency symbols (`₹`, `€`, etc.) in `--font-sans` (`SN Pro` / UI font) so symbols never break when a monospace font lacks a currency glyph.

---

## 5. Modular Component Library (`src/components/`)

Build every screen from shared primitives mapped 1:1 with Figma and PrimeReact `10.9.9`:
- **Foundation & Layout:** `AppShell` (`NavigationRail` 240px/76px, `TopHeaderBar`, `MobileBottomBar`), `SurfaceCard`, `SegmentedList` (`3px` gaps, `listTop`/`listMiddle`/`listBottom`/`listSingle`), `StateView` (`Empty`, `Error`, `Lockout`).
- **Inputs & Controls:** `FormField`, `Button` (48px min height, Primary/Tonal/Outlined/Destructive), `SelectionControls` (44px+ hit-area Checkbox & Switch), `KeycapHint`.
- **Financial & Iconography:** `MoneyText` (lighter symbol + bold tabular digits + muted minor decimals + privacy mask `••••••`), `StatusPill`, `CategoryBadge` (44px tonal squircle across 9 Vittify badge tones + Lucide/brand icons), `VittifyMark`.
- **DataTable & Bulk CRUD:**
  - PrimeReact `DataTable` with multi-select checkboxes and `TransactionRow` states (`Default`, `Hover`, `Selected`, `LiveWsPulse`, `Skeleton`).
  - Floating **`BulkActionBar`** with count + `Bulk Edit` (opens **Bulk Edit Modal** to batch-edit Category, Account, Type, Notes across selected rows), `Delete`, and `Esc` clear.
  - Quick single-row inline edit (`Enter` saves, `Esc` cancels) alongside full Create/Edit `Dialog` modals.
- **Overlays & Search:** `CommandPalette` (`Ctrl/Cmd+K` Global Search across Transactions, Accounts, Cards, Shortcuts, Navigation, Quick Actions), `ShortcutsCheatsheetModal` (`Shift+?`), `UndoToast`.

---

## 6. Responsive Layout & Page Inventory

- **Breakpoints:**
  - **Desktop (`>= 1024px`, 1440px reference):** Expanded `240px` Navigation Rail + `TopHeaderBar` + multi-column Bento grid.
  - **Tablet (`768px–1023px`, 840px reference):** Collapsed `76px` Navigation Rail + `TopHeaderBar`.
  - **Mobile (`< 768px`, 390px reference):** Single-column cards + floating `MobileBottomBar` (`48px` hit targets + Quick Add FAB).
- **Planned & Core Pages:** Pairing/Auth (same-origin `http://<phone-ip>:<port>` — asks only for **Password** + **Remember this browser**; theme sync controls live in Settings), Home Dashboard (Quick Add NLP, Net Worth + sparkline, 7-day Spend Pulse, Accounts & Cards strip, Recent Transactions, Budgets & Subscriptions, Shortcuts strip), Transactions (`DataTable`), Accounts & Cards CRUD, Budgets, Categories, Subscriptions, Analytics, Global Search (`⌘K` + `/search`), Shortcuts (1-click activity templates + cheat sheet), Settings (Phone-Synced vs Web-Saved).

---

## 7. Accessibility, Keyboard Navigation & Directional Rules

- **Hit Targets & Focus:** Minimum `44px × 44px` (`48px` for primary controls) interactive targets; high-visibility `3px` `--focus-ring` on `:focus-visible`.
- **Contrast & System Modes:** Maintain `>= 4.5:1` text / `>= 3:1` UI contrast in all Light and Dark presets; honor `@media (forced-colors: active)` and `@media (prefers-reduced-motion: reduce)`.
- **Keyboard Chords & Navigation:**
  - `Ctrl+K` / `Cmd+K`: Global Search Command Palette (`↑↓` move, `↵` open/run, `Esc` close)
  - `G` then `H` / `T` / `A` / `B` / `S` / `,`: Navigate Home, Transactions, Accounts & Cards, Budgets, Shortcuts, Settings
  - `N`: Quick Add Transaction modal
  - `M`: Toggle Privacy Mask (`••••••`)
  - `Shift+?`: Open Shortcuts Cheat Sheet modal
  - `Esc`: Clear DataTable selection or dismiss active modal
- **Directional & Screen Reader Best Practices:**
  - Use CSS logical properties (`padding-inline`, `margin-inline`, `inset-inline-start/end`, `text-align: start/end`) for RTL/LTR safety.
  - Announce live WebSocket sync updates, bulk mutations, and form errors with `aria-live="polite"` / `role="alert"`.
  - Include explicit `aria-label` descriptions for directional financial values (e.g., `"Expense 450 rupees"`).

---

## 8. Performance-Safe Micro-Interactions (60fps)

- Animate **only GPU-composited properties** (`transform`, `opacity`, `background-color`, `border-color`) within `150ms–220ms` (`cubic-bezier(0.22, 1, 0.36, 1)`).
- Keep table rows memoized (`React.memo`) and virtualized/paginated so large ledgers scroll without frame drops.
- Standard interactions:
  - Tactile button/chip press: `active:scale-[0.97]` (`180ms`)
  - Row hover elevation: subtle tonal step (`container → high`) + quick `Edit`/`Delete` action reveal
  - Live WebSocket arrival: `900ms` mint hairline pulse (`Live/WsGlow`) on the newly synced row
  - Privacy mask toggle & Undo toast countdown: lightweight CSS transition without layout shifts
