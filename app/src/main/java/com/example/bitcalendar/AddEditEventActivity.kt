package com.example.bitcalendar

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.bitcalendar.data.AppDatabase
import com.example.bitcalendar.data.Event
import com.example.bitcalendar.viewmodel.EventViewModel
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AddEditEventActivity : AppCompatActivity() {

    private val eventViewModel: EventViewModel by viewModels()
    private var eventId: Long = 0
    private var selectedStartDate: Calendar = Calendar.getInstance()
    private var selectedEndDate: Calendar = Calendar.getInstance()
    private var isEditMode = false

    private lateinit var titleEditText: TextInputEditText
    private lateinit var descriptionEditText: TextInputEditText
    private lateinit var locationEditText: TextInputEditText
    private lateinit var dateButton: Button
    private lateinit var startTimeButton: Button
    private lateinit var endTimeButton: Button
    private lateinit var reminderSpinner: AutoCompleteTextView

    private val reminderOptions = listOf("无", "提前10分钟", "提前30分钟", "提前1小时", "提前1天")
    private val reminderValues = listOf(null, 10L, 30L, 60L, 1440L) // Minutes

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_event)

        val toolbar = findViewById<MaterialToolbar>(R.id.add_edit_toolbar)
        setSupportActionBar(toolbar)
        toolbar.setNavigationOnClickListener { finish() }

        titleEditText = findViewById(R.id.editTextTitle)
        descriptionEditText = findViewById(R.id.editTextDescription)
        locationEditText = findViewById(R.id.editTextLocation)
        dateButton = findViewById(R.id.btnDate)
        startTimeButton = findViewById(R.id.btnStartTime)
        endTimeButton = findViewById(R.id.btnEndTime)
        reminderSpinner = findViewById(R.id.reminderSpinner)
        val fabSave = findViewById<FloatingActionButton>(R.id.fab_save_event)

        setupSpinners()

        // Hide keyboard when clicking outside input fields
        findViewById<View>(android.R.id.content).setOnClickListener {
             currentFocus?.clearFocus()
             val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
             imm.hideSoftInputFromWindow(window.decorView.windowToken, 0)
        }

        eventId = intent.getLongExtra("EVENT_ID", 0)
        val initialDate = intent.getLongExtra("SELECTED_DATE", 0)
        
        if (eventId != 0L) {
            isEditMode = true
            supportActionBar?.title = "编辑日程"
            loadEvent(eventId)
        } else {
             supportActionBar?.title = "添加日程"
             if (initialDate != 0L) {
                 selectedStartDate.timeInMillis = initialDate
                 selectedEndDate.timeInMillis = initialDate
                 // Default to next hour
                 val currentHour = selectedStartDate.get(Calendar.HOUR_OF_DAY)
                 selectedStartDate.set(Calendar.HOUR_OF_DAY, currentHour + 1)
                 selectedStartDate.set(Calendar.MINUTE, 0)
                 selectedEndDate.timeInMillis = selectedStartDate.timeInMillis
                 selectedEndDate.add(Calendar.HOUR_OF_DAY, 1)
             }
             updateDateTimeViews()
        }

        dateButton.setOnClickListener { showDatePicker() }
        startTimeButton.setOnClickListener { showTimePicker(true) }
        endTimeButton.setOnClickListener { showTimePicker(false) }

        fabSave.setOnClickListener { saveEvent() }
    }

    private fun setupSpinners() {
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, reminderOptions)
        reminderSpinner.setAdapter(adapter)
        reminderSpinner.setText(reminderOptions[0], false)
    }

    private fun loadEvent(id: Long) {
        lifecycleScope.launch {
             val event = AppDatabase.getDatabase(applicationContext).eventDao().getEventById(id)
             event?.let {
                 titleEditText.setText(it.title)
                 descriptionEditText.setText(it.description)
                 locationEditText.setText(it.location)
                 selectedStartDate.timeInMillis = it.startTime
                 selectedEndDate.timeInMillis = it.endTime
                 updateDateTimeViews()
                 
                 val reminderIndex = reminderValues.indexOf(it.reminderOffset)
                 if (reminderIndex >= 0) {
                     reminderSpinner.setText(reminderOptions[reminderIndex], false)
                 }
             }
        }
    }

    private fun updateDateTimeViews() {
        val dateFormat = SimpleDateFormat("yyyy年MM月dd日 EEE", Locale.CHINA)
        val timeFormat = SimpleDateFormat("HH:mm", Locale.CHINA)

        dateButton.text = dateFormat.format(selectedStartDate.time)
        startTimeButton.text = timeFormat.format(selectedStartDate.time)
        endTimeButton.text = timeFormat.format(selectedEndDate.time)
    }

    private fun showDatePicker() {
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selectedStartDate.set(year, month, dayOfMonth)
                // Keep the time difference or reset end date? 
                // For simplicity, just update end date year/month/day to match, keeping time diff if needed, 
                // or just ensure end date is >= start date
                val diff = selectedEndDate.timeInMillis - selectedStartDate.timeInMillis
                if (diff < 0) {
                     selectedEndDate.timeInMillis = selectedStartDate.timeInMillis + 3600000 // +1 hour
                } else {
                     // Set end date to same day
                     val endHour = selectedEndDate.get(Calendar.HOUR_OF_DAY)
                     val endMinute = selectedEndDate.get(Calendar.MINUTE)
                     selectedEndDate.set(year, month, dayOfMonth, endHour, endMinute)
                }
                updateDateTimeViews()
            },
            selectedStartDate.get(Calendar.YEAR),
            selectedStartDate.get(Calendar.MONTH),
            selectedStartDate.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun showTimePicker(isStart: Boolean) {
        val calendar = if (isStart) selectedStartDate else selectedEndDate
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                calendar.set(Calendar.MINUTE, minute)
                
                if (isStart) {
                     if (selectedEndDate.before(selectedStartDate)) {
                         selectedEndDate.timeInMillis = selectedStartDate.timeInMillis + 3600000
                     }
                } else {
                     if (selectedEndDate.before(selectedStartDate)) {
                         selectedStartDate.timeInMillis = selectedEndDate.timeInMillis - 3600000
                     }
                }
                updateDateTimeViews()
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        ).show()
    }

    private fun saveEvent() {
        val title = titleEditText.text.toString().trim()
        val description = descriptionEditText.text.toString().trim()
        val location = locationEditText.text.toString().trim()

        if (title.isEmpty()) {
            titleEditText.error = "请输入标题"
            return
        }

        val reminderSelection = reminderSpinner.text.toString()
        val reminderIndex = reminderOptions.indexOf(reminderSelection)
        val reminderOffset = if (reminderIndex != -1) reminderValues[reminderIndex] else null

        val event = Event(
            id = eventId,
            title = title,
            description = description,
            startTime = selectedStartDate.timeInMillis,
            endTime = selectedEndDate.timeInMillis,
            location = location,
            reminderOffset = reminderOffset
        )

        if (isEditMode) {
            eventViewModel.update(event)
        } else {
            eventViewModel.insert(event)
        }
        
        // Use ReminderManager to schedule
        ReminderManager.scheduleReminder(this, event)

        finish()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        if (isEditMode) {
            menuInflater.inflate(R.menu.menu_add_edit, menu)
            return true
        }
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_delete -> {
                showDeleteConfirmation()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showDeleteConfirmation() {
        AlertDialog.Builder(this)
            .setTitle("删除日程")
            .setMessage("确定要删除这个日程吗?")
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                     val eventToDelete = AppDatabase.getDatabase(applicationContext).eventDao().getEventById(eventId)
                     if (eventToDelete != null) {
                         eventViewModel.delete(eventToDelete)
                         // Cancel reminder using ReminderManager
                         ReminderManager.cancelReminder(this@AddEditEventActivity, eventToDelete)
                         finish()
                     }
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
