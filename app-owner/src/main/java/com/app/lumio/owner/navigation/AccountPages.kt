package com.app.lumio.owner.navigation

import android.content.pm.PackageInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.app.lumio.owner.feature.account.data.License
import com.app.lumio.owner.feature.account.data.readLicenses
import com.app.lumio.owner.feature.account.domain.AccountRepository
import com.app.lumio.owner.feature.account.ui.AccountScreen
import com.app.lumio.owner.feature.account.ui.AccountViewModel
import com.app.lumio.owner.feature.account.ui.about.AboutScreen
import com.app.lumio.owner.feature.account.ui.about.LicensesScreen
import com.app.lumio.owner.feature.account.ui.outlet.OutletDetailScreen
import com.app.lumio.owner.feature.account.ui.outlet.OutletListScreen
import com.app.lumio.owner.feature.account.ui.outlet.OutletsState
import com.app.lumio.owner.feature.account.ui.outlet.OutletsViewModel
import com.app.lumio.owner.feature.account.ui.signout.SignOutDialog
import com.app.lumio.owner.feature.account.ui.signout.SignOutViewModel
import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.alert.domain.NotificationState
import com.app.lumio.owner.feature.alert.ui.NotificationsPage
import com.app.lumio.owner.feature.alert.ui.NotificationsViewModel
import com.app.lumio.owner.feature.alert.ui.rememberNotificationState
import com.app.lumio.owner.feature.sale.ui.Period
import com.app.lumio.owner.feature.sale.ui.SalesFilter
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.outlet.OutletRepository
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object Notifications : NavKey

@Serializable
data object About : NavKey

@Serializable
data object Licenses : NavKey

@Serializable
data object Outlets : NavKey

/** [name] is there for the title while the outlets load. */
@Serializable
data class OutletDetail(val outletId: String, val name: String) : NavKey

class AccountPages @Inject constructor(
    private val accounts: AccountRepository,
    private val connection: Connection,
    private val session: SessionRepository,
    private val access: AccessRepository,
    private val outlets: OutletRepository,
    private val sales: SalesPages,
    private val notifications: NotificationAccess,
) : TabPages {
    override fun EntryProviderScope<NavKey>.add(tabs: OwnerTabs, viewModels: PartViewModels) {
        entry<AccountRoot> {
            val signOut = viewModels.get(signedIn = true) { SignOutViewModel(session, connection) }
            val account = viewModels.get(signedIn = true) { AccountViewModel(accounts, connection) }
            val outlets = outletsOf(viewModels)
            val notificationState = rememberNotificationState(notificationsOf(viewModels))
            AccountScreen(
                viewModel = account,
                // The page has one button for both.
                onRetry = {
                    account.retry()
                    outlets.retry()
                },
                // A finger can still be down on a page that was just left, and the dialog would open over the next tab.
                onSignOut = { if (tabs.selected == OwnerTab.AccountTab) signOut.ask() },
                notificationsOn = notificationState?.let { it == NotificationState.On },
                onNotifications = { tabs.open(Notifications, from = AccountRoot) },
                version = packageInfo().versionName.orEmpty(),
                onAbout = { tabs.open(About, from = AccountRoot) },
                outlets = outletsState(outlets),
                onOutlets = { tabs.open(Outlets, from = AccountRoot) },
                contentPadding = LocalBarPadding.current,
            )
            signOut.state?.let { SignOutDialog(it, onConfirm = signOut::confirm, onDismiss = signOut::dismiss) }
        }
        entry<Outlets> {
            val viewModel = outletsOf(viewModels)
            OutletListScreen(
                state = outletsState(viewModel) ?: OutletsState.NoAccess,
                onOutlet = { tabs.open(OutletDetail(it.id, it.name), from = Outlets) },
                onRetry = viewModel::retry,
                onBack = { tabs.close(Outlets) },
                contentPadding = LocalBarPadding.current,
            )
        }
        entry<OutletDetail> { page ->
            val viewModel = outletsOf(viewModels)
            var now by remember { mutableStateOf(Instant.now()) }
            // A change that was still to come can apply when the app returns.
            LifecycleResumeEffect(Unit) {
                now = Instant.now()
                onPauseOrDispose {}
            }
            OutletDetailScreen(
                state = outletsState(viewModel) ?: OutletsState.NoAccess,
                outletId = page.outletId,
                fallbackName = page.name,
                now = now,
                canOpenReceipts = OwnerTab.SalesTab in tabs.visible,
                onSales = { outlet ->
                    if (outlet.isActive) {
                        tabs.open(OutletSalesPage(outlet.id, outlet.name), from = page)
                    } else {
                        // Its sales can all be older than the periods that end today.
                        val everySale = SalesFilter(outlet.id, Period.All)
                        sales.openReceipts(everySale, tabs, viewModels, from = page)
                    }
                },
                onRetry = viewModel::retry,
                onBack = { tabs.close(page) },
                contentPadding = LocalBarPadding.current,
            )
        }
        entry<Notifications> {
            NotificationsPage(
                viewModel = notificationsOf(viewModels),
                onBack = { tabs.close(Notifications) },
                contentPadding = LocalBarPadding.current,
            )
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

    /** The same one for Akun, the list and each outlet, so that a page opens with what is there already. */
    private fun outletsOf(viewModels: PartViewModels) =
        viewModels.get(signedIn = true) { OutletsViewModel(outlets, connection) }

    /** The same one for the row on Akun and the page, so that both say the same. */
    private fun notificationsOf(viewModels: PartViewModels) =
        viewModels.get(signedIn = true) { NotificationsViewModel(notifications) }

    /** Follows the outlets while the page is in front. Null, and nothing is read, when the role may not see them. */
    @Composable
    private fun outletsState(viewModel: OutletsViewModel): OutletsState? {
        val permissions by access.permissions.collectAsState()
        if ("outlets.view" !in permissions.orEmpty()) return null
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(viewModel, lifecycle) {
            // A page that fades out is started but not resumed, so two pages never read at the same time.
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.follow() }
        }
        return viewModel.state
    }
}

@Composable
private fun packageInfo(): PackageInfo {
    val context = LocalContext.current
    return remember(context) { context.packageManager.getPackageInfo(context.packageName, 0) }
}
