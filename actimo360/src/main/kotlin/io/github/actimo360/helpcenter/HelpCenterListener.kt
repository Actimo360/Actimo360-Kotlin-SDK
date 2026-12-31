package io.github.actimo360.helpcenter

public interface HelpCenterListener {

    /** Called each time the Help Center opens or reloads. */
    public fun onReady() {}

    /** The customer already sees a message about the [error]. */
    public fun onError(error: HelpCenterError) {}
}

public enum class HelpCenterError {

    /** No internet, a wrong id, or a website that the portal does not allow. */
    LOAD_FAILED,

    /** The phone's WebView app, Chrome or Android System WebView, is older than version 111. */
    WEBVIEW_OUTDATED,

    /** Android stopped the page, usually because of low memory. */
    PAGE_CRASHED,
}
