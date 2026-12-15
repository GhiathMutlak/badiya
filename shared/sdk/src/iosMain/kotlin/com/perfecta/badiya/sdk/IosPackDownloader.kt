package com.perfecta.badiya.sdk

import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.domain.ports.PackDownloader
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionDownloadTask
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSError
import platform.Foundation.NSURLResponse
import platform.Foundation.downloadTaskWithURL

/**
 * Downloads packs with URLSession, then hands each file to the shared installer
 * for its SHA-256 check and place import (PCK-02..05).
 */
@OptIn(ExperimentalForeignApi::class)
class IosPackDownloader(
    private val installer: () -> PackInstaller,
    private val packs: () -> SqlPackRepository,
    private val scope: CoroutineScope,
) : PackDownloader {
    private val tasks = mutableMapOf<String, NSURLSessionDownloadTask>()

    override fun enqueue(packId: String, url: String, sha256: String, bytes: Long) {
        scope.launch {
            val version = packs().get(packId)?.version ?: return@launch
            val target = installer().targetPath(packId, version)
            val fm = NSFileManager.defaultManager
            fm.createDirectoryAtPath(target.substringBeforeLast('/'), withIntermediateDirectories = true, attributes = null, error = null)
            val task = NSURLSession.sharedSession.downloadTaskWithURL(NSURL.URLWithString(url)!!) { location: NSURL?, response: NSURLResponse?, error: NSError? ->
                val ok = error == null && location != null && ((response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 200) in 200..299
                if (ok) {
                    fm.removeItemAtPath(target, null)
                    fm.moveItemAtURL(location!!, NSURL.fileURLWithPath(target), null)
                }
                scope.launch {
                    tasks.remove(packId)
                    if (ok) installer().onDownloaded(packId) else installer().onFailed(packId)
                }
            }
            tasks[packId] = task
            task.resume()
        }
    }

    override fun cancel(packId: String) {
        tasks.remove(packId)?.cancel()
    }
}
