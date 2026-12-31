package io.github.actimo360.helpcenter.internal

import android.net.Uri
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.webkit.JavaScriptExecutionException
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewOutcomeReceiver
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PageBridgeTest {
    private val webView = WebView(ApplicationProvider.getApplicationContext())
    private val replies = mutableListOf<String?>()
    private val events = mutableListOf<String>()
    private val tokens = HelpCenterTokens()
    private val scope = TestScope()
    private val bridge = PageBridge(
        config = SdkConfig("https://shop.com", "https://example.com", debug = false),
        renderOptions = JSONObject().put("treeId", "tree"),
        tokens = tokens,
        scope = scope,
        onReady = { events += "ready" },
        onLoadFailed = { events += "failed" },
    )

    @Test
    fun `the page gets its settings when it starts`() {
        receive("""{"type":"start"}""")

        val expected = """{"type":"config","serverAddress":"https://example.com","config":{"treeId":"tree"}}"""
        assertEquals(listOf(JSONObject(expected).toString()), replies)
    }

    @Test
    fun `ready and error are passed on`() {
        receive("""{"type":"ready"}""")
        receive("""{"type":"error"}""")

        assertEquals(listOf("ready", "failed"), events)
    }

    @Test
    fun `messages from inside a frame, empty messages and unknown messages are ignored`() {
        receive("""{"type":"start"}""", isMainFrame = false)
        receive(null)
        receive("""{"type":"unknown"}""")

        assertEquals(emptyList<String>(), replies)
        assertEquals(emptyList<String>(), events)
    }

    @Test
    fun `each token is answered from its own source`() {
        tokens.token = TokenSource.PlainText("first")
        tokens.refreshToken = TokenSource.Function { "second" }
        tokens.newToken = TokenSource.Function { "third" }

        assertEquals("""{"type":"answer","id":1,"value":"first"}""", ask("token"))
        assertEquals("""{"type":"answer","id":1,"value":"second"}""", ask("refreshToken"))
        assertEquals("""{"type":"answer","id":1,"value":"third"}""", ask("newToken"))
    }

    @Test
    fun `missing first tokens are answered without a value`() {
        assertEquals("""{"type":"answer","id":1}""", ask("token"))
        assertEquals("""{"type":"answer","id":1}""", ask("refreshToken"))
    }

    @Test
    fun `a missing new token is an error`() {
        val error = """{"type":"answer","id":1,"error":"IllegalStateException"}"""

        assertEquals(error, ask("newToken"))
        tokens.newToken = TokenSource.Function { null }
        assertEquals(error, ask("newToken"))
    }

    @Test
    fun `an unknown token is an error`() {
        assertEquals("""{"type":"answer","id":1,"error":"IllegalStateException"}""", ask("password"))
    }

    @Test
    fun `a failing token function is answered with the kind of error only`() {
        tokens.token = TokenSource.Function { throw IllegalArgumentException("secret") }
        assertEquals("""{"type":"answer","id":1,"error":"IllegalArgumentException"}""", ask("token"))

        tokens.token = TokenSource.Function { throw object : Exception() {} }
        assertEquals("""{"type":"answer","id":1,"error":"UNKNOWN"}""", ask("token"))
    }

    @Test
    fun `a token function has 30 seconds`() {
        tokens.token = TokenSource.Function { awaitCancellation() }
        receive(question("token"))

        scope.advanceTimeBy(30.seconds)
        assertEquals(emptyList<String>(), replies)

        scope.runCurrent()
        assertEquals(listOf("""{"type":"answer","id":1,"error":"TIMEOUT"}"""), replies)
    }

    @Test
    fun `nothing is answered after the page is closed`() {
        tokens.token = TokenSource.Function { awaitCancellation() }
        receive(question("token"))
        scope.runCurrent()

        scope.cancel()
        scope.runCurrent()

        assertEquals(emptyList<String>(), replies)
    }

    @Test
    fun `only plain text tokens are forgotten`() {
        tokens.token = TokenSource.PlainText("old")
        tokens.refreshToken = TokenSource.PlainText("old")
        tokens.forgetPlainText()
        assertEquals(null, tokens.token)
        assertEquals(null, tokens.refreshToken)

        val function = TokenSource.Function { "current" }
        tokens.token = function
        tokens.refreshToken = function
        tokens.forgetPlainText()
        assertEquals(function, tokens.token)
        assertEquals(function, tokens.refreshToken)
    }

    private fun question(what: String) = """{"type":"ask","id":1,"what":"$what"}"""

    private fun ask(what: String): String? {
        receive(question(what))
        scope.runCurrent()
        return replies.last()
    }

    private fun receive(message: String?, isMainFrame: Boolean = true) =
        bridge.onPostMessage(webView, WebMessageCompat(message), Uri.EMPTY, isMainFrame, FakeReplyProxy())

    private inner class FakeReplyProxy : JavaScriptReplyProxy() {
        override fun postMessage(message: String) {
            replies += message
        }

        override fun postMessage(arrayBuffer: ByteArray) = error("The page expects text")

        override fun executeJavaScript(
            script: String,
            receiver: WebViewOutcomeReceiver<String, JavaScriptExecutionException>?,
        ) = error("The page expects messages")
    }
}
