package io.github.actimo360

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class Actimo360Test {

    @Test
    fun `every call gives a new help center`() {
        val actimo360 = Actimo360("https://shop.com")

        val first = actimo360.helpCenter("company", "portal", "tree")
        val second = actimo360.helpCenter("company", "portal", "tree")

        assertNotSame(first, second)
    }

    @Test
    fun `an address that is not a website is refused`() {
        assertRefused("websiteUrl must be a website address, such as https://shop.com") { Actimo360("shop") }
    }

    @Test
    fun `blank ids are refused with a clear message`() {
        val actimo360 = Actimo360("https://shop.com")

        assertRefused("tenantSlug must not be blank") { actimo360.helpCenter("", "portal", "tree") }
        assertRefused("portalId must not be blank") { actimo360.helpCenter("company", " ", "tree") }
        assertRefused("treeId must not be blank") { actimo360.helpCenter("company", "portal", "") }
    }

    private fun assertRefused(message: String, action: () -> Unit) {
        val error = assertThrows(IllegalArgumentException::class.java) { action() }
        assertEquals(message, error.message)
    }
}
