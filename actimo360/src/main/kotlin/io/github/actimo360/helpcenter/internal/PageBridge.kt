package io.github.actimo360.helpcenter.internal

import android.annotation.SuppressLint
import android.net.Uri
import android.util.Log
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.time.Duration.Companion.seconds

internal class PageBridge(
    private val config: SdkConfig,
    private val renderOptions: JSONObject,
    private val tokens: HelpCenterTokens,
    private val scope: CoroutineScope,
    private val onReady: () -> Unit,
    private val onLoadFailed: () -> Unit,
) : WebViewCompat.WebMessageListener {

    override fun onPostMessage(
        view: WebView,
        message: WebMessageCompat,
        sourceOrigin: Uri,
        isMainFrame: Boolean,
        replyProxy: JavaScriptReplyProxy,
    ) {
        if (!isMainFrame) return
        val request = JSONObject(message.data ?: return)

        when (request.getString("type")) {
            "start" -> replyProxy.send(startAnswer())
            "ask" -> scope.launch { replyProxy.send(answer(request)) }
            "ready" -> onReady()
            "error" -> onLoadFailed()
        }
    }

    private fun startAnswer() = JSONObject()
        .put("type", "config")
        .put("serverAddress", config.serverAddress)
        .put("config", renderOptions)

    private suspend fun answer(request: JSONObject): JSONObject {
        config.logDebug("The Help Center asked for: ${request.getString("what")}")
        val answer = JSONObject().put("type", "answer").put("id", request.getInt("id"))
        return try {
            answer.put("value", withTimeout(TOKEN_TIMEOUT) { readToken(request.getString("what")) })
        } catch (e: TimeoutCancellationException) {
            Log.w(LOG_TAG, "The app took too long to give a token", e)
            answer.put("error", "TIMEOUT")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(LOG_TAG, "The app could not give a token", e)
            answer.put("error", e.javaClass.simpleName.ifEmpty { "UNKNOWN" })
        }
    }

    private suspend fun readToken(kind: String): String? = when (kind) {
        "token" -> tokens.token?.read()
        "refreshToken" -> tokens.refreshToken?.read()
        "newToken" -> checkNotNull(tokens.newToken?.read()) { "There is no new token" }
        else -> error("Unknown token: $kind")
    }

    @SuppressLint("RequiresFeature")
    private fun JavaScriptReplyProxy.send(message: JSONObject) = postMessage(message.toString())

    private companion object {
        val TOKEN_TIMEOUT = 30.seconds
    }
}
