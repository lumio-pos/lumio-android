package com.app.lumio.owner.feature.stock.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class StockBadgeTest {
    @Test
    fun `below 0 is minus, 0 is empty however it is written, and the rest is low`() {
        val badges = mapOf(
            "-3" to StockBadge.Minus,
            "-0.001" to StockBadge.Minus,
            "0" to StockBadge.Empty,
            "0.000" to StockBadge.Empty,
            "0.001" to StockBadge.Low,
            "10" to StockBadge.Low,
            "2.35" to StockBadge.Low,
        )

        for ((onHand, badge) in badges) {
            assertEquals(onHand, badge, stockBadge(onHand, isNegative = onHand.startsWith("-")))
        }
    }
}
