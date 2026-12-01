package de.lunacycle.core.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DataSmokeTest {
    @Test
    fun androidContextAndDomainLinkageWorkInRobolectric() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(context)
        assertEquals("de.lunacycle.core.data.test", context.packageName)
        assertEquals(28, DataModuleInfo.DEFAULT_CYCLE_LENGTH_DAYS)
    }
}
