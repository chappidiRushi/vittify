package com.reddy.vittify.presentation.navigation.graphs

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import com.reddy.vittify.presentation.navigation.About
import com.reddy.vittify.presentation.navigation.AccountAudit
import com.reddy.vittify.presentation.navigation.AiSettings
import com.reddy.vittify.presentation.navigation.Appearance
import com.reddy.vittify.presentation.navigation.Budgets
import com.reddy.vittify.presentation.navigation.Categories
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
import com.reddy.vittify.presentation.navigation.ManageArchivedTransactions
import com.reddy.vittify.presentation.navigation.NotificationSettings
import com.reddy.vittify.presentation.navigation.P2pDeviceSync
import com.reddy.vittify.presentation.navigation.PdfReport
import com.reddy.vittify.presentation.navigation.PrivacyPolicy
import com.reddy.vittify.presentation.navigation.Profile
import com.reddy.vittify.presentation.navigation.Rules
import com.reddy.vittify.presentation.navigation.Settings
import com.reddy.vittify.presentation.navigation.SmsSettings
import com.reddy.vittify.presentation.navigation.SyncSms
import com.reddy.vittify.presentation.navigation.TermsOfService
import com.reddy.vittify.presentation.navigation.TransactionSettings
import com.reddy.vittify.presentation.navigation.UnrecognizedSms
import com.reddy.vittify.presentation.navigation.WebhookEditor
import com.reddy.vittify.presentation.navigation.Webhooks
import com.reddy.vittify.presentation.navigation.safeNavigate
import com.reddy.vittify.presentation.navigation.safePopBackStack
import com.reddy.vittify.presentation.ui.features.couple.CoupleTrackerScreen
import com.reddy.vittify.presentation.ui.features.profile.ProfileScreen
import com.reddy.vittify.presentation.ui.features.settings.SettingsScreen
import com.reddy.vittify.presentation.ui.features.settings.about.AboutScreen
import com.reddy.vittify.presentation.ui.features.settings.about.CreditsScreen
import com.reddy.vittify.presentation.ui.features.settings.about.FaqScreen
import com.reddy.vittify.presentation.ui.features.settings.about.GuidesScreen
import com.reddy.vittify.presentation.ui.features.settings.about.LicensesScreen
import com.reddy.vittify.presentation.ui.features.settings.about.PrivacyPolicyScreen
import com.reddy.vittify.presentation.ui.features.settings.about.TermsOfServiceScreen
import com.reddy.vittify.presentation.ui.features.settings.ai.AiSettingsScreen
import com.reddy.vittify.presentation.ui.features.settings.appearance.AppearanceScreen
import com.reddy.vittify.presentation.ui.features.settings.appearance.ThemeUiState
import com.reddy.vittify.presentation.ui.features.settings.cloudbackup.BackupSyncScreen
import com.reddy.vittify.presentation.ui.features.settings.currency.CurrencySettingsScreen
import com.reddy.vittify.presentation.ui.features.settings.customization.CustomizationScreen
import com.reddy.vittify.presentation.ui.features.settings.dataprivacy.DataPrivacyScreen
import com.reddy.vittify.presentation.ui.features.settings.developer.ComponentPreviewScreen
import com.reddy.vittify.presentation.ui.features.settings.developer.DeveloperScreen
import com.reddy.vittify.presentation.ui.features.settings.importwizard.ImportWizardScreen
import com.reddy.vittify.presentation.ui.features.settings.notifications.NotificationScreen
import com.reddy.vittify.presentation.ui.features.settings.sanitization.DataSanitizationScreen
import com.reddy.vittify.presentation.ui.features.settings.sms.SMSScreen
import com.reddy.vittify.presentation.ui.features.settings.statementsreports.StatementsReportsScreen
import com.reddy.vittify.presentation.ui.features.settings.transactions.TransactionSettingsScreen
import com.reddy.vittify.presentation.ui.features.settings.webhooks.WebhookEditorScreen
import com.reddy.vittify.presentation.ui.features.settings.webhooks.WebhooksScreen
import com.reddy.vittify.presentation.ui.features.sync.SyncSmsScreen
import com.reddy.vittify.presentation.ui.features.sync.p2p.P2pSyncScreen

