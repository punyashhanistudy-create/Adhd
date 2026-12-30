package com.focusdrive.app.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/**
 * Writes CSV and JSON exports to an internal cache file and shares them via FileProvider
 * (avoids Intent.EXTRA_TEXT TransactionTooLargeException on large raw event streams).
 */
object ExportHelper {
    fun shareTextFile(
        context: Context,
        filename: String,
        mimeType: String,
        subject: String,
        content: String,
        chooserTitle: String
    ) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, filename)
        file.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}
