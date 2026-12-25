package com.app.lumio.owner.navigation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.ui.AccountScreen
import com.app.lumio.owner.feature.account.ui.AccountViewModel
import com.app.lumio.owner.feature.account.ui.signout.SignOutDialog
import com.app.lumio.owner.feature.account.ui.signout.SignOutViewModel
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.shared.connection.Connection
import javax.inject.Inject

class AccountPages @Inject constructor(
    private val accounts: AccountRepository,
    private val connection: Connection,
    private val session: SessionRepository,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<AccountRoot> {
            val signOut = viewModels.get(signedIn = true) { SignOutViewModel(session, connection) }
            AccountScreen(
                viewModel = viewModels.get(signedIn = true) { AccountViewModel(accounts, connection) },
                // A page still takes taps while it fades out, and the dialog would open over the next tab.
                onSignOut = { if (tabs.selected == OwnerTab.AccountTab) signOut.ask() },
                contentPadding = LocalBarPadding.current,
            )
            signOut.state?.let { SignOutDialog(it, onConfirm = signOut::confirm, onDismiss = signOut::dismiss) }
        }
    }
}
