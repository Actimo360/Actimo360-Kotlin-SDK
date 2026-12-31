package io.github.actimo360.helpcenter.internal

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import io.github.actimo360.helpcenter.HelpCenterError
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject

@SuppressLint("RequiresFeature", "SetJavaScriptEnabled", "ViewConstructor")
internal class HelpCenterWebView(
    context: Context,
    private val config: SdkConfig,
    renderOptions: JSONObject,
    tokens: HelpCenterTokens,
    private val onReady: () -> Unit,
    private val onError: (HelpCenterError) -> Unit,
) : WebView(context) {
    private val scope = MainScope()
    private val filePicker = FilePicker(context)

    init {
        if (config.debug) setWebContentsDebuggingEnabled(true)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        webViewClient = PageClient()
        webChromeClient = ChromeClient()

        val bridge = PageBridge(
            config = config,
            renderOptions = renderOptions,
            tokens = tokens,
            scope = scope,
            onReady = ::reportReady,
            onLoadFailed = { reportError(HelpCenterError.LOAD_FAILED) },
        )
        WebViewCompat.addWebMessageListener(this, BRIDGE_NAME, setOf(config.websiteUrl), bridge)
        WebViewCompat.addDocumentStartJavaScript(this, "localStorage.clear()", setOf(config.serverAddress))

        val page = context.assets.open(PAGE_FILE).bufferedReader().use { it.readText() }
        config.logDebug("Opening ${config.serverAddress} from ${config.websiteUrl}")
        loadDataWithBaseURL(config.websiteUrl, page, "text/html", "utf-8", null)
    }

    fun close() {
        scope.cancel()
        filePicker.close()
        destroy()
    }

    private fun reportReady() {
        config.logDebug("The Help Center is ready")
        onReady()
    }

    private fun reportError(error: HelpCenterError) {
        scope.launch { onError(error) }
    }

    private inner class PageClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            context.openInAnotherApp(request.url)
            return true
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForHelpCenter()) reportLoadFailed(request, reason = "${error.description}")
        }

        override fun onReceivedHttpError(
            view: WebView,
            request: WebResourceRequest,
            errorResponse: WebResourceResponse,
        ) {
            if (request.isForHelpCenter()) reportLoadFailed(request, reason = "HTTP ${errorResponse.statusCode}")
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            reportError(HelpCenterError.PAGE_CRASHED)
            return true
        }

        private fun reportLoadFailed(request: WebResourceRequest, reason: String) {
            config.logDebug("Could not load ${request.url}: $reason")
            reportError(HelpCenterError.LOAD_FAILED)
        }

        private fun WebResourceRequest.isForHelpCenter() =
            "$url" == "${config.serverAddress}/sdk/loader.js" ||
                "$url".startsWith("${config.serverAddress}/embed/")
    }

    private inner class ChromeClient : WebChromeClient() {

        override fun onShowFileChooser(
            webView: WebView,
            onFilesPicked: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean = filePicker.open(params, onFilesPicked)

        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
            if (message.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                config.logDebug("Page error: ${message.message()}")
            }
            if (message.saysWebsiteIsNotAllowed()) {
                config.logDebug("The portal does not allow ${config.websiteUrl}")
                reportError(HelpCenterError.LOAD_FAILED)
            }
            return super.onConsoleMessage(message)
        }

        private fun ConsoleMessage.saysWebsiteIsNotAllowed() =
            "frame-ancestors" in message() && "'${config.serverAddress}/" in message()
    }

    private companion object {
        const val BRIDGE_NAME = "Actimo360Native"
        const val PAGE_FILE = "actimo360_help_center.html"
    }
}
