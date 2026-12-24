package com.app.lumio.cashier.feature.sale.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class PickedDiscountTest {
    private val order = PickedDiscount("order", lineId = null)

    @Test
    fun `an offer leaves room for 4 picked discounts`() =
        assertEquals(emptyList<PickedDiscount>(), picksOverTheLimit(picksOn("a", 3) + order, setOf("a")))

    @Test
    fun `the discount picked last for the line goes when the offer would be the sixth`() {
        val onA = picksOn("a", 5)

        assertEquals(listOf(onA.last()), picksOverTheLimit(onA + picksOn("b", 1), setOf("a", "b")))
    }

    @Test
    fun `an order discount counts on every line and goes when it was picked last`() {
        val onA = picksOn("a", 4)

        assertEquals(listOf(order), picksOverTheLimit(onA + order, setOf("a")))
        assertEquals(listOf(onA.last()), picksOverTheLimit(listOf(order) + onA, setOf("a")))
    }

    @Test
    fun `a line keeps a discount that fits after an order discount went`() {
        val onA = picksOn("a", 4)
        val onB = picksOn("b", 4)

        assertEquals(listOf(order), picksOverTheLimit(onA + order + onB, setOf("a", "b")))
    }

    @Test
    fun `a line without an offer keeps its 5 picked discounts`() =
        assertEquals(emptyList<PickedDiscount>(), picksOverTheLimit(picksOn("a", 5), setOf("b")))

    private fun picksOn(lineId: String, count: Int) = List(count) { PickedDiscount("$lineId-$it", lineId) }
}
