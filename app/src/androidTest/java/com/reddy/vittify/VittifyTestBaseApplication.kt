package com.reddy.vittify

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import dagger.hilt.EntryPoint
import dagger.hilt.EntryPoints
import dagger.hilt.InstallIn
import dagger.hilt.android.testing.CustomTestApplication
import dagger.hilt.components.SingletonComponent

/**
 * Base Application for Hilt instrumented tests.
 * Provides WorkManager configuration via HiltWorkerFactory and initializes PDFBox
 * without installing the production CrashHandler (so JUnit captures uncaught exceptions).
 */
open class VittifyTestBaseApplication : Application(), Configuration.Provider {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface TestAppEntryPoint {
        fun workerFactory(): HiltWorkerFactory
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(
                EntryPoints.get(this, TestAppEntryPoint::class.java).workerFactory()
            )
            .build()

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}

@CustomTestApplication(VittifyTestBaseApplication::class)
interface VittifyHiltTestApplication
