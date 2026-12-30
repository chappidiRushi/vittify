package com.reddy.vittify.presentation.ui.features.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifySearchBar
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.icons.DollarCircle
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.NotificationBing
import com.reddy.vittify.presentation.ui.icons.SecuritySafe
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay

private val SUPPORTED_LANGUAGES: List<Pair<String, String>> = listOf(
    "en" to "English",
    "af" to "Afrikaans",
    "ar" to "العربية (Arabic)",
    "az" to "Azərbaycan (Azerbaijani)",
    "bg" to "Български (Bulgarian)",
    "bn" to "বাংলা (Bengali)",
    "bo" to "བོད་སྐད་ (Tibetan)",
    "ca" to "Català (Catalan)",
    "cs" to "Čeština (Czech)",
    "da" to "Dansk (Danish)",
    "de" to "Deutsch (German)",
    "dz" to "རྫོང་ཁ་ (Dzongkha)",
    "el" to "Ελληνικά (Greek)",
    "es" to "Español (Spanish)",
    "fa" to "فارسی (Persian)",
    "fr" to "Français (French)",
    "gu" to "ગુજરાતી (Gujarati)",
    "haw" to "ʻŌlelo Hawaiʻi (Hawaiian)",
    "he" to "עברית (Hebrew)",
    "hi" to "हिन्दी (Hindi)",
    "hr" to "Hrvatski (Croatian)",
    "hu" to "Magyar (Hungarian)",
    "id" to "Bahasa Indonesia (Indonesian)",
    "is" to "Íslenska (Icelandic)",
    "it" to "Italiano (Italian)",
    "ja" to "日本語 (Japanese)",
    "kab" to "Taqbaylit (Kabyle)",
    "kn" to "ಕನ್ನಡ (Kannada)",
    "ks" to "कश्मीरी (Kashmiri)",
    "la" to "Latina (Latin)",
    "ml" to "മലയാളം (Malayalam)",
    "mr" to "मराठी (Marathi)",
    "ne" to "नेपाली (Nepali)",
    "nl" to "Nederlands (Dutch)",
    "no" to "Norsk (Norwegian)",
    "ny" to "Chichewa (Nyanja)",
    "or" to "ଓଡ଼ିଆ (Odia)",
    "os" to "Ирон (Ossetian)",
    "pa" to "ਪੰਜਾਬੀ (Punjabi)",
    "pl" to "Polski (Polish)",
    "pt" to "Português (Portuguese)",
    "ro" to "Română (Romanian)",
    "ru" to "Русский (Russian)",
    "sk" to "Slovenčina (Slovak)",
    "sl" to "Slovenščina (Slovenian)",
    "sv" to "Svenska (Swedish)",
    "ta" to "தமிழ் (Tamil)",
    "te" to "తెలుగు (Telugu)",
    "th" to "ไทย (Thai)",
    "tk" to "Türkmençe (Turkmen)",
    "tr" to "Türkçe (Turkish)",
    "uk" to "Українська (Ukrainian)",
    "ur" to "اردو (Urdu)",
    "uz" to "Oʻzbekcha (Uzbek)",
    "val" to "Valencian",
    "vi" to "Tiếng Việt (Vietnamese)",
    "zh" to "中文 (Chinese)"
)

@Immutable
private data class SettingsHubRowModel(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tone: VittifyBadgeTone,
    val badgeShape: VittifyBadgeShape,
    val onClick: () -> Unit
)

@Immutable
private data class SettingsMoneySetupTile(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tone: VittifyBadgeTone,
    val badgeShape: VittifyBadgeShape,
    val onClick: () -> Unit
)