fun NavGraphBuilder.settingsNavGraph(
    navController: NavHostController,
    themeUiState: ThemeUiState
) {
    slideComposable<Settings> { backStackEntry ->
        val targetSettingId = backStackEntry.toRoute<Settings>().targetSettingId
        SettingsScreen(
            targetSettingId = targetSettingId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToCategories = { navController.safeNavigate(Categories) },
            onNavigateToManageAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToRules = { navController.safeNavigate(Rules) },
            onNavigateToAppearance = { navController.safeNavigate(Appearance()) },
            onNavigateToProfile = { navController.safeNavigate(Profile) },
            onNavigateToCustomization = { navController.safeNavigate(Customization()) },
            onNavigateToSms = { navController.safeNavigate(SmsSettings()) },
            onNavigateToNotifications = { navController.safeNavigate(NotificationSettings()) },
            onNavigateToWebhooks = { navController.safeNavigate(Webhooks) },
            onNavigateToBudgets = { navController.safeNavigate(Budgets()) },
            onNavigateToDataPrivacy = { navController.safeNavigate(DataPrivacy()) },
            onNavigateToCloudBackup = { navController.safeNavigate(CloudBackup()) },
            onNavigateToP2pSync = { navController.safeNavigate(P2pDeviceSync) },
            onNavigateToCoupleTracker = { navController.safeNavigate(CoupleTracker) },
            onNavigateToAbout = { navController.safeNavigate(About) },
            onNavigateToCurrency = { navController.safeNavigate(CurrencySettings()) },
            onNavigateToPdfReport = { navController.safeNavigate(PdfReport) },
            onNavigateToAi = { navController.safeNavigate(AiSettings()) },
            onNavigateToManageArchivedTransactions = { navController.safeNavigate(DataSanitization(initialTab = "archived")) },
            onNavigateToTransactionSettings = { navController.safeNavigate(TransactionSettings()) },
            onNavigateToDeveloper = { navController.safeNavigate(DeveloperOptions) },
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<Customization> { backStackEntry ->
        CustomizationScreen(
            targetOptionId = backStackEntry.toRoute<Customization>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<AiSettings> { backStackEntry ->
        AiSettingsScreen(
            targetOptionId = backStackEntry.toRoute<AiSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<PdfReport> {
        StatementsReportsScreen(
            onNavigateBack = { navController.safePopBackStack() },
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<SyncSms> {
        SyncSmsScreen(
            onNavigateBack = { navController.safePopBackStack() },
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<Webhooks> {
        WebhooksScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToEditor = { profileId -> navController.safeNavigate(WebhookEditor(profileId)) }
        )
    }

    slideComposable<WebhookEditor> { backStackEntry ->
        WebhookEditorScreen(
            profileId = backStackEntry.toRoute<WebhookEditor>().profileId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<About> {
        AboutScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToLicenses = { navController.safeNavigate(Licenses) },
            onNavigateToFaq = { navController.safeNavigate(Faq) },
            onNavigateToGuides = { navController.safeNavigate(Guides) },
            onNavigateToPrivacyPolicy = { navController.safeNavigate(PrivacyPolicy) },
            onNavigateToTermsOfService = { navController.safeNavigate(TermsOfService) },
            onNavigateToCredits = { navController.safeNavigate(Credits) },
            blurEffects = themeUiState.blurEffects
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
            onNavigateToArchivedTransactions = { navController.safeNavigate(DataSanitization(initialTab = "archived")) },
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<DataSanitization> { backStackEntry ->
        DataSanitizationRoute(
            navController = navController,
            initialTabName = backStackEntry.toRoute<DataSanitization>().initialTab,
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<ManageArchivedTransactions> {
        DataSanitizationRoute(
            navController = navController,
            initialTabName = "archived",
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<CloudBackup> { backStackEntry ->
        val args = backStackEntry.toRoute<CloudBackup>()
        BackupSyncScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToAccounts = { navController.safeNavigate(ManageAccounts) },
            onNavigateToImportWizard = { navController.safeNavigate(ImportWizard) },
            onRestoreSuccess = {
                if (args.fromOnboarding) {
                    navController.safeNavigate(Home) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            },
            blurEffects = themeUiState.blurEffects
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
    slideComposable<CoupleTracker> { CoupleTrackerScreen(onNavigateBack = { navController.safePopBackStack() }) }

    slideComposable<DeveloperOptions> {
        DeveloperScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToComponentPreview = { navController.safeNavigate(ComponentPreview) }
        )
    }

    slideComposable<ComponentPreview> { ComponentPreviewScreen(onNavigateBack = { navController.safePopBackStack() }) }

    slideComposable<SmsSettings> { backStackEntry ->
        SMSScreen(
            targetOptionId = backStackEntry.toRoute<SmsSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToUnrecognizedSms = { navController.safeNavigate(UnrecognizedSms) },
            blurEffects = themeUiState.blurEffects
        )
    }

    slideComposable<TransactionSettings> { backStackEntry ->
        TransactionSettingsScreen(
            targetOptionId = backStackEntry.toRoute<TransactionSettings>().targetOptionId,
            onNavigateBack = { navController.safePopBackStack() }
        )
    }

    slideComposable<CurrencySettings> { backStackEntry ->
        CurrencySettingsScreen(
            targetOptionId = backStackEntry.toRoute<CurrencySettings>().targetOptionId,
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
            onNavigateBack = { navController.safePopBackStack() },
            blurEffects = themeUiState.blurEffects
        )
    }
}

@Composable
private fun DataSanitizationRoute(
    navController: NavHostController,
    initialTabName: String?,
    blurEffects: Boolean
) {
    DataSanitizationScreen(
        onNavigateBack = { navController.safePopBackStack() },
        onNavigateToAccountAudit = { bankName, last4, accountId ->
            navController.safeNavigate(AccountAudit(bankName, last4, accountId))
        },
        initialTabName = initialTabName,
        blurEffects = blurEffects
    )
}
