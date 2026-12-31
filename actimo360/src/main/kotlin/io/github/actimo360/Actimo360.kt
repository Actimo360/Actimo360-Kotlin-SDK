package io.github.actimo360

import io.github.actimo360.helpcenter.HelpCenter
import io.github.actimo360.helpcenter.internal.HelpCenterContent
import io.github.actimo360.helpcenter.internal.SdkConfig

/**
 * ```
 * val helpCenter = Actimo360(websiteUrl = "https://shop.com")
 *     .helpCenter(tenantSlug = "my-company", portalId = "...", treeId = "...")
 *     .user(User(email = "alex@example.com"))
 *     .token { auth.getAccessToken() }
 *     .onRefreshToken { auth.refresh() }
 *
 * helpCenter.mount(container).render()
 * ```
 */
public class Actimo360 internal constructor(private val config: SdkConfig) {

    /**
     * @param websiteUrl a website that the portal allows, such as `https://shop.com`.
     *   `localhost` works too. The Actimo360 server addresses are refused.
     * @param environment the Actimo360 server to connect to.
     * @param debug writes logs and turns on `chrome://inspect`. Use it only while developing.
     */
    public constructor(
        websiteUrl: String,
        environment: Environment = Environment.PROD,
        debug: Boolean = false,
    ) : this(SdkConfig(websiteUrl, environment.serverAddress, debug))

    /**
     * Creates a new [HelpCenter]. Use it on the main thread.
     *
     * @param tenantSlug your company's short name in Actimo360.
     * @param portalId the id of the portal to open.
     * @param treeId the id of the tree that holds the topics to show.
     */
    public fun helpCenter(tenantSlug: String, portalId: String, treeId: String): HelpCenter {
        require(tenantSlug.isNotBlank()) { "tenantSlug must not be blank" }
        require(portalId.isNotBlank()) { "portalId must not be blank" }
        require(treeId.isNotBlank()) { "treeId must not be blank" }

        return HelpCenter(config, HelpCenterContent(tenantSlug, portalId, treeId))
    }
}
