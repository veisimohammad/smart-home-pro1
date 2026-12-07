package com.example.ui.util

import com.example.data.model.HardwareHealth
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationSeverity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Persian (fa-IR) display formatters:
 * - Converts ASCII digits (0-9) to Persian digits (۰-۹) for user-facing display only.
 * - Converts internal UTC ISO-8601 timestamps to the device's local timezone and Jalali (شمسی) calendar.
 * - Never alters underlying backend numeric values or English JSON protocol keys.
 */
object PersianFormat {
    const val NOT_AVAILABLE = "در دسترس نیست"

    private val jalaliMonths = arrayOf(
        "فروردین", "اردیبهشت", "خرداد",
        "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر",
        "دی", "بهمن", "اسفند"
    )

    private val persianWeekdays = mapOf(
        Calendar.SATURDAY to "شنبه",
        Calendar.SUNDAY to "یکشنبه",
        Calendar.MONDAY to "دوشنبه",
        Calendar.TUESDAY to "سه‌شنبه",
        Calendar.WEDNESDAY to "چهارشنبه",
        Calendar.THURSDAY to "پنجشنبه",
        Calendar.FRIDAY to "جمعه"
    )

    fun digits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            sb.append(if (ch in '0'..'9') ('۰' + (ch - '0')) else ch)
        }
        return sb.toString()
    }

    fun intFa(value: Int): String = digits(value.toString())

    fun channelFa(channel: Int): String = "کانال ${digits(String.format(Locale.US, "%02d", channel))}"

    fun doubleFa(value: Double, decimals: Int = 1): String =
        digits(String.format(Locale.US, "%.${decimals}f", value))

    fun currentJalaliHeader(): String {
        val cal = Calendar.getInstance() // Device local timezone
        val (_, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val weekday = persianWeekdays[cal.get(Calendar.DAY_OF_WEEK)] ?: ""
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val timeStr = String.format(Locale.US, "%02d:%02d", hour, min)
        return digits("$weekday $jd ${jalaliMonths[jm - 1]} • $timeStr")
    }

    /** Converts a UTC ISO-8601 timestamp (YYYY-MM-DDTHH:MM:SSZ) to local timezone Jalali string. */
    fun formatUtcToLocalJalali(utcIso: String?): String {
        if (utcIso.isNullOrBlank()) return NOT_AVAILABLE
        val date = parseUtcIso(utcIso) ?: return digits(utcIso.replace("T", " ").replace("Z", ""))
        val cal = Calendar.getInstance()
        cal.time = date
        val (jy, jm, jd) = gregorianToJalali(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
        val time = String.format(
            Locale.US,
            "%02d:%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
        return digits("$jy/${String.format(Locale.US, "%02d", jm)}/${String.format(Locale.US, "%02d", jd)} - $time")
    }

    /** Short local time HH:mm for compact device cards and charts. */
    fun formatUtcToLocalTime(utcIso: String?): String {
        if (utcIso.isNullOrBlank()) return "—"
        val date = parseUtcIso(utcIso) ?: return digits(utcIso.substringAfter("T").take(5))
        val cal = Calendar.getInstance()
        cal.time = date
        return digits(
            String.format(
                Locale.US,
                "%02d:%02d",
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE)
            )
        )
    }

    private fun parseUtcIso(utcIso: String): Date? {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(utcIso)
        } catch (_: Exception) {
            null
        }
    }

    /** Accurate Kazimierz Borkowski / JDF algorithm for Gregorian to Jalali (Solar Hijri). */
    fun gregorianToJalali(gyInput: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gyInput + 1 else gyInput
        var days = 355666 + (365 * gyInput) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val (jm, jd) = if (days < 186) {
            (1 + (days / 31)) to (1 + (days % 31))
        } else {
            (7 + ((days - 186) / 30)) to (1 + ((days - 186) % 30))
        }
        return Triple(jy, jm, jd)
    }

    fun severityLabel(severity: NotificationSeverity): String = when (severity) {
        NotificationSeverity.NORMAL -> "عادی"
        NotificationSeverity.INFO -> "اطلاع‌رسانی"
        NotificationSeverity.WARNING -> "هشدار"
        NotificationSeverity.CRITICAL -> "بحرانی"
    }

    fun categoryLabel(category: NotificationCategory): String = when (category) {
        NotificationCategory.SECURITY -> "امنیت"
        NotificationCategory.INTRUSION -> "هشدار نفوذ"
        NotificationCategory.POWER -> "برق اصلی"
        NotificationCategory.BATTERY -> "باتری پشتیبان"
        NotificationCategory.HARDWARE -> "سخت‌افزار"
        NotificationCategory.CONNECTION -> "ارتباط سرور"
        NotificationCategory.DEVICE -> "دستگاه‌ها"
    }

    fun healthLabel(health: HardwareHealth): String = when (health) {
        HardwareHealth.HEALTHY -> "سالم"
        HardwareHealth.WARNING -> "هشدار"
        HardwareHealth.ERROR -> "خطا"
        HardwareHealth.OFFLINE -> "آفلاین"
    }

    fun eventTypeLabel(code: String): String = when (code.uppercase(Locale.US)) {
        "INTRUSION_DETECTED" -> "تشخیص نفوذ"
        "ARMED" -> "دزدگیر فعال"
        "DISARMED" -> "دزدگیر غیرفعال"
        "SECURE" -> "امن"
        "ALARM_ACKNOWLEDGED" -> "تأیید هشدار"
        "DOOR_OPENED" -> "باز شدن درب"
        "WINDOW_OPENED" -> "باز شدن پنجره"
        "MOTION_DETECTED" -> "تشخیص حرکت"
        "SENSOR_OFFLINE" -> "قطع سنسور"
        "POWER_FAILURE" -> "قطعی برق اصلی"
        "POWER_RESTORED" -> "وصل مجدد برق"
        else -> code
    }

    fun zoneLabel(zoneCode: String): String = when (zoneCode.uppercase(Locale.US)) {
        "MAIN_ENTRANCE" -> "ورودی اصلی"
        "LIVING_INTERIOR" -> "فضای داخلی نشیمن"
        "PERIMETER_WEST" -> "محیط غربی"
        "GARAGE_UTILITY" -> "پارکینگ و انباری"
        else -> zoneCode
    }
}
