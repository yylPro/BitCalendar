package com.example.bitcalendar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.bitcalendar.data.Event

object ReminderManager {

    private const val TAG = "ReminderManager"

    fun scheduleReminder(context: Context, event: Event) {
        val reminderOffset = event.reminderOffset ?: return
        val triggerTime = event.startTime - (reminderOffset * 60 * 1000)

        Log.d(TAG, "Scheduling reminder for event: ${event.title}, ID: ${event.id}")
        Log.d(TAG, "Event Start Time: ${event.startTime}, Trigger Time: $triggerTime, Current Time: ${System.currentTimeMillis()}")

        // Don't schedule past events
        if (triggerTime < System.currentTimeMillis()) {
            Log.d(TAG, "Trigger time is in the past. Skipping alarm.")
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("EVENT_ID", event.id)
            putExtra("EVENT_TITLE", event.title)
            putExtra("EVENT_MESSAGE", "日程 '${event.title}' 即将开始!")
        }

        // Use a unique request code based on time to avoid collisions
        // Using startTime / 1000 (seconds) is usually safe enough for int range
        val requestCode = (event.startTime / 1000).toInt()

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerTime,
                        pendingIntent
                    )
                    Log.d(TAG, "Exact alarm scheduled successfully for $triggerTime")
                } else {
                    Log.e(TAG, "Cannot schedule exact alarm. Permission not granted.")
                     // Fallback or request permission logic should be handled in UI, here we just log
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerTime,
                    pendingIntent
                )
                 Log.d(TAG, "Exact alarm scheduled successfully (Pre-S) for $triggerTime")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException when scheduling alarm: ${e.message}")
        }
    }

    fun cancelReminder(context: Context, event: Event) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java)
        val requestCode = (event.startTime / 1000).toInt()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }
}
