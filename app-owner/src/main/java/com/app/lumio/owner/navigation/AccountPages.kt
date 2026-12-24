package com.app.lumio.owner.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.account.ui.AccountScreen
import com.app.lumio.owner.feature.account.ui.AccountViewModel
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import javax.inject.Inject

class AccountPages @Inject constructor(private val session: SessionRepository) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<AccountRoot> {
            AccountScreen(
                viewModel = viewModels.get(signedIn = true) { AccountViewModel(session) },
                contentPadding = LocalBarPadding.current,
                isShown = { tabs.selected == OwnerTab.AccountTab },
            )
        }
    }
}
