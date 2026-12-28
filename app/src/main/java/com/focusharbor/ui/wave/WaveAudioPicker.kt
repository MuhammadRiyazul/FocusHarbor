package com.focusharbor.ui.wave

import android.content.Intent
import android.net.Uri

/**
 * System audio picker for My Audio (`02_AppFlow.md` §10i, Storage Access Framework only).
 *
 * The picker is started with a plain 16-bit request code and its result is read in
 * MainActivity.onActivityResult. The Compose `rememberLauncherForActivityResult` path was
 * rejected by FragmentActivity with "Can only use lower 16 bits for requestCode", so it is not used.
 */
object WaveAudioPicker {
    const val REQUEST_CODE: Int = 0x2A11

    private var pending: ((Uri?) -> Unit)? = null

    fun setPending(callback: ((Uri?) -> Unit)?) {
        pending = callback
    }

    /** Called from MainActivity with the picked URI, or null when the user cancelled. */
    fun deliver(uri: Uri?) {
        val callback = pending
        pending = null
        callback?.invoke(uri)
    }

    fun openDocumentIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("audio/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    fun getContentIntent(): Intent = Intent(Intent.ACTION_GET_CONTENT)
        .addCategory(Intent.CATEGORY_OPENABLE)
        .setType("audio/*")
}
