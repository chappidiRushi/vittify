# Vittify Engineering & Design Guide

**Vittify** is a privacy-first, offline-first Android expense tracker. It parses bank SMS and push notifications on-device, supports receipt scanning and PDF/spreadsheet imports, offers optional bring-your-own-key Gemini AI and local NLP Quick Add, syncs privately across devices (Couple P2P Sync, Encrypted Cloud Backup, and an end-to-end encrypted Local Wi-Fi Web Companion), and presents personal finances in a calm, tactile **Material 3 Expressive** interface.

> **Product Essence:** A tiny, smart financial companion that makes tracking money surprisingly delightful.

---

# 1. Product Principles & Vittify UI Law

Vittify follows these principles in strict priority order:

1. **Clear first. Delightful second.**
2. **Fast and lightweight.**
3. **Financial information must be immediately understandable.**
4. **Expressiveness communicates hierarchy, interaction, or feedback — never decorative noise.**
5. **Consistency over novelty.**
6. **Accessibility over aesthetics.**
7. **Meaning over color.**
8. **Motion should explain causality.**
9. **Tonal surfaces over borders.**
10. **Prefer simple interactions over complicated workflows.**

> **The Vittify UI Law:**
> - **Hierarchy over decoration.**
> - **Meaning over color.**
> - **Motion over static ornament.**
> - **Tonal surfaces over borders.**
> - **Consistency over novelty.**
> - **Accessibility over aesthetics.**
>
> *If everything is expressive, nothing is expressive. Expressive components must be surrounded by calm, quiet UI.*

---

# 2. Tech Stack & Multi-Module Architecture

## Build & Platform Baseline
- **Package / Namespace:** `com.reddy.vittify` (debug builds append `.debug` suffix and display `"Vittify Beta"`)
- **SDK Levels:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`
- **Language & Toolchain:** Kotlin `2.3.0`, JVM target `11`, AGP `8.12.1`, KSP `2.3.0`
- **UI:** Jetpack Compose (BOM `2026.03.01`), Material 3 Expressive (`androidx.compose.material3` `1.5.0-alpha12`), Navigation Compose `2.9.6` (type-safe `@Serializable` routes), Coil 3 (`3.3.0`), Compose Charts, Reorderable
- **DI & Persistence:** Hilt `2.58` (`@HiltAndroidApp`, `@HiltViewModel`, `@HiltWorker`), Room `2.8.4` (exported schemas in `app/schemas/`), DataStore Preferences `1.2.0`, `androidx.security:security-crypto`
- **Concurrency & Background:** Kotlin Coroutines, `StateFlow`, WorkManager `2.11.0` (custom `HiltWorkerFactory` via `Configuration.Provider`, default `WorkManagerInitializer` disabled in Manifest)
- **Networking & Documents:** Ktor Client (`3.3.3`, Android engine + Kotlinx Serialization), Ktor Server (`Netty` + WebSockets in `:web-companion`), Gson, OpenCSV, Apache POI, PDFBox Android, Google Play Services ML Kit Document Scanner / Code Scanner / Nearby Connections, Stream WebRTC
- **Flavors:** `standard` (default; includes Play In-App Updates & In-App Reviews) and legacy `fdroid` no-op manager sources (`app/src/fdroid/`).

## Gradle Modules (`settings.gradle.kts`)

```text
vittify/
├── :app              # Android application (UI, domain, data, workers, widgets, receivers, DI)
├── :parser-core      # Pure Kotlin JVM SMS parsing library (zero Android framework dependencies)
└── :web-companion    # Android library hosting E2EE Ktor HTTP/WS server + bundled React SPA
    └── web-ui/       # React 19 + TypeScript + Vite + Tailwind + PrimeReact + @noble/* crypto
