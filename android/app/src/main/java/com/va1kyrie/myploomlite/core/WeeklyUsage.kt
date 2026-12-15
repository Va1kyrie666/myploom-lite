package com.va1kyrie.myploomlite.core

import android.content.SharedPreferences
import java.time.LocalDate

data class UsageDay(val date: LocalDate, val sessions: Int)

internal class WeeklyUsage(private val preferences: SharedPreferences) {
    fun days(today: LocalDate = LocalDate.now()): List<UsageDay> =
        (6 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            UsageDay(date, preferences.getInt(date.toString(), 0))
        }

    fun recordSession(completedOn: LocalDate = LocalDate.now()): List<UsageDay> {
        val key = completedOn.toString()
        val count = preferences.getInt(key, 0) + 1
        preferences.edit().putInt(key, count).apply()
        return days(completedOn)
    }
}
