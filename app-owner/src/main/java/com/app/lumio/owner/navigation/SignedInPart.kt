package com.app.lumio.owner.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.owner.feature.signin.domain.AccessRefresh
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.shared.connection.Connection
import com.app.lumio.owner.shared.connection.retryWithPauses
import kotlin.time.Duration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * The tabs that the role may see. Shows nothing until the phone has been read, and Beranda without a bar
 * while neither the phone nor the API knows the permissions.
 */
@Composable
internal fun SignedInPart(
    access: AccessRepository,
    connection: Connection,
    viewModels: PartViewModels,
    pages: () -> List<TabPages>,
) {
    val permissions = access.permissions.collectAsState()
    var loaded by remember { mutableStateOf(permissions.value != null) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(access, connection, lifecycle) {
        access.load()
        loaded = true
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Asks once without a connection too, so that Akun and its "Keluar" show even then.
            connection.online.collectLatest { online ->
                retryWithPauses(wait = { delay(it) }) {
                    when (val result = access.refresh()) {
                        AccessRefresh.Done -> null
                        AccessRefresh.NoConnection -> Duration.ZERO
                        is AccessRefresh.Failed -> result.retryAfter
                    }.takeIf { online }
                }
            }
        }
    }

    val chosen = rememberSaveable { mutableStateOf(OwnerTab.HomeTab) }
    // Also those of tabs that do not show, or a restored tab would be lost before the permissions are read.
    val stacks = OwnerTab.entries.associateWith { tab -> key(tab) { rememberNavBackStack(tab.root) } }
    val tabs = remember { OwnerTabs(stacks, chosen, permissions) }
    val providers = remember {
        val pageOf = entryProvider<NavKey> { for (part in pages()) with(part) { add(tabs, viewModels) } }
        OwnerTab.entries.associateWith { tab ->
            { key: NavKey ->
                val entry = pageOf(key)
                // Beranda and the selected tab are in one NavDisplay, and both can hold the same page.
                NavEntry(key, "$tab/${entry.contentKey}", entry.metadata) {
                    TouchableWhile({ tabs.shown == tab to key }) { entry.Content() }
                }
            }
        }
    }
    // One list per tab. In a joined list, leaving a tab would count as closing its pages.
    val entries = OwnerTab.entries.associateWith { tab ->
        key(tab) {
            rememberDecoratedNavEntries(
                stacks.getValue(tab),
                listOf(rememberSaveableStateHolderNavEntryDecorator()),
                providers.getValue(tab),
            )
        }
    }

    Scaffold(
        modifier = Modifier.testTag("signed-in"),
        bottomBar = { if (tabs.visible.isNotEmpty()) TabBar(tabs.visible, tabs.selected, tabs::select) },
        containerColor = LumioColors.bgApp,
        contentWindowInsets = WindowInsets.safeDrawing.only(
            // The bottom counts only without a bar. The bar brings its own.
            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
        ),
    ) { barPadding ->
        if (loaded) {
            CompositionLocalProvider(LocalBarPadding provides barPadding) {
                NavDisplay(
                    // Beranda lies below every other tab, so back leads there before it leaves the app.
                    entries = setOf(OwnerTab.HomeTab, tabs.selected).flatMap(entries::getValue),
                    modifier = Modifier.fillMaxSize().keepDoubleTapsOnOnePage { tabs.shown },
                    onBack = tabs::back,
                )
            }
        }
    }
}
