package io.github.actimo360.helpcenter.internal

import android.content.Context
import android.webkit.WebSettings
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

private const val OLDEST_SUPPORTED_VERSION = 111

internal fun isWebViewSupported(context: Context): Boolean =
    WebViewCompat.getCurrentWebViewPackage(context) != null &&
        chromeVersionOf(WebSettings.getDefaultUserAgent(context)) >= OLDEST_SUPPORTED_VERSION &&
        WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
        WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)

internal fun chromeVersionOf(userAgent: String): Int =
    userAgent.substringAfter("Chrome/", missingDelimiterValue = "0").substringBefore('.').toInt()
