package io.github.actimo360

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserTest {

    @Test
    fun `every detail is optional`() {
        assertEquals(User(), User(null, null, null, null, emptyMap()))
    }
}
