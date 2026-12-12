package com.reddy.vittify.bughunt

import android.content.Intent
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import com.reddy.vittify.BuildConfig
import com.reddy.vittify.MainActivity
import com.reddy.vittify.data.generator.RandomDataGeneratorService
import com.reddy.vittify.data.generator.RandomDataPreset
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlin.random.Random
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Deterministic seeded exploratory UI crawler running on the emulator.
 * Discovers clickable/scrollable controls inside Vittify, exercises navigation, scrolls,
 * back-presses, and orientation changes, and records a full reproduction trail if any
 * crash, ANR, or CrashActivity occurs.
 */
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class EmulatorUiCrawlerBugHuntTest {

    @get:Rule
    val hiltRule = HiltAndroidRule(this)

    @Inject
    lateinit var userPreferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var randomDataGeneratorService: RandomDataGeneratorService

    private val pkg = BuildConfig.APPLICATION_ID

    @Before
    fun setUp() {
        hiltRule.inject()
        BugHuntTestHarness.grantRuntimePermissions(pkg)
        BugHuntTestHarness.preparePopulatedAppState(
            userPreferencesRepository = userPreferencesRepository,
            randomDataGeneratorService = randomDataGeneratorService,
            preset = RandomDataPreset.REALISTIC_2_YEARS
        )
    }

    @After
    fun cleanUp() {
        runCatching {
            val device = BugHuntTestHarness.uiDevice()
            device.setOrientationNatural()
            device.unfreezeRotation()
        }
    }

    @Test
    fun seededUiCrawler_exploresAppWithoutCrashOrAnr() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val device = BugHuntTestHarness.uiDevice()
        val seed = 20261212L
        val rng = Random(seed)
        val trail = mutableListOf<String>()

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }

        ActivityScenario.launch<MainActivity>(launchIntent).use {
            Thread.sleep(2500)
            device.waitForIdle()
            BugHuntTestHarness.dismissTransientOsDialogsIfPresent(device)
            BugHuntTestHarness.assertNoCrashScreen(device, "crawler_start")

            val totalSteps = 50
            val w = device.displayWidth
            val h = device.displayHeight

            for (step in 1..totalSteps) {
                BugHuntTestHarness.dismissTransientOsDialogsIfPresent(device)

                // Recover cleanly if a tap opened an external chooser/browser/settings app
                val currentPkg = device.currentPackageName
                if (currentPkg != null && currentPkg != pkg) {
                    trail.add("Step $step: left app ($currentPkg) -> pressBack")
                    device.pressBack()
                    device.waitForIdle()
                    if (device.currentPackageName != pkg) {
                        context.startActivity(
                            Intent(context, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                            }
                        )
                        device.waitForIdle()
                    }
                }

                val roll = rng.nextInt(100)
                when {
                    roll < 65 -> {
                        val clickables = device.findObjects(By.pkg(pkg).clickable(true))
                            .filter { node ->
                                runCatching {
                                    val bounds = node.visibleBounds
                                    // Avoid system status/nav bar edge gestures
                                    bounds.top > (h * 0.05f) && bounds.bottom < (h * 0.94f)
                                }.getOrDefault(false)
                            }
                        if (clickables.isNotEmpty()) {
                            val chosen = clickables[rng.nextInt(clickables.size)]
                            val label = runCatching {
                                chosen.text ?: chosen.contentDescription ?: chosen.resourceName ?: "node@${chosen.visibleBounds}"
                            }.getOrElse { "stale-node" }
                            "Step $step: click [$label]".also {
                                Log.i("VittifyBugHuntStep", it)
                                trail.add(it)
                                runCatching { chosen.click() }
                            }
                        } else {
                            "Step $step: swipeDown (no clickables)".also {
                                Log.i("VittifyBugHuntStep", it)
                                trail.add(it)
                                device.swipe(w / 2, (h * 0.7).toInt(), w / 2, (h * 0.3).toInt(), 12)
                            }
                        }
                    }
                    roll < 82 -> {
                        val up = rng.nextBoolean()
                        "Step $step: scroll ${if (up) "down" else "up"}".also {
                            Log.i("VittifyBugHuntStep", it)
                            trail.add(it)
                            if (up) {
                                device.swipe(w / 2, (h * 0.72).toInt(), w / 2, (h * 0.28).toInt(), 14)
                            } else {
                                device.swipe(w / 2, (h * 0.32).toInt(), w / 2, (h * 0.74).toInt(), 14)
                            }
                        }
                    }
                    roll < 94 -> {
                        "Step $step: pressBack".also {
                            Log.i("VittifyBugHuntStep", it)
                            trail.add(it)
                            device.pressBack()
                        }
                    }
                    else -> {
                        val toLandscape = rng.nextBoolean()
                        "Step $step: rotate ${if (toLandscape) "landscape" else "portrait"}".also {
                            Log.i("VittifyBugHuntStep", it)
                            trail.add(it)
                            runCatching {
                                if (toLandscape) device.setOrientationLeft() else device.setOrientationNatural()
                            }
                        }
                    }
                }

                device.waitForIdle()
                try {
                    BugHuntTestHarness.assertNoCrashScreen(device, "crawler_step_$step")
                } catch (assertion: AssertionError) {
                    BugHuntTestHarness.writeReportFile(
                        "crawler_repro_trail.txt",
                        "Seed: $seed\n" + trail.joinToString("\n")
                    )
                    Log.e("VittifyBugHunt", "Crawler found a crash at step $step:\n${trail.takeLast(15).joinToString("\n")}")
                    throw assertion
                }
            }

            BugHuntTestHarness.writeReportFile(
                "crawler_completed_trail.txt",
                "Seed: $seed\nCompleted $totalSteps steps cleanly.\n" + trail.joinToString("\n")
            )
        }
    }
}
