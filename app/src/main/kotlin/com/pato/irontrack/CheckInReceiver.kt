package com.pato.irontrack

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

// 24h inactivity watchdog + silent "No" reprogrammer. Never launches UI on "No".

class CheckInReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_CHECK_24H -> {
                val force = intent.getBooleanExtra(EXTRA_FORCE_TEST, false)
                val state = Store.load(context)
                val elapsed = System.currentTimeMillis() - state.lastCheckInMs
                if (force || elapsed >= CHECK_INTERVAL_MS - 60_000L) {
                    showCheckInNotification(context)
                }
                scheduleNextCheckIn(context)
            }

            ACTION_SILENT_NO -> {
                // Silent background reprogram: zero Activity launch.
                val state = Store.load(context)
                val msg = Engine.applySkipAndReprogram(state, silent = true)
                Store.save(context, state)
                NotificationManagerCompat.from(context).cancel(NOTIF_ID)
                scheduleNextCheckIn(context)
                Toast.makeText(context, "IronTrack: $msg", Toast.LENGTH_SHORT).show()
            }

            Intent.ACTION_BOOT_COMPLETED -> {
                scheduleNextCheckIn(context)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "irontrack_checkin"
        const val NOTIF_ID = 2401
        const val ACTION_CHECK_24H = "com.pato.irontrack.ACTION_CHECK_24H"
        const val ACTION_SILENT_NO = "com.pato.irontrack.ACTION_SILENT_NO"
        const val EXTRA_OPEN_FREESTYLE = "open_freestyle"
        const val EXTRA_FORCE_TEST = "force_test"
        const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
                    val ch = NotificationChannel(
                        CHANNEL_ID,
                        "Daily Workout Check-In",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "24h check-in to reprogram or log missed routines."
                    }
                    mgr.createNotificationChannel(ch)
                }
            }
        }

        fun scheduleNextCheckIn(context: Context, delayMs: Long = CHECK_INTERVAL_MS) {
            ensureChannel(context)
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, CheckInReceiver::class.java).apply {
                action = ACTION_CHECK_24H
            }
            val pi = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val triggerAt = System.currentTimeMillis() + delayMs
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }

        fun showCheckInNotification(context: Context) {
            ensureChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            // Action 1: No -> BroadcastReceiver shifts week silently, never opens app.
            val noIntent = Intent(context, CheckInReceiver::class.java).apply {
                action = ACTION_SILENT_NO
            }
            val noPi = PendingIntent.getBroadcast(
                context,
                2001,
                noIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            // Action 2: Yes -> Opens MainActivity straight on Freestyle / Friend Workout logger.
            val yesIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_FREESTYLE, true)
            }
            val yesPi = PendingIntent.getActivity(
                context,
                2002,
                yesIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_dumbbell)
                .setContentTitle("Did you go today?")
                .setContentText("No routine started in 24h. Tap No to auto-shift your week, or Yes to log your workout.")
                .setStyle(
                    NotificationCompat.BigTextStyle().bigText(
                        "No routine started in 24h. Tap 'No, shift week' to reprogram silently without opening the app, or 'Yes, log workout' to record what you trained."
                    )
                )
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(yesPi)
                .addAction(0, "No, shift week", noPi)
                .addAction(0, "Yes, log workout", yesPi)
                .build()

            NotificationManagerCompat.from(context).notify(NOTIF_ID, notif)
        }
    }
}
