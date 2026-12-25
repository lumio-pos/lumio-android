package com.app.lumio.owner.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.navigation.OwnerTab.AccountTab
import com.app.lumio.owner.navigation.OwnerTab.HomeTab
import com.app.lumio.owner.navigation.OwnerTab.SalesTab
import com.app.lumio.owner.navigation.OwnerTab.StockTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerTabsTest {
    private val stacks = OwnerTab.entries.associateWith { NavBackStack<NavKey>(it.root) }
    private val permissions = mutableStateOf<Set<String>?>(setOf("sales.view", "stock.view"))
    private val tabs = OwnerTabs(stacks, mutableStateOf(HomeTab), permissions)

    @Test
    fun `a tab shows only with its permission`() {
        val expected = mapOf(
            setOf("sales.view", "stock.view", "a.new-one") to listOf(HomeTab, SalesTab, StockTab, AccountTab),
            setOf("sales.view") to listOf(HomeTab, SalesTab, AccountTab),
            emptySet<String>() to listOf(HomeTab, AccountTab),
            null to emptyList(),
        )

        for ((held, visible) in expected) {
            permissions.value = held
            assertEquals(visible, tabs.visible)
        }
    }

    @Test
    fun `a chosen tab waits for its permission`() {
        tabs.select(StockTab)
        tabs.open(FirstPage, from = StockRoot)

        for (held in listOf(null, setOf("sales.view"))) {
            permissions.value = held
            assertEquals(HomeTab, tabs.selected)
        }

        permissions.value = setOf("stock.view")
        assertEquals(StockTab, tabs.selected)
        assertEquals(listOf(StockRoot, FirstPage), stack(StockTab))
    }

    @Test
    fun `two rows tapped at once open one page`() {
        tabs.select(SalesTab)

        tabs.open(FirstPage, from = SalesRoot)
        tabs.open(SecondPage, from = SalesRoot)

        assertEquals(listOf(SalesRoot, FirstPage), stack(SalesTab))
    }

    @Test
    fun `a double tap on back closes one page`() {
        tabs.open(FirstPage, from = HomeRoot)
        tabs.open(SecondPage, from = FirstPage)

        tabs.close(SecondPage)
        tabs.close(SecondPage)

        assertEquals(listOf(HomeRoot, FirstPage), stack(HomeTab))
    }

    @Test
    fun `only the top page of the selected tab shows`() {
        tabs.open(FirstPage, from = HomeRoot)
        assertEquals(HomeTab to FirstPage, tabs.shown)

        tabs.select(StockTab)
        assertEquals(StockTab to StockRoot, tabs.shown)

        permissions.value = emptySet()
        assertEquals(HomeTab to FirstPage, tabs.shown)
    }

    @Test
    fun `a root never closes`() {
        tabs.close(HomeRoot)

        assertEquals(listOf(HomeRoot), stack(HomeTab))
    }

    @Test
    fun `a page that fades out after a change of the tab opens and closes nothing`() {
        tabs.select(StockTab)
        tabs.open(FirstPage, from = StockRoot)
        tabs.select(SalesTab)

        tabs.open(SecondPage, from = FirstPage)
        tabs.close(FirstPage)

        assertEquals(listOf(StockRoot, FirstPage), stack(StockTab))
        assertEquals(listOf(SalesRoot), stack(SalesTab))
    }

    @Test
    fun `back leaves the page, then the tab`() {
        tabs.select(SalesTab)
        tabs.select(StockTab)
        tabs.open(FirstPage, from = StockRoot)

        tabs.back()
        assertEquals(StockTab to listOf(StockRoot), tabs.selected to stack(StockTab))

        tabs.back()
        assertEquals(HomeTab to listOf(StockRoot), tabs.selected to stack(StockTab))
    }

    @Test
    fun `a link to another tab shows its root and leaves its own page open`() {
        tabs.select(SalesTab)
        tabs.open(FirstPage, from = SalesRoot)
        tabs.open(SecondPage, from = FirstPage)
        tabs.select(HomeTab)
        tabs.open(FirstPage, from = HomeRoot)

        assertTrue(tabs.openRoot(SalesTab, from = FirstPage))

        assertEquals(SalesTab to listOf(SalesRoot), tabs.selected to stack(SalesTab))
        assertEquals(listOf(HomeRoot, FirstPage), stack(HomeTab))
    }

    @Test
    fun `a link on a page that fades out opens no tab`() {
        tabs.open(FirstPage, from = HomeRoot)
        tabs.select(SalesTab)
        tabs.open(SecondPage, from = SalesRoot)

        assertFalse(tabs.openRoot(SalesTab, from = FirstPage))
        assertFalse(tabs.openRoot(StockTab, from = FirstPage))

        assertEquals(SalesTab to listOf(SalesRoot, SecondPage), tabs.selected to stack(SalesTab))
    }

    @Test
    fun `a call from outside the pages opens a tab over any page`() {
        tabs.open(FirstPage, from = HomeRoot)

        assertTrue(tabs.openRoot(StockTab, from = null))

        assertEquals(StockTab, tabs.selected)
    }

    private fun stack(tab: OwnerTab) = stacks.getValue(tab).toList()

    private data object FirstPage : NavKey

    private data object SecondPage : NavKey
}
