package com.perfecta.badiya.android.platform

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.perfecta.badiya.android.BadiyaApp
import com.perfecta.badiya.android.R
import com.perfecta.badiya.data.PackInstaller
import com.perfecta.badiya.data.SqlPackRepository
import com.perfecta.badiya.domain.ports.PackDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

/** Queues one WorkManager job per pack; jobs resume partial files with HTTP Range (PCK-03). */
class WorkManagerPackDownloader(private val context: Context) : PackDownloader {
    override fun enqueue(packId: String, url: String, sha256: String, bytes: Long) {
        val request = OneTimeWorkRequestBuilder<PackDownloadWorker>()
            .setInputData(workDataOf(KEY_PACK to packId, KEY_URL to url, KEY_BYTES to bytes))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresStorageNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(workName(packId), ExistingWorkPolicy.KEEP, request)
    }

    override fun cancel(packId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(packId))
    }

    companion object {
        const val TAG = "pack-download"
        const val KEY_PACK = "pack"; const val KEY_URL = "url"; const val KEY_BYTES = "bytes"
        fun workName(packId: String) = "pack:$packId"
    }
}

class PackDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params), KoinComponent {
    private val installer: PackInstaller by inject()
    private val packs: SqlPackRepository by inject()

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val packId = inputData.getString(WorkManagerPackDownloader.KEY_PACK) ?: return@withContext Result.failure()
        val url = inputData.getString(WorkManagerPackDownloader.KEY_URL) ?: return@withContext Result.failure()
        val total = inputData.getLong(WorkManagerPackDownloader.KEY_BYTES, -1)
        val pack = packs.get(packId) ?: return@withContext Result.failure()
        val target = File(installer.targetPath(packId, pack.version))
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        try { setForeground(foregroundInfo(packId, 0)) } catch (_: IllegalStateException) { }

        try {
            var have = if (part.exists()) part.length() else 0L
            if (total > 0 && have > total) { part.delete(); have = 0 }
            if (have < total || total <= 0) {
                val request = Request.Builder().url(url).apply { if (have > 0) header("Range", "bytes=$have-") }.build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext if (resp.code in 500..599 || resp.code == 429) Result.retry() else fail(packId)
                    if (have > 0 && resp.code != 206) { have = 0; part.delete() }
                    RandomAccessFile(part, "rw").use { out ->
                        out.seek(have)
                        val buf = ByteArray(64 * 1024)
                        val body = resp.body.byteStream()
                        var lastReport = 0L
                        while (true) {
                            if (isStopped) return@withContext Result.retry()
                            val n = body.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            have += n
                            if (have - lastReport > 1_000_000) {
                                lastReport = have
                                installer.onProgress(packId, have)
                                val pct = if (total > 0) (have * 100 / total).toInt() else 0
                                try { setForeground(foregroundInfo(packId, pct)) } catch (_: IllegalStateException) { }
                            }
                        }
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) return@withContext fail(packId)
            if (!installer.onDownloaded(packId)) return@withContext Result.failure()
            installer.completedRegion(packId)?.let { notifyReady(it) }
            Result.success()
        } catch (e: java.io.IOException) {
            installer.onProgress(packId, part.length())
            if (runAttemptCount < 8) Result.retry() else fail(packId)
        }
    }

    /** Tells the user the region now works offline; tapping opens the map (PCK-05). */
    private fun notifyReady(region: com.perfecta.badiya.domain.packs.RegionInfo) {
        val ctx = applicationContext
        val name = if (java.util.Locale.getDefault().language == "ar") region.nameAr else region.nameEn
        val open = android.app.PendingIntent.getActivity(ctx, region.id.hashCode(),
            android.content.Intent(ctx, com.perfecta.badiya.android.MainActivity::class.java)
                .setAction(com.perfecta.badiya.android.MainActivity.ACTION_OPEN_MAP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(ctx, BadiyaApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.region_ready_title, name))
            .setContentText(ctx.getString(R.string.region_ready_body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { androidx.core.app.NotificationManagerCompat.from(ctx).notify(region.id.hashCode(), n) } catch (_: SecurityException) { }
    }

    private suspend fun fail(packId: String): Result { installer.onFailed(packId); return Result.failure() }

    private fun foregroundInfo(packId: String, percent: Int): ForegroundInfo {
        val n = NotificationCompat.Builder(applicationContext, BadiyaApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(applicationContext.getString(R.string.downloading_maps))
            .setContentText(packId)
            .setProgress(100, percent, percent == 0)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(packId.hashCode(), n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(packId.hashCode(), n)
    }

    private companion object {
        val client: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }
}
