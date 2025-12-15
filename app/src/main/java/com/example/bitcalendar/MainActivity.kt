package com.example.bitcalendar

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bitcalendar.data.Event
import com.example.bitcalendar.viewmodel.EventViewModel
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.prolificinteractive.materialcalendarview.CalendarDay
import com.prolificinteractive.materialcalendarview.MaterialCalendarView
import com.prolificinteractive.materialcalendarview.OnDateSelectedListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity(), OnDateSelectedListener {

    private val eventViewModel: EventViewModel by viewModels()
    private lateinit var adapter: EventAdapter
    private lateinit var tvLunarDate: TextView
    private var selectedDate: Long = 0
    private lateinit var calendarView: MaterialCalendarView

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (!isGranted) {
                Toast.makeText(this, "需要通知权限才能接收日程提醒", Toast.LENGTH_LONG).show()
            }
        }
        
    private val exportLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                exportEventsToUri(uri)
            }
        }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                importEventsFromUri(uri)
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val configuration = newBase.resources.configuration
        configuration.setLocale(Locale.CHINA)
        val context = newBase.createConfigurationContext(configuration)
        super.attachBaseContext(context)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        checkNotificationPermission()

        val toolbar = findViewById<MaterialToolbar>(R.id.topAppBar)
        setSupportActionBar(toolbar)

        calendarView = findViewById(R.id.calendarView)
        tvLunarDate = findViewById(R.id.tvLunarDate)
        val recyclerView = findViewById<RecyclerView>(R.id.eventsRecyclerView)
        val fab = findViewById<FloatingActionButton>(R.id.fab_add_event)

        adapter = EventAdapter { event ->
            val intent = Intent(this, AddEditEventActivity::class.java)
            intent.putExtra("EVENT_ID", event.id)
            startActivity(intent)
        }
        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)
        
        setupSwipeToDelete(recyclerView)

        // Initialize Calendar
        val today = Calendar.getInstance()
        calendarView.setDateSelected(today, true)
        
        selectedDate = today.timeInMillis
        // Initialize selected date in ViewModel
        eventViewModel.setSelectedDate(selectedDate)
        
        updateTitle(selectedDate)
        updateDateInfo(selectedDate) // Just updates UI text, not observer

        calendarView.setOnDateChangedListener(this)

        fab.setOnClickListener {
            val intent = Intent(this, AddEditEventActivity::class.java)
            intent.putExtra("SELECTED_DATE", selectedDate)
            startActivity(intent)
        }
        
        // Observe current day events (SwitchMap handles updates when selectedDate changes)
        eventViewModel.currentDayEvents.observe(this, Observer { events ->
            adapter.submitList(events)
        })
        
        // Observe all events to update decorators
        eventViewModel.allEvents.observe(this, Observer { events ->
            updateDecorators(events)
        })
    }
    
    private fun updateDecorators(events: List<Event>) {
        val datesWithEvents = HashSet<CalendarDay>()
        for (event in events) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = event.startTime
            val day = CalendarDay.from(cal)
            datesWithEvents.add(day)
        }
        
        calendarView.removeDecorators()
        calendarView.addDecorator(EventDecorator(Color.parseColor("#FF6200EE"), datesWithEvents))
    }

    override fun onDateSelected(widget: MaterialCalendarView, date: CalendarDay, selected: Boolean) {
        val cal = Calendar.getInstance()
        cal.set(date.year, date.month, date.day)
        selectedDate = cal.timeInMillis
        
        // Update ViewModel selected date -> Triggers switchMap
        eventViewModel.setSelectedDate(selectedDate)
        
        updateDateInfo(selectedDate)
        updateTitle(selectedDate)
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
    
    private fun updateTitle(date: Long) {
        val dateFormat = SimpleDateFormat("yyyy年MM月", Locale.CHINA)
        val title = dateFormat.format(date)
        supportActionBar?.title = title
    }
    
    private fun setupSwipeToDelete(recyclerView: RecyclerView) {
        val swipeHandler = object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT) {
            private val deleteIcon: Drawable? = ContextCompat.getDrawable(this@MainActivity, android.R.drawable.ic_menu_delete)
            private val background: ColorDrawable = ColorDrawable(Color.RED)

            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean {
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                val eventToDelete = adapter.currentList[position]
                
                eventViewModel.delete(eventToDelete)
                ReminderManager.cancelReminder(this@MainActivity, eventToDelete)
                
                Snackbar.make(recyclerView, "已删除日程", Snackbar.LENGTH_LONG)
                    .setAction("撤销") {
                        eventViewModel.insert(eventToDelete)
                        ReminderManager.scheduleReminder(this@MainActivity, eventToDelete)
                    }.show()
            }

            override fun onChildDraw(
                c: Canvas,
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                dX: Float,
                dY: Float,
                actionState: Int,
                isCurrentlyActive: Boolean
            ) {
                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
                val itemView = viewHolder.itemView
                val iconMargin = (itemView.height - (deleteIcon?.intrinsicHeight ?: 0)) / 2

                if (dX < 0) { // Swiping to the left
                    val iconTop = itemView.top + (itemView.height - (deleteIcon?.intrinsicHeight ?: 0)) / 2
                    val iconBottom = iconTop + (deleteIcon?.intrinsicHeight ?: 0)
                    val iconLeft = itemView.right - iconMargin - (deleteIcon?.intrinsicWidth ?: 0)
                    val iconRight = itemView.right - iconMargin

                    deleteIcon?.setBounds(iconLeft, iconTop, iconRight, iconBottom)
                    background.setBounds(itemView.right + dX.toInt(), itemView.top, itemView.right, itemView.bottom)
                    
                    background.draw(c)
                    deleteIcon?.draw(c)
                } else {
                    background.setBounds(0, 0, 0, 0)
                }
            }
        }
        
        val itemTouchHelper = ItemTouchHelper(swipeHandler)
        itemTouchHelper.attachToRecyclerView(recyclerView)
    }
    
    private fun updateDateInfo(date: Long) {
        // Update Lunar Date and Solar Date
        val solarFormat = SimpleDateFormat("yyyy年MM月dd日 EEEE", Locale.CHINA)
        val solarDateStr = solarFormat.format(date)
        val lunarDateStr = LunarUtils.getLunarDateString(date)
        
        tvLunarDate.text = "$solarDateStr\n$lunarDateStr"
        
        // Note: Event List update is handled by observer on eventViewModel.currentDayEvents
    }
    
    private fun startExport() {
        val dateFormat = SimpleDateFormat("yyyyMMdd", Locale.CHINA)
        val dateStr = dateFormat.format(selectedDate)
        
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "calendar_events_${dateStr}.json")
        }
        exportLauncher.launch(intent)
    }
    
    private fun exportEventsToUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                // Export events for the selected date only
                val events = eventViewModel.getEventsListForDate(selectedDate)
                
                if (events.isEmpty()) {
                    Toast.makeText(this@MainActivity, "当前日期没有日程可导出", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                
                val gson = Gson()
                val jsonString = gson.toJson(events)
                
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { outputStream ->
                        outputStream.write(jsonString.toByteArray())
                    }
                }
                Toast.makeText(this@MainActivity, "导出成功 (仅当前日期)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@MainActivity, "导出失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun startImport() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        importLauncher.launch(intent)
    }
    
    private fun importEventsFromUri(uri: Uri) {
        lifecycleScope.launch {
            try {
                val jsonString = withContext(Dispatchers.IO) {
                    val stringBuilder = StringBuilder()
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        BufferedReader(InputStreamReader(inputStream)).use { reader ->
                            var line: String? = reader.readLine()
                            while (line != null) {
                                stringBuilder.append(line)
                                line = reader.readLine()
                            }
                        }
                    }
                    stringBuilder.toString()
                }
                
                val gson = Gson()
                val type = object : TypeToken<List<Event>>() {}.type
                val events: List<Event> = gson.fromJson(jsonString, type)
                
                eventViewModel.importEvents(events, selectedDate)
                Toast.makeText(this@MainActivity, "成功导入 ${events.size} 个日程到当前日期", Toast.LENGTH_SHORT).show()
                
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this@MainActivity, "导入失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.top_app_bar, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_export -> {
                startExport()
                true
            }
            R.id.action_import -> {
                startImport()
                true
            }
            R.id.action_month_view -> {
                calendarView.visibility = View.VISIBLE
                calendarView.state().edit()
                   .setCalendarDisplayMode(com.prolificinteractive.materialcalendarview.CalendarMode.MONTHS)
                   .commit()
                Toast.makeText(this, "月视图", Toast.LENGTH_SHORT).show()
                true
            }
            R.id.action_week_view -> {
                 calendarView.visibility = View.VISIBLE
                 calendarView.state().edit()
                   .setCalendarDisplayMode(com.prolificinteractive.materialcalendarview.CalendarMode.WEEKS)
                   .commit()
                Toast.makeText(this, "周视图", Toast.LENGTH_SHORT).show()
                true
            }
            R.id.action_day_view -> {
                 calendarView.visibility = View.GONE
                 Toast.makeText(this, "日视图", Toast.LENGTH_SHORT).show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
