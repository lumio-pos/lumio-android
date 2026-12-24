package com.app.lumio.model

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class DateTextTest {
    private val defaultLocale = Locale.getDefault()
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val makassar = ZoneId.of("Asia/Makassar")
    private val jayapura = ZoneId.of("Asia/Jayapura")

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `a time has two digits for hours and minutes and no seconds`() {
        assertEquals("00.00", formatTime(LocalTime.MIDNIGHT))
        assertEquals("04.00", formatTime(LocalTime.of(4, 0)))
        assertEquals("09.05", formatTime(LocalTime.of(9, 5)))
        assertEquals("14.32", formatTime(LocalTime.of(14, 32)))
        assertEquals("23.59", formatTime(LocalTime.of(23, 59, 59)))
    }

    @Test
    fun `every month has its short name`() {
        val expected =
            "3 Jan, 3 Feb, 3 Mar, 3 Apr, 3 Mei, 3 Jun, 3 Jul, 3 Agu, 3 Sep, 3 Okt, 3 Nov, 3 Des"
        assertEquals(expected, (1..12).joinToString { formatDate(LocalDate.of(2027, it, 3)) })
    }

    @Test
    fun `every weekday has its short and its whole name`() {
        val week = (21..27).map { LocalDate.of(2026, 12, it) }
        assertEquals(
            listOf(
                "Sen, 21 Des",
                "Sel, 22 Des",
                "Rab, 23 Des",
                "Kam, 24 Des",
                "Jum, 25 Des",
                "Sab, 26 Des",
                "Min, 27 Des",
            ),
            week.map { formatDay(it) },
        )
        assertEquals(
            listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"),
            week.map { weekdayName(it) },
        )
    }

    @Test
    fun `the year is written on request`() {
        assertEquals("19 Des 2026", formatDate(LocalDate.of(2026, 12, 19), withYear = true))
        assertEquals("3 Jan 2027", formatDate(LocalDate.of(2027, 1, 3), withYear = true))
        assertEquals("Sab, 19 Des 2026", formatDay(LocalDate.of(2026, 12, 19), withYear = true))
    }

    @Test
    fun `one instant has the time and the day of each zone`() {
        assertEquals("23.30 Sab, 19 Des", timeAndDay("2026-12-19T16:30:00Z", jakarta))
        assertEquals("00.30 Min, 20 Des", timeAndDay("2026-12-19T16:30:00Z", makassar))
        assertEquals("01.30 Min, 20 Des", timeAndDay("2026-12-19T16:30:00Z", jayapura))
    }

    @Test
    fun `the day changes at midnight in the zone`() {
        assertEquals("23.59 Sab, 19 Des", timeAndDay("2026-12-19T14:59:59Z", jayapura))
        assertEquals("00.00 Min, 20 Des", timeAndDay("2026-12-19T15:00:00Z", jayapura))
    }

    @Test
    fun `the year changes at midnight in the zone`() {
        assertEquals("31 Des 2026", dateWithYear("2026-12-31T16:59:59Z"))
        assertEquals("1 Jan 2027", dateWithYear("2026-12-31T17:00:00Z"))
    }

    @Test
    fun `a zone has its Indonesian name, and an unknown one its id`() {
        assertEquals("WIB", zoneAbbreviation(jakarta))
        assertEquals("WITA", zoneAbbreviation(makassar))
        assertEquals("WIT", zoneAbbreviation(jayapura))
        assertEquals("Asia/Singapore", zoneAbbreviation(ZoneId.of("Asia/Singapore")))
    }

    @Test
    fun `the language of the phone changes nothing`() {
        val date = LocalDate.of(2026, 12, 20)
        for (tag in listOf("ar-EG", "th-TH-u-nu-thai", "tr-TR", "en-US")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            assertEquals(tag, "14.32", formatTime(LocalTime.of(14, 32)))
            assertEquals(tag, "Min, 20 Des 2026", formatDay(date, withYear = true))
            assertEquals(tag, "Minggu", weekdayName(date))
            assertEquals(tag, "WIB", zoneAbbreviation(jakarta))
        }
    }

    private fun timeAndDay(instant: String, zone: ZoneId): String {
        val local = Instant.parse(instant).atZone(zone)
        return "${formatTime(local.toLocalTime())} ${formatDay(local.toLocalDate())}"
    }

    private fun dateWithYear(instant: String) =
        formatDate(Instant.parse(instant).atZone(jakarta).toLocalDate(), withYear = true)
}
