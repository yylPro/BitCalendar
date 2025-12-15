package com.example.bitcalendar.data

import kotlinx.coroutines.flow.Flow

class EventRepository(private val eventDao: EventDao) {
    val allEvents: Flow<List<Event>> = eventDao.getAllEvents()

    fun getEventsForDateRange(start: Long, end: Long): Flow<List<Event>> {
        return eventDao.getEventsForDateRange(start, end)
    }

    suspend fun getEventById(id: Long): Event? {
        return eventDao.getEventById(id)
    }
    
    suspend fun getFutureEventsWithReminders(): List<Event> {
        return eventDao.getFutureEventsWithReminders(System.currentTimeMillis())
    }

    suspend fun insert(event: Event) {
        eventDao.insertEvent(event)
    }

    suspend fun update(event: Event) {
        eventDao.updateEvent(event)
    }

    suspend fun delete(event: Event) {
        eventDao.deleteEvent(event)
    }
}
