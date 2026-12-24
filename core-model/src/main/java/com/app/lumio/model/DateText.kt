package com.app.lumio.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

// The names are written here, because those of the platform follow the phone's language.

private val shortMonths =
    listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
private val weekdays = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

/** Hours and minutes: `14.32`. Seconds are cut off. */
fun formatTime(time: LocalTime): String = "${twoDigits(time.hour)}.${twoDigits(time.minute)}"

/** `19 Des`, or `19 Des 2026` [withYear]. */
fun formatDate(date: LocalDate, withYear: Boolean = false): String {
    val day = "${date.dayOfMonth} ${shortMonths[date.monthValue - 1]}"
    return if (withYear) "$day ${date.year}" else day
}

/** `Min, 20 Des`, or `Min, 20 Des 2026` [withYear]. */
fun formatDay(date: LocalDate, withYear: Boolean = false): String =
    "${weekdayName(date).take(3)}, ${formatDate(date, withYear)}"

/** The whole name of the weekday: `Minggu`. */
fun weekdayName(date: LocalDate): String = weekdays[date.dayOfWeek.value - 1]

/** WIB, WITA or WIT for the time zones an outlet can have. Any other [zone] gives its id. */
fun zoneAbbreviation(zone: ZoneId): String =
    when (zone.id) {
        "Asia/Jakarta" -> "WIB"
        "Asia/Makassar" -> "WITA"
        "Asia/Jayapura" -> "WIT"
        else -> zone.id
    }

private fun twoDigits(number: Int): String = number.toString().padStart(2, '0')
