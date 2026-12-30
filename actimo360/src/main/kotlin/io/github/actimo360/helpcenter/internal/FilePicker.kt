package io.github.actimo360.helpcenter.internal

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import android.webkit.ValueCallback
import android.webkit.WebChromeClient.FileChooserParams
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import java.util.UUID

internal class FilePicker(private val context: Context) {
    private var launcher: ActivityResultLauncher<Array<String>>? = null
    private var onFilesPicked: ValueCallback<Array<Uri>>? = null

    fun open(params: FileChooserParams, onFilesPicked: ValueCallback<Array<Uri>>): Boolean {
        val activity = context.findActivity() as? ComponentActivity ?: return false
        close()
        this.onFilesPicked = onFilesPicked

        val registry = activity.activityResultRegistry
        val key = "actimo360-${UUID.randomUUID()}"
        val launcher = if (params.mode == FileChooserParams.MODE_OPEN_MULTIPLE) {
            registry.register(key, OpenMultipleDocuments()) { finish(it) }
        } else {
            registry.register(key, OpenDocument()) { finish(listOfNotNull(it)) }
        }
        this.launcher = launcher

        try {
            launcher.launch(params.mimeTypes())
        } catch (_: ActivityNotFoundException) {
            close()
        }
        return true
    }

    fun close() = finish(files = emptyList())

    private fun finish(files: List<Uri>) {
        launcher?.unregister()
        launcher = null
        onFilesPicked?.onReceiveValue(files.ifEmpty { null }?.toTypedArray())
        onFilesPicked = null
    }

    private fun FileChooserParams.mimeTypes(): Array<String> = acceptTypes
        .flatMap { it.split(',') }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map { if (it.startsWith('.')) mimeTypeOfExtension(it.drop(1)) else it }
        .ifEmpty { listOf(ANY_FILE) }
        .toTypedArray()

    private fun mimeTypeOfExtension(extension: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension.lowercase()) ?: ANY_FILE

    private companion object {
        const val ANY_FILE = "*/*"
    }
}
