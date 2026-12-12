package com.reddy.vittify

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

/**
 * Custom AndroidJUnitRunner that boots the Hilt-enabled test application
 * ([VittifyHiltTestApplication_Application]) for all instrumented tests.
 */
class VittifyTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        cl: ClassLoader?,
        name: String?,
        context: Context?
    ): Application {
        return super.newApplication(
            cl,
            VittifyHiltTestApplication_Application::class.java.name,
            context
        )
    }
}
