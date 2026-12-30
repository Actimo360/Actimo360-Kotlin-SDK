package io.github.actimo360.helpcenter

import android.app.Instrumentation.ActivityMonitor
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.content.IntentFilter
import android.view.View
import android.webkit.WebView
import android.widget.Button
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.core.view.descendants
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.actimo360.Actimo360
import io.github.actimo360.User
import io.github.actimo360.helpcenter.internal.SdkConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import mockwebserver3.MockResponse
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class HelpCenterOnDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val server = FakeHelpCenterServer(allowedWebsite = WEBSITE_URL)
    private val scenario = ActivityScenario.launch(ComponentActivity::class.java)
    private val events = LinkedBlockingQueue<Any>()
    private val listener = object : HelpCenterListener {
        override fun onReady() {
            events += READY
        }

        override fun onError(error: HelpCenterError) {
            events += error
        }
    }
    private val helpCenter = onMain { helpCenterFrom(WEBSITE_URL).addListener(listener) }
    private lateinit var container: FrameLayout

    @After
    fun cleanUp() {
        onMain { helpCenter.destroy() }
        scenario.close()
        server.close()
    }

    @Test
    fun givesTheSettingsToTheLoader() {
        show {
            user(User(email = "alex@example.com", name = "Zo\u00eb \"</script>\""))
            addCategoryTags("vip")
            addFilterTags("billing")
            formInitializers(mapOf("subject" to "Hello"))
        }

        val options = server.nextReport()
        assertEquals("company", options.getString("tenantSlug"))
        assertEquals("portal", options.getString("portalId"))
        assertEquals("tree", options.getString("treeId"))
        assertEquals("#help-center", options.getString("mount"))
        assertEquals("Zo\u00eb \"</script>\"", options.getJSONObject("user").getString("name"))
        assertEquals("vip", options.getJSONArray("categoryTags").getString(0))
        assertEquals("billing", options.getJSONArray("filterTags").getString(0))
        assertEquals("Hello", options.getJSONObject("formInitializers").getString("subject"))
        assertEquals(READY, nextEvent())
    }

    @Test
    fun givesTheTokensToTheLoader() {
        server.loader = server.loaderThat(
            """
            report({
                token: await options.token(),
                refreshToken: await options.refreshToken(),
                newToken: await options.onRefreshToken(),
            });
            """,
        )
        show {
            token { "first" }
            refreshToken("second")
            onRefreshToken { "third" }
        }

        val tokens = server.nextReport()
        assertEquals("first", tokens.getString("token"))
        assertEquals("second", tokens.getString("refreshToken"))
        assertEquals("third", tokens.getString("newToken"))
    }

    @Test
    fun tellsTheLoaderWhenThereIsNoToken() {
        server.loader = server.loaderThat(
            """
            const token = await options.token();
            const error = await options.onRefreshToken().catch((e) => e.message);
            report({ token, error });
            """,
        )
        show()

        val report = server.nextReport()
        assertTrue(report.isNull("token"))
        assertEquals("IllegalStateException", report.getString("error"))
    }

    @Test
    fun neverGivesTheOldUsersTokenToTheNewUser() {
        server.loader = server.loaderThat(
            "report({ email: options.user.email, token: await options.token() });",
        )
        val oldUserIsWaiting = CompletableDeferred<Unit>()
        show {
            user(User(email = "alex@example.com"))
            token {
                oldUserIsWaiting.complete(Unit)
                awaitCancellation()
            }
        }
        waitUntil { oldUserIsWaiting.isCompleted }

        onMain { helpCenter.user(User(email = "sam@example.com")).token("sam-token") }

        val report = server.nextReport()
        assertEquals("sam@example.com", report.getString("email"))
        assertEquals("sam-token", report.getString("token"))
    }

    @Test
    fun forgetsWhatThePageStoredWhenTheUserChanges() {
        server.loader = server.loaderThat("addFrame('/embed/storage');")
        show { user(User(email = "alex@example.com")) }
        server.nextReport()
        assertEquals(READY, nextEvent())

        onMain { helpCenter.user(User(email = "sam@example.com")) }

        val stored = server.nextReport()
        assertTrue(stored.isNull("local"))
        assertTrue(stored.isNull("session"))
    }

    @Test
    fun showsAnErrorWhenThePortalDoesNotAllowTheWebsite() {
        val blocked = onMain { helpCenterFrom("https://other-shop.com").addListener(listener) }
        show(blocked)

        assertEquals(HelpCenterError.LOAD_FAILED, nextEvent())
        onMain { blocked.destroy() }
    }

    @Test
    fun ignoresMessagesFromInsideTheFrame() {
        server.loader = server.loaderThat("addFrame('/frame'); setTimeout(becomeReady, 1000);")
        show()

        assertEquals(READY, nextEvent())
        assertNull(events.poll(500, TimeUnit.MILLISECONDS))
    }

    @Test
    fun showsAnErrorAndTriesAgainWhenTheLoaderIsMissing() {
        val workingLoader = server.loader
        server.loader = MockResponse(code = 500)
        show()
        assertEquals(HelpCenterError.LOAD_FAILED, nextEvent())
        assertNull(find<WebView>())

        server.loader = workingLoader
        val tryAgain = checkNotNull(find<Button>())
        onMain { tryAgain.performClick() }

        assertEquals(READY, nextEvent())
        assertNotNull(find<WebView>())
        assertNull(find<Button>())
    }

    @Test
    fun showsAnErrorWhenTheTreeDoesNotExist() {
        server.loader = server.loaderThat("addFrame('/embed/missing');")
        show()

        assertEquals(HelpCenterError.LOAD_FAILED, nextEvent())
    }

    @Test
    fun ignoresMissingImages() {
        server.loader = server.loaderThat(
            """
            document.body.innerHTML = '<img src="${server.address}/missing-image"><img src="http://localhost:1/">';
            setTimeout(becomeReady, 1000);
            """,
        )
        show()

        assertEquals(READY, nextEvent())
    }

    @Test
    fun followsLinksInsideTheFrame() {
        server.loader = server.loaderThat("addFrame('/embed/first');")
        show()

        assertEquals("/embed/second", server.nextReport().getString("path"))
    }

    @Test
    fun showsAnErrorWhenTheServerCannotBeReached() {
        server.close()
        show()

        assertEquals(HelpCenterError.LOAD_FAILED, nextEvent())
    }

    @Test
    fun showsAnErrorWhenThePageCrashes() {
        show()
        assertEquals(READY, nextEvent())

        val webView = checkNotNull(find<WebView>())
        onMain { webView.loadUrl("chrome://crash") }

        assertEquals(HelpCenterError.PAGE_CRASHED, nextEvent())
    }

    @Test
    fun opensLinksInAnotherApp() {
        val browser = blockActivities(Intent.ACTION_VIEW, scheme = "https")
        server.loader = server.loaderThat(
            """
            document.body.innerHTML = '<a href="https://example.com" target="_blank">Link</a>';
            document.querySelector('a').style = 'position: fixed; inset: 0';
            becomeReady();
            """,
        )
        show()
        assertEquals(READY, nextEvent())

        tapContainerUntil { browser.hits > 0 }
        assertNotNull(find<WebView>())
    }

    @Test
    fun opensPhoneLinksInsideTheFrameInAnotherApp() {
        val phone = blockActivities(Intent.ACTION_VIEW, scheme = "tel")
        server.loader = server.loaderThat("addFrame('tel:123');")
        show()

        waitUntil { phone.hits == 1 }
    }

    @Test
    fun opensTheFilePicker() {
        val filePicker = ActivityMonitor(
            IntentFilter(Intent.ACTION_OPEN_DOCUMENT).apply { addDataType("*/*") },
            ActivityResult(0, null),
            true,
        )
        instrumentation.addMonitor(filePicker)
        server.loader = server.loaderThat(
            """
            const input = document.createElement('input');
            input.type = 'file';
            input.style = 'position: fixed; inset: 0; width: 100%; height: 100%';
            input.oncancel = () => report({ cancelled: true });
            document.body.append(input);
            becomeReady();
            """,
        )
        show()
        assertEquals(READY, nextEvent())

        tapContainerUntil { filePicker.hits > 0 }
        assertTrue(server.nextReport().getBoolean("cancelled"))
    }

    @Test
    fun pausesWithTheScreenAndClosesWithIt() {
        show()
        assertEquals(READY, nextEvent())

        scenario.moveToState(Lifecycle.State.STARTED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        assertNotNull(find<WebView>())

        scenario.moveToState(Lifecycle.State.DESTROYED)
        assertEquals(0, container.childCount)
    }

    @Test
    fun canBeShownAgainOnARecreatedScreen() {
        show { addCategoryTags("vip") }
        server.nextReport()

        scenario.recreate()
        show()

        assertEquals("vip", server.nextReport().getJSONArray("categoryTags").getString(0))
    }

    @Test
    fun showsTwoHelpCentersAtOnce() {
        val popup = onMain { helpCenterFrom(WEBSITE_URL) }
        show { addCategoryTags("main") }
        val mainTags = server.nextReport().getJSONArray("categoryTags")

        onMain {
            val popupContainer = FrameLayout(container.context)
            container.addView(popupContainer)
            popup.addCategoryTags("popup").mount(popupContainer).render()
        }
        val popupTags = server.nextReport().getJSONArray("categoryTags")
        onMain { popup.destroy() }

        assertEquals("""["main"]""", mainTags.toString())
        assertEquals("""["popup"]""", popupTags.toString())
        assertFalse(container.childCount == 0)
    }

    private fun helpCenterFrom(websiteUrl: String) =
        Actimo360(SdkConfig(websiteUrl, server.address, debug = true)).helpCenter("company", "portal", "tree")

    private fun show(helpCenter: HelpCenter = this.helpCenter, configure: HelpCenter.() -> Unit = {}) {
        scenario.onActivity { activity ->
            container = FrameLayout(activity)
            activity.setContentView(container)
            helpCenter.apply(configure).mount(container).render()
        }
    }

    private fun nextEvent(): Any? = events.poll(10, TimeUnit.SECONDS)

    private inline fun <reified V : View> find(): V? =
        onMain { container.descendants.filterIsInstance<V>().firstOrNull() }

    private fun blockActivities(action: String, scheme: String): ActivityMonitor {
        val filter = IntentFilter(action).apply { addDataScheme(scheme) }
        return ActivityMonitor(filter, null, true).also(instrumentation::addMonitor)
    }

    private fun tapContainerUntil(condition: () -> Boolean) = waitUntil {
        tapContainer()
        Thread.sleep(300)
        condition()
    }

    private fun tapContainer() {
        val location = IntArray(2)
        onMain { container.getLocationOnScreen(location) }
        val x = location[0] + container.width / 2
        val y = location[1] + container.height / 2
        instrumentation.uiAutomation.executeShellCommand("input tap $x $y").close()
    }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Nothing happened for 10 seconds" }
            Thread.sleep(50)
        }
    }

    private fun <T> onMain(action: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }

    private companion object {
        const val WEBSITE_URL = "https://shop.com"
        const val READY = "ready"
    }
}
