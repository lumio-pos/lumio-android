package com.app.lumio.owner.navigation

import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.R
import javax.inject.Inject

class HomePages @Inject constructor() : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<HomeRoot> { TitleOnlyScreen(stringResource(R.string.tab_home)) }
    }
}