```

### `:app` Package Map (`app/src/main/java/com/reddy/vittify/`)

```text
com.reddy.vittify/
├── MainActivity.kt               # Single-activity host, intent/shortcut/deep-link entry
├── VittifyApplication.kt         # Hilt, WorkManager config, Coil ImageLoader, :crash check, IO startup
├── VittifyApp.kt                 # Root Compose tree, ThemeViewModel, AppLock, navigation effects
├── core/                         # Shared constants & CompiledPatterns
├── di/                           # ApplicationModule, DatabaseModule, RuleModule, WebCompanionModule
├── domain/                       # Pure business logic (independent of Android UI)
│   ├── catalogue/                # CategoryItemCatalogue
│   ├── model/                    # BalanceCalculator, rule/ (TransactionRule, RuleCondition, RuleAction)
│   ├── repository/               # RuleRepository interface
│   ├── security/                 # BiometricAuthManager
│   ├── service/                  # RuleEngine, RuleTemplateService, TransactionBalanceService
│   └── usecase/                  # AddTransactionUseCase, AddSubscriptionUseCase, etc.
├── data/                         # Repositories, Room, preferences, parsing, sync, AI, cloud, webhooks
│   ├── ai/                       # AiProvider, GeminiAiProvider, AiPreferencesRepository, AiModels
│   ├── backup/                   # BackupExporter, BackupImporter, importwizard/ (Cashew SQLite, CSV, Excel)
│   ├── cloud/                    # CloudBackupManager, CloudSyncEngine, GoogleDrive/WebDav providers, encryption
│   ├── currency/                 # CurrencyConversionService, ExchangeRateProvider
│   ├── database/                 # VittifyDatabase (v65), DAOs, Entities, Converters, Migrations
│   ├── export/                   # CsvExporter
│   ├── generator/                # RandomDataGeneratorService (dev/testing presets)
│   ├── manager/                  # SmsScanManager, SmsScanner, SmsTransactionProcessor, TransactionDeduplication,
│   │                             # BalanceUpdateProcessor, TransactionNotificationManager, NotificationScheduler
│   ├── mapper/                   # ParsedTransactionMapper (:parser-core -> Room entities)
│   ├── nlp/                      # NlpTransactionParser, NlpDateParser, ReceiptTransactionParser
│   ├── parser/pdf/               # PdfStatementParser (PDFBox)
│   ├── preferences/              # UserPreferencesRepository, ThemeStyle, AccentColor, AppFont, HomeWidget, NavigationBarStyle
│   ├── repository/               # Transaction, AccountBalance, Card, Budget, Category, Subcategory, Subscription, etc.
│   ├── service/                  # AttachmentService
│   ├── sync/                     # Couple P2P Sync (P2pSyncEngine, SyncMergeEngine, SyncChangeTracker, Nearby/WebRTC, QR)
│   ├── update/                   # AppUpdateService
│   ├── webcompanion/             # AppWebCompanionGateway (implements :web-companion contract)
│   └── webhook/                  # WebhookDeliveryService, WebhookSyncManager, WebhookSyncScheduler
├── initializer/                  # WorkManagerInitializer
├── presentation/                 # All UI, ViewModels, navigation, design tokens, and components
│   ├── accounts/                 # Shared CurrencyViewModel
│   ├── common/                   # core/ (FinancialTone, MoneyDisplay, UiText/UiError, VittifyMathEvaluator),
│   │                             # icons/ (BrandIcons, CategoryMapping, VittifyIconCatalog), mappers/, Filters
│   ├── effects/                  # Overscroll fling behavior
│   ├── navigation/               # VittifyDestinations, VittifyTransitions, VittifyAppShell, VittifyNavHost,
│   │                             # SettingsDeepLink, SafeNavigation, graphs/
│   └── ui/
│       ├── components/           # Canonical reusable UI library (buttons, inputs, financial, foundation,
│       │                         # overlays, feedback, charts)
│       ├── features/             # Feature-sliced screens (*Screen.kt, *State.kt, *ViewModel.kt, *Mappers.kt)
│       ├── icons/                # Iconax & custom vector assets
│       ├── screens/crash/        # CrashActivity (runs in isolated :crash process)
│       ├── theme/                # Theme.kt, Color.kt, Type.kt, Haptics.kt, VittifyModifiers.kt
│       │   └── tokens/           # VittifyDesignSystem, VittifyTheme, Colors, Spacing, Shapes, Sizes, Motion, Alpha/Elevation, WindowSize
│       └── util/                 # ToastManager
├── receiver/                     # SmsBroadcastReceiver, BankNotificationListenerService, NotificationActionReceiver,
│                                 # BootReceiver, ReminderReceiver, CoupleSyncAlarmReceiver, WebhookSyncAlarmReceiver
├── service/                      # Quick Settings tiles (AddTransactionTileService, AddSubscriptionTileService, AddTransferTileService)
├── utils/                        # CurrencyFormatter, PiiRedactor, CrashHandler, IconResolutionUtils, NanoId, etc.
├── widget/                       # FinancialOverviewWidgetProvider, QuickAddWidgetProvider (+ Activity), ScanReceiptWidgetProvider
└── worker/                       # OptimizedSmsReaderWorker, SmsReaderWorker, BankNotificationRetryWorker,
                                  # ArchiveAutoDeleteWorker, WebhookSyncWorker
```

---

# 3. Clean Architecture & Unidirectional Data Flow (UDF)

Vittify enforces strict layer separation with Room + DataStore as the Single Source of Truth (SSOT):

```text
UI (Composables)  ──[ User Intents / Events ]──▶  ViewModel (@HiltViewModel)
       ▲                                                    │
       │  StateFlow<UiState>                                ▼
       │  (collectAsStateWithLifecycle)              Domain (UseCases / Services)
       │                                                    │
       └──────────────  Flow<Domain/Entity>  ◀────  Data (Repositories / Room / DataStore)
