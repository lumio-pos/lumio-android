package com.app.lumio.cashier.feature.sale.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BuyGetOfferTest {
    private val today = LocalDate.parse("2026-12-24")
    private val buy2Get1 = BuyGetOffer(
        id = "offer-1",
        name = "Beli 2 gratis 1",
        period = DiscountPeriod(startsOn = null, endsOn = null),
        buyQuantity = 2,
        getQuantity = 1,
        itemIds = setOf("coffee"),
    )

    // The six examples of the contract: buy 2 get 1 on a coffee of 20000, without PBJT.

    @Test
    fun `2 coffees have no discount`() = assertExample(listOf(line(1, quantity = 2)), emptyMap(), pays = 40_000)

    @Test
    fun `3 coffees have 1 free`() =
        assertExample(listOf(line(1, quantity = 3)), mapOf("line-1" to 20_000), pays = 40_000)

    @Test
    fun `5 coffees have 1 free`() =
        assertExample(listOf(line(1, quantity = 5)), mapOf("line-1" to 20_000), pays = 80_000)

    @Test
    fun `6 coffees have 2 free`() =
        assertExample(listOf(line(1, quantity = 6)), mapOf("line-1" to 40_000), pays = 80_000)

    @Test
    fun `2 coffees with an extra shot and 1 coffee have the plain one free`() = assertExample(
        lines = listOf(line(1, quantity = 2, modifiers = listOf(2_000)), line(2)),
        discounts = mapOf("line-2" to 20_000),
        pays = 44_000,
    )

    @Test
    fun `an order discount of 10 percent comes off what the offer leaves of 3 coffees`() {
        val lines = listOf(line(1, quantity = 3))
        val left = lines.total() - amounts(lines).values.sum()

        // The till has no order discount yet, so the test takes the 10 percent off.
        val orderDiscount = left / 10

        assertEquals(mapOf("line-1" to 20_000L), amounts(lines))
        assertEquals(4_000L, orderDiscount)
        assertEquals(36_000L, left - orderDiscount)
    }

    @Test
    fun `the free units are a preset line discount in rupiah that names the offer`() {
        val expected = SaleLineDiscount(
            discountId = "offer-1",
            name = "Beli 2 gratis 1",
            kind = SaleDiscountKind.AMOUNT,
            scope = DiscountScope.LINE,
            origin = DiscountOrigin.PRESET,
            amount = 20_000,
        )

        assertEquals(mapOf("line-1" to expected), listOf(buy2Get1).discountsFor(listOf(line(1, quantity = 3)), today))
    }

    @Test
    fun `an offer counts only in its period`() {
        val lines = listOf(line(1, quantity = 3))
        val onlyToday = buy2Get1.copy(period = DiscountPeriod(startsOn = today, endsOn = today))

        val datesWithOffer = listOf(today.minusDays(1), today, today.plusDays(1))
            .filter { listOf(onlyToday).discountsFor(lines, it).isNotEmpty() }

        assertEquals(listOf(today), datesWithOffer)
    }

    @Test
    fun `the lines of one item count together`() =
        assertEquals(mapOf("line-1" to 20_000L), amounts(listOf(line(1), line(2), line(3))))

    @Test
    fun `two items of one offer never fill a group together`() {
        val offer = buy2Get1.copy(itemIds = setOf("coffee", "tea"))

        assertEquals(emptyMap<String, Long>(), amounts(listOf(line(1, quantity = 2), line(2, item = "tea")), offer))
        assertEquals(
            mapOf("line-1" to 20_000L, "line-2" to 20_000L),
            amounts(listOf(line(1, quantity = 3), line(2, item = "tea", quantity = 3)), offer),
        )
    }

    @Test
    fun `an item that the offer does not name has no discount`() =
        assertEquals(emptyMap<String, Long>(), amounts(listOf(line(1, item = "tea", quantity = 3))))

    @Test
    fun `a line that is not sold as goods is left out`() =
        assertEquals(emptyMap<String, Long>(), amounts(listOf(line(1, quantity = 2), line(2).copy(isGoods = false))))

    @Test
    fun `the free units go on to the next line when the cheapest has too few`() {
        val offer = buy2Get1.copy(getQuantity = 2)
        val lines = listOf(line(1, quantity = 3, price = 25_000), line(2, price = 18_000))

        assertEquals(mapOf("line-1" to 25_000L, "line-2" to 18_000L), amounts(lines, offer))
    }

    @Test
    fun `on the same price the line with the lowest position goes first`() =
        assertEquals(mapOf("line-1" to 20_000L), amounts(listOf(line(3), line(1), line(2))))

    @Test
    fun `a free unit with a price of 0 or below is not a discount`() {
        val free = line(1, modifiers = listOf(-25_000))

        assertEquals(emptyMap<String, Long>(), amounts(listOf(free, line(2, quantity = 2))))
    }

    @Test
    fun `only the offer that takes off the most counts for an item`() {
        val buy1Get1 = buy2Get1.copy(id = "offer-2", buyQuantity = 1)
        val teaOnly = buy2Get1.copy(id = "offer-3", itemIds = setOf("tea"))
        val lines = listOf(line(1, quantity = 6), line(2, item = "tea", quantity = 3))

        val discounts = listOf(buy2Get1, buy1Get1, teaOnly).discountsFor(lines, today)

        assertEquals(mapOf("line-1" to "offer-2", "line-2" to "offer-3"), discounts.mapValues { it.value.discountId })
        assertEquals(mapOf("line-1" to 60_000L, "line-2" to 20_000L), discounts.mapValues { it.value.amount })
    }

    @Test
    fun `the offer with the lowest id counts when two take off the same`() {
        val offers = listOf(buy2Get1.copy(id = "offer-2"), buy2Get1)

        val discounts = offers.discountsFor(listOf(line(1, quantity = 3)), today)

        assertEquals(listOf("offer-1"), discounts.values.map { it.discountId })
    }

    private fun assertExample(lines: List<CartLine>, discounts: Map<String, Long>, pays: Long) {
        assertEquals(discounts, amounts(lines))
        assertEquals(pays, lines.total() - amounts(lines).values.sum())
    }

    private fun amounts(lines: List<CartLine>, offer: BuyGetOffer = buy2Get1): Map<String, Long> =
        listOf(offer).discountsFor(lines, today).mapValues { it.value.amount }

    private fun List<CartLine>.total() = sumOf { it.unitPrice * it.quantity }

    private fun line(
        position: Int,
        item: String = "coffee",
        quantity: Int = 1,
        price: Long = 20_000,
        modifiers: List<Long> = emptyList(),
    ) = CartLine("line-$position", position, item, quantity, price, modifiers, isGoods = true)
}
