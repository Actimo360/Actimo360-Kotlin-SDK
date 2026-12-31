package io.github.actimo360.helpcenter

import android.app.Activity
import android.app.Dialog
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.net.Uri
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.core.view.descendants
import io.github.actimo360.User
import io.github.actimo360.helpcenter.internal.HelpCenterContent
import io.github.actimo360.helpcenter.internal.SdkConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper.idleMainLooper
import org.robolectric.shadows.ShadowWebView

@RunWith(RobolectricTestRunner::class)
class HelpCenterTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup()
    private val container = FrameLayout(activity.get())
    private val shownErrors = mutableListOf<HelpCenterError>()
    private val errorListener = object : HelpCenterListener {
        override fun onError(error: HelpCenterError) {
            shownErrors += error
        }
    }
    private val helpCenter = HelpCenter(
        SdkConfig("https://shop.com", "https://example.com", debug = false),
        HelpCenterContent("company", "portal", "tree"),
    )

    @Before
    fun showContainer() {
        activity.get().setContentView(container)
        helpCenter.addListener(errorListener)
    }

    @Test
    fun `every function returns the same help center`() {
        val chained = helpCenter
            .user(User(email = "alex@example.com"))
            .addCategoryTags("vip")
            .removeCategoryTags("vip")
            .addFilterTags("billing")
            .removeFilterTags("billing")
            .formInitializers(mapOf("subject" to "Hello"))
            .token("token")
            .token { "token" }
            .refreshToken("refresh")
            .refreshToken { "refresh" }
            .onRefreshToken { "new" }
            .mount(container)
            .render()
            .unmount()
            .addListener(errorListener)
            .removeListener(errorListener)

        assertSame(helpCenter, chained)
    }

    @Test
    fun `render shows it in the mounted container`() {
        helpCenter.mount(container)
        assertShownScreens(0)

        helpCenter.render()
        assertShownScreens(1)
    }

    @Test
    fun `render before mount shows nothing`() {
        helpCenter.render()
        helpCenter.mount(container)

        assertShownScreens(0)
    }

    @Test
    fun `it can be shown again after unmount`() {
        show()

        helpCenter.unmount()
        assertShownScreens(0)

        helpCenter.mount(container).render()
        assertShownScreens(1)
    }

    @Test
    fun `mounting or rendering again in the same place does nothing`() {
        show()
        val screen = container.getChildAt(0)

        helpCenter.mount(container).render()
        idleMainLooper()

        assertSame(screen, container.getChildAt(0))
    }

    @Test
    fun `mounting in another container moves it at the next render`() {
        show()
        val otherContainer = FrameLayout(activity.get())

        helpCenter.mount(otherContainer)
        idleMainLooper()
        assertEquals(0, container.childCount)
        assertEquals(0, otherContainer.childCount)

        helpCenter.render()
        idleMainLooper()
        assertEquals(1, otherContainer.childCount)
    }

    @Test
    fun `changes made together cause one reload`() {
        show()
        shownErrors.clear()

        helpCenter.user(User(email = "alex@example.com")).addCategoryTags("vip").addFilterTags("billing")
        idleMainLooper()

        assertEquals(1, shownErrors.size)
    }

    @Test
    fun `changes that change nothing do not reload`() {
        helpCenter.user(User(email = "alex@example.com")).addCategoryTags("vip").addFilterTags("billing")
        show()
        val screen = container.getChildAt(0)

        helpCenter
            .user(User(email = "alex@example.com"))
            .addCategoryTags("vip")
            .removeCategoryTags("missing")
            .addFilterTags("billing")
            .removeFilterTags("missing")
            .formInitializers(emptyMap())
        idleMainLooper()

        assertSame(screen, container.getChildAt(0))
    }

    @Test
    fun `new tokens do not reload`() {
        show()
        val screen = container.getChildAt(0)

        helpCenter.token("token").refreshToken("refresh").onRefreshToken { "new" }.token(null).refreshToken(null)
        idleMainLooper()

        assertSame(screen, container.getChildAt(0))
    }

    @Test
    fun `a new user reloads`() {
        helpCenter.user(User(email = "alex@example.com"))
        show()
        val screen = container.getChildAt(0)

        helpCenter.user(User(email = "sam@example.com"))
        idleMainLooper()

        assertNotSame(screen, container.getChildAt(0))
    }

    @Test
    fun `unmount before it appears cancels it`() {
        helpCenter.mount(container).render().unmount()

        assertShownScreens(0)
    }

    @Test
    fun `a removed listener hears nothing`() {
        helpCenter.removeListener(errorListener)

        show()

        assertEquals(emptyList<HelpCenterError>(), shownErrors)
    }

    @Test
    fun `an outdated webview is reported`() {
        show()

        assertEquals(listOf(HelpCenterError.WEBVIEW_OUTDATED), shownErrors)
    }

    @Test
    fun `an outdated webview can be updated from the message`() {
        assertEquals("market://details?id=com.google.android.webview".toUri(), openedStorePage())

        ShadowWebView.setCurrentWebViewPackage(PackageInfo().apply { packageName = "com.android.chrome" })
        helpCenter.unmount()
        assertEquals("market://details?id=com.android.chrome".toUri(), openedStorePage())
    }

    @Test
    fun `the message names the app to update`() {
        show()
        assertEquals("Update Android System WebView to open the Help Center.", shownMessage())

        val chrome = ApplicationInfo().apply { nonLocalizedLabel = "Chrome" }
        ShadowWebView.setCurrentWebViewPackage(PackageInfo().apply { applicationInfo = chrome })
        helpCenter.unmount()
        show()
        assertEquals("Update Chrome to open the Help Center.", shownMessage())
    }

    @Test
    fun `the message survives pausing and moving the container`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        (container.parent as ViewGroup).removeView(container)
        activity.get().setContentView(container)
        show()

        activity.pause().resume()
        activity.get().setContentView(FrameLayout(activity.get()))
        activity.get().setContentView(container)

        assertShownScreens(1)
    }

    @Test
    fun `it closes with the activity when shown in a dialog`() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val dialogContainer = FrameLayout(activity.get())
        Dialog(activity.get()).apply { setContentView(dialogContainer) }.show()
        helpCenter.mount(dialogContainer).render()
        idleMainLooper()
        assertEquals(1, dialogContainer.childCount)

        activity.destroy()

        assertEquals(0, dialogContainer.childCount)
    }

    @Test
    fun `a listener can leave out the events it does not need`() {
        val listener = object : HelpCenterListener {}

        listener.onReady()
        listener.onError(HelpCenterError.LOAD_FAILED)
    }

    @Test
    fun `a destroyed help center ignores every call`() {
        show()

        helpCenter.destroy()
        helpCenter.destroy()
        helpCenter.mount(container).render()

        assertShownScreens(0)
    }

    @Test
    fun `a destroyed help center forgets everything given to it`() {
        helpCenter
            .user(User(email = "alex@example.com"))
            .addCategoryTags("vip")
            .addFilterTags("billing")
            .formInitializers(mapOf("subject" to "Hello"))
            .token("token")
            .refreshToken { "refresh" }
            .onRefreshToken { "new" }

        helpCenter.destroy()

        assertEquals(HelpCenterContent("company", "portal", "tree"), helpCenter.content)
        assertNull(helpCenter.tokens.token)
        assertNull(helpCenter.tokens.refreshToken)
        assertNull(helpCenter.tokens.newToken)
    }

    private fun openedStorePage(): Uri? {
        show()
        container.descendants.filterIsInstance<Button>().single().performClick()
        return shadowOf(activity.get()).nextStartedActivity.data
    }

    private fun shownMessage() =
        container.descendants.filterIsInstance<TextView>().single { it !is Button }.text.toString()

    private fun show() {
        helpCenter.mount(container).render()
        idleMainLooper()
    }

    private fun assertShownScreens(count: Int) {
        idleMainLooper()
        assertEquals(count, container.childCount)
    }
}
