package com.reddy.vittify.presentation.ui.features.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionBottomSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifySelectionOption
import com.reddy.vittify.presentation.ui.theme.settingOptionHighlight
import com.reddy.vittify.presentation.ui.icons.BagTimer
import com.reddy.vittify.presentation.ui.icons.Box2
import com.reddy.vittify.presentation.ui.icons.Clock
import com.reddy.vittify.presentation.ui.icons.CodeCircle
import com.reddy.vittify.presentation.ui.icons.DollarCircle
import com.reddy.vittify.presentation.ui.icons.Fireworks7
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.ImportArrow01
import com.reddy.vittify.presentation.ui.icons.NotificationBing
import com.reddy.vittify.presentation.ui.icons.SecuritySafe
import com.reddy.vittify.presentation.ui.icons.Status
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
    val icon: ImageVector? = null,
    val tone: VittifyBadgeTone = VittifyBadgeTone.BLUE,
    val badgeShape: VittifyBadgeShape = VittifyBadgeShape.Squircle,
    val useProfileAvatar: Boolean = false,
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
    onNavigateToManageAccounts: () -> Unit = {},
    onNavigateToRules: () -> Unit = {},
    onNavigateToAppearance: () -> Unit = {},
    onNavigateToCustomization: () -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onNavigateToSms: () -> Unit = {},
    onNavigateToNotifications: () -> Unit = {},
    onNavigateToWebhooks: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToDataPrivacy: () -> Unit = {},
    onNavigateToCloudBackup: () -> Unit = {},
    onNavigateToWebCompanion: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onNavigateToP2pSync: () -> Unit = {},
    onNavigateToCoupleTracker: () -> Unit = {},
    onNavigateToAbout: () -> Unit = {},
    onNavigateToCurrency: () -> Unit = {},
    onNavigateToPdfReport: () -> Unit = {},
    onNavigateToAi: () -> Unit = {},
    onNavigateToManageArchivedTransactions: () -> Unit = {},
    onNavigateToTransactionSettings: () -> Unit = {},
    onNavigateToDeveloper: () -> Unit = {},
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val headerState by settingsViewModel.hubHeaderState.collectAsStateWithLifecycle()
    val googleDriveEmail by settingsViewModel.googleDriveEmail.collectAsStateWithLifecycle()

    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var isPersonalizationExpanded by rememberSaveable { mutableStateOf(true) }
    var isFinancesExpanded by rememberSaveable { mutableStateOf(true) }
    var isDataSyncExpanded by rememberSaveable { mutableStateOf(true) }
    var isSystemSecurityExpanded by rememberSaveable { mutableStateOf(true) }
    var highlightedSettingId by remember { mutableStateOf<String?>(null) }
    var showLanguageBottomSheet by remember { mutableStateOf(false) }

    val bringIntoViewRequesters = remember {
        listOf(
            "profile", "appearance", "language", "currency", "notifications",
            "accounts", "categories", "budgets", "rules", "transaction_settings",
            "sms", "couple_tracker", "webhooks",
            "pdf_report", "cloud_backup", "web_companion", "archived_transactions",
            "data_privacy", "ai", "customization", "about", "developer"
        ).associateWith { BringIntoViewRequester() }
    }

    LaunchedEffect(targetSettingId) {
        targetSettingId?.let { id ->
            when (id) {
                "profile", "appearance", "language", "currency", "notifications" -> isPersonalizationExpanded = true
                "accounts", "budgets", "categories", "rules", "transaction_settings", "sms", "couple_tracker", "webhooks" -> isFinancesExpanded = true
                "pdf_report", "cloud_backup", "web_companion", "archived_transactions" -> isDataSyncExpanded = true
                "data_privacy", "ai", "customization", "about", "developer" -> isSystemSecurityExpanded = true
            }
            delay(300)
            bringIntoViewRequesters[id]?.bringIntoView()
            highlightedSettingId = id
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
    }

    val personalizationRows = listOf(
        SettingsHubRowModel(
            id = "profile",
            title = headerState.userName.ifBlank { stringResource(R.string.default_user_name) },
            subtitle = stringResource(R.string.profile_setup_prompt),
            useProfileAvatar = true,
            onClick = onNavigateToProfile
        ),
        SettingsHubRowModel(
            id = "appearance",
            title = stringResource(R.string.appearance),
            subtitle = stringResource(R.string.appearance_subtitle),
            icon = Icons.Rounded.Palette,
            tone = VittifyBadgeTone.ORANGE,
            badgeShape = VittifyBadgeShape.Pentagon,
            onClick = onNavigateToAppearance
        ),
        SettingsHubRowModel(
            id = "language",
            title = stringResource(R.string.language),
            subtitle = currentLanguageName,
            icon = Icons.Rounded.Translate,
            tone = VittifyBadgeTone.BLUE,
            badgeShape = VittifyBadgeShape.Clover,
            onClick = { showLanguageBottomSheet = true }
        ),
        SettingsHubRowModel(
            id = "currency",
            title = stringResource(R.string.currency),
            subtitle = stringResource(R.string.currency_subtitle),
            icon = Iconax.DollarCircle,
            tone = VittifyBadgeTone.GREEN,
            badgeShape = VittifyBadgeShape.Circle,
            onClick = onNavigateToCurrency
        ),
        SettingsHubRowModel(
            id = "notifications",
            title = stringResource(R.string.notifications),
            subtitle = stringResource(R.string.notifications_subtitle),
            icon = Iconax.NotificationBing,
            tone = VittifyBadgeTone.PURPLE,
            badgeShape = VittifyBadgeShape.Flower,
            onClick = onNavigateToNotifications
        )
    ).toImmutableList()

    val financesRows = buildList {
        add(
            SettingsHubRowModel(
                id = "accounts",
                title = stringResource(R.string.accounts_and_cards),
                subtitle = stringResource(R.string.accounts_subtitle),
                icon = Icons.Rounded.AccountBalance,
                tone = VittifyBadgeTone.RED,
                badgeShape = VittifyBadgeShape.Scallop,
                onClick = onNavigateToManageAccounts
            )
        )
        add(
            SettingsHubRowModel(
                id = "categories",
                title = stringResource(R.string.categories),
                subtitle = stringResource(R.string.categories_subtitle),
                icon = Iconax.Box2,
                tone = VittifyBadgeTone.CYAN,
                badgeShape = VittifyBadgeShape.Pentagon,
                onClick = onNavigateToCategories
            )
        )
        add(
            SettingsHubRowModel(
                id = "people_and_tags",
                title = "People & Tags",
                subtitle = "Track events, family spending & balances",
                icon = Icons.Rounded.Group,
                tone = VittifyBadgeTone.PURPLE,
                badgeShape = VittifyBadgeShape.Clover,
                onClick = onNavigateToPeopleAndTags
            )
        )
        add(
            SettingsHubRowModel(
                id = "budgets",
                title = stringResource(R.string.budgets),
                subtitle = stringResource(R.string.budgets_subtitle),
                icon = Iconax.Status,
                tone = VittifyBadgeTone.GREEN,
                badgeShape = VittifyBadgeShape.Clover,
                onClick = onNavigateToBudgets
            )
        )
        add(
            SettingsHubRowModel(
                id = "rules",
                title = stringResource(R.string.rules),
                subtitle = stringResource(R.string.rules_subtitle),
                icon = Iconax.Fireworks7,
                tone = VittifyBadgeTone.YELLOW,
                badgeShape = VittifyBadgeShape.TiltedOval,
                onClick = onNavigateToRules
            )
        )
        add(
            SettingsHubRowModel(
                id = "transaction_settings",
                title = stringResource(R.string.transaction_settings),
                subtitle = stringResource(R.string.transaction_settings_desc),
                icon = Icons.Rounded.Tune,
                tone = VittifyBadgeTone.PINK,
                badgeShape = VittifyBadgeShape.Flower,
                onClick = onNavigateToTransactionSettings
            )
        )
        add(
            SettingsHubRowModel(
                id = "sms",
                title = stringResource(R.string.sms_title),
                subtitle = stringResource(R.string.sms_subtitle),
                icon = Iconax.Clock,
                tone = VittifyBadgeTone.BLUE,
                badgeShape = VittifyBadgeShape.Squircle,
                onClick = onNavigateToSms
            )
        )
        add(
            SettingsHubRowModel(
                id = "couple_tracker",
                title = stringResource(R.string.couple_tracker),
                subtitle = stringResource(R.string.couple_tracker_subtitle),
                icon = Icons.Rounded.Favorite,
                tone = VittifyBadgeTone.PINK,
                badgeShape = VittifyBadgeShape.Circle,
                onClick = onNavigateToCoupleTracker
            )
        )
        if (headerState.isWebhookModeEnabled) {
            add(
                SettingsHubRowModel(
                    id = "webhooks",
                    title = stringResource(R.string.webhooks),
                    subtitle = stringResource(R.string.webhooks_subtitle),
                    icon = Icons.Rounded.Webhook,
                    tone = VittifyBadgeTone.ORANGE,
                    badgeShape = VittifyBadgeShape.Scallop,
                    onClick = onNavigateToWebhooks
                )
            )
        }
    }.toImmutableList()

    val cloudSubtitle = googleDriveEmail?.let {
        stringResource(R.string.syncing_with, it)
    } ?: stringResource(R.string.backup_sync_subtitle)

    val dataSyncRows = persistentListOf(
        SettingsHubRowModel(
            id = "pdf_report",
            title = stringResource(R.string.statements_reports_title),
            subtitle = stringResource(R.string.statements_reports_sub),
            icon = Iconax.ImportArrow01,
            tone = VittifyBadgeTone.BLUE,
            badgeShape = VittifyBadgeShape.Pentagon,
            onClick = onNavigateToPdfReport
        ),
        SettingsHubRowModel(
            id = "cloud_backup",
            title = stringResource(R.string.backup_and_sync),
            subtitle = cloudSubtitle,
            icon = Icons.Rounded.CloudSync,
            tone = VittifyBadgeTone.CYAN,
            badgeShape = VittifyBadgeShape.Clover,
            onClick = onNavigateToCloudBackup
        ),
        SettingsHubRowModel(
            id = "web_companion",
            title = stringResource(R.string.web_companion),
            subtitle = stringResource(R.string.web_companion_subtitle),
            icon = Icons.Rounded.Laptop,
            tone = VittifyBadgeTone.PURPLE,
            badgeShape = VittifyBadgeShape.Squircle,
            onClick = onNavigateToWebCompanion
        ),
        SettingsHubRowModel(
            id = "archived_transactions",
            title = stringResource(R.string.manage_archived_transactions),
            subtitle = stringResource(R.string.archived_transactions_subtitle),
            icon = Iconax.BagTimer,
            tone = VittifyBadgeTone.ORANGE,
            badgeShape = VittifyBadgeShape.Flower,
            onClick = onNavigateToManageArchivedTransactions
        )
    )

    val systemSecurityRows = persistentListOf(
        SettingsHubRowModel(
            id = "data_privacy",
            title = stringResource(R.string.data_privacy),
            subtitle = stringResource(R.string.data_privacy_subtitle),
            icon = Iconax.SecuritySafe,
            tone = VittifyBadgeTone.GREEN,
            badgeShape = VittifyBadgeShape.Scallop,
            onClick = onNavigateToDataPrivacy
        ),
        SettingsHubRowModel(
            id = "ai",
            title = stringResource(R.string.ai_integration),
            subtitle = stringResource(R.string.ai_settings_subtitle),
            icon = Icons.Rounded.AutoAwesome,
            tone = VittifyBadgeTone.PURPLE,
            badgeShape = VittifyBadgeShape.Flower,
            onClick = onNavigateToAi
        ),
        SettingsHubRowModel(
            id = "customization",
            title = stringResource(R.string.customization),
            subtitle = stringResource(R.string.customization_subtitle),
            icon = Icons.Rounded.Tune,
            tone = VittifyBadgeTone.ORANGE,
            badgeShape = VittifyBadgeShape.Pentagon,
            onClick = onNavigateToCustomization
        ),
        SettingsHubRowModel(
            id = "about",
            title = stringResource(R.string.about),
            subtitle = stringResource(R.string.about_subtitle),
            icon = Icons.Rounded.Info,
            tone = VittifyBadgeTone.NEUTRAL,
            badgeShape = VittifyBadgeShape.Circle,
            onClick = onNavigateToAbout
        ),
        SettingsHubRowModel(
            id = "developer",
            title = stringResource(R.string.developer_options),
            subtitle = stringResource(R.string.developer_options_desc),
            icon = Iconax.CodeCircle,
            tone = VittifyBadgeTone.RED,
            badgeShape = VittifyBadgeShape.TiltedOval,
            onClick = onNavigateToDeveloper
        )
    )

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
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            item(key = "section_personalization") {
                SettingsHubSection(
                    title = stringResource(R.string.settings_section_personalization),
                    expanded = isPersonalizationExpanded,
                    onToggleExpand = { isPersonalizationExpanded = !isPersonalizationExpanded },
                    rows = personalizationRows,
                    headerState = headerState,
                    highlightedSettingId = highlightedSettingId,
                    bringIntoViewRequesters = bringIntoViewRequesters
                )
            }

            item(key = "section_finances") {
                SettingsHubSection(
                    title = stringResource(R.string.settings_section_finances),
                    expanded = isFinancesExpanded,
                    onToggleExpand = { isFinancesExpanded = !isFinancesExpanded },
                    rows = financesRows,
                    headerState = headerState,
                    highlightedSettingId = highlightedSettingId,
                    bringIntoViewRequesters = bringIntoViewRequesters
                )
            }

            item(key = "section_data_sync") {
                SettingsHubSection(
                    title = stringResource(R.string.settings_section_data_sync),
                    expanded = isDataSyncExpanded,
                    onToggleExpand = { isDataSyncExpanded = !isDataSyncExpanded },
                    rows = dataSyncRows,
                    headerState = headerState,
                    highlightedSettingId = highlightedSettingId,
                    bringIntoViewRequesters = bringIntoViewRequesters
                )
            }

            item(key = "section_system_security") {
                SettingsHubSection(
                    title = stringResource(R.string.settings_section_system_security),
                    expanded = isSystemSecurityExpanded,
                    onToggleExpand = { isSystemSecurityExpanded = !isSystemSecurityExpanded },
                    rows = systemSecurityRows,
                    headerState = headerState,
                    highlightedSettingId = highlightedSettingId,
                    bringIntoViewRequesters = bringIntoViewRequesters
                )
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
private fun SettingsHubSection(
    title: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    rows: ImmutableList<SettingsHubRowModel>,
    headerState: SettingsHubHeaderState,
    highlightedSettingId: String?,
    bringIntoViewRequesters: Map<String, BringIntoViewRequester>
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion

    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.snappyFloatSpec,
        label = "section_expand"
    )

    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
        VittifySectionHeader(
            title = title,
            modifier = Modifier
                .clip(shapes.small)
                .clickable(onClick = onToggleExpand),
            trailingContent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(rotation)
                    )
                }
            }
        )

        AnimatedVisibility(
            visible = expanded,
            enter = if (motion.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
            exit = if (motion.reducedMotion) fadeOut() else shrinkVertically() + fadeOut()
        ) {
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
                            if (row.useProfileAvatar) {
                                VittifyProfileAvatar(
                                    profileImageUri = headerState.profileImageUri,
                                    backgroundColor = headerState.profileBackgroundColor,
                                    size = sizes.settingsBadge,
                                    shape = shapes.pill,
                                    contentDescription = row.title
                                )
                            } else if (row.icon != null) {
                                VittifyCategoryBadge(
                                    iconSpec = VittifyIconSpec.Vector(row.icon),
                                    tone = row.tone,
                                    badgeShape = row.badgeShape,
                                    badgeSize = sizes.settingsBadge,
                                    iconSize = sizes.iconLg
                                )
                            }
                        },
                        headline = {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        supporting = {
                            Text(
                                text = row.subtitle,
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
                }
            }
        }
    }
}
