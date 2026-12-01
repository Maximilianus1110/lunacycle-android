package de.lunacycle.app

import android.app.Application
import androidx.annotation.VisibleForTesting
import de.lunacycle.app.di.AppDependencies
import de.lunacycle.app.di.DefaultAppContainer

class LunaCycleApp : Application() {
    companion object {
        /**
         * Test-only DI hook used by unit and Robolectric E2E tests
         * to inject a deterministic TestAppContainer per test case.
         */
        @VisibleForTesting
        var appDependenciesOverride: AppDependencies? = null
    }

    private val defaultDependencies: AppDependencies by lazy {
        DefaultAppContainer(applicationContext)
    }

    val dependencies: AppDependencies
        get() = appDependenciesOverride ?: defaultDependencies
}
