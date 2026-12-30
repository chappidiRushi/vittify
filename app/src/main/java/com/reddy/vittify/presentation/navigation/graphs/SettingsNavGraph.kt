package com.reddy.vittify.presentation.navigation.graphs

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.reddy.vittify.presentation.navigation.About
import com.reddy.vittify.presentation.navigation.AboutAndDeveloper
import com.reddy.vittify.presentation.navigation.AccountAudit
import com.reddy.vittify.presentation.navigation.AiSettings
import com.reddy.vittify.presentation.navigation.Appearance
import com.reddy.vittify.presentation.navigation.AutoCaptureSettings
import com.reddy.vittify.presentation.navigation.BackupImportReports
import com.reddy.vittify.presentation.navigation.Budgets
import com.reddy.vittify.presentation.navigation.Categories
import com.reddy.vittify.presentation.navigation.CategoriesAndTags
import com.reddy.vittify.presentation.navigation.CloudBackup
import com.reddy.vittify.presentation.navigation.ComponentPreview
import com.reddy.vittify.presentation.navigation.CoupleTracker
import com.reddy.vittify.presentation.navigation.Credits
import com.reddy.vittify.presentation.navigation.CurrencySettings
import com.reddy.vittify.presentation.navigation.Customization
import com.reddy.vittify.presentation.navigation.DataPrivacy
import com.reddy.vittify.presentation.navigation.DataSanitization
import com.reddy.vittify.presentation.navigation.DeveloperOptions
import com.reddy.vittify.presentation.navigation.Faq
import com.reddy.vittify.presentation.navigation.Guides
import com.reddy.vittify.presentation.navigation.Home
import com.reddy.vittify.presentation.navigation.ImportWizard
import com.reddy.vittify.presentation.navigation.Licenses
import com.reddy.vittify.presentation.navigation.ManageAccounts
import com.reddy.vittify.presentation.navigation.PeopleAndTags
import com.reddy.vittify.presentation.navigation.ManageArchivedTransactions
import com.reddy.vittify.presentation.navigation.NotificationSettings
import com.reddy.vittify.presentation.navigation.P2pDeviceSync
import com.reddy.vittify.presentation.navigation.PdfReport
import com.reddy.vittify.presentation.navigation.PrivacyPolicy
import com.reddy.vittify.presentation.navigation.Profile
import com.reddy.vittify.presentation.navigation.Rules
import com.reddy.vittify.presentation.navigation.Settings
import com.reddy.vittify.presentation.navigation.SettingsDeepLink
import com.reddy.vittify.presentation.navigation.SmsSettings
import com.reddy.vittify.presentation.navigation.SyncAndDevices
import com.reddy.vittify.presentation.navigation.SyncSms
import com.reddy.vittify.presentation.navigation.TermsOfService
import com.reddy.vittify.presentation.navigation.TransactionSettings
import com.reddy.vittify.presentation.navigation.TransactionsAndCurrencySettings
import com.reddy.vittify.presentation.navigation.UnrecognizedSms
import com.reddy.vittify.presentation.navigation.WebCompanion
import com.reddy.vittify.presentation.navigation.WebhookEditor
import com.reddy.vittify.presentation.navigation.Webhooks
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.navigation.safePopBackStack
import com.reddy.vittify.presentation.ui.features.couple.CoupleTrackerScreen
import com.reddy.vittify.presentation.ui.features.profile.ProfileScreen
import com.reddy.vittify.presentation.ui.features.settings.SettingsScreen
import com.reddy.vittify.presentation.ui.features.settings.about.AboutAndDeveloperScreen
import com.reddy.vittify.presentation.ui.features.settings.about.CreditsScreen
import com.reddy.vittify.presentation.ui.features.settings.about.FaqScreen
import com.reddy.vittify.presentation.ui.features.settings.about.GuidesScreen
import com.reddy.vittify.presentation.ui.features.settings.about.LicensesScreen
import com.reddy.vittify.presentation.ui.features.settings.about.PrivacyPolicyScreen
import com.reddy.vittify.presentation.ui.features.settings.about.TermsOfServiceScreen
import com.reddy.vittify.presentation.ui.features.settings.ai.AiSettingsScreen
import com.reddy.vittify.presentation.ui.features.settings.appearance.AppearanceScreen
import com.reddy.vittify.presentation.ui.features.settings.autocapture.AutoCaptureScreen
import com.reddy.vittify.presentation.ui.features.settings.cloudbackup.BackupImportReportsScreen
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.DataPrivacyScreen
import com.reddy.vittify.presentation.ui.features.settings.developer.ComponentPreviewScreen
import com.reddy.vittify.presentation.ui.features.settings.importwizard.ImportWizardScreen
import com.reddy.vittify.presentation.ui.features.settings.notifications.NotificationScreen
import com.reddy.vittify.presentation.ui.features.settings.sanitization.DataSanitizationScreen
import com.reddy.vittify.presentation.ui.features.settings.sync.SyncAndDevicesScreen
import com.reddy.vittify.presentation.ui.features.settings.transactions.TransactionsAndCurrencyScreen
import com.reddy.vittify.presentation.ui.features.settings.webhooks.WebhookEditorScreen
import com.reddy.vittify.presentation.ui.features.sync.SyncSmsScreen
import com.reddy.vittify.presentation.ui.features.sync.p2p.P2pSyncScreen

