package com.xavierclavel.cooknco.platform

import android.app.Activity
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/**
 * Writes the picture into the cache's `shares/` directory and sends it through the
 * FileProvider the camera capture already declares, with a read grant on that one URI.
 *
 * The directory is listed in `file_paths.xml` beside the captures and nothing else is, so the
 * provider can hand out these files and still nothing else of the app's. Each share overwrites
 * the previous file of the same name: the sheet has read it by the time another is made, and a
 * cache directory the system clears anyway needs no tidying.
 */
@Composable
actual fun rememberImageSharer(): ImageSharer {
    val context = LocalContext.current
    return remember(context) {
        ImageSharer { name, png ->
            val directory = File(context.cacheDir, "shares").apply { mkdirs() }
            val file = File(directory, "$name.png").apply { writeBytes(png) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            // A chooser for the reason LinkSharer gives; it carries the grant on to the target.
            val chooser = Intent.createChooser(send, null).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }
}
