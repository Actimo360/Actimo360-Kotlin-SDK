package io.github.actimo360.helpcenter.internal

import android.annotation.SuppressLint
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.net.toUri
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.webkit.WebViewCompat
import io.github.actimo360.R
import io.github.actimo360.helpcenter.HelpCenterError
import org.json.JSONObject

@SuppressLint("ViewConstructor")
internal class HelpCenterScreen(
    private val container: ViewGroup,
    private val config: SdkConfig,
    private val renderOptions: JSONObject,
    private val tokens: HelpCenterTokens,
    private val onReady: () -> Unit,
    private val onError: (HelpCenterError) -> Unit,
    private val onContainerDestroyed: () -> Unit,
) : FrameLayout(container.context), DefaultLifecycleObserver {
    private var webView: HelpCenterWebView? = null
    private var lifecycle: Lifecycle? = null

    init {
        container.addView(this, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        loadPage()
    }

    fun close() {
        lifecycle?.removeObserver(this)
        closePage()
        container.removeView(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (lifecycle != null) return
        val owner = findViewTreeLifecycleOwner() ?: context.findActivity() as? LifecycleOwner
        lifecycle = owner?.lifecycle?.also { it.addObserver(this) }
    }

    override fun onResume(owner: LifecycleOwner) {
        webView?.onResume()
    }

    override fun onPause(owner: LifecycleOwner) {
        webView?.onPause()
    }

    override fun onDestroy(owner: LifecycleOwner) = onContainerDestroyed()

    private fun loadPage() {
        closePage()
        if (!isWebViewSupported(context)) return showError(HelpCenterError.WEBVIEW_OUTDATED)

        webView = HelpCenterWebView(context, config, renderOptions, tokens, onReady, ::showError)
            .also { addView(it, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT) }
    }

    private fun closePage() {
        removeAllViews()
        webView?.close()
        webView = null
    }

    private fun showError(error: HelpCenterError) {
        closePage()
        val errorView = when (error) {
            HelpCenterError.WEBVIEW_OUTDATED -> webViewOutdatedView()

            HelpCenterError.LOAD_FAILED, HelpCenterError.PAGE_CRASHED -> ErrorView(
                context,
                message = context.getString(R.string.actimo360_load_failed),
                action = R.string.actimo360_try_again,
                onAction = ::loadPage,
            )
        }
        addView(errorView, LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        onError(error)
    }

    // The provider is Chrome on some phones and Android System WebView on others.
    private fun webViewOutdatedView(): ErrorView {
        val provider = WebViewCompat.getCurrentWebViewPackage(context)
        val appName = provider?.applicationInfo?.loadLabel(context.packageManager) ?: "Android System WebView"
        val packageName = provider?.packageName ?: "com.google.android.webview"
        return ErrorView(
            context,
            message = context.getString(R.string.actimo360_webview_outdated, appName),
            action = R.string.actimo360_update,
            onAction = { context.openInAnotherApp("market://details?id=$packageName".toUri()) },
        )
    }
}
