package com.rafiq.app.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Dates {
    private val arabic = Locale("ar")
    private val dayFormat = SimpleDateFormat("EEEE d MMMM", arabic)
    private val shortFormat = SimpleDateFormat("d MMM", arabic)
    private val timeFormat = SimpleDateFormat("h:mm a", arabic)

    fun pretty(ts: Long): String = if (ts <= 0L) "" else dayFormat.format(Date(ts))
    fun short(ts: Long): String = if (ts <= 0L) "" else shortFormat.format(Date(ts))
    fun time(ts: Long): String = timeFormat.format(Date(ts))

    fun startOfDay(ts: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun daysBetween(from: Long, to: Long): Long =
        (startOfDay(to) - startOfDay(from)) / (24 * 60 * 60 * 1000L)

    /** Human wording for a due date, e.g. "متأخرة يومين" or "بعد 3 أيام". */
    fun dueLabel(dueAt: Long, now: Long = System.currentTimeMillis()): String {
        if (dueAt <= now) {
            val late = ((now - dueAt) / (24 * 60 * 60 * 1000L)).toInt()
            return when {
                late <= 0 -> "مستحقة الآن"
                late == 1 -> "متأخرة يوم"
                late == 2 -> "متأخرة يومين"
                late < 11 -> "متأخرة $late أيام"
                else -> "متأخرة $late يومًا"
            }
        }
        val days = daysBetween(now, dueAt).toInt()
        return when {
            days <= 0 -> "مستحقة اليوم"
            days == 1 -> "بعد يوم"
            days == 2 -> "بعد يومين"
            days < 11 -> "بعد $days أيام"
            else -> "بعد $days يومًا"
        }
    }

    fun dayName(index: Int): String = when (index) {
        0 -> "الأحد"
        1 -> "الاثنين"
        2 -> "الثلاثاء"
        3 -> "الأربعاء"
        4 -> "الخميس"
        5 -> "الجمعة"
        else -> "السبت"
    }
}
