package com.app.lumio.owner.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

/**
 * The tabs of the signed-in part, each with its own back stack. Every member reads state, so call them
 * inside the content of a page and not while the pages are built.
 */
class OwnerTabs(
    private val stacks: Map<OwnerTab, NavBackStack<NavKey>>,
    chosen: MutableState<OwnerTab>,
    permissions: State<Set<String>?>,
) {
    private var chosen by chosen
    private val permissions by permissions

    /** Empty while the permissions are not known. */
    val visible: List<OwnerTab>
        get() = permissions?.let { held ->
            OwnerTab.entries.filter { it.permission == null || it.permission in held }
        }.orEmpty()

    /** Beranda while the chosen tab is not visible, so that the tab returns together with its permission. */
    val selected: OwnerTab
        get() = chosen.takeIf { it in visible } ?: OwnerTab.HomeTab

    private val stack get() = stacks.getValue(selected)

    /** The page that shows and its tab. A page that fades out is not it, from the moment it is left. */
    val shown: Pair<OwnerTab, NavKey>
        get() = selected to stack.last()

    fun select(tab: OwnerTab) {
        chosen = tab
    }

    /**
     * Selects [tab] and shows its root, without the pages that were open there. A link inside a page
     * passes that page as [from]. When it is no longer the page that shows, this does nothing and returns
     * false. Null is for a call from outside the pages.
     */
    fun openRoot(tab: OwnerTab, from: NavKey?): Boolean {
        if (from != null && stack.last() != from) return false
        val target = stacks.getValue(tab)
        while (target.size > 1) target.removeLastOrNull()
        select(tab)
        return true
    }

    /**
     * Opens [page] on top of [from]. Does nothing when [from] is no longer the page that shows, because
     * a second finger can still be down on a page that was just left.
     */
    fun open(page: NavKey, from: NavKey) {
        if (stack.last() == from) stack.add(page)
    }

    /** Closes [page] when it is the one that shows, so that two taps never close two pages. */
    fun close(page: NavKey) {
        if (stack.size > 1 && stack.last() == page) stack.removeLastOrNull()
    }

    /** The back of the system: to the page below, and from the root of a tab to Beranda. */
    fun back() {
        if (stack.size > 1) stack.removeLastOrNull() else chosen = OwnerTab.HomeTab
    }
}

/** The space that a page keeps free below its top bar: at the sides for the system, at the bottom for the tabs too. */
val LocalBarPadding = compositionLocalOf { PaddingValues() }
