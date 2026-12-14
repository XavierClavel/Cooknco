package com.xavierclavel.cooknco.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIImage
import platform.UIKit.popoverPresentationController

/**
 * `UIActivityViewController` with a [UIImage]: the share sheet offers "Save Image", the
 * messaging apps and Instagram's story target, which is where a Wrapped card is meant to go.
 * Compile-checked only — see CLAUDE.md on what can be verified on iOS from here.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberImageSharer(): ImageSharer = remember {
    ImageSharer { _, png ->
        val data = png.usePinned { pinned ->
            NSData.create(bytes = pinned.addressOf(0), length = png.size.toULong())
        }
        val image = UIImage.imageWithData(data) ?: return@ImageSharer
        val controller = UIActivityViewController(activityItems = listOf(image), applicationActivities = null)
        val root = UIApplication.sharedApplication.keyWindow?.rootViewController ?: return@ImageSharer
        // Anchored for iPad, as LinkSharer's sheet is.
        controller.popoverPresentationController?.let { popover ->
            popover.sourceView = root.view
            popover.sourceRect = root.view.bounds.useContents {
                CGRectMake(size.width / 2, size.height / 2, 0.0, 0.0)
            }
        }
        root.presentViewController(controller, animated = true, completion = null)
    }
}
