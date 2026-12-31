package io.github.actimo360.helpcenter.internal

import io.github.actimo360.User
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HelpCenterContentTest {
    private val guestContent = HelpCenterContent("company", "portal", "tree")

    @Test
    fun `all settings are given to the page`() {
        val content = guestContent.copy(
            user = User("alex@example.com", "+123", "Alex", "42", mapOf("plan" to "gold")),
            categoryTags = setOf("vip"),
            filterTags = setOf("billing", "orders"),
            formInitializers = mapOf("subject" to "Hello"),
        )

        val expected = """
            {
                "tenantSlug": "company",
                "portalId": "portal",
                "treeId": "tree",
                "user": {
                    "email": "alex@example.com",
                    "phone": "+123",
                    "name": "Alex",
                    "externalId": "42",
                    "metadata": {"plan": "gold"}
                },
                "categoryTags": ["vip"],
                "filterTags": ["billing", "orders"],
                "formInitializers": {"subject": "Hello"}
            }
        """
        assertEquals(JSONObject(expected).toString(), content.toRenderOptions().toString())
    }

    @Test
    fun `a guest has no user`() {
        assertFalse(guestContent.toRenderOptions().has("user"))
    }

    @Test
    fun `missing user details are left out`() {
        val options = guestContent.copy(user = User(email = "alex@example.com")).toRenderOptions()

        assertEquals("""{"email":"alex@example.com","metadata":{}}""", options.getJSONObject("user").toString())
    }

    @Test
    fun `text, numbers, booleans, null, lists and maps are kept`() {
        val values = mapOf(
            "text" to "She said \"hi\" \uD83D\uDE00 </script>",
            "number" to 1.5,
            "boolean" to true,
            "nothing" to null,
            "list" to listOf("a", 2, null),
            "map" to mapOf("inner" to setOf(1)),
        )

        val options = JSONObject(guestContent.copy(formInitializers = values).toRenderOptions().toString())
        val json = options.getJSONObject("formInitializers")

        assertEquals("She said \"hi\" \uD83D\uDE00 </script>", json.getString("text"))
        assertEquals(1.5, json.getDouble("number"), 0.0)
        assertEquals(true, json.getBoolean("boolean"))
        assertEquals(true, json.isNull("nothing"))
        assertEquals("""["a",2,null]""", json.getJSONArray("list").toString())
        assertEquals("""{"inner":[1]}""", json.getJSONObject("map").toString())
    }
}
