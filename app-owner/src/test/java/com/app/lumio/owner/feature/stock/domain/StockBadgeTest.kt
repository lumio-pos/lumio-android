package com.app.lumio.owner.feature.stock.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class StockBadgeTest {
    @Test
    fun `below 0 is minus, also without a threshold`() {
        for (onHand in listOf("-3", "-0.001")) {
            for (isLow in listOf(true, false)) {
                assertEquals("$onHand, $isLow", StockBadge.Minus, stockBadge(onHand, isNegative = true, isLow))
            }
        }
    }

    @Test
    fun `0 is empty however it is written, also without a threshold`() {
        for (onHand in listOf("0", "0.000")) {
            for (isLow in listOf(true, false)) {
                assertEquals("$onHand, $isLow", StockBadge.Empty, stockBadge(onHand, isNegative = false, isLow))
            }
        }
    }

    @Test
    fun `above 0 the API decides what is low`() {
        for (onHand in listOf("0.001", "10", "2.35")) {
            assertEquals(onHand, StockBadge.Low, stockBadge(onHand, isNegative = false, isLow = true))
            assertEquals(onHand, null, stockBadge(onHand, isNegative = false, isLow = false))
        }
    }
}
