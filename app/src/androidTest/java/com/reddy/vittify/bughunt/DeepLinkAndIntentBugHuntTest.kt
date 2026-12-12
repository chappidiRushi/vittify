package com.reddy.vittify.bughunt

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.reddy.vittify.MainActivity
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Exercises every MainActivity deep link, intent action, and configuration recreation path
 * on the emulator to catch navigation crashes, broken route argument serialization, and
 * unhandled malformed intent extras.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DeepLinkAndIntentBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Before
    fun setUp() {
        hiltRule.inject()
        BugHuntTestHarness.grantRuntimePermissions()
        BugHuntTestHarness.preparePostOnboardingEmptyState(userPreferencesRepository)
    }

    @Test
    fun allSettingsDeepLinks_launchAndSurviveRecreationWithoutCrash() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val device = BugHuntTestHarness.uiDevice()

        val deepLinks = listOf(
            "vittify://settings",
            "vittify://settings/appearance",
            "vittify://settings/appearance/dynamic-theme",
            "vittify://settings/transactions",
            "vittify://settings/notifications",
            "vittify://settings/data-privacy",
            "vittify://settings/backup",
            "vittify://settings/currency",
            "vittify://settings/customization",
            "vittify://settings/ai",
            "vittify://settings/sms",
            "vittify://settings/profile",
            "vittify://settings/accounts",
            "vittify://settings/categories",
            "vittify://settings/budgets",
            "vittify://settings/rules",
            "vittify://settings/couple-tracker",
            "vittify://settings/p2p-sync",
            "vittify://settings/webhooks",
            "vittify://settings/pdf-report",
            "vittify://settings/archived-transactions",
            "vittify://settings/data-sanitization/archived",
            "vittify://settings/about",
            "vittify://settings/licenses",
            "vittify://settings/faq",
            "vittify://settings/guides",
            "vittify://settings/developer",
            // Malformed / adversarial slugs
            "vittify://settings/../../unknown-route",
            "vittify://settings/appearance/non-existent-option"
        )

        deepLinks.forEach { uriString ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString), context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                device.waitForIdle()
                BugHuntTestHarness.dismissTransientOsDialogsIfPresent(device)
                BugHuntTestHarness.assertNoCrashScreen(device, "deeplink_open_$uriString")

                // Simulate configuration change / process recreation
                scenario.recreate()
                device.waitForIdle()
                BugHuntTestHarness.assertNoCrashScreen(device, "deeplink_recreate_$uriString")
            }
        }
    }

    @Test
    fun actionIntents_includingMalformedNlpExtras_doNotCrash() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val device = BugHuntTestHarness.uiDevice()

        val intents = listOf(
            Intent(MainActivity.ACTION_ADD_TRANSACTION, null, context, MainActivity::class.java).apply {
                putExtra("amount", "450.50")
                putExtra("merchant", "Coffee Shop")
                putExtra("category", "Food & Drinks")
            },
            Intent(MainActivity.ACTION_ADD_SUBSCRIPTION, null, context, MainActivity::class.java),
            Intent(MainActivity.ACTION_ADD_TRANSFER, null, context, MainActivity::class.java),
            Intent(MainActivity.ACTION_QUICK_ADD_PREFILL, null, context, MainActivity::class.java).apply {
                // Adversarial / non-numeric NLP extras
                putExtra(MainActivity.EXTRA_NLP_AMOUNT, "not-a-number-₹NaN")
                putExtra(MainActivity.EXTRA_NLP_MERCHANT, "☕ Test Merchant ' \"")
                putExtra(MainActivity.EXTRA_NLP_TYPE, "UNKNOWN_TYPE")
                putExtra(MainActivity.EXTRA_NLP_DATE, "9999-99-99")
            }
        )

        intents.forEachIndexed { index, intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                device.waitForIdle()
                BugHuntTestHarness.dismissTransientOsDialogsIfPresent(device)
                BugHuntTestHarness.assertNoCrashScreen(device, "action_intent_$index")

                scenario.recreate()
                device.waitForIdle()
                BugHuntTestHarness.assertNoCrashScreen(device, "action_intent_recreate_$index")
            }
        }
    }
}
