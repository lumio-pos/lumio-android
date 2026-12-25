package com.app.lumio.owner.navigation

import android.content.pm.PackageInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.account.data.License
import com.app.lumio.owner.feature.account.data.readLicenses
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.ui.AccountScreen
import com.app.lumio.owner.feature.account.ui.AccountViewModel
import com.app.lumio.owner.feature.account.ui.about.AboutScreen
import com.app.lumio.owner.feature.account.ui.about.LicensesScreen
import com.app.lumio.owner.feature.account.ui.signout.SignOutDialog
import com.app.lumio.owner.feature.account.ui.signout.SignOutViewModel
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.shared.connection.Connection
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object About : NavKey

@Serializable
data object Licenses : NavKey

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
                version = packageInfo().versionName.orEmpty(),
                onAbout = { tabs.open(About, from = AccountRoot) },
                contentPadding = LocalBarPadding.current,
            )
            signOut.state?.let { SignOutDialog(it, onConfirm = signOut::confirm, onDismiss = signOut::dismiss) }
        }
        entry<About> {
            val app = packageInfo()
            val uriHandler = LocalUriHandler.current
            AboutScreen(
                version = app.versionName.orEmpty(),
                versionCode = app.longVersionCode.toString(),
                onOpen = { address ->
                    try {
                        uriHandler.openUri(address)
                        true
                    } catch (_: IllegalArgumentException) {
                        // No app on the phone opens a web address.
                        false
                    }
                },
                onLicenses = { tabs.open(Licenses, from = About) },
                onBack = { tabs.close(About) },
                contentPadding = LocalBarPadding.current,
            )
        }
        entry<Licenses> {
            val assets = LocalContext.current.assets
            val licenses by produceState<List<License>?>(initialValue = null, assets) {
                value = withContext(Dispatchers.IO) {
                    readLicenses { name -> assets.open(name).bufferedReader().use { it.readText() } }
                }
            }
            LicensesScreen(
                licenses = licenses,
                onBack = { tabs.close(Licenses) },
                contentPadding = LocalBarPadding.current,
            )
        }
    }
}

@Composable
private fun packageInfo(): PackageInfo {
    val context = LocalContext.current
    return remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
}
