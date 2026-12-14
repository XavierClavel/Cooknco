package com.xavierclavel.cooknco.platform

import androidx.compose.runtime.Composable

/**
 * Hands a picture to the platform's share sheet — the Wrapped summary card today.
 *
 * The counterpart of [LinkSharer] for bytes rather than an address: the card is a PNG the
 * backend printed, and what a story or a chat wants is the image itself, not a link to a page
 * nobody else could open. Like [LinkSharer], nothing reports what became of it.
 *
 * [name] is the file name the targets that keep one see (a mail attachment, Files), without
 * its extension: the picture is always a PNG.
 */
fun interface ImageSharer {
    fun share(name: String, png: ByteArray)
}

@Composable
expect fun rememberImageSharer(): ImageSharer
