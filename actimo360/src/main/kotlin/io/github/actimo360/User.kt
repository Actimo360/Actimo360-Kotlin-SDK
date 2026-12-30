package io.github.actimo360

/**
 * Give at least one of [email], [phone] or [externalId], or the customer is a guest.
 *
 * @property email the customer's email address.
 * @property phone the customer's phone number, in E.164 format.
 * @property name the customer's full name.
 * @property externalId the customer's id in your own system.
 * @property metadata extra details about the customer. Values can be text, numbers, booleans, lists, maps or null.
 */
public data class User(
    val email: String? = null,
    val phone: String? = null,
    val name: String? = null,
    val externalId: String? = null,
    val metadata: Map<String, Any?> = emptyMap(),
)
