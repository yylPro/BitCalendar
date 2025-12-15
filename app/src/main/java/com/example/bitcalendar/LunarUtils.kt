package com.example.bitcalendar

import android.icu.util.ChineseCalendar
import java.util.Calendar
import java.util.Locale

object LunarUtils {
    private val chineseNumber = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二")
    
    fun getLunarDateString(timeInMillis: Long): String {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = timeInMillis
        
        val chineseCalendar = ChineseCalendar()
        chineseCalendar.timeInMillis = timeInMillis

        // Month is 0-based
        val lunarMonth = chineseCalendar.get(ChineseCalendar.MONTH) + 1
        val lunarDay = chineseCalendar.get(ChineseCalendar.DAY_OF_MONTH)
        
        // Year calculation (Stem-Branch) is complex, for assignment usually Month/Day is key.
        // We can add simple Zodiac or Year if needed, but let's stick to Month/Day.
        
        return "农历 ${getChineseMonth(lunarMonth)}月${getChineseDay(lunarDay)}"
    }

    private fun getChineseMonth(month: Int): String {
        return if (month in 1..12) chineseNumber[month - 1] else "$month"
    }

    private fun getChineseDay(day: Int): String {
        return when {
            day == 10 -> "初十"
            day == 20 -> "二十"
            day == 30 -> "三十"
            day < 11 -> "初" + chineseNumber[day - 1]
            day < 20 -> "十" + chineseNumber[day - 11]
            day < 30 -> "廿" + chineseNumber[day - 21]
            else -> "卅" + chineseNumber[day - 31]
        }
    }
}
