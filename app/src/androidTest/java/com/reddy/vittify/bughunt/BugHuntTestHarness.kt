package com.reddy.vittify.bughunt

import android.app.Instrumentation
import android.content.Context
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import com.reddy.vittify.BuildConfig
import com.reddy.vittify.data.generator.RandomDataGeneratorService
import com.reddy.vittify.data.generator.RandomDataPreset
import com.reddy.vittify.data.preferences.UserPreferencesRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.fail

/**
 * Shared emulator bug-hunting harness for diagnostics, crash/ANR detection,
 * permission setup, and deterministic state seeding.
 */
object BugHuntTestHarness {
    private const val TAG = "VittifyBugHunt"

    fun uiDevice(instrumentation: Instrumentation = InstrumentationRegistry.getInstrumentation()): UiDevice {
        return UiDevice.getInstance(instrumentation)
    }

    /**
     * Grants common runtime permissions via ADB shell so exploratory tests do not stall
     * on OS permission popups unless a test specifically targets permission flows.
     */
    fun grantRuntimePermissions(
        packageName: String = BuildConfig.APPLICATION_ID,
        permissions: List<String> = listOf(
            android.Manifest.permission.POST_NOTIFICATIONS,
            android.Manifest.permission.READ_SMS,
            android.Manifest.permission.RECEIVE_SMS,
            android.Manifest.permission.CAMERA
        )
    ) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        permissions.forEach { permission ->
            runCatching {
                val pfd: ParcelFileDescriptor = automation.executeShellCommand(
                    "pm grant $packageName $permission"
                )
                pfd.close()
            }.onFailure { err ->
                Log.w(TAG, "Unable to grant $permission: ${err.message}")
            }
        }
    }

    /**
     * Seeds realistic app state and disables app lock / onboarding gate when testing
     * post-onboarding flows.
     */
    fun preparePopulatedAppState(
        userPreferencesRepository: UserPreferencesRepository,
        randomDataGeneratorService: RandomDataGeneratorService,
        preset: RandomDataPreset = RandomDataPreset.MINIMAL_STARTER
    ) = runBlocking {
        userPreferencesRepository.setAppLockEnabled(false)
        userPreferencesRepository.updateHasShownScanTutorial(true)
        userPreferencesRepository.updateHasSkippedSmsPermission(true)
        userPreferencesRepository.setDeveloperModeEnabled(true)
        randomDataGeneratorService.generateRandomData(preset.toConfig())
    }

    fun preparePostOnboardingEmptyState(
        userPreferencesRepository: UserPreferencesRepository
    ) = runBlocking {
        userPreferencesRepository.setAppLockEnabled(false)
        userPreferencesRepository.updateHasShownScanTutorial(true)
        userPreferencesRepository.updateHasSkippedSmsPermission(true)
    }

    /**
     * Checks the live emulator screen for Vittify's CrashActivity, Android crash/ANR dialogs,
     * or fatal crash log files in cacheDir. Captures screenshot + UI hierarchy on failure.
     */
    fun assertNoCrashScreen(
        device: UiDevice,
        stepContext: String,
        targetContext: Context = InstrumentationRegistry.getInstrumentation().targetContext
    ) {
        val crashDialog = device.findObject(By.textContains("keeps stopping"))
            ?: device.findObject(By.textContains("isn't responding"))
            ?: device.findObject(By.text("Close app"))
            ?: device.findObject(By.textContains("Vittify AI Tracker — Crash Report"))
            ?: device.findObject(By.textContains("Something went wrong"))

        val crashFiles = targetContext.cacheDir
            ?.listFiles { file -> file.name.startsWith("vittify_crash_") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

        if (crashDialog != null || crashFiles.isNotEmpty()) {
            val diagDir = captureDiagnostics(device, "crash_${sanitizeTag(stepContext)}", targetContext)
            val crashSummary = crashFiles.firstOrNull()?.readText()?.take(1500)
                ?: crashDialog?.text
                ?: "System crash/ANR dialog visible"
            fail(
                "BUG DETECTED at [$stepContext]. Diagnostics saved to ${diagDir.absolutePath}.\n" +
                    "Crash details:\n$crashSummary"
            )
        }
    }

    /**
     * Dismisses transient OS permission/notification prompts if they appear unexpectedly.
     */
    fun dismissTransientOsDialogsIfPresent(device: UiDevice) {
        val candidates = listOf(
            "While using the app",
            "Only this time",
            "Allow",
            "ALLOW",
            "Not now",
            "No thanks"
        )
        for (label in candidates) {
            val btn = device.findObject(By.pkg("com.google.android.permissioncontroller").text(label))
                ?: device.findObject(By.pkg("com.android.permissioncontroller").text(label))
            if (btn != null) {
                btn.click()
                device.waitForIdle()
                return
            }
        }
    }

    fun captureDiagnostics(
        device: UiDevice,
        tag: String,
        targetContext: Context = InstrumentationRegistry.getInstrumentation().targetContext
    ): File {
        val baseDir = targetContext.getExternalFilesDir(null) ?: targetContext.filesDir
        val outDir = File(baseDir, "bug-hunt").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        val prefix = "${stamp}_${sanitizeTag(tag)}"

        val screenshotFile = File(outDir, "$prefix.png")
        runCatching { device.takeScreenshot(screenshotFile) }

        val hierarchyFile = File(outDir, "$prefix.xml")
        runCatching { device.dumpWindowHierarchy(hierarchyFile) }

        mirrorToTmp(targetContext.packageName, outDir)
        Log.i(TAG, "Saved emulator diagnostics to ${outDir.absolutePath}/$prefix.*")
        return outDir
    }

    fun writeReportFile(
        fileName: String,
        content: String,
        targetContext: Context = InstrumentationRegistry.getInstrumentation().targetContext
    ): File {
        val baseDir = targetContext.getExternalFilesDir(null) ?: targetContext.filesDir
        val outDir = File(baseDir, "bug-hunt").apply { mkdirs() }
        val file = File(outDir, fileName).apply { writeText(content) }
        val cacheCopyDir = File(targetContext.cacheDir, "bug-hunt").apply { mkdirs() }
        File(cacheCopyDir, fileName).writeText(content)
        content.lines().forEach { line ->
            Log.i("VittifyBugHuntReport", "[$fileName] $line")
        }
        mirrorToTmp(targetContext.packageName, outDir)
        return file
    }

    private fun mirrorToTmp(packageName: String, outDir: File) {
        runCatching {
            val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
            val mkdirPfd = automation.executeShellCommand("mkdir -p /data/local/tmp/vittify-bug-hunt")
            mkdirPfd.close()
            outDir.listFiles()?.forEach { f ->
                val cmd = "sh -c 'cat ${f.absolutePath} > /data/local/tmp/vittify-bug-hunt/${f.name} 2>/dev/null || run-as $packageName cat cache/bug-hunt/${f.name} > /data/local/tmp/vittify-bug-hunt/${f.name} 2>/dev/null || true'"
                val pfd = automation.executeShellCommand(cmd)
                pfd.close()
            }
        }
    }

    private fun sanitizeTag(raw: String): String {
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
    }
}
