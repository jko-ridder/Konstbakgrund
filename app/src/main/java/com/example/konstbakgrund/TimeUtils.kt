package com.example.konstbakgrund

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

val STOCKHOLM: TimeZone = TimeZone.getTimeZone("Europe/Stockholm")

fun stockholmCalendar(nowMillis: Long = System.currentTimeMillis()): Calendar =
    Calendar.getInstance(STOCKHOLM).apply { timeInMillis = nowMillis }

fun stockholmDateKey(calendar: Calendar = stockholmCalendar()): String = String.format(
    Locale.US,
    "%04d-%02d-%02d",
    calendar.get(Calendar.YEAR),
    calendar.get(Calendar.MONTH) + 1,
    calendar.get(Calendar.DAY_OF_MONTH)
)

fun stockholmDateKey(nowMillis: Long): String = stockholmDateKey(stockholmCalendar(nowMillis))

/** Tolkar "ÅÅÅÅ-MM-DD" i svensk tid. */
fun calendarFromDateKey(dateKey: String): Calendar? {
    val parts = dateKey.split("-")
    if (parts.size != 3) return null
    val y = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val d = parts[2].toIntOrNull() ?: return null
    if (m !in 1..12 || d !in 1..31) return null
    return Calendar.getInstance(STOCKHOLM).apply {
        clear()
        set(y, m - 1, d, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
}

fun nextMidnightDelayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
    val next = stockholmCalendar(nowMillis).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, 1)
    }
    return (next.timeInMillis - nowMillis).coerceAtLeast(1L)
}

/**
 * Nästa tidpunkt för notis (lokal tid) vid valda minuter efter midnatt.
 * Om tiden redan passerat idag returneras samma tid imorgon.
 */
fun nextNotificationTimeMillis(minutesAfterMidnight: Int, nowMillis: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, (minutesAfterMidnight / 60) % 24)
        set(Calendar.MINUTE, minutesAfterMidnight % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    if (cal.timeInMillis <= nowMillis) cal.add(Calendar.DAY_OF_MONTH, 1)
    return cal.timeInMillis
}

fun formatTimeMinutes(minutes: Int): String =
    String.format(Locale.US, "%02d:%02d", (minutes / 60) % 24, minutes % 60)

fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return "–"
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    return String.format(
        Locale.US,
        "%04d-%02d-%02d %02d:%02d",
        cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH),
        cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)
    )
}

/** Påskdagen (gregorianska kalendern) för ett givet år. */
fun easterSunday(year: Int): Pair<Int, Int> {
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val d = b / 4
    val e = b % 4
    val f = (b + 8) / 25
    val g = (b - f + 1) / 3
    val h = (19 * a + b - d - g + 15) % 30
    val i = c / 4
    val k = c % 4
    val l = (32 + 2 * e + 2 * i - h - k) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val month = (h + l - 7 * m + 114) / 31
    val day = ((h + l - 7 * m + 114) % 31) + 1
    return month to day
}

/** Midsommarafton: fredagen mellan 19 och 25 juni. */
fun midsummerEve(year: Int): Pair<Int, Int> {
    val cal = Calendar.getInstance(STOCKHOLM).apply {
        clear()
        set(year, Calendar.JUNE, 19, 12, 0, 0)
    }
    while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) {
        cal.add(Calendar.DAY_OF_MONTH, 1)
    }
    return Calendar.JUNE + 1 to cal.get(Calendar.DAY_OF_MONTH)
}
