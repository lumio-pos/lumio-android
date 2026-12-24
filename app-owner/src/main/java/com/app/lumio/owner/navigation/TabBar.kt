package com.app.lumio.owner.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.app.lumio.designsystem.BottomNav
import com.app.lumio.designsystem.TabItem
import com.app.lumio.owner.R
import com.app.lumio.designsystem.R as DesignR

@Composable
fun TabBar(tabs: List<OwnerTab>, selected: OwnerTab, onSelect: (OwnerTab) -> Unit) {
    BottomNav {
        for (tab in tabs) {
            val look = tab.look
            TabItem(
                label = stringResource(look.label),
                icon = painterResource(look.icon),
                selectedIcon = painterResource(look.selectedIcon),
                selected = tab == selected,
                onClick = { onSelect(tab) },
            )
        }
    }
}

private class TabLook(@StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int)

private val OwnerTab.look: TabLook
    get() = when (this) {
        OwnerTab.HomeTab -> TabLook(R.string.tab_home, DesignR.drawable.ic_house, DesignR.drawable.ic_house_fill)
        OwnerTab.SalesTab -> TabLook(R.string.tab_sales, DesignR.drawable.ic_receipt, DesignR.drawable.ic_receipt_fill)
        OwnerTab.StockTab -> TabLook(R.string.tab_stock, DesignR.drawable.ic_stack, DesignR.drawable.ic_stack_fill)
        OwnerTab.AccountTab ->
            TabLook(R.string.tab_account, DesignR.drawable.ic_user_circle, DesignR.drawable.ic_user_circle_fill)
    }
