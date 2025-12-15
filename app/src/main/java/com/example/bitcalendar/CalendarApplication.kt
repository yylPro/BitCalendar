package com.example.bitcalendar

import android.app.Application
import com.example.bitcalendar.data.AppDatabase

class CalendarApplication : Application() {
    val database: AppDatabase by lazy { AppDatabase.getDatabase(this) }
}
