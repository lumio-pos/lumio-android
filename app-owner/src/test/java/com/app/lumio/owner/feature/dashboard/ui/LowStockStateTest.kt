package com.app.lumio.owner.feature.dashboard.ui

import com.app.lumio.owner.feature.dashboard.ui.LowStockState.Hidden
import com.app.lumio.owner.feature.dashboard.ui.LowStockState.Loading
import com.app.lumio.owner.feature.dashboard.ui.LowStockState.Shown
import com.app.lumio.owner.feature.stock.domain.LowStockCount
import com.app.lumio.owner.feature.stock.domain.StockResult
import com.app.lumio.owner.feature.stock.domain.StockResult.Failure
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Test

class LowStockStateTest {
    private val before = listOf(Hidden, Loading, Shown(items = 6, outlets = 2))

    @Test
    fun `a new count shows, and nothing low hides the section`() {
        for (state in before) {
            assertEquals("$state", Shown(items = 7, outlets = 3), state.after(StockResult.Success(LowStockCount(7, 3))))
            assertEquals("$state", Hidden, state.after(StockResult.Success(LowStockCount(0, 0))))
        }
    }

    @Test
    fun `while the API cannot be reached the last count stays, and the skeleton ends`() {
        val expected = listOf(Hidden, Hidden, Shown(items = 6, outlets = 2))

        for (failure in listOf(Failure.NoConnection, Failure.NoAnswer(), Failure.NoAnswer(30.seconds))) {
            assertEquals("$failure", expected, before.map { it.after(failure) })
        }
    }

    @Test
    fun `a refused read hides the section`() {
        for (failure in listOf(Failure.NoAccess, Failure.OutletLost)) {
            assertEquals("$failure", List(3) { Hidden }, before.map { it.after(failure) })
        }
    }
}
