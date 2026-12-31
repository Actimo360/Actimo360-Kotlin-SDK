package io.github.actimo360.helpcenter.internal

import android.content.Context
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowWebSettings
import org.robolectric.shadows.ShadowWebView

@RunWith(RobolectricTestRunner::class)
class WebViewSupportTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `the version is read from the user agent`() {
        assertEquals(145, chromeVersionOf("Mozilla/5.0 Version/4.0 Chrome/145.0.7632.218 Mobile Safari/537.36"))
        assertEquals(0, chromeVersionOf("Mozilla/5.0"))
    }

    @Test
    fun `a missing webview is not supported`() {
        ShadowWebView.setCurrentWebViewPackage(null)

        assertFalse(isWebViewSupported(context))
    }

    @Test
    fun `an old webview is not supported`() {
        ShadowWebView.setCurrentWebViewPackage(PackageInfo())
        ShadowWebSettings.setDefaultUserAgent("Chrome/110.0.0.0")

        assertFalse(isWebViewSupported(context))
    }

    @Test
    fun `a webview without safe messages is not supported`() {
        ShadowWebView.setCurrentWebViewPackage(PackageInfo())
        ShadowWebSettings.setDefaultUserAgent("Chrome/111.0.0.0")

        assertFalse(isWebViewSupported(context))
    }
}
