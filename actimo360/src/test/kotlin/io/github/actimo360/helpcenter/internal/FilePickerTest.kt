package io.github.actimo360.helpcenter.internal

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.webkit.WebChromeClient.FileChooserParams
import androidx.activity.ComponentActivity
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class FilePickerTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val picker = FilePicker(activity)
    private val picked = mutableListOf<List<Uri>?>()
    private val photo = "content://files/photo".toUri()

    @Test
    fun `one file is picked`() {
        open(FileChooserParams.MODE_OPEN)

        finishPicking(Activity.RESULT_OK, Intent().setData(photo))

        assertEquals(listOf(listOf(photo)), picked)
    }

    @Test
    fun `several files are picked`() {
        open(FileChooserParams.MODE_OPEN_MULTIPLE)

        finishPicking(Activity.RESULT_OK, Intent().setData(photo))

        assertEquals(listOf(listOf(photo)), picked)
    }

    @Test
    fun `cancelling answers with null`() {
        open(FileChooserParams.MODE_OPEN)

        finishPicking(Activity.RESULT_CANCELED, data = null)

        assertEquals(listOf(null), picked)
    }

    @Test
    fun `cancelling several files answers with null`() {
        open(FileChooserParams.MODE_OPEN_MULTIPLE)

        finishPicking(Activity.RESULT_CANCELED, data = null)

        assertEquals(listOf(null), picked)
    }

    @Test
    fun `closing and opening again answer the earlier question`() {
        open(FileChooserParams.MODE_OPEN)
        open(FileChooserParams.MODE_OPEN)
        picker.close()
        picker.close()

        assertEquals(listOf(null, null), picked)
    }

    @Test
    fun `only the accepted kinds of files are offered`() {
        assertArrayEquals(arrayOf("*/*"), offeredTypes(""))
        assertArrayEquals(arrayOf("*/*"), offeredTypes(".unknown"))
        assertArrayEquals(arrayOf("image/png", "*/*"), offeredTypes("image/png, .unknown"))
        assertArrayEquals(arrayOf("image/png", "application/pdf"), offeredTypes("image/png, .PDF"))
    }

    @Test
    fun `a phone without a file app answers with null`() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>()).checkActivities(true)

        open(FileChooserParams.MODE_OPEN)

        assertEquals(listOf(null), picked)
    }

    @Test
    fun `files cannot be picked outside a component activity`() {
        val plainActivity = Robolectric.buildActivity(Activity::class.java).get()

        assertFalse(FilePicker(plainActivity).open(params(FileChooserParams.MODE_OPEN, "")) {})
    }

    private fun open(mode: Int, acceptTypes: String = "") {
        assertTrue(picker.open(params(mode, acceptTypes)) { files: Array<Uri>? -> picked.add(files?.toList()) })
    }

    private fun offeredTypes(acceptTypes: String): Array<String>? {
        open(FileChooserParams.MODE_OPEN, acceptTypes)
        return shadowOf(activity).nextStartedActivityForResult.intent.getStringArrayExtra(Intent.EXTRA_MIME_TYPES)
    }

    private fun finishPicking(resultCode: Int, data: Intent?) {
        val request = shadowOf(activity).nextStartedActivityForResult.intent
        shadowOf(activity).receiveResult(request, resultCode, data)
    }

    private fun params(mode: Int, acceptTypes: String) = object : FileChooserParams() {
        override fun getMode() = mode
        override fun getAcceptTypes() = arrayOf(acceptTypes)
        override fun isCaptureEnabled() = false
        override fun getTitle() = null
        override fun getFilenameHint() = null
        override fun createIntent() = Intent()
    }
}
