package io.github.actimo360.helpcenter.internal

import android.app.Activity
import android.app.Application
import android.content.ContextWrapper
import android.content.Intent
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ContextExtensionsTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `the activity is found through wrappers`() {
        val activity = Robolectric.buildActivity(Activity::class.java).get()

        assertSame(activity, ContextWrapper(ContextWrapper(activity)).findActivity())
        assertNull(application.findActivity())
    }

    @Test
    fun `every kind of link opens in another app`() {
        listOf("https://example.com", "mailto:a@example.com", "tel:123", "whatsapp://send").forEach { link ->
            application.openInAnotherApp(link.toUri())

            assertEquals(link.toUri(), shadowOf(application).nextStartedActivity.data)
        }
    }

    @Test
    fun `a link that no app can open is ignored`() {
        shadowOf(application).checkActivities(true)

        application.openInAnotherApp("https://example.com".toUri())

        assertNull(shadowOf(application).nextStartedActivity)
    }

    @Test
    fun `a link that Android refuses to open is ignored`() {
        val refusingContext = object : ContextWrapper(application) {
            override fun startActivity(intent: Intent) = throw SecurityException()
        }

        refusingContext.openInAnotherApp("https://example.com".toUri())
    }
}