fun NavGraphBuilder.settingsNavGraph(
    navController: NavHostController
) {
    slideComposable<Settings> { backStackEntry ->
        val targetSettingId = backStackEntry.toRoute<Settings>().targetSettingId
        SettingsScreen(
            targetSettingId = targetSettingId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToCategories = { navController.safeNavigate(CategoriesAndTags()) },
            onNavigateToPeopleAndTags = { navController.safeNavigate(CategoriesAndTags(initialSection = 1)) },
            onNavigateToCategoriesAndTags = { navController.safeNavigate(CategoriesAndTags()) },
            onNavigateToManageAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToRules = { navController.safeNavigate(Rules) },
            onNavigateToAppearance = { navController.safeNavigate(Appearance()) },
            onNavigateToProfile = { navController.safeNavigate(Profile) },
            onNavigateToCustomization = { navController.safeNavigate(Appearance(targetOptionId = "global-search")) },
            onNavigateToAutoCapture = { navController.safeNavigate(AutoCaptureSettings()) },
            onNavigateToSms = { navController.safeNavigate(AutoCaptureSettings()) },
            onNavigateToNotifications = { navController.safeNavigate(NotificationSettings()) },
            onNavigateToTransactionsAndCurrency = { navController.safeNavigate(TransactionsAndCurrencySettings()) },
            onNavigateToWebhooks = { navController.safeNavigate(SyncAndDevices(initialTab = 2)) },
            onNavigateToBudgets = { navController.safeNavigate(Budgets()) },
            onNavigateToDataPrivacy = { navController.safeNavigate(DataPrivacy()) },
            onNavigateToBackupImportReports = { navController.safeNavigate(BackupImportReports()) },
            onNavigateToCloudBackup = { navController.safeNavigate(BackupImportReports()) },
            onNavigateToSyncAndDevices = { navController.safeNavigate(SyncAndDevices()) },
            onNavigateToWebCompanion = { navController.safeNavigate(SyncAndDevices(initialTab = 1)) },
            onNavigateToP2pSync = { navController.safeNavigate(P2pDeviceSync) },
            onNavigateToCoupleTracker = { navController.safeNavigate(SyncAndDevices(initialTab = 0)) },
            onNavigateToAboutAndDeveloper = { navController.safeNavigate(AboutAndDeveloper()) },
            onNavigateToAbout = { navController.safeNavigate(AboutAndDeveloper(initialTab = 0)) },
            onNavigateToCurrency = { navController.safeNavigate(TransactionsAndCurrencySettings(targetOptionId = "display-currency")) },
            onNavigateToPdfReport = { navController.safeNavigate(BackupImportReports(initialTab = 2)) },
            onNavigateToAi = { navController.safeNavigate(AiSettings()) },
            onNavigateToManageArchivedTransactions = { navController.safeNavigate(DataSanitization(initialTab = "archived")) },
            onNavigateToTransactionSettings = { navController.safeNavigate(TransactionsAndCurrencySettings()) },
            onNavigateToDeveloper = { navController.safeNavigate(AboutAndDeveloper(initialTab = 1)) },
            onNavigateWithDeepLink = { pageSlug, optionSlug ->
                val uri = if (optionSlug.isNullOrBlank()) {
                    "vittify://settings/$pageSlug"
                } else {
                    "vittify://settings/$pageSlug/$optionSlug"
                }
                SettingsDeepLink.parse(uri)?.destination?.let { navController.safeNavigate(it) }
            }
        )
    }

    slideComposable<Customization> { backStackEntry ->
        AppearanceScreen(
            targetOptionId = backStackEntry.toRoute<Customization>().targetOptionId ?: "global-search",
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<AiSettings> { backStackEntry ->
        AiSettingsScreen(
            targetOptionId = backStackEntry.toRoute<AiSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<PdfReport> {
        BackupImportReportsScreen(
            initialTab = 2,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToImportWizard = { navController.safeNavigate(ImportWizard) }
        )
    }

    slideComposable<SyncSms> {
        SyncSmsScreen(
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<Webhooks> {
        SyncAndDevicesScreen(
            initialTab = 2,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToWebhookEditor = { profileId -> navController.safeNavigate(WebhookEditor(profileId)) }
        )
    }

    slideComposable<WebhookEditor> { backStackEntry ->
        WebhookEditorScreen(
            profileId = backStackEntry.toRoute<WebhookEditor>().profileId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<About> {
        AboutAndDeveloperScreen(
            initialTab = 0,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToLicenses = { navController.safeNavigate(Licenses) },
            onNavigateToFaq = { navController.safeNavigate(Faq) },
            onNavigateToGuides = { navController.safeNavigate(Guides) },
            onNavigateToPrivacyPolicy = { navController.safeNavigate(PrivacyPolicy) },
            onNavigateToTermsOfService = { navController.safeNavigate(TermsOfService) },
            onNavigateToCredits = { navController.safeNavigate(Credits) },
            onNavigateToComponentPreview = { navController.safeNavigate(ComponentPreview) }
        )
    }

    slideComposable<AboutAndDeveloper> { backStackEntry ->
        val args = backStackEntry.toRoute<AboutAndDeveloper>()
        AboutAndDeveloperScreen(
            initialTab = args.initialTab,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToLicenses = { navController.safeNavigate(Licenses) },
            onNavigateToFaq = { navController.safeNavigate(Faq) },
            onNavigateToGuides = { navController.safeNavigate(Guides) },
            onNavigateToPrivacyPolicy = { navController.safeNavigate(PrivacyPolicy) },
            onNavigateToTermsOfService = { navController.safeNavigate(TermsOfService) },
            onNavigateToCredits = { navController.safeNavigate(Credits) },
            onNavigateToComponentPreview = { navController.safeNavigate(ComponentPreview) }
        )
    }

    slideComposable<Licenses> { LicensesScreen(onNavigateBack = { navController.safePopBackStack() }) }
    slideComposable<Faq> { FaqScreen(onNavigateBack = { navController.safePopBackStack() }) }
    slideComposable<Guides> { GuidesScreen(onNavigateBack = { navController.safePopBackStack() }) }
    slideComposable<PrivacyPolicy> { PrivacyPolicyScreen(onNavigateBack = { navController.safePopBackStack() }) }
    slideComposable<TermsOfService> { TermsOfServiceScreen(onNavigateBack = { navController.safePopBackStack() }) }
    slideComposable<Credits> { CreditsScreen(onNavigateBack = { navController.safePopBackStack() }) }

    slideComposable<DataPrivacy> { backStackEntry ->
        DataPrivacyScreen(
            targetOptionId = backStackEntry.toRoute<DataPrivacy>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToDataSanitization = { tab -> navController.safeNavigate(DataSanitization(tab)) },
            onNavigateToArchivedTransactions = { navController.safeNavigate(DataSanitization(initialTab = "archived")) }
        )
    }

    slideComposable<DataSanitization> { backStackEntry ->
        DataSanitizationRoute(
            navController = navController,
            initialTabName = backStackEntry.toRoute<DataSanitization>().initialTab
        )
    }

    slideComposable<ManageArchivedTransactions> {
        DataSanitizationRoute(
            navController = navController,
            initialTabName = "archived"
        )
    }

    slideComposable<CloudBackup> { backStackEntry ->
        val args = backStackEntry.toRoute<CloudBackup>()
        BackupImportReportsScreen(
            targetOptionId = args.targetOptionId,
            initialTab = 0,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToImportWizard = { navController.safeNavigate(ImportWizard) },
            onRestoreSuccess = {
                if (args.fromOnboarding) {
                    navController.safeNavigate(Home) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }
        )
    }

    slideComposable<BackupImportReports> { backStackEntry ->
        val args = backStackEntry.toRoute<BackupImportReports>()
        BackupImportReportsScreen(
            initialTab = args.initialTab,
            targetOptionId = args.targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToImportWizard = { navController.safeNavigate(ImportWizard) }
        )
    }

    slideComposable<ImportWizard> {
        ImportWizardScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateHome = {
                navController.safeNavigate(Home) {
                    popUpTo(0) { inclusive = true }
                }
            },
            onNavigateAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateAudit = { navController.safeNavigate(DataSanitization()) }
        )
    }

    slideComposable<P2pDeviceSync> { P2pSyncScreen(onNavigateBack = { navController.safePopBackStack() }) }
    slideComposable<CoupleTracker> {
        SyncAndDevicesScreen(
            initialTab = 0,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToWebhookEditor = { profileId -> navController.safeNavigate(WebhookEditor(profileId)) }
        )
    }
    slideComposable<WebCompanion> {
        SyncAndDevicesScreen(
            initialTab = 1,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToWebhookEditor = { profileId -> navController.safeNavigate(WebhookEditor(profileId)) }
        )
    }
    slideComposable<SyncAndDevices> { backStackEntry ->
        val args = backStackEntry.toRoute<SyncAndDevices>()
        SyncAndDevicesScreen(
            initialTab = args.initialTab,
            targetOptionId = args.targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToWebhookEditor = { profileId -> navController.safeNavigate(WebhookEditor(profileId)) }
        )
    }

    slideComposable<DeveloperOptions> {
        AboutAndDeveloperScreen(
            initialTab = 1,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToLicenses = { navController.safeNavigate(Licenses) },
            onNavigateToFaq = { navController.safeNavigate(Faq) },
            onNavigateToGuides = { navController.safeNavigate(Guides) },
            onNavigateToPrivacyPolicy = { navController.safeNavigate(PrivacyPolicy) },
            onNavigateToTermsOfService = { navController.safeNavigate(TermsOfService) },
            onNavigateToCredits = { navController.safeNavigate(Credits) },
            onNavigateToComponentPreview = { navController.safeNavigate(ComponentPreview) }
        )
    }

    slideComposable<ComponentPreview> { ComponentPreviewScreen(onNavigateBack = { navController.safePopBackStack() }) }

    slideComposable<AutoCaptureSettings> { backStackEntry ->
        AutoCaptureScreen(
            targetOptionId = backStackEntry.toRoute<AutoCaptureSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToUnrecognizedSms = { navController.safeNavigate(UnrecognizedSms) }
        )
    }

    slideComposable<SmsSettings> { backStackEntry ->
        AutoCaptureScreen(
            targetOptionId = backStackEntry.toRoute<SmsSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToUnrecognizedSms = { navController.safeNavigate(UnrecognizedSms) }
        )
    }

    slideComposable<TransactionsAndCurrencySettings> { backStackEntry ->
        TransactionsAndCurrencyScreen(
            targetOptionId = backStackEntry.toRoute<TransactionsAndCurrencySettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<TransactionSettings> { backStackEntry ->
        TransactionsAndCurrencyScreen(
            targetOptionId = backStackEntry.toRoute<TransactionSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<CurrencySettings> { backStackEntry ->
        TransactionsAndCurrencyScreen(
            targetOptionId = backStackEntry.toRoute<CurrencySettings>().targetOptionId ?: "display-currency",
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<Profile> { ProfileScreen(onNavigateBack = { navController.safePopBackStack() }) }

    slideComposable<Appearance> { backStackEntry ->
        AppearanceScreen(
            targetOptionId = backStackEntry.toRoute<Appearance>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<NotificationSettings> { backStackEntry ->
        NotificationScreen(
            targetOptionId = backStackEntry.toRoute<NotificationSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }
}

@Composable
private fun DataSanitizationRoute(
    navController: NavHostController,
    initialTabName: String?
) {
    DataSanitizationScreen(
        onNavigateBack = { navController.safePopBackStack() },
        onNavigateToAccountAudit = { bankName, last4, accountId ->
            navController.safeNavigate(AccountAudit(bankName, last4, accountId))
        },
        initialTabName = initialTabName
    )
}
