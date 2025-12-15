package com.example.bitcalendar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.bitcalendar.data.AppDatabase
import com.example.bitcalendar.data.EventRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val repository = EventRepository(AppDatabase.getDatabase(context).eventDao())
            CoroutineScope(Dispatchers.IO).launch {
                val events = repository.getFutureEventsWithReminders()
                for (event in events) {
                    ReminderManager.scheduleReminder(context, event)
                }
            }
        }
    }
}
