package com.perfecta.badiya.android.platform

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * The overview map bundled in the APK (assets/overview.pmtiles, fetched at build time).
 *
 * MapLibre reads PMTiles from a file, so the asset is copied to app storage once
 * per app version. [path] stays null if the build has no overview map; the map
 * then works as before, from the region packs only.
 */
class OverviewMap(private val context: Context, scope: CoroutineScope) {
    private val _path = MutableStateFlow<String?>(null)
    val path: StateFlow<String?> = _path

    init {
        scope.launch(Dispatchers.IO) { _path.value = runCatching { ensureCopied() }.getOrNull() }
    }

    private fun ensureCopied(): String? {
        val size = runCatching { context.assets.openFd(ASSET).use { it.length } }.getOrNull()
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        val dir = File(context.filesDir, "overview").apply { mkdirs() }
        val target = File(dir, "overview-$version.pmtiles")
        if (target.exists() && (size == null || target.length() == size)) return target.absolutePath
        val exists = runCatching { context.assets.open(ASSET).close(); true }.getOrDefault(false)
        if (!exists) return null
        val tmp = File(dir, "overview.part")
        context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it, 1 shl 16) } }
        dir.listFiles()?.filter { it.name.startsWith("overview-") }?.forEach { it.delete() }
        check(tmp.renameTo(target))
        return target.absolutePath
    }

    private companion object { const val ASSET = "overview.pmtiles" }
}
