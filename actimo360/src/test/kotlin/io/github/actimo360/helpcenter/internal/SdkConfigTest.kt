package io.github.actimo360.helpcenter.internal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class SdkConfigTest {

    @Test
    fun `only the website part of the website url is kept`() {
        assertEquals("https://shop.com", websiteUrlFrom("https://shop.com"))
        assertEquals("https://shop.com", websiteUrlFrom(" HTTPS://Shop.com/support?page=1 "))
        assertEquals("http://localhost:5173", websiteUrlFrom("http://localhost:5173/"))
    }

    @Test
    fun `an address that is not a website is refused`() {
        listOf("", "shop.com", "https://", "file:///page.html", "ftp://shop.com").forEach { url ->
            val error = assertThrows(url, IllegalArgumentException::class.java) { websiteUrlFrom(url) }
            assertEquals("websiteUrl must be a website address, such as https://shop.com", error.message)
        }
    }

    @Test
    fun `localhost is allowed`() {
        assertEquals("http://localhost", websiteUrlFrom("http://localhost"))
        assertEquals("https://localhost:3000", websiteUrlFrom("https://localhost:3000"))
    }

    @Test
    fun `the Actimo360 servers are refused`() {
        listOf(
            "https://dash.actimo360.com",
            "https://d-dash.actbee.xyz",
            "http://DASH.actimo360.com:8080/page",
            "https://d-dash.actbee.xyz./",
        ).forEach { url ->
            val error = assertThrows(url, IllegalArgumentException::class.java) { websiteUrlFrom(url) }
            assertEquals("websiteUrl must be your own website, not an Actimo360 server", error.message)
        }
    }

    @Test
    fun `messages are logged only while debugging`() {
        SdkConfig("https://shop.com", "https://example.com", debug = false).logDebug("hidden")
        SdkConfig("https://shop.com", "https://example.com", debug = true).logDebug("shown")

        assertEquals(listOf("shown"), ShadowLog.getLogsForTag(LOG_TAG).map { it.msg })
    }

    private fun websiteUrlFrom(url: String) = SdkConfig(url, "https://example.com", debug = false).websiteUrl
}
