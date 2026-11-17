package com.willone.willdesign.asset

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Notifications shown by the download foreground service (see reference frames 08 and 09). */
internal class DownloadNotifications(private val context: Context) {

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_PROGRESS, "3D model downloads", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Progress of 3D model downloads"
                },
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, "Download results", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Tells you when a 3D model is ready to view"
                },
            )
        }
    }

    fun progressId(designId: String) = 1_000 + (designId.hashCode() and 0xFFFF)
    private fun resultId(designId: String) = 100_000 + (designId.hashCode() and 0xFFFF)

    fun progress(designId: String, title: String, done: Long, total: Long, phase: ModelDownloader.Phase) =
        NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading $title")
            .setContentText(
                when (phase) {
                    ModelDownloader.Phase.PREPARING -> "Resuming download…"
                    ModelDownloader.Phase.VERIFYING -> "Verifying file…"
                    ModelDownloader.Phase.DOWNLOADING -> "Downloading 3D model… ${percent(done, total)}%"
                },
            )
            .setProgress(100, percent(done, total), phase != ModelDownloader.Phase.DOWNLOADING)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openDesign(designId))
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    fun completed(designId: String, title: String) = post(
        resultId(designId),
        NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download Complete! 🚀")
            .setContentText("$title is ready. Tap to view 3D model.")
            .setAutoCancel(true)
            .setContentIntent(openDesign(designId))
            .build(),
    )

    fun failed(designId: String, title: String, message: String) = post(
        resultId(designId),
        NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Download failed: $title")
            .setContentText(message)
            .setAutoCancel(true)
            .setContentIntent(openDesign(designId))
            .build(),
    )

    private fun post(id: Int, notification: android.app.Notification) {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (granted) NotificationManagerCompat.from(context).notify(id, notification)
    }

    private fun openDesign(designId: String): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("$DEEP_LINK_PREFIX$designId"))
            .setPackage(context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            designId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun percent(done: Long, total: Long) = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0

    companion object {
        const val CHANNEL_PROGRESS = "model_downloads"
        const val CHANNEL_DONE = "model_download_results"
        const val DEEP_LINK_PREFIX = "willdesign://design/"
    }
}
