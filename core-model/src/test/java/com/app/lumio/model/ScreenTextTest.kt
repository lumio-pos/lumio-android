package com.app.lumio.model

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

// The expected texts are read from the owner app screens in Figma, not from the formatters.
// Figma has a plain space where the app has U+00A0.
class ScreenTextTest {
    private val saturday = LocalDate.parse("2026-12-19")
    private val sunday = LocalDate.parse("2026-12-20")

    // Home / Default (180:2678)
    @Test
    fun `home`() {
        assertEquals("Minggu", weekdayName(sunday))
        assertEquals("20 Des", formatDate(sunday))
        assertEquals("14.32", time("14:32"))
        assertEquals("Rp\u00A04.865.000", formatRupiah(4_865_000))
        assertEquals("186", formatNumber(186))
        assertEquals("Rp\u00A026.156", formatRupiah(averageAmount(4_865_000, 186)!!))
        assertEquals("Sab, 19 Des", formatDay(saturday))
        assertEquals("WITA", zoneAbbreviation(ZoneId.of("Asia/Makassar")))
        // Figma shows 34%, but the share is 34.6% and the other outlets on the screen are rounded.
        assertEquals("35%", formatPercent(sharePercent(1_684_000, 4_865_000)!!))
    }

    // Home / No sales yet (180:2942)
    @Test
    fun `home, no sales yet`() {
        assertEquals("Minggu", weekdayName(sunday))
        assertEquals("20 Des", formatDate(sunday))
        assertEquals("07.10", time("07:10"))
        assertEquals("Rp\u00A00", formatRupiah(0))
        assertEquals("0", formatNumber(0))
        assertEquals("Rp\u00A020.000", formatRupiah(20_000))
        assertEquals("Sab, 19 Des", formatDay(saturday))
        assertEquals("WITA", zoneAbbreviation(ZoneId.of("Asia/Makassar")))
    }

    // Transactions / List (183:430)
    @Test
    fun `transactions, list`() {
        assertEquals("Min, 20 Des", formatDay(sunday))
        assertEquals("44", formatNumber(44))
        assertEquals("14.28", time("14:28"))
        assertEquals("Rp\u00A048.000", formatRupiah(48_000))
    }

    // Transactions / Detail (183:640)
    @Test
    fun `transactions, detail`() {
        assertEquals("Rp\u00A082.000", formatRupiah(82_000))
        assertEquals("Sab, 19 Des 2026", formatDay(saturday, withYear = true))
        assertEquals("19.42", time("19:42"))
        assertEquals("\u2212Rp\u00A028.000", formatRupiah(-28_000))
        assertEquals("19 Des", formatDate(saturday))
    }

    // Transactions / Detail · Flagged (317:33669)
    @Test
    fun `transactions, flagged detail`() {
        assertEquals("Rp\u00A057.000", formatRupiah(57_000))
        assertEquals("Min, 20 Des 2026", formatDay(sunday, withYear = true))
        assertEquals("13.40", time("13:40"))
    }

    // Stock / All outlets (193:637)
    @Test
    fun `stock, all outlets`() {
        assertEquals("4", formatNumber(4))
        assertEquals("\u22121.200\u00A0ml", formatQuantity("-1200", "ml"))
        assertEquals("2.000\u00A0ml", formatQuantity("2000", "ml"))
        assertEquals("0\u00A0pcs", formatQuantity("0", "pcs"))
        assertEquals("850\u00A0g", formatQuantity("850", "g"))
    }

    // Stock / Outlet (193:896)
    @Test
    fun `stock, one outlet`() {
        assertEquals("7", formatNumber(7))
        assertEquals("\u22121.200\u00A0ml", formatQuantity("-1200", "ml"))
        assertEquals("1.800\u00A0ml", formatQuantity("1800", "ml"))
        assertEquals("0\u00A0pcs", formatQuantity("0", "pcs"))
        assertEquals("420\u00A0pcs", formatQuantity("420", "pcs"))
    }

    // Akun / Default (242:170)
    @Test
    fun `account`() {
        assertEquals("31 Jan 2027", formatDate(LocalDate.parse("2027-01-31"), withYear = true))
        assertEquals("4", formatNumber(4))
    }

    // Akun / Grace (242:435)
    @Test
    fun `account in the grace period`() {
        assertEquals("3 Jan 2027", formatDate(LocalDate.parse("2027-01-03"), withYear = true))
    }

    // Outlets / Detail (243:676)
    @Test
    fun `outlet detail`() {
        assertEquals("WIB", zoneAbbreviation(ZoneId.of("Asia/Jakarta")))
        assertEquals("04.00", time("04:00"))
    }

    private fun time(value: String) = formatTime(LocalTime.parse(value))
}
