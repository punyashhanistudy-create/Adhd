package com.focusdrive.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.focusdrive.app.R
import java.util.concurrent.TimeUnit

/**
 * Gentle, opt-in, offline periodic reminder worker using Android WorkManager.
 * Never sends compulsive streak alerts or guilt-based notifications.
 */
class FocusReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        if (!hasNotificationPermission(applicationContext)) {
            return Result.success()
        }
        ensureChannel(applicationContext)
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Gentle Focus Check-In")
            .setContentText("When you're ready, pick one small task or a calm FocusDrive session.")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        }
        return Result.success()
    }

    companion object {
        private const val CHANNEL_ID = "focusdrive_gentle_reminders"
        private const val WORK_NAME = "focusdrive_periodic_reminder"
        private const val NOTIFICATION_ID = 2001

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun ensureChannel(context: Context) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Gentle Reminders",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Optional low-priority check-ins to support focus and planning."
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }

        fun scheduleOrCancel(context: Context, enabled: Boolean, intervalHours: Int) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            ensureChannel(context)
            val safeHours = intervalHours.coerceIn(1, 24).toLong()
            val req = PeriodicWorkRequestBuilder<FocusReminderWorker>(safeHours, TimeUnit.HOURS)
                .setInitialDelay(safeHours, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
