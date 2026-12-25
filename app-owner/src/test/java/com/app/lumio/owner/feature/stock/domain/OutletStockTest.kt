package com.app.lumio.owner.feature.stock.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OutletStockTest {
    @Test
    fun `the most urgent items come first, those without a badge last, and names keep the order of the API`() {
        // The API sorts without case, so "es krim" stands between "Cup" and "Gula".
        val stock = OutletStock(
            listOf(
                item("Air Galon", null),
                item("Biji Kopi", StockBadge.Low),
                item("Cup", null),
                item("es krim", StockBadge.Empty),
                item("Gula", StockBadge.Empty),
                item("Kental Manis", StockBadge.Low),
                item("Susu", StockBadge.Minus),
                item("Tepung", StockBadge.Minus),
            ),
        )

        val expected = mapOf(
            StockFilter.All to
                listOf("Susu", "Tepung", "es krim", "Gula", "Biji Kopi", "Kental Manis", "Air Galon", "Cup"),
            StockFilter.Minus to listOf("Susu", "Tepung"),
            StockFilter.Empty to listOf("es krim", "Gula"),
            StockFilter.Low to listOf("Biji Kopi", "Kental Manis"),
        )
        assertEquals(expected, StockFilter.entries.associateWith { filter -> stock.rows(filter).map { it.name } })
    }

    @Test
    fun `a filter that no item fits is empty`() {
        val stock = OutletStock(listOf(item("Aqua", null), item("Susu", StockBadge.Low)))

        assertEquals(listOf(2, 0, 0, 1), StockFilter.entries.map { stock.rows(it).size })
        assertEquals(listOf(0, 0, 0, 0), StockFilter.entries.map { OutletStock(emptyList()).rows(it).size })
    }

    private fun item(name: String, badge: StockBadge?) = StockItem(name, name, "1", "kg", "5", badge)
}
