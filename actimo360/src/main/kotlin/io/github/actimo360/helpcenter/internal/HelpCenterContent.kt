package io.github.actimo360.helpcenter.internal

import io.github.actimo360.User
import org.json.JSONArray
import org.json.JSONObject

internal data class HelpCenterContent(
    val tenantSlug: String,
    val portalId: String,
    val treeId: String,
    val user: User? = null,
    val categoryTags: Set<String> = emptySet(),
    val filterTags: Set<String> = emptySet(),
    val formInitializers: Map<String, Any?> = emptyMap(),
) {
    fun toRenderOptions(): JSONObject = JSONObject()
        .put("tenantSlug", tenantSlug)
        .put("portalId", portalId)
        .put("treeId", treeId)
        .put("user", user?.toJson())
        .put("categoryTags", JSONArray(categoryTags))
        .put("filterTags", JSONArray(filterTags))
        .put("formInitializers", JSONObject(formInitializers))
}

private fun User.toJson() = JSONObject()
    .put("email", email)
    .put("phone", phone)
    .put("name", name)
    .put("externalId", externalId)
    .put("metadata", JSONObject(metadata))
