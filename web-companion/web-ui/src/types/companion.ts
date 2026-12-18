export interface HealthResponse {
  service: string
  protocolVersion: number
  deviceName: string
  requiresAuth: boolean
}

export interface AuthChallengeRequest {
  clientEphemeralPubKey: string
  clientNonce: string
}

export interface AuthChallengeResponse {
  challengeId: string
  serverEphemeralPubKey: string
  salt: string
  serverNonce: string
  iterations: number
}

export interface AuthVerifyRequest {
  challengeId: string
  clientProof: string
  clientLabel: string
}

export interface AuthVerifyResponse {
  sessionId: string
  serverProof: string
  expiresInSeconds: number
}

export interface QrAuthInitResponse {
  qrId: string
  serverEphemeralPubKey: string
  serverNonce: string
  expiresInSeconds: number
}

export interface QrAuthStatusResponse {
  status: 'PENDING' | 'APPROVED' | 'EXPIRED' | string
  expiresInSeconds: number
}

export interface QrPairingSession {
  qrId: string
  qrPayload: string
  expiresInSeconds: number
  completeClaim: (rememberMe: boolean) => Promise<CompanionOverviewDto>
}

export interface EncryptedEnvelope {
  sid: string
  seq: number
  iv: string
  ct: string
}

export interface WsFramePayload {
  type: 'CONNECTED' | 'PING' | 'PONG' | 'DISCONNECT' | 'ERROR' | 'DATA_CHANGED' | 'THEME_CHANGED' | string
  timestampEpochMs: number
  dataJson?: string | null
}

export interface MutationResultDto {
  success: boolean
  id?: string | null
  affectedCount: number
  message?: string | null
}

export interface CompanionDailySpendDto {
  dateIso: string
  label: string
  amount: string
}

export interface CompanionCategorySpendDto {
  category: string
  amount: string
  percentage: number
  count: number
}

export interface CompanionOverviewDto {
  deviceName: string
  accountCount: number
  cardCount: number
  transactionCount: number
  primaryCurrency: string
  totalLiquidity: string
  monthIncome: string
  monthExpense: string
  monthSavingsRatePct: number
  activeSubscriptionCount: number
  monthlySubscriptionTotal: string
  dailySpendLast7: CompanionDailySpendDto[]
  topCategoriesThisMonth: CompanionCategorySpendDto[]
}

export interface CompanionAccountDto {
  id: string
  bankName: string
  accountLast4: string
  accountName?: string | null
  balance: string
  currency: string
  isCreditCard: boolean
  isWallet: boolean
  creditLimit?: string | null
  iconName?: string | null
  updatedAtIso: string
}

export interface UpsertAccountRequest {
  id?: string | null
  bankName: string
  accountLast4: string
  accountName?: string | null
  balance: string
  currency: string
  isCreditCard: boolean
  isWallet: boolean
  creditLimit?: string | null
}

export interface CompanionCardDto {
  id: number
  bankName: string
  cardLast4: string
  cardType: 'DEBIT' | 'CREDIT' | string
  accountLast4?: string | null
  nickname?: string | null
  currency: string
  isActive: boolean
  lastBalance?: string | null
  updatedAtIso: string
}

export interface UpsertCardRequest {
  id?: number | null
  bankName: string
  cardLast4: string
  cardType: 'DEBIT' | 'CREDIT'
  accountLast4?: string | null
  nickname?: string | null
  currency: string
  isActive: boolean
  lastBalance?: string | null
}

export type TransactionTypeDto =
  | 'EXPENSE'
  | 'INCOME'
  | 'TRANSFER'
  | 'INVESTMENT'
  | 'CREDIT'
  | 'INITIAL_BALANCE'
  | 'BALANCE_UPDATE'
  | string

export interface CompanionTransactionDto {
  id: number
  uuid: string
  amount: string
  merchantName: string
  category: string
  subcategory?: string | null
  transactionType: TransactionTypeDto
  dateTimeIso: string
  description?: string | null
  currency: string
  accountId?: string | null
  fromAccount?: string | null
  toAccount?: string | null
  balanceAfter?: string | null
  updatedAtIso: string
}