@Immutable
private data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: String,
    val icon: ImageVector,
    val tone: VittifyBadgeTone,
    val badgeShape: VittifyBadgeShape,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    targetSettingId: String? = null,
    onNavigateBack: () -> Unit = {},
    onNavigateToCategories: () -> Unit = {},
    onNavigateToPeopleAndTags: () -> Unit = {},
    onNavigateToCategoriesAndTags: () -> Unit = onNavigateToCategories,
    onNavigateToManageAccounts: () -> Unit = {},
    onNavigateToRules: () -> Unit = {},
    onNavigateToAppearance: () -> Unit = {},
    onNavigateToCustomization: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToAutoCapture: () -> Unit = {},
    onNavigateToSms: () -> Unit = onNavigateToAutoCapture,
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToTransactionsAndCurrency: () -> Unit = {},
    onNavigateToWebhooks: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToDataPrivacy: () -> Unit = {},
    onNavigateToBackupImportReports: () -> Unit = {},
    onNavigateToCloudBackup: () -> Unit = onNavigateToBackupImportReports,
    onNavigateToSyncAndDevices: () -> Unit = {},
    onNavigateToWebCompanion: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onNavigateToP2pSync: () -> Unit = {},
    onNavigateToCoupleTracker: () -> Unit = onNavigateToSyncAndDevices,
    onNavigateToAboutAndDeveloper: () -> Unit = {},
    onNavigateToAbout: () -> Unit = onNavigateToAboutAndDeveloper,
    onNavigateToCurrency: () -> Unit = onNavigateToTransactionsAndCurrency,
    onNavigateToPdfReport: () -> Unit = {},
    onNavigateToAi: () -> Unit = {},
    onNavigateToManageArchivedTransactions: () -> Unit = {},
    onNavigateToTransactionSettings: () -> Unit = onNavigateToTransactionsAndCurrency,
    onNavigateToDeveloper: () -> Unit = {},
    onNavigateWithDeepLink: (String, String?) -> Unit = { _, _ -> },
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val headerState by settingsViewModel.hubHeaderState.collectAsStateWithLifecycle()
    val googleDriveEmail by settingsViewModel.googleDriveEmail.collectAsStateWithLifecycle()

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var highlightedSettingId by remember { mutableStateOf<String?>(null) }
    var showLanguageBottomSheet by remember { mutableStateOf(false) }

    val bringIntoViewRequesters = remember {
        listOf(
            "profile", "accounts", "categories", "budgets", "rules",
            "auto_capture", "notifications", "transactions_currency", "ai",
            "backup_import_reports", "sync_devices",
            "appearance", "language", "data_privacy", "about_developer"
        ).associateWith { BringIntoViewRequester() }
    }

    LaunchedEffect(targetSettingId) {
        targetSettingId?.let { id ->
            val mappedId = when (id) {
                "sms" -> "auto_capture"
                "transaction_settings", "currency" -> "transactions_currency"
                "cloud_backup", "pdf_report" -> "backup_import_reports"
                "couple_tracker", "web_companion", "webhooks" -> "sync_devices"
                "customization" -> "appearance"
                "archived_transactions" -> "data_privacy"
                "about", "developer" -> "about_developer"
                else -> id
            }
            delay(300)
            bringIntoViewRequesters[mappedId]?.bringIntoView()
            highlightedSettingId = mappedId
            delay(2500)
            highlightedSettingId = null
        }
    }

    val configuration = LocalConfiguration.current
    val currentLanguageCode = remember(configuration) {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (!locales.isEmpty) {
            locales.get(0)?.language ?: "en"
        } else {
            Locale.getDefault().language
        }
    }
    val currentLanguageName = remember(currentLanguageCode) {
        SUPPORTED_LANGUAGES.firstOrNull { it.first == currentLanguageCode }?.second
            ?: Locale.forLanguageTag(currentLanguageCode).displayName
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    }

    val moneySetupRow1 = remember(onNavigateToManageAccounts, onNavigateToCategoriesAndTags) {
        listOf(
            SettingsMoneySetupTile(
                id = "accounts",
                title = "Accounts & Cards",
                subtitle = "Bank & card balances",
                icon = Icons.Rounded.AccountBalance,
                tone = VittifyBadgeTone.BLUE,
                badgeShape = VittifyBadgeShape.Squircle,
                onClick = onNavigateToManageAccounts
            ),
            SettingsMoneySetupTile(
                id = "categories",
                title = "Categories & Tags",
                subtitle = "Categories, people & tags",
                icon = Icons.Rounded.Category,
                tone = VittifyBadgeTone.ORANGE,
                badgeShape = VittifyBadgeShape.Pentagon,
                onClick = onNavigateToCategoriesAndTags
            )
        )
    }

    val moneySetupRow2 = remember(onNavigateToBudgets, onNavigateToRules) {
        listOf(
            SettingsMoneySetupTile(
                id = "budgets",
                title = "Budgets",
                subtitle = "Monthly limits",
                icon = Iconax.DollarCircle,
                tone = VittifyBadgeTone.GREEN,
                badgeShape = VittifyBadgeShape.Flower,
                onClick = onNavigateToBudgets
            ),
            SettingsMoneySetupTile(
                id = "rules",
                title = "Smart Rules",
                subtitle = "Auto-categorize entries",
                icon = Icons.Rounded.AutoFixHigh,
                tone = VittifyBadgeTone.PURPLE,
                badgeShape = VittifyBadgeShape.Scallop,
                onClick = onNavigateToRules
            )
        )
    }

    val captureBehaviorRows = persistentListOf(
        SettingsHubRowModel(
            id = "auto_capture",
            title = "Auto-Capture",
            subtitle = "SMS parser, bank push & popup review",
            icon = Icons.Rounded.Sms,
            tone = VittifyBadgeTone.PURPLE,
            badgeShape = VittifyBadgeShape.Pentagon,
            onClick = onNavigateToAutoCapture
        ),
        SettingsHubRowModel(
            id = "notifications",
            title = "Notifications & Reminders",
            subtitle = "Daily scan alerts & upcoming bills",
            icon = Iconax.NotificationBing,
            tone = VittifyBadgeTone.ORANGE,
            badgeShape = VittifyBadgeShape.Circle,
            onClick = onNavigateToNotifications
        ),
        SettingsHubRowModel(
            id = "transactions_currency",
            title = "Transactions & Currency",
            subtitle = "Entry defaults, display currency & FX",
            icon = Iconax.DollarCircle,
            tone = VittifyBadgeTone.GREEN,
            badgeShape = VittifyBadgeShape.TiltedOval,
            onClick = onNavigateToTransactionsAndCurrency
        ),
        SettingsHubRowModel(
            id = "ai",
            title = stringResource(R.string.ai_integration),
            subtitle = "Gemini smart add & parsing",
            icon = Icons.Rounded.AutoAwesome,
            tone = VittifyBadgeTone.BLUE,
            badgeShape = VittifyBadgeShape.Flower,
            onClick = onNavigateToAi
        )
    )

    val cloudSubtitle = googleDriveEmail?.let {
        stringResource(R.string.syncing_with, it)
    } ?: "Cloud sync, imports & PDF statements"

    val syncSubtitle = if (headerState.isWebhookModeEnabled) {
        "Partner sync, web companion & webhooks"
    } else {
        "Partner sync & local web companion"
    }

    val backupSyncRows = persistentListOf(
        SettingsHubRowModel(
            id = "backup_import_reports",
            title = "Backup, Import & Reports",
            subtitle = cloudSubtitle,
            icon = Icons.Rounded.CloudSync,
            tone = VittifyBadgeTone.CYAN,
            badgeShape = VittifyBadgeShape.Clover,
            onClick = onNavigateToBackupImportReports
        ),
        SettingsHubRowModel(
            id = "sync_devices",
            title = "Sync & Connected Devices",
            subtitle = syncSubtitle,
            icon = Icons.Rounded.Laptop,
            tone = VittifyBadgeTone.PINK,
            badgeShape = VittifyBadgeShape.Scallop,
            onClick = onNavigateToSyncAndDevices
        )
    )

    val appPrivacyRows = persistentListOf(
        SettingsHubRowModel(
            id = "appearance",
            title = "Appearance & Navigation",
            subtitle = "Theme, fonts, nav style & search",
            icon = Icons.Rounded.Palette,
            tone = VittifyBadgeTone.ORANGE,
            badgeShape = VittifyBadgeShape.Flower,
            onClick = onNavigateToAppearance
        ),
        SettingsHubRowModel(
            id = "language",
            title = stringResource(R.string.language),
            subtitle = currentLanguageName,
            icon = Icons.Rounded.Translate,
            tone = VittifyBadgeTone.BLUE,
            badgeShape = VittifyBadgeShape.Circle,
            onClick = { showLanguageBottomSheet = true }
        ),
        SettingsHubRowModel(
            id = "data_privacy",
            title = "Privacy & Data Health",
            subtitle = "App lock, cleanup & deleted items",
            icon = Iconax.SecuritySafe,
            tone = VittifyBadgeTone.GREEN,
            badgeShape = VittifyBadgeShape.Squircle,
            onClick = onNavigateToDataPrivacy
        ),
        SettingsHubRowModel(
            id = "about_developer",
            title = "About & Developer",
            subtitle = "Version, updates, legal & debug tools",
            icon = Icons.Rounded.Info,
            tone = VittifyBadgeTone.NEUTRAL,
            badgeShape = VittifyBadgeShape.Pentagon,
            onClick = onNavigateToAboutAndDeveloper
        )
    )

    val searchIndex = remember(headerState.isWebhookModeEnabled, currentLanguageName, googleDriveEmail) {
        buildList {
            // Money Setup
            add(
                SettingsSearchEntry(
                    id = "s_accounts",
                    title = "Accounts & Cards",
                    subtitle = "Manage bank accounts, cards, and balances",
                    keywords = "accounts cards bank balance credit debit",
                    icon = Icons.Rounded.AccountBalance,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    onClick = onNavigateToManageAccounts
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_categories",
                    title = "Categories",
                    subtitle = "Categories & Tags • Expense, income, credit & investment categories",
                    keywords = "categories subcategories budget type",
                    icon = Icons.Rounded.Category,
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Pentagon,
                    onClick = onNavigateToCategoriesAndTags
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_people",
                    title = "People & Ledger",
                    subtitle = "Categories & Tags • Split expenses & track person balances",
                    keywords = "people person ledger lend owe split",
                    icon = Icons.Rounded.Group,
                    tone = VittifyBadgeTone.PURPLE,
                    badgeShape = VittifyBadgeShape.Circle,
                    onClick = { onNavigateWithDeepLink("categories", "people") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_tags",
                    title = "Tags / Events",
                    subtitle = "Categories & Tags • Track trips, weddings, or custom event tags",
                    keywords = "tags events trips labels",
                    icon = Icons.Rounded.LocalOffer,
                    tone = VittifyBadgeTone.CYAN,
                    badgeShape = VittifyBadgeShape.TiltedOval,
                    onClick = { onNavigateWithDeepLink("categories", "tags") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_budgets",
                    title = "Budgets",
                    subtitle = "Monthly and category spending budgets",
                    keywords = "budgets limits spending cap",
                    icon = Iconax.DollarCircle,
                    tone = VittifyBadgeTone.GREEN,
                    badgeShape = VittifyBadgeShape.Flower,
                    onClick = onNavigateToBudgets
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_rules",
                    title = "Smart Rules",
                    subtitle = "Automated transaction categorization & renaming rules",
                    keywords = "rules smart auto categorize merchant pattern",
                    icon = Icons.Rounded.AutoFixHigh,
                    tone = VittifyBadgeTone.PURPLE,
                    badgeShape = VittifyBadgeShape.Scallop,
                    onClick = onNavigateToRules
                )
            )

            // Auto-Capture
            add(
                SettingsSearchEntry(
                    id = "s_sms_scan",
                    title = "SMS Scanning & Scan Period",
                    subtitle = "Auto-Capture • Rescan SMS, period window & category-for-SMS",
                    keywords = "sms scanning rescan period days unrecognized category for sms",
                    icon = Icons.Rounded.Sms,
                    tone = VittifyBadgeTone.PURPLE,
                    badgeShape = VittifyBadgeShape.Pentagon,
                    onClick = { onNavigateWithDeepLink("autocapture", "scan-range") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_bank_push",
                    title = "Bank Push Notifications",
                    subtitle = "Auto-Capture • Capture real-time GPay & bank app notifications",
                    keywords = "bank push notification listener gpay phonepe paytm",
                    icon = Icons.Rounded.Sms,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Circle,
                    onClick = { onNavigateWithDeepLink("autocapture", "bank-push-notifications") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_popup",
                    title = "Transaction Review Popup",
                    subtitle = "Auto-Capture • Overlay card after detected SMS/push transactions",
                    keywords = "popup review overlay display over other apps",
                    icon = Icons.Rounded.Sms,
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    onClick = { onNavigateWithDeepLink("autocapture", "transaction-popup") }
                )
            )

            // Notifications & Reminders
            add(
                SettingsSearchEntry(
                    id = "s_reminders",
                    title = "Daily Scan Reminders & Alert Time",
                    subtitle = "Notifications & Reminders • Daily reminder schedule & upcoming bills",
                    keywords = "notifications reminders daily alert time upcoming bills subscriptions",
                    icon = Iconax.NotificationBing,
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Circle,
                    onClick = { onNavigateWithDeepLink("notifications", "remind-transactions") }
                )
            )

            // Transactions & Currency
            add(
                SettingsSearchEntry(
                    id = "s_tx_behavior",
                    title = "Transaction Entry Defaults",
                    subtitle = "Transactions & Currency • Category as merchant, fixed account order, direct edit",
                    keywords = "category as merchant account order direct field editing description",
                    icon = Iconax.DollarCircle,
                    tone = VittifyBadgeTone.GREEN,
                    badgeShape = VittifyBadgeShape.TiltedOval,
                    onClick = { onNavigateWithDeepLink("transactions-currency", "use-category-as-merchant") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_currency",
                    title = "Display Currency, Entry Currency & Exchange Rates",
                    subtitle = "Transactions & Currency • Multi-currency totals & custom rates",
                    keywords = "currency primary display default entry exchange rate fx USD INR EUR",
                    icon = Iconax.DollarCircle,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    onClick = { onNavigateWithDeepLink("transactions-currency", "unified-currency") }
                )
            )

            // AI
            add(
                SettingsSearchEntry(
                    id = "s_ai",
                    title = "Vittify AI (Gemini)",
                    subtitle = "API key, model picker & smart quick-add context",
                    keywords = "ai gemini api key model quick add",
                    icon = Icons.Rounded.AutoAwesome,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Flower,
                    onClick = { onNavigateWithDeepLink("ai", "api-key") }
                )
            )

            // Backup, Import & Reports
            add(
                SettingsSearchEntry(
                    id = "s_backup",
                    title = "Cloud Backup (Google Drive / WebDAV)",
                    subtitle = "Backup, Import & Reports • Cloud storage, schedule & E2E passphrase",
                    keywords = "backup google drive webdav nextcloud schedule retention e2e passphrase export",
                    icon = Icons.Rounded.CloudSync,
                    tone = VittifyBadgeTone.CYAN,
                    badgeShape = VittifyBadgeShape.Clover,
                    onClick = { onNavigateWithDeepLink("backup", "google-drive") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_import",
                    title = "Import Backup / Excel / Cashew / CSV / PDF",
                    subtitle = "Backup, Import & Reports • Restore or import financial files",
                    keywords = "import restore zip cashew csv excel pdf statement",
                    icon = Icons.Rounded.CloudSync,
                    tone = VittifyBadgeTone.GREEN,
                    badgeShape = VittifyBadgeShape.Squircle,
                    onClick = { onNavigateWithDeepLink("backup", "import-tab") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_pdf_report",
                    title = "Export Statement PDF",
                    subtitle = "Backup, Import & Reports • Generate filtered bank-style PDF reports",
                    keywords = "pdf statement report export ledger date range download",
                    icon = Icons.Rounded.CloudSync,
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Pentagon,
                    onClick = { onNavigateWithDeepLink("backup", "statements") }
                )
            )

            // Sync & Connected Devices
            add(
                SettingsSearchEntry(
                    id = "s_partner",
                    title = "Partner Sync",
                    subtitle = "Sync & Connected Devices • Encrypted P2P couple ledger sync",
                    keywords = "partner sync couple p2p qr nearby webrtc",
                    icon = Icons.Rounded.Laptop,
                    tone = VittifyBadgeTone.PINK,
                    badgeShape = VittifyBadgeShape.Circle,
                    onClick = { onNavigateWithDeepLink("sync_devices", "partner-sync") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_web",
                    title = "Web Companion",
                    subtitle = "Sync & Connected Devices • Manage finances from local Wi-Fi browser",
                    keywords = "web companion browser wifi local qr port password",
                    icon = Icons.Rounded.Laptop,
                    tone = VittifyBadgeTone.PURPLE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    onClick = { onNavigateWithDeepLink("sync_devices", "web-companion") }
                )
            )
            if (headerState.isWebhookModeEnabled) {
                add(
                    SettingsSearchEntry(
                        id = "s_webhooks",
                        title = "Webhooks",
                        subtitle = "Sync & Connected Devices • Outbound API sync profiles",
                        keywords = "webhooks api endpoint sync",
                        icon = Icons.Rounded.Webhook,
                        tone = VittifyBadgeTone.ORANGE,
                        badgeShape = VittifyBadgeShape.Scallop,
                        onClick = { onNavigateWithDeepLink("sync_devices", "webhooks") }
                    )
                )
            }

            // Appearance & Navigation
            add(
                SettingsSearchEntry(
                    id = "s_theme",
                    title = "Theme Mode, AMOLED Black & Colors",
                    subtitle = "Appearance & Navigation • Light/dark, Material You & curated palettes",
                    keywords = "theme mode amoled black dynamic palette seed color fonts effects geometry",
                    icon = Icons.Rounded.Palette,
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Flower,
                    onClick = { onNavigateWithDeepLink("appearance", "theme-mode") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_nav_search",
                    title = "Navigation Style, App Logo & Global Search",
                    subtitle = "Appearance & Navigation • Floating/docked nav bar & search scopes",
                    keywords = "navigation style floating docked labels pill app logo global search settings",
                    icon = Icons.Rounded.Search,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Scallop,
                    onClick = { onNavigateWithDeepLink("appearance", "global-search") }
                )
            )

            // Language
            add(
                SettingsSearchEntry(
                    id = "s_language",
                    title = "Language ($currentLanguageName)",
                    subtitle = "Choose from 58 app display languages",
                    keywords = "language locale translate hindi tamil telugu spanish french",
                    icon = Icons.Rounded.Translate,
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Circle,
                    onClick = { showLanguageBottomSheet = true }
                )
            )

            // Privacy & Data Health
            add(
                SettingsSearchEntry(
                    id = "s_applock",
                    title = "App Lock & Timeout",
                    subtitle = "Privacy & Data Health • Biometric / device lock & auto-lock delay",
                    keywords = "app lock biometric fingerprint face timeout security",
                    icon = Icons.Rounded.Lock,
                    tone = VittifyBadgeTone.GREEN,
                    badgeShape = VittifyBadgeShape.Flower,
                    onClick = { onNavigateWithDeepLink("dataprivacy", "app-lock") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_sanitization",
                    title = "Data Sanitization & Recently Deleted",
                    subtitle = "Privacy & Data Health • Clean duplicates, recover archived & wipe all",
                    keywords = "data sanitization cleanup archived recently deleted trash delete all data wipe",
                    icon = Iconax.SecuritySafe,
                    tone = VittifyBadgeTone.CYAN,
                    badgeShape = VittifyBadgeShape.TiltedOval,
                    onClick = { onNavigateWithDeepLink("dataprivacy", "data-sanitization") }
                )
            )

            // About & Developer
            add(
                SettingsSearchEntry(
                    id = "s_about",
                    title = "About, Updates, FAQ & Legal",
                    subtitle = "About & Developer • App version, release check, guides & policies",
                    keywords = "about version update faq guides privacy terms licenses credits",
                    icon = Icons.Rounded.Info,
                    tone = VittifyBadgeTone.NEUTRAL,
                    badgeShape = VittifyBadgeShape.Circle,
                    onClick = { onNavigateWithDeepLink("about_developer", "about") }
                )
            )
            add(
                SettingsSearchEntry(
                    id = "s_developer",
                    title = "Developer Options",
                    subtitle = "About & Developer • Random data seeder, SMS simulator & webhook toggle",
                    keywords = "developer debug webhook sample data simulate sms showcase",
                    icon = Icons.Rounded.Info,
                    tone = VittifyBadgeTone.RED,
                    badgeShape = VittifyBadgeShape.Pentagon,
                    onClick = { onNavigateWithDeepLink("about_developer", "developer") }
                )
            )
        }
    }

    val filteredSearchResults = remember(searchQuery, searchIndex) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            emptyList()
        } else {
            searchIndex.filter { entry ->
                entry.title.lowercase().contains(q) ||
                    entry.subtitle.lowercase().contains(q) ||
                    entry.keywords.lowercase().contains(q)
            }
        }
    }

    VittifyScreenScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        scrollBehavior = scrollBehavior,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.settings),
                    showBackButton = false
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = spacing.tight,
                bottom = sizes.bottomBarHeight + spacing.standard
            ),
            verticalArrangement = Arrangement.spacedBy(
                if (searchQuery.isBlank()) spacing.section else spacing.compact
            )
        ) {
            item(key = "header_search_setup") {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                    VittifyListItem(
                        modifier = Modifier.settingOptionHighlight(
                            id = "profile",
                            requester = bringIntoViewRequesters["profile"],
                            highlightedId = highlightedSettingId,
                            shape = shapes.forListPosition(ListItemPosition.Single)
                        ),
                        position = ListItemPosition.Single,
                        onClick = onNavigateToProfile,
                        leading = {
                            VittifyProfileAvatar(
                                profileImageUri = headerState.profileImageUri,
                                backgroundColor = headerState.profileBackgroundColor,
                                size = sizes.avatarMd,
                                shape = shapes.pill,
                                contentDescription = headerState.userName.ifBlank { stringResource(R.string.profile) }
                            )
                        },
                        headline = {
                            Text(
                                text = headerState.userName.ifBlank { stringResource(R.string.profile) },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supporting = {
                            Text(
                                text = "Personal Ledger • Edit profile & monthly stats",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )

                    VittifySearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search settings, permissions, backup..."
                    )

                    if (searchQuery.isBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                            VittifySectionHeader(title = "Money Setup")
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                                listOf(moneySetupRow1, moneySetupRow2).forEach { rowTiles ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                                    ) {
                                        rowTiles.forEach { tile ->
                                            MoneySetupGridTile(
                                                tile = tile,
                                                requester = bringIntoViewRequesters[tile.id],
                                                highlightedSettingId = highlightedSettingId,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (searchQuery.isNotBlank()) {
                if (filteredSearchResults.isEmpty()) {
                    item(key = "search_empty") {
                        VittifyStateView(
                            mode = VittifyStateMode.Empty,
                            title = "No matching settings",
                            message = "Try searching for SMS, backup, lock, currency, or theme.",
                            icon = Icons.Rounded.Search
                        )
                    }
                } else {
                    item(key = "search_results_group") {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
                            filteredSearchResults.forEachIndexed { index, entry ->
                                val position = ListItemPosition.from(index, filteredSearchResults.size)
                                VittifyListItem(
                                    position = position,
                                    onClick = entry.onClick,
                                    leading = {
                                        VittifyCategoryBadge(
                                            iconSpec = VittifyIconSpec.Vector(entry.icon),
                                            tone = entry.tone,
                                            badgeShape = entry.badgeShape,
                                            badgeSize = sizes.settingsBadge,
                                            iconSize = sizes.iconLg
                                        )
                                    },
                                    headline = {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    supporting = {
                                        Text(
                                            text = entry.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailing = {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            } else {

                item(key = "capture_behavior_group") {
                    SettingsHubGroup(
                        title = "Capture & Behavior",
                        rows = captureBehaviorRows,
                        highlightedSettingId = highlightedSettingId,
                        bringIntoViewRequesters = bringIntoViewRequesters
                    )
                }

                item(key = "backup_sync_group") {
                    SettingsHubGroup(
                        title = "Backup, Sync & Devices",
                        rows = backupSyncRows,
                        highlightedSettingId = highlightedSettingId,
                        bringIntoViewRequesters = bringIntoViewRequesters
                    )
                }

                item(key = "app_privacy_group") {
                    SettingsHubGroup(
                        title = "App, Privacy & Info",
                        rows = appPrivacyRows,
                        highlightedSettingId = highlightedSettingId,
                        bringIntoViewRequesters = bringIntoViewRequesters
                    )
                }
            }
        }
    }

    if (showLanguageBottomSheet) {
        val options = remember {
            SUPPORTED_LANGUAGES.map { (code, name) ->
                VittifySelectionOption(
                    key = code,
                    title = name,
                    trailingText = code.uppercase()
                )
            }.toImmutableList()
        }
        VittifySelectionBottomSheet(
            title = stringResource(R.string.language),
            options = options,
            selectedKeys = persistentSetOf(currentLanguageCode),
            searchable = true,
            searchPlaceholder = stringResource(R.string.language),
            onSingleSelect = { code ->
                showLanguageBottomSheet = false
                val localeList = if (code == "en") {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(code)
                }
                AppCompatDelegate.setApplicationLocales(localeList)
            },
            onDismiss = { showLanguageBottomSheet = false }
        )
    }
}

@Composable
private fun MoneySetupGridTile(
    tile: SettingsMoneySetupTile,
    requester: BringIntoViewRequester?,
    highlightedSettingId: String?,
    modifier: Modifier = Modifier
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    VittifyPlatter(
        modifier = modifier.settingOptionHighlight(
            id = tile.id,
            requester = requester,
            highlightedId = highlightedSettingId,
            shape = shapes.large
        ),
        shape = shapes.large,
        containerColor = VittifyTheme.platterColor(MaterialTheme.colorScheme.surfaceContainer),
        onClick = tile.onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(tile.icon),
                    tone = tile.tone,
                    badgeShape = tile.badgeShape,
                    badgeSize = sizes.settingsBadge,
                    iconSize = sizes.iconLg
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.hairline)) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SettingsHubGroup(
    title: String,
    rows: ImmutableList<SettingsHubRowModel>,
    highlightedSettingId: String?,
    bringIntoViewRequesters: Map<String, BringIntoViewRequester>
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
        VittifySectionHeader(title = title)
        Column(verticalArrangement = Arrangement.spacedBy(spacing.segmentedGap)) {
            rows.forEachIndexed { index, row ->
                val position = ListItemPosition.from(index, rows.size)
                VittifyListItem(
                    modifier = Modifier.settingOptionHighlight(
                        id = row.id,
                        requester = bringIntoViewRequesters[row.id],
                        highlightedId = highlightedSettingId,
                        shape = shapes.forListPosition(position)
                    ),
                    position = position,
                    onClick = row.onClick,
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(row.icon),
                            tone = row.tone,
                            badgeShape = row.badgeShape,
                            badgeSize = sizes.settingsBadge,
                            iconSize = sizes.iconLg
                        )
                    },
                    headline = {
                        Text(
                            text = row.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supporting = {
                        Text(
                            text = row.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }
    }
}