```

### UI Layer Rules (`presentation/`)
- Render immutable UI state (`@Immutable` state classes, `ImmutableList` / `ImmutableSet` from `kotlinx.collections.immutable`).
- Collect state exclusively via `collectAsStateWithLifecycle()`.
- Use `UiText` and `UiError` (`presentation/common/core/UiText.kt`) so ViewModels **never** hold `Context` or call `Toast` directly.
- Map database entities into slim, stable UI models (`TransactionRowUiModel`, `MoneyDisplay`, etc.) in ViewModels/mappers before reaching Composables.
- **NEVER** put business logic, Room/DAO queries, repository calls, SMS parsing, or financial math inside Composables.

### Domain Layer Rules (`domain/`)
- Keep domain logic pure Kotlin and completely decoupled from Jetpack Compose and Android Views.
- Centralize balance arithmetic in `BalanceCalculator` / `TransactionBalanceService` and rule matching in `RuleEngine`.
- Keep use cases single-purpose, injected via Hilt, and unit-testable with fakes/mocks.

### Data Layer Rules (`data/`)
- Repositories own all mutations to Room DAOs, DataStore, and remote/P2P/cloud endpoints.
- Map `:parser-core` `ParsedTransaction` models to Room entities exclusively through `ParsedTransactionMapper` — never leak parser models into UI.
- Record mutations in `SyncChangeTracker` where Couple P2P Sync applies.
- ViewModels expose flows using `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialValue)`.

---

# 4. Domain Subsystems & Module Contracts

## 4.1 SMS & Bank Parsing (`:parser-core`)
- **Location:** `parser-core/src/main/kotlin/com/reddy/parser/core/bank/` (168+ bank parsers).
- **Contract:** Every parser extends `BankParser`, implements bank identification (`canHandle(sender)`), extracts `ParsedTransaction` (`amount`, `TransactionType`, `currency`, `merchant`, `accountLast4`, `balance`, `MandateInfo`, etc.), and is registered in `BankParserFactory`.
- **Priority Ordering:** `BankParserFactory` evaluates parsers in list order — place narrower DLT/sender-specific parsers above greedy or broad bank parsers (see comments in `BankParserFactory.kt`).
- **Isolation:** Never move bank-specific SMS regex or parsing logic into `:app` UI or ViewModels.
- **Standards:** Follow [docs/parser-test-standards.md](docs/parser-test-standards.md) and [docs/CONTRIBUTING_BANK_PARSERS.md](docs/CONTRIBUTING_BANK_PARSERS.md) (JUnit 5 + `ParserTestUtils`, branding assets in `BrandIcons.kt`, and `docs/BANK_SUPPORT.md`).

## 4.2 Real-Time Ingestion, Notifications & Overlay Popups
- `SmsBroadcastReceiver` (`SMS_RECEIVED`) and `BankNotificationListenerService` (`NotificationListenerService`) capture incoming bank alerts, schedule background processing (`OptimizedSmsReaderWorker`, `BankNotificationRetryWorker`), and deduplicate via `TransactionDeduplication`.
- `TransactionPopupActivity` provides a transparent review overlay (`Theme.Vittify.Transparent`, `singleTop`, `excludeFromRecents`) when enabled, and `QuickCategoryPickerActivity` enables fast categorization directly from notifications.

## 4.3 AI, NLP & Document Import
- **Gemini AI (`data/ai/`):** `GeminiAiProvider` calls the Gemini REST API via Ktor Client only when the user explicitly configures an API key and enables AI features (BYOK, opt-in).
- **On-Device NLP (`data/nlp/`):** `NlpTransactionParser` and `NlpDateParser` power plain-English Quick Add parsing offline, with optional AI fallback.
- **Receipts & Statements:** `ReceiptTransactionParser` works with ML Kit Document Scanner; `PdfStatementParser` uses PDFBox; `importwizard/` supports Vittify JSON backups, Cashew SQLite databases, CSV, and Excel (`.xlsx`).

## 4.4 Couple P2P Sync, Cloud Backup & Webhooks
- **Couple Sync (`data/sync/`):** End-to-end encrypted sync (`P2pCryptoEngine`) over Google Nearby Connections (`NearbyP2pTransport`) and WebRTC (`WebRtcP2pTransport`), paired via QR (`QrCodeGenerator` / `QrCodeScanner`), merged deterministically by `SyncMergeEngine`. View filtering uses `ViewMode` (`PERSONAL`, `COMBINED`, `PARTNER`) via `CoupleFilterExtensions`.
- **Cloud Backup (`data/cloud/`):** `CloudBackupManager` & `CloudSyncEngine` back up encrypted snapshots (`BackupEncryptionEngine`) to Google Drive or WebDAV (`CloudStorageProvider`).
- **Webhooks (`data/webhook/`):** User-configured outbound sync profiles delivered by `WebhookDeliveryService` and scheduled via `WebhookSyncWorker` / `WebhookSyncScheduler`.

## 4.5 Local Wi-Fi Web Companion (`:web-companion`)
- **Boundary:** `:web-companion` is decoupled from `:app` via the `WebCompanionGateway` interface (`contract/WebCompanionGateway.kt`) and `CompanionDtos`, implemented in `:app` by `AppWebCompanionGateway` and bound in `WebCompanionModule`. Never import `:app` repositories directly into `:web-companion`.
- **Transport & Lifecycle:** `KtorCompanionServer` runs an embedded Ktor Netty HTTP + WebSocket server bound strictly to the active local Wi-Fi IPv4 interface (`LanNetworkGuard`), kept alive by the `WebCompanionService` foreground service.
- **Security:** `CompanionCryptoEngine` enforces ephemeral ECDH (`secp256r1` / P-256) key exchange for Forward Secrecy, PBKDF2-HMAC-SHA256 (`100_000` iterations) pairing passphrase derivation, HKDF-SHA256 key separation, and AES-256-GCM envelopes with monotonic sequence AAD.
- **Web UI (`web-companion/web-ui/`):** React 19 + TypeScript + Vite + Tailwind + PrimeReact + `@tanstack/react-query` + `@noble/*` crypto. Vite builds production static assets directly into `web-companion/src/main/assets/web/` so the phone serves the SPA same-origin over HTTP.

---

# 5. Database & Migration Standards (Room)

- **Database:** `VittifyDatabase` (currently `version = 65`, 19 entities, `exportSchema = true`).
- **Schema History:** All exported JSON schemas live in `app/schemas/com.reddy.vittify.data.database.VittifyDatabase/` and **must** be committed to version control.
- **Mandatory Migration Policy:**
  - Every schema change must increment the database version and provide either a Room `AutoMigration` (with `AutoMigrationSpec` for renames/deletes) or a manual `Migration(x, y)` registered in `DatabaseModule`.
  - **Never** enable destructive migration fallbacks in production builds.
  - Validate migrations with instrumented migration tests (`DatabaseMigrationAndSqliteBugHuntTest` / Room `MigrationTestHelper`) against exported schemas.
  - Keep `DatabaseCallback` integrity/seeding queries idempotent and executed off the main thread.

---

# 6. Privacy, Security & Runtime Stability

## Privacy & Data Protection
- **Zero Telemetry / Zero Ad Tracking:** `com.google.android.gms.permission.AD_ID` is explicitly removed in `AndroidManifest.xml`; `android:allowBackup="false"` is enforced.
- **PII Redaction:** Always sanitize strings with `PiiRedactor.redact(...)` / `PiiRedactor.redactSuffix(...)` before writing logs or crash diagnostics. Never log raw SMS messages, UPI IDs, account numbers, API keys, or transaction amounts.
- **Credential Storage:** Store pairing secrets, cloud credentials, and sensitive tokens in `EncryptedSharedPreferences` / Android Keystore-backed stores (`CloudCredentialStore`, `P2pSyncPreferencesRepository`).
- **App Lock:** Support biometric/device-credential lock via `BiometricAuthManager` and `AppLockLifecycleObserver` in `VittifyApplication`.

## Process, ANR & Graphics Safety
- **Startup ANR Prevention:** `VittifyApplication.onCreate()` must never block the main thread. Heavy setup (`PDFBoxResourceLoader.init`, `webhookSyncScheduler`, `coupleSyncScheduler`, `archiveAutoDeleteScheduler`) runs asynchronously on `Dispatchers.IO`.
- **Isolated Crash Process:** `CrashHandler` routes uncaught main-thread and `applicationScope` coroutine exceptions to `CrashActivity`, which runs in an isolated `:crash` process (`VittifyApplication` returns early when `processName.endsWith(":crash")` to prevent Room/WorkManager lock conflicts and crash loops).
- **Coil Hardware Bitmap Guard:** `VittifyApplication` implements `SingletonImageLoader.Factory` with `.allowHardware(false)` because software canvases (receipt capture, offscreen graphics layers, dialogs) crash when drawing `HARDWARE` bitmaps. Do not override this with hardware bitmaps on shared loaders.

---

# 7. Material 3 Expressive Design System & Tokens

## 7.1 Centralized Token Access (`VittifyTheme`)
All UI styling flows from `VittifyTheme` (`presentation/ui/theme/tokens/VittifyDesignSystem.kt`), backed by `LocalVittifyDesignSystem` and `LocalVittifyWindowSize` inside `MaterialExpressiveTheme`:

- `VittifyTheme.colors` — `VittifySemanticColors` (`income`, `expense`, `transfer`, `investment`, `credit`, `success`, `warning`, `info`, and `badgeBlue..badgeNeutral` via `VittifyBadgeTone`), resolved for the active in-app light/dark theme.
- `VittifyTheme.spacing` — `VittifySpacingTokens`
- `VittifyTheme.shapes` — `VittifyShapeTokens`
- `VittifyTheme.sizes` — `VittifySizeTokens`
- `VittifyTheme.motion` — `VittifyMotionTokens`
- `VittifyTheme.alpha` — `VittifyAlphaTokens`
- `VittifyTheme.elevation` — `VittifyElevationTokens`
- `VittifyTheme.windowWidthClass` — `VittifyWindowWidthClass` (`COMPACT`, `MEDIUM`, `EXPANDED`)
- Helpers: `VittifyTheme.platterColor()`, `VittifyTheme.elevatedPlatterColor()`, `VittifyTheme.dividerColor()`, `VittifyTheme.platterBorder()`

### Strict Token Rules
- **NEVER** hardcode `Color(0x...)`, `.dp`, `.sp`, or `RoundedCornerShape(...)` in feature screens or components.
- **NEVER** call `isSystemInDarkTheme()` inside components or feature screens (the user may override light/dark in-app; always read `VittifyTheme.colors.isDark` or `VittifyTheme.colors.*`).
- **NEVER** create one-off spacing or typography styles — extend token files if a genuinely new reusable token is needed.

## 7.2 Spacing Scale (`VittifySpacingTokens`)

| Token | Value | Use |
| :--- | :--- | :--- |
| `none` | `0.dp` | Zero padding / collapsed borders |
| `hairline` | `1.5.dp` | Ultra-tight visual separation |
| `segmentedGap` | `3.dp` | Gap between rows in `VittifyGroupedList` |
| `micro` | `4.dp` | Tightest inline icon/badge gaps |
| `tight` | `8.dp` | Chip gaps, label-to-value gaps |
| `compact` | `12.dp` | Row internal spacing, dense lists |
| `standard` | `16.dp` | Default screen horizontal margin & card padding |
| `comfortable` | `20.dp` | Spacious platter padding |
| `section` | `24.dp` | Vertical separation between sections |
| `expressive` | `28.dp` | Hero container breathing room |
| `hero` | `32.dp` | Large hero / empty state insets |
| `huge` | `48.dp` | Major vertical spacers |

Use `scaledMicro..scaledHuge` (or `spacing.scaled(base)`) for user-adjustable `paddingScale` layouts where appropriate.

## 7.3 Shape System (`VittifyShapeTokens`)
All squircle radii scale automatically with user `cornerRadiusScale`:
- `micro` (`3.dp`), `xs` (`4.dp`), `small` (`8.dp`), `badge` (`14.dp`)
- `input` (`16.dp`) — Inputs, search bars, nested pickers
- `button` (`18.dp`) — Primary/secondary CTA buttons
- `large` (`24.dp`) — Hero amount containers, medium platters
- `hero` / `platter` / `dialog` (`28.dp`) — Home widgets, summary platters, dialogs
- `bottomSheet` (`32.dp` top corners, `0.dp` bottom) — Modal bottom sheets
- `extraLarge` (`32.dp`), `pill` (`CircleShape`) — Chips, pills, tags
- Segmented list shapes (`forListPosition(ListItemPosition)`): `listTop` / `listBottom` (`24.dp` outer, `4.dp` inner), `listMiddle` (`4.dp`), `listSingle` (`24.dp`), plus `splitLeft` / `splitRight` for split-pill action pairs.

## 7.4 Surface, Shadow & Canvas Architecture
- **No Frosted Glass / No Haze Blur:** Offscreen `hazeEffect` blur passes were intentionally removed for smooth frame pacing and crisp contrast. Use solid tonal `MaterialTheme.colorScheme` surfaces and `VittifyTheme.platterColor()` (which applies single-pass `surfaceOpacity` only when `PlayfulBackgroundCanvas` is enabled).
- **Refined Canvas Surfaces (`Theme.kt`):** `applyRefinedCanvasSurfaces` provides airy porcelain-mist light canvases with crisp white cards, unified dark charcoal surfaces, Rosé Pine / Dawn curated surfaces, and optional pure-black AMOLED mode (`isAmoledMode`).
- **Unified Surface Primitive (`VittifySurface` / `Modifier.vittifySurface`):** Every card, platter, and container should render via `VittifySurface` or `VittifyPlatter`, which unifies:
  1. Equal 4-sided exterior-only drop shadow (`Modifier.vittifyDropShadow` + `DropShadowPainter`) in `VittifyShadowTier.Subtle`, `Standard`, or `Elevated`, governed by `shadowScale`.
  2. Tonal surface fill.
  3. Clean hairline border (`hairlineThickness = 0.5.dp`, or user-configured `platterBorder()`).
- **Tonal Surface Hierarchy:**
  - `surfaceContainerLowest` — Recessed wells, AMOLED base, deep canvas
  - `surfaceContainerLow` — Default screen / modal sheet background
  - `surfaceContainer` — Platter / card islands, Home widgets
  - `surfaceContainerHigh` — Inputs, search bars, highlighted controls, switch tracks
  - `surfaceContainerHighest` — Dialogs, elevated pills, shimmer bases

## 7.5 Dynamic & Curated Themes & Fonts
- **Themes (`ThemeStyle` & `AccentColor`):**
  - `ThemeStyle.DYNAMIC`: Android 12+ wallpaper Dynamic Color, or custom `dynamicSeedColor` palette generation.
  - `ThemeStyle.DEFAULT`: Curated Catppuccin **Latte** (light) / **Macchiato** (dark) and **Rosé Pine** / **Rosé Pine Dawn** (`PINE_*` accents).
  - Supports `isAmoledMode` and `PlayfulBackgroundCanvas`.
- **Typography (`AppFont` & `Type.kt`):** Supports `SN_PRO` (`SNProFontFamily` — Regular, Medium, SemiBold, Bold, ExtraBold, etc.), `SYSTEM`, `SANS_SERIF`, `SERIF`, `MONOSPACE`, `CURSIVE`, and `CUSTOM` font files. Always use `MaterialTheme.typography.*` roles and keep hierarchy disciplined (avoid mixing many font sizes on one screen).

## 7.6 Financial Semantic Colors & Number Formatting
- **Semantic Roles (`FinancialTone`):**
  - `INCOME` — Fresh emerald / mint (`VittifyTheme.colors.income`)
  - `EXPENSE` — Soft coral / crimson (`VittifyTheme.colors.expense`)
  - `TRANSFER` — Playful lavender / purple (`VittifyTheme.colors.transfer`)
  - `INVESTMENT` — Deep teal / cyan (`VittifyTheme.colors.investment`)
  - `CREDIT` — Warm amber / orange (`VittifyTheme.colors.credit`)
  - `NEUTRAL` — Surface-appropriate `onSurface` fallback
- **Never Rely on Color Alone:** Always pair semantic color with a directional glyph (`↑`, `↓`, `⇄`, `↗`), sign, icon, or label.
- **Single Source of Truth (`MoneyFormatter` → `MoneyDisplay` → `VittifyMoneyText`):**
  - Formats currency symbol (lighter weight), major digits (bold/headline), and minor/decimal digits (smaller, `alpha.mutedText`), handles privacy masking (`isMasked`), and generates TalkBack `accessibilityLabel` (e.g., `"Expense ₹2,450"`).
  - For Hero Balances, pair `VittifySummaryCard` with `MoneyDisplay`. For amount entry, use `VittifyHeroAmountInput` + `VittifyMathEvaluator`.

---

# 8. Canonical Component Library & UX Standards

**Always inspect `presentation/ui/components/` before creating any new UI element.** Reuse or extend existing components rather than duplicating styling.

## 8.1 Component Catalog (`presentation/ui/components/`)

| Category | Canonical Components | Key Patterns |
| :--- | :--- | :--- |
| **Foundation** | `VittifyScreenScaffold`, `VittifyTopAppBar`, `VittifyBottomBar`, `VittifyNavigationRail`, `VittifySurface`, `VittifyPlatter`, `VittifyGroupedList`, `VittifySectionHeader`, `VittifyHorizontalDivider`, `VittifyCarousel`, `VittifyReorderableList` | Unified top bar (`VittifyTopBarMode`), pull-to-refresh, `LocalBottomNavPadding`, `640.dp` max content width on large screens, `ListItemPosition` (`Top`/`Middle`/`Bottom`/`Single`) |
| **Buttons & Controls** | `VittifyButton`, `VittifyFab`, `VittifyFabStack`, `VittifyIconButton`, `VittifyChip`, `VittifySegmentedSwitcher`, `VittifyCheckbox`, `VittifySwitch`, `VittifyRadioButton`, `VittifySlider` | `VittifyButtonVariant` (`Primary`, `Tonal`, `Secondary`, `Outlined`, `Text`, `Destructive`), `VittifyButtonState` (`Default`, `Disabled`, `Loading`, `Success`), `48.dp` min touch target, `56.dp` primary height |
| **Financial** | `VittifyMoneyText`, `VittifySummaryCard`, `VittifyTransactionRow`, `VittifySwipeableRow`, `VittifyAccountBudgetCards`, `VittifyCategoryBadge`, `VittifyBadgeStack`, `VittifyListItem`, `VittifyProfileAvatar` | Bidirectional swipe (Left = Delete / 3s delayed Archive; Right = Duplicate/Edit) **always** paired with an accessible overflow menu (`VittifyDropdownMenu`) |
| **Inputs** | `VittifyHeroAmountInput`, `VittifyTextField`, `VittifyPickerField`, `VittifySearchBar`, `VittifyColorPicker` | Filled `surfaceContainerHigh`/`surfaceContainerLow` inputs, `16.dp` squircle, inline calculator evaluation (`VittifyCalculatorState`) |
| **Overlays** | `VittifyModalBottomSheet`, `VittifySpringDragHandle`, `VittifyDialog`, `VittifyActionSheet`, `VittifySelectionBottomSheet`, `VittifyDropdownMenu`, `VittifyNumberPadSheet`, `VittifyPickers` | Bottom sheets: `32.dp` top corners, opaque `surfaceContainerLow`, `32dp × 4dp` spring drag handle, sticky title/footer. Dialogs: `28.dp` squircle, `VittifyDialogTone` (`Info`, `Warning`, `Destructive`), split-pill actions |
| **Feedback & Charts** | `VittifyLoadingIndicator`, `VittifySkeleton` (`rememberVittifyShimmerBrush`), `VittifyStateView`, `VittifyInlineBanner`, `VittifySnackbarHost`, `VittifyToastHost`, `VittifyCharts`, `VittifyProgressBar` | Structural skeletons for known list/card layouts; M3 Expressive morphing `LoadingIndicator` for full-screen loads; `VittifyStateView` (`Empty`, `Error`, `PermissionRequired`) |

## 8.2 Grouped Platters vs. Segmented Lists
- **Avoid nested cards (`Card` inside `Card` inside `Card`).** Follow *"One surface, one purpose."*
- For unified summary/form blocks, place rows inside a single `VittifyPlatter` separated by `VittifyHorizontalDivider` (`VittifyTheme.dividerColor()` = `outlineVariant` at `alpha.divider`).
- For repeating timeline/settings items, use `VittifyGroupedList` with `ListItemPosition` (`listTop`, `listMiddle`, `listBottom`, `listSingle`) separated by `spacing.segmentedGap` (`3.dp`).

## 8.3 Navigation, App Shell & Adaptive Layouts
- **Type-Safe Routes:** Define all destinations as `@Serializable` objects/data classes in `VittifyDestinations.kt` and organize graphs under `presentation/navigation/graphs/`.
- **Navigation Modes (`NavigationBarStyle`):** Support both `FLOATING` (floating toolbar footer) and `NORMAL` (edge-to-edge bottom bar) on `COMPACT` screens, automatically switching to `VittifyNavigationRail` on `EXPANDED` (`>= 840.dp`) layouts (`usesNavigationRail()`). Always consume `LocalBottomNavPadding` in `VittifyScreenScaffold` so floating bars and FABs never collide with content or system gesture insets.
- **Couple View Switcher (`ViewMode`):** Belongs in the top app bar beside the profile avatar (`VittifyAppShell` / `AppShellCoupleState`) — never in the bottom navigation bar.
- **Deep Links & Settings Highlighting:** Settings destinations support `targetOptionId` via `SettingsDeepLink` and `Modifier.settingOptionHighlight` (scrolls into view and pulses primary border).
- **Responsive Breakpoints (`VittifyWindowWidthClass`):**
  - `COMPACT` (`< 600.dp`): Single column.
  - `MEDIUM` (`600–839.dp`): Single column constrained to `sizes.maxContentWidth` (`640.dp`).
  - `EXPANDED` (`>= 840.dp`): `VittifyNavigationRail` + multi-column dashboard layout. Never stretch cards edge-to-edge.

## 8.4 Home Screen & Quick Add
- **Home Widgets (`HomeWidget`):** `QUICK_ADD`, `NETWORTH_SUMMARY`, `FINANCIAL_OVERVIEW`, `ACCOUNT_CAROUSEL`, `UPCOMING_SUBSCRIPTIONS`, `RECENT_TRANSACTIONS`, `BUDGET_CAROUSEL`, `TRANSACTION_HEATMAP`, `SHORTCUTS`. Each widget is a self-contained `28.dp` squircle platter.
- **Quick Add (`QuickAddCard`):** Progressive disclosure — calm collapsed prompt (`"✨ Type a transaction in plain English..."`) that spring-expands on focus to show parsed preview chips and accessible save/edit actions.
- **Refresh:** Manual sync uses pull-to-refresh (`VittifyScreenScaffold` `onRefresh`); avoid permanent refresh toolbar buttons.
- **One Primary CTA Rule:** Every screen should have one dominant primary action (`VittifyFab` or primary `VittifyButton`), with secondary actions visually subordinate.

## 8.5 Motion, Haptics & Reduced Motion
- **Springs (`VittifyTheme.motion`):**
  - **Snappy** (`DampingRatioMediumBouncy`, `StiffnessMedium`): Buttons, toggles, tabs, indicators, `vittifyPressScale` (`0.96f`).
  - **Bouncy** (`DampingRatioLowBouncy`, `StiffnessLow`): Card expansion, FAB/dialog transitions.
  - **Smooth** (`DampingRatioNoBouncy`, `StiffnessLow`): Bottom sheets, layout settling.
- **Reduced Motion:** `VittifyMotionTokens` automatically checks `Settings.Global.ANIMATOR_DURATION_SCALE == 0f` (`rememberSystemReducedMotion()`), swapping springs to `tween` and disabling `vittifyPressScale` (`1f`) while preserving clear state transitions.
- **Haptics (`rememberAppHapticFeedback()`):** Trigger immediately on user interaction, never after animation completion:
  - `click()` / `toggle()` / `selection()` — Light tick for taps, tabs, chips.
  - `longClick()` — Long-press menus / drag reorder.
  - `success()` — `HapticFeedbackConstants.CONFIRM` for saved transactions and completed actions.
  - `warning()` — `HapticFeedbackConstants.REJECT` for delete, threshold breach, or serious errors.

## 8.6 Accessibility, Iconography & Product Voice
- **Accessibility (WCAG AA):**
  - Minimum `48.dp × 48.dp` touch target (`sizes.minTouchTarget`); `52.dp–56.dp` for primary CTAs.
  - Logical TalkBack reading order, explicit `semantics { contentDescription = ... }` on icon-only controls, `contentDescription = null` on decorative icons, dynamic font scaling support, and zero color-only indicators.
- **Iconography:**
  - Categories/merchants: 3D illustrations (`R.drawable.type_*`) and brand logos (`BrandIcons` / `R.drawable.ic_brand_*`) inside `44.dp` squircle `VittifyCategoryBadge` with `VittifyBadgeTone` containers and vector fallbacks (`CategoryMapping`, `VittifyIconCatalog`).
  - System/navigation: Consistent `Icons.Rounded.*` / `Iconax` vectors — never mix unrelated icon families inside the same component or row.
- **Product Voice:** Calm, concise, helpful, and human — never robotic database errors or fear-based warnings.
  - Prefer `"Your spending story starts here."` over `"No records found."`
  - Prefer `"We couldn't read this message yet. Try scanning again."` over `"ParserException: SMS_PARSE_FAILED"`.
  - Keep security/financial error states calm (no bouncy/playful animations for failed auth, suspicious state, or destructive confirmations).

## 8.7 Design Anti-Patterns (Never Do)
- Nesting squircle cards unnecessarily or using borders to separate ordinary rows inside a platter.
- Using `AlertDialog` directly instead of `VittifyDialog`, or raw `ModalBottomSheet` instead of `VittifyModalBottomSheet`.
- Hardcoding `.dp`, `.sp`, `Color(...)`, or `RoundedCornerShape(...)` instead of `VittifyTheme.*`.
- Calling `isSystemInDarkTheme()` inside components or screens.
- Adding `hazeEffect` or offscreen blur passes.
- Making destructive or important actions gesture-only (swipe without overflow menu fallback).
- Using generic spinners for known list/card structures where `VittifySkeleton` applies.
- Blocking the main thread on startup or loading `HARDWARE` bitmaps on software-drawn surfaces.

---

# 9. Compose & Kotlin Performance Standards

- **Stability:** Annotate UI state models with `@Immutable`; use `ImmutableList` / `ImmutableSet` from `kotlinx.collections.immutable` instead of standard `List`/`Set` in Compose parameters.
- **Modifier Efficiency:** Implement reusable custom draw/animation modifiers using `Modifier.Node` + `ModifierNodeElement` (see `vittifyPressScale` in `VittifyModifiers.kt`) rather than `Modifier.composed`.
- **Recomposition Hygiene:** Derive computed values in ViewModels or `remember(...)` with exact keys; keep state hoisted and scopes narrow (e.g., `AppShellCoupleState` isolates top-bar recomposition from Home dashboard state).
- **Small Composables:** Split large screens into focused, cohesive files (`*Screen.kt`, `*State.kt`, `*ViewModel.kt`, `*Sheets.kt`, `*Components.kt`).

---

# 10. Testing & Verification Standards

## Test Suites Across the Repo

| Suite | Location | Command / Tooling |
| :--- | :--- | :--- |
| **Parser Unit Tests** | `parser-core/src/test/kotlin/com/reddy/parser/core/bank/` | `./gradlew :parser-core:test` (JUnit 5 + `ParserTestUtils`) |
| **App Unit Tests** | `app/src/test/java/com/reddy/vittify/` | `./gradlew :app:testStandardDebugUnitTest` (JUnit 4, Coroutines Test, Room Testing, Ktor Mock) |
| **Web Companion JVM Tests** | `web-companion/src/test/kotlin/` | `./gradlew :web-companion:test` |
| **Web UI Tests & Build** | `web-companion/web-ui/` | `npm test` (Vitest) & `npm run build` (bundles into `web-companion/src/main/assets/web/`) |
| **Emulator & Bug-Hunt Suites** | `app/src/androidTest/java/com/reddy/vittify/bughunt/` | `./gradlew :app:connectedStandardDebugAndroidTest` (`VittifyTestRunner`, `HiltTestActivity`, `BugHuntTestHarness`, UIAutomator, Room migration & flow tests) |

---

# 11. Developer & Agent Workflow Rules

1. **Inspect before inventing:** Check `presentation/ui/components/` and `presentation/ui/theme/tokens/` before creating new components or tokens.
2. **Respect module boundaries:** Bank parsers go in `:parser-core`; Web Companion server/SPA goes in `:web-companion` behind `WebCompanionGateway`; business logic stays out of Composables.
3. **Preview major UI changes:** Before implementing new UI screens or significant visual redesigns, generate/present a visual UI mockup for feedback first, then apply the code changes.
4. **Verify states & accessibility:** Check `Loading`, `Empty`, `Error`, `Disabled`, `Success`, reduced motion, dynamic font scaling, and `48.dp` touch targets.
5. **Tests & Debug APK:** After code changes, ask the user if they want to run the relevant tests and if they want to build (and install) the debug APK (`./gradlew :app:assembleStandardDebug`).

---

# 12. Definition of Done Checklist

- [ ] **Architecture:** UDF preserved (`UI` → `ViewModel` → `UseCase/Service` → `Repository` → `Room/DataStore`); no business logic or `Context`/`Toast` in ViewModels/Composables.
- [ ] **Database:** Any Room schema change increments version, exports schema JSON to `app/schemas/`, and includes a tested `AutoMigration` or manual `Migration`.
- [ ] **Privacy & Stability:** No PII in logs (`PiiRedactor` used), no main-thread blocking at startup, Coil hardware bitmaps disabled globally.
- [ ] **Design System:** Uses `VittifyTheme.*`, `VittifySurface`/`VittifyPlatter`/`VittifyGroupedList`, `VittifyButton`, `VittifyMoneyText`, `VittifyDialog`, `VittifyModalBottomSheet`, and `VittifyScreenScaffold` — zero hardcoded colors/spacing/shapes or blur passes.
- [ ] **UX & Accessibility:** Clear primary CTA, directional + semantic financial display, `48.dp`+ touch targets, TalkBack labels, accessible menu fallbacks for swipe gestures, calm human copy, and reduced-motion compliance.
- [ ] **Verification:** Relevant unit/integration tests and debug APK build confirmed with the user.

---

# 13. Chat & Interaction Rules

- **Minimal Replies Only:** In chat, reply only with the text strictly necessary (even a single word is fine). Keep every response crisp and short.
- **Done Without Unsolicited Explanations:** When changes are completed, reply only with `Done.` — provide explanations **only** if the user explicitly asks for an explanation.
- **Clarify Before Coding:** Ask as many follow-up questions as needed to get a complete, unambiguous picture of the requirements. Only make code changes once you are 100% certain of what needs to be done.
- **Ask Before Tests & Debug Build:** After finishing changes, ask the user if they want to run tests and if they want to build the debug APK.
