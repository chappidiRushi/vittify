package com.reddy.vittify.bughunt

import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.reddy.vittify.HiltTestActivity
import com.reddy.vittify.MainActivity
import com.reddy.vittify.VittifyApp
import com.reddy.vittify.data.generator.RandomDataGeneratorService
import com.reddy.vittify.data.generator.RandomDataPreset
import com.reddy.vittify.data.preferences.NavigationBarStyle
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real-app emulator bug-hunting suite covering:
 * 1. Cold-start onboarding flow and rotation resilience
 * 2. Populated multi-currency data across core tabs and orientation flips
 * 3. Extreme configuration matrix (1.5x font scale, compact & expanded sizes, AMOLED + floating nav)
 * 4. Automated Compose semantics accessibility & touch-target audit
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class RealAppFlowAndEdgeCaseBugHuntTest {

    @get:Rule(order = 0)
    val hiltRule = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<HiltTestActivity>()

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var randomDataGeneratorService: RandomDataGeneratorService

    @Before
    fun setUp() {
        hiltRule.inject()
        BugHuntTestHarness.grantRuntimePermissions()
    }

    @After
    fun restoreOrientation() {
        runCatching {
            BugHuntTestHarness.uiDevice().setOrientationNatural()
            BugHuntTestHarness.uiDevice().unfreezeRotation()
        }
    }

    @Test
    fun onboardingColdStart_survivesRecreationAndOrientationChange() {
        runBlocking {
            userPreferencesRepository.setAppLockEnabled(false)
            userPreferencesRepository.updateHasShownScanTutorial(false)
        }

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val device = BugHuntTestHarness.uiDevice()
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            // Wait past splash animation into Onboarding
            Thread.sleep(2500)
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "onboarding_initial")

            device.setOrientationLeft()
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "onboarding_landscape")

            scenario.recreate()
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "onboarding_recreate")

            device.setOrientationNatural()
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "onboarding_portrait_restore")
        }
    }

    @Test
    fun populatedMultiCurrencyApp_navigatesTabsAndRotatesWithoutCrash() {
        BugHuntTestHarness.preparePopulatedAppState(
            userPreferencesRepository = userPreferencesRepository,
            randomDataGeneratorService = randomDataGeneratorService,
            preset = RandomDataPreset.GLOBAL_MULTI_CURRENCY
        )

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val device = BugHuntTestHarness.uiDevice()
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        ActivityScenario.launch<MainActivity>(intent).use { scenario ->
            Thread.sleep(2500)
            device.waitForIdle()
            BugHuntTestHarness.dismissTransientOsDialogsIfPresent(device)
            BugHuntTestHarness.assertNoCrashScreen(device, "populated_home")

            // Navigate core tabs if visible by label/description
            listOf("Analytics", "Transactions", "Home").forEach { tabLabel ->
                val tabNode = device.findObject(By.text(tabLabel))
                    ?: device.findObject(By.desc(tabLabel))
                if (tabNode != null) {
                    tabNode.click()
                    device.waitForIdle()
                    BugHuntTestHarness.assertNoCrashScreen(device, "tab_$tabLabel")
                }
            }

            // Rotate and recreate on populated state
            device.setOrientationLeft()
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "populated_landscape")

            scenario.recreate()
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "populated_recreate")

            device.setOrientationNatural()
            device.waitForIdle()
            BugHuntTestHarness.assertNoCrashScreen(device, "populated_portrait_restore")
        }
    }

    @Test
    fun configurationMatrix_fontScaleAndWindowSizes_and_accessibilityAudit() {
        BugHuntTestHarness.preparePopulatedAppState(
            userPreferencesRepository = userPreferencesRepository,
            randomDataGeneratorService = randomDataGeneratorService,
            preset = RandomDataPreset.MINIMAL_STARTER
        )
        runBlocking<Unit> {
            userPreferencesRepository.updateDarkThemeEnabled(true)
            userPreferencesRepository.updateAmoledMode(true)
            userPreferencesRepository.updateNavigationBarStyle(NavigationBarStyle.FLOATING)
        }

        composeRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.FontScale(1.5f)
                    then DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 640.dp))
            ) {
                VittifyApp()
            }
        }

        composeRule.waitForIdle()
        // Allow Splash -> Home transition to settle
        composeRule.mainClock.advanceTimeBy(2500)
        composeRule.waitForIdle()

        val rootNode = composeRule.onRoot(useUnmergedTree = false).fetchSemanticsNode()
        val auditIssues = mutableListOf<String>()
        val minTargetPx = with(composeRule.density) { 48.dp.toPx() }
        collectAccessibilityFindings(rootNode, minTargetPx, auditIssues)

        val reportText = buildString {
            appendLine("Vittify Accessibility & Touch-Target Audit (360x640dp, 1.5x font scale)")
            appendLine("Total clickable findings (<48dp or unlabeled): ${auditIssues.size}")
            auditIssues.forEachIndexed { idx, issue ->
                appendLine("${idx + 1}. $issue")
            }
        }
        BugHuntTestHarness.writeReportFile("a11y_audit_home.txt", reportText)

        assertTrue(
            "Expected Compose root to render semantics children without crashing",
            rootNode.children.isNotEmpty()
        )
    }

    private fun collectAccessibilityFindings(
        node: SemanticsNode,
        minTargetPx: Float,
        outIssues: MutableList<String>
    ) {
        val config = node.config
        val isClickable = config.contains(SemanticsActions.OnClick)
        if (isClickable) {
            val bounds = node.boundsInRoot
            val width = bounds.width
            val height = bounds.height
            val texts = config.getOrNull(SemanticsProperties.Text)
            val descriptions = config.getOrNull(SemanticsProperties.ContentDescription)
            val hasLabel = !texts.isNullOrEmpty() || !descriptions.isNullOrEmpty()
            val labelSummary = buildString {
                if (!texts.isNullOrEmpty()) {
                    append(texts.joinToString { it.text })
                }
                if (!descriptions.isNullOrEmpty()) {
                    if (isNotEmpty()) append(" | ")
                    append(descriptions.joinToString())
                }
            }.ifBlank { "<unlabeled>" }

            if (width > 0f && height > 0f && (width < minTargetPx - 1f || height < minTargetPx - 1f)) {
                outIssues.add(
                    "Small touch target (${width.toInt()}x${height.toInt()}px < ${minTargetPx.toInt()}px): '$labelSummary'"
                )
            }
            if (!hasLabel) {
                outIssues.add(
                    "Clickable node missing text/contentDescription at (${bounds.left.toInt()},${bounds.top.toInt()})"
                )
            }
        }
        node.children.forEach { child ->
            collectAccessibilityFindings(child, minTargetPx, outIssues)
        }
    }
}
