package com.example.bitcalendar.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String?,
    val startTime: Long, // Timestamp
    val endTime: Long,   // Timestamp
    val location: String?,
    val reminderOffset: Long? = null // Minutes before event to remind
)
