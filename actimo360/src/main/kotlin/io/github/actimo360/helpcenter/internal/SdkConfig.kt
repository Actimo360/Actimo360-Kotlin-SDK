package io.github.actimo360.helpcenter.internal

import android.util.Log
import androidx.core.net.toUri
import io.github.actimo360.Environment

internal const val LOG_TAG = "Actimo360"

private val serverHosts = Environment.entries.map { it.serverAddress.toUri().host }

internal class SdkConfig(websiteUrl: String, val serverAddress: String, val debug: Boolean) {
    val websiteUrl: String = originOf(websiteUrl)

    fun logDebug(message: String) {
        if (debug) Log.d(LOG_TAG, message)
    }
}

private fun originOf(url: String): String {
    val uri = url.trim().toUri()
    val scheme = uri.scheme?.lowercase()
    val host = uri.host?.lowercase()
    require((scheme == "https" || scheme == "http") && !host.isNullOrEmpty()) {
        "websiteUrl must be a website address, such as https://shop.com"
    }
    require(host.removeSuffix(".") !in serverHosts) {
        "websiteUrl must be your own website, not an Actimo360 server"
    }
    return if (uri.port == -1) "$scheme://$host" else "$scheme://$host:${uri.port}"
}
