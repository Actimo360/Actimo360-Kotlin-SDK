package io.github.actimo360.helpcenter

import android.util.Log
import android.view.ViewGroup
import io.github.actimo360.User
import io.github.actimo360.helpcenter.internal.HelpCenterContent
import io.github.actimo360.helpcenter.internal.HelpCenterScreen
import io.github.actimo360.helpcenter.internal.HelpCenterTokens
import io.github.actimo360.helpcenter.internal.LOG_TAG
import io.github.actimo360.helpcenter.internal.SdkConfig
import io.github.actimo360.helpcenter.internal.TokenSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArraySet

/** Changing the user, tags or form values reloads the page, and a half-written ticket is lost. */
public class HelpCenter internal constructor(
    private val config: SdkConfig,
    content: HelpCenterContent,
) {
    private val mainScope = MainScope()
    private val listeners = CopyOnWriteArraySet<HelpCenterListener>()
    internal val tokens = HelpCenterTokens()
    internal var content = content
        private set
    private var container: ViewGroup? = null
    private var screen: HelpCenterScreen? = null
    private var pendingScreen: Job? = null
    private var isRendered = false
    private var isDestroyed = false

    /** `null` means logged out. Give the new user's token after this. */
    public fun user(user: User?): HelpCenter = ifNotDestroyed {
        if (content.user != null && content.user != user) tokens.forgetPlainText()
        updateContent(content.copy(user = user))
    }

    public fun addCategoryTags(vararg tags: String): HelpCenter = ifNotDestroyed {
        updateContent(content.copy(categoryTags = content.categoryTags + tags))
    }

    public fun removeCategoryTags(vararg tags: String): HelpCenter = ifNotDestroyed {
        updateContent(content.copy(categoryTags = content.categoryTags - tags.toSet()))
    }

    public fun addFilterTags(vararg tags: String): HelpCenter = ifNotDestroyed {
        updateContent(content.copy(filterTags = content.filterTags + tags))
    }

    public fun removeFilterTags(vararg tags: String): HelpCenter = ifNotDestroyed {
        updateContent(content.copy(filterTags = content.filterTags - tags.toSet()))
    }

    /** Fills in ticket fields in advance. */
    public fun formInitializers(values: Map<String, Any?>): HelpCenter = ifNotDestroyed {
        updateContent(content.copy(formInitializers = values.toMap()))
    }

    public fun token(token: String?): HelpCenter = ifNotDestroyed {
        tokens.token = token?.let(TokenSource::PlainText)
    }

    /** Called each time the page loads. It has 30 seconds to answer. */
    public fun token(getToken: suspend () -> String?): HelpCenter = ifNotDestroyed {
        tokens.token = TokenSource.Function(getToken)
    }

    public fun refreshToken(refreshToken: String?): HelpCenter = ifNotDestroyed {
        tokens.refreshToken = refreshToken?.let(TokenSource::PlainText)
    }

    /** Called each time the page loads. It has 30 seconds to answer. */
    public fun refreshToken(getRefreshToken: suspend () -> String?): HelpCenter = ifNotDestroyed {
        tokens.refreshToken = TokenSource.Function(getRefreshToken)
    }

    /** Called when the token stops working. It has 30 seconds to answer. */
    public fun onRefreshToken(getNewToken: suspend () -> String?): HelpCenter = ifNotDestroyed {
        tokens.newToken = TokenSource.Function(getNewToken)
    }

    /** The [container] must be inside a `ComponentActivity`, or the customer cannot choose files. */
    public fun mount(container: ViewGroup): HelpCenter = ifNotDestroyed {
        if (this.container !== container) {
            unmount()
            this.container = container
        }
    }

    /** Shows the Help Center. Call [mount] first. */
    public fun render(): HelpCenter = ifNotDestroyed {
        if (container == null) {
            Log.w(LOG_TAG, "Nothing to show yet. Call mount() before render().")
        } else if (!isRendered) {
            isRendered = true
            reloadScreen()
        }
    }

    /** Takes it off the screen but keeps the settings. [mount] and [render] show it again. */
    public fun unmount(): HelpCenter = ifNotDestroyed {
        closeScreen()
        container = null
        isRendered = false
    }

    /** Takes it off the screen and forgets everything. It cannot be used again. */
    public fun destroy() {
        if (isDestroyed) return
        unmount()
        listeners.clear()
        tokens.forgetAll()
        content = HelpCenterContent(content.tenantSlug, content.portalId, content.treeId)
        mainScope.cancel()
        isDestroyed = true
    }

    public fun addListener(listener: HelpCenterListener): HelpCenter = ifNotDestroyed {
        listeners += listener
    }

    public fun removeListener(listener: HelpCenterListener): HelpCenter = ifNotDestroyed {
        listeners -= listener
    }

    private inline fun ifNotDestroyed(action: () -> Unit): HelpCenter = apply {
        if (isDestroyed) {
            Log.w(LOG_TAG, "This Help Center was destroyed. Get a new one from Actimo360.helpCenter().")
        } else {
            action()
        }
    }

    private fun updateContent(newContent: HelpCenterContent) {
        if (newContent == content) return
        content = newContent
        reloadScreen()
    }

    private fun reloadScreen() {
        closeScreen()
        pendingScreen = mainScope.launch { openScreen() }
    }

    private fun closeScreen() {
        pendingScreen?.cancel()
        screen?.close()
        screen = null
    }

    private fun openScreen() {
        val container = container?.takeIf { isRendered } ?: return
        screen = HelpCenterScreen(
            container = container,
            config = config,
            renderOptions = content.toRenderOptions(),
            tokens = tokens,
            onReady = { listeners.forEach { it.onReady() } },
            onError = { error -> listeners.forEach { it.onError(error) } },
            onContainerDestroyed = ::unmount,
        )
    }
}
