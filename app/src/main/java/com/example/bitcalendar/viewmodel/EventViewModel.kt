package com.example.bitcalendar.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.switchMap
import androidx.lifecycle.viewModelScope
import com.example.bitcalendar.data.AppDatabase
import com.example.bitcalendar.data.Event
import com.example.bitcalendar.data.EventRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

class EventViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: EventRepository
    val allEvents: LiveData<List<Event>>

    // 1. 保存当前选中的日期
    private val _selectedDate = MutableLiveData<Long>()

    // 2. 使用 switchMap 自动根据 selectedDate 的变化来更新 currentDayEvents
    // 这样 UI 层只需要观察这一个 LiveData
    val currentDayEvents: LiveData<List<Event>> = _selectedDate.switchMap { date ->
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = date
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis
        
        calendar.add(Calendar.DAY_OF_MONTH, 1)
        val end = calendar.timeInMillis
        
        repository.getEventsForDateRange(start, end).asLiveData()
    }

    init {
        val eventDao = AppDatabase.getDatabase(application).eventDao()
        repository = EventRepository(eventDao)
        allEvents = repository.allEvents.asLiveData()
    }

    // 设置选中的日期
    fun setSelectedDate(date: Long) {
        _selectedDate.value = date
    }
    
    // Helper to get raw data for alarm rescheduling if needed
    suspend fun getFutureEventsWithReminders(): List<Event> {
        return repository.getFutureEventsWithReminders()
    }
    
    // For Export (Single Day)
    suspend fun getEventsListForDate(date: Long): List<Event> {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = date
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val start = calendar.timeInMillis

        calendar.add(Calendar.DAY_OF_MONTH, 1)
        val end = calendar.timeInMillis

        return repository.getEventsForDateRange(start, end).first()
    }
    
    // Import events to a specific target date
    suspend fun importEvents(events: List<Event>, targetDate: Long) {
        val targetCalendar = Calendar.getInstance()
        targetCalendar.timeInMillis = targetDate
        val targetYear = targetCalendar.get(Calendar.YEAR)
        val targetMonth = targetCalendar.get(Calendar.MONTH)
        val targetDay = targetCalendar.get(Calendar.DAY_OF_MONTH)

        for (event in events) {
            val startCalendar = Calendar.getInstance()
            startCalendar.timeInMillis = event.startTime
            
            val newStartCalendar = Calendar.getInstance()
            newStartCalendar.set(targetYear, targetMonth, targetDay, 
                                 startCalendar.get(Calendar.HOUR_OF_DAY),
                                 startCalendar.get(Calendar.MINUTE),
                                 0)
            newStartCalendar.set(Calendar.MILLISECOND, 0)
            
            val duration = event.endTime - event.startTime
            val newStartTime = newStartCalendar.timeInMillis
            val newEndTime = newStartTime + duration
            
            val newEvent = event.copy(
                id = 0, 
                startTime = newStartTime,
                endTime = newEndTime
            )
            repository.insert(newEvent)
        }
    }

    fun insert(event: Event) = viewModelScope.launch {
        repository.insert(event)
    }

    fun update(event: Event) = viewModelScope.launch {
        repository.update(event)
    }

    fun delete(event: Event) = viewModelScope.launch {
        repository.delete(event)
    }
}