export interface ListTransactionsRequest {
  query?: string | null
  type?: string | null
  category?: string | null
  accountId?: string | null
  limit?: number
  offset?: number
}

export interface ListTransactionsResponse {
  items: CompanionTransactionDto[]
  totalCount: number
}

export interface UpsertTransactionRequest {
  id?: number | null
  amount: string
  merchantName: string
  category: string
  subcategory?: string | null
  transactionType: TransactionTypeDto
  dateTimeIso?: string | null
  description?: string | null
  currency: string
  accountId?: string | null
  toAccountId?: string | null
}

export interface BulkUpdateTransactionsRequest {
  ids: number[]
  category?: string | null
  subcategory?: string | null
  transactionType?: string | null
  accountId?: string | null
  appendNoteTag?: string | null
}

export interface ParsedTransactionDraftDto {
  amount: string
  merchantName: string
  transactionType: TransactionTypeDto
  bankName: string
  accountId?: string | null
  category: string
  subcategory: string
  description: string
  dateTimeIso?: string | null
}

export interface CompanionSubcategoryDto {
  id: number
  categoryId: number
  name: string
  color: string
  iconName?: string | null
}

export interface CompanionCategoryDto {
  id: number
  name: string
  description: string
  color: string
  categoryType: 'EXPENSE' | 'INCOME' | string
  isSystem: boolean
  iconName?: string | null
  subcategories: CompanionSubcategoryDto[]
}

export interface CreateCategoryRequest {
  name: string
  description?: string
  color: string
  categoryType: 'EXPENSE' | 'INCOME'
}

export interface CompanionBudgetDto {
  id: number
  name: string
  amount: string
  spent: string
  remaining: string
  percentUsed: number
  isOverBudget: boolean
  currency: string
  year: number
  month: number
  periodType: string
  color: string
  daysRemaining: number
  updatedAtIso: string
}

export interface UpsertBudgetRequest {
  id?: number | null
  name: string
  amount: string
  currency: string
  year: number
  month: number
  color: string
}

export interface CompanionSubscriptionDto {
  id: number
  merchantName: string
  amount: string
  currency: string
  nextPaymentDateIso?: string | null
  state: 'ACTIVE' | 'HIDDEN' | string
  bankName?: string | null
  category?: string | null
  billingCycle?: string | null
  updatedAtIso: string
}

export interface UpsertSubscriptionRequest {
  id?: number | null
  merchantName: string
  amount: string
  currency: string
  nextPaymentDateIso?: string | null
  bankName?: string | null
  category?: string | null
  billingCycle?: string | null
  state: 'ACTIVE' | 'HIDDEN'
}

export interface CompanionShortcutDto {
  id: string
  title: string
  nlpText: string
  merchantName: string
  amount: string
  category: string
  transactionType: TransactionTypeDto
  accountId?: string | null
  createdAtIso: string
}

export interface GlobalSearchResponse {
  transactions: CompanionTransactionDto[]
  accounts: CompanionAccountDto[]
  cards: CompanionCardDto[]
  budgets: CompanionBudgetDto[]
}

export interface PhoneThemeStateDto {
  isDark: boolean
  isAmoled: boolean
  themeStyle: string
  accentName: string
  accentHex: string
  suggestedWebThemeId: string
}

export interface WebCompanionPreferencesDto {
  syncPhoneTheme: boolean
  themeId: string
  customAccentHex?: string | null
  fontPairing: string
  density: string
  railCollapsed: boolean
  privacyMask: boolean
  defaultRoute: string
  idleLockMinutes: number
  rememberHost: boolean
}

export interface CompanionBootstrapSettingsDto {
  phoneTheme: PhoneThemeStateDto
  webPreferences: WebCompanionPreferencesDto
}

export interface ApiErrorResponse {
  code: string
  message: string
}

export interface ConnectionCredentials {
  baseUrl: string
  password: string
  clientLabel?: string
  rememberMe?: boolean
}

export type ConnectionPhase = 'disconnected' | 'connecting' | 'connected' | 'error'

export type WsStatus = 'offline' | 'connecting' | 'live' | 'reconnecting'
