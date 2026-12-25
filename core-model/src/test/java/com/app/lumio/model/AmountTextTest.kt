package com.app.lumio.model

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmountTextTest {
    private val defaultLocale = Locale.getDefault()
    private val largestAmount = 10_000_000_000_000

    @After
    fun restoreLocale() {
        Locale.setDefault(defaultLocale)
    }

    @Test
    fun `a number has a dot between thousands`() {
        assertEquals("0", formatNumber(0))
        assertEquals("186", formatNumber(186))
        assertEquals("1.250", formatNumber(1_250))
        assertEquals("100.000", formatNumber(100_000))
        assertEquals("\u22121.250", formatNumber(-1_250))
    }

    @Test
    fun `rupiah has a no-break space and a minus before Rp`() {
        assertEquals("Rp\u00A00", formatRupiah(0))
        assertEquals("Rp\u00A0999", formatRupiah(999))
        assertEquals("Rp\u00A01.000", formatRupiah(1_000))
        assertEquals("Rp\u00A04.865.000", formatRupiah(4_865_000))
        assertEquals("\u2212Rp\u00A028.000", formatRupiah(-28_000))
    }

    @Test
    fun `rupiah writes the largest amounts`() {
        assertEquals("Rp\u00A010.000.000.000.000", formatRupiah(largestAmount))
        assertEquals("\u2212Rp\u00A010.000.000.000.000", formatRupiah(-largestAmount))
        assertEquals("\u2212Rp\u00A09.223.372.036.854.775.808", formatRupiah(Long.MIN_VALUE))
    }

    @Test
    fun `an average is rounded to whole rupiah, a half away from zero`() {
        assertEquals(26_156L, averageAmount(4_865_000, 186))
        assertEquals(3L, averageAmount(5, 2))
        assertEquals(-3L, averageAmount(-5, 2))
        assertEquals(2L, averageAmount(7, 3))
        assertEquals(-2L, averageAmount(-7, 3))
        assertEquals(0L, averageAmount(0, 5))
        assertEquals(largestAmount, averageAmount(largestAmount, 1))
        assertEquals(-largestAmount, averageAmount(-largestAmount, 1))
    }

    @Test
    fun `a count of 0 has no average`() {
        assertNull(averageAmount(0, 0))
        assertNull(averageAmount(4_865_000, 0))
    }

    @Test
    fun `a share is a whole percent, a half away from zero`() {
        assertEquals(23L, sharePercent(1_120_000, 4_865_000))
        assertEquals(1L, sharePercent(1, 200))
        assertEquals(0L, sharePercent(1, 201))
        assertEquals(-1L, sharePercent(-1, 200))
        assertEquals(-1L, sharePercent(1, -200))
        assertEquals(1L, sharePercent(-1, -200))
        assertEquals(0L, sharePercent(0, 5))
        assertEquals(100L, sharePercent(largestAmount, largestAmount))
        assertEquals(0L, sharePercent(1, largestAmount))
    }

    @Test
    fun `a total of 0 has no share`() {
        assertNull(sharePercent(0, 0))
        assertNull(sharePercent(28_000, 0))
    }

    @Test
    fun `a percent has no space`() {
        assertEquals("0%", formatPercent(0))
        assertEquals("23%", formatPercent(23))
        assertEquals("100%", formatPercent(100))
        assertEquals("\u22125%", formatPercent(-5))
    }

    @Test
    fun `a quantity keeps every decimal`() {
        assertEquals("0\u00A0pcs", formatQuantity("0", "pcs"))
        assertEquals("850\u00A0g", formatQuantity("850", "g"))
        assertEquals("\u22121.200\u00A0ml", formatQuantity("-1200", "ml"))
        assertEquals("3,5\u00A0kg", formatQuantity("3.5", "kg"))
        assertEquals("\u22120,25\u00A0kg", formatQuantity("-0.25", "kg"))
        assertEquals("1.234,567\u00A0kg", formatQuantity("1234.567", "kg"))
        assertEquals("1.100,1234\u00A0kg", formatQuantity("1100.1234", "kg"))
        assertEquals("999.999.999.999,999\u00A0kg", formatQuantity("999999999999.999", "kg"))
        assertEquals("\u2212999.999.999.999,999\u00A0kg", formatQuantity("-999999999999.999", "kg"))
    }

    @Test
    fun `an unbroken text has no space that breaks`() {
        assertEquals("Sab,\u00A019\u00A0Des\u00A02026", "Sab, 19 Des 2026".unbroken())
        assertEquals("", "".unbroken())
    }

    @Test
    fun `the language of the phone changes nothing`() {
        for (tag in listOf("ar-EG", "th-TH-u-nu-thai", "tr-TR", "en-US")) {
            Locale.setDefault(Locale.forLanguageTag(tag))
            assertEquals(tag, "1.250", formatNumber(1_250))
            assertEquals(tag, "\u2212Rp\u00A028.000", formatRupiah(-28_000))
            assertEquals(tag, "23%", formatPercent(23))
            assertEquals(tag, "\u22121.234,5\u00A0ml", formatQuantity("-1234.5", "ml"))
        }
    }
}
