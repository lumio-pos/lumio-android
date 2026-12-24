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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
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
                var pause = FIRST_PAUSE
                while (true) {
                    val result = access.refresh()
                    if (result == AccessRefresh.Done || !online) break
                    val retryAfter = (result as? AccessRefresh.Failed)?.retryAfter ?: Duration.ZERO
                    delay(maxOf(pause, retryAfter))
                    pause = minOf(pause * 2, LONGEST_PAUSE)
                }
            }
        }
    }

    val chosen = rememberSaveable { mutableStateOf(OwnerTab.HomeTab) }
    // Also those of tabs that do not show, or a restored tab would be lost before the permissions are read.
    val stacks = OwnerTab.entries.associateWith { tab -> key(tab) { rememberNavBackStack(tab.root) } }
    val tabs = remember { OwnerTabs(stacks, chosen, permissions) }
    val provider = remember {
        entryProvider<NavKey> { for (part in pages()) with(part) { add(tabs, viewModels) } }
    }
    // One list per tab. In a joined list, leaving a tab would count as closing its pages.
    val entries = OwnerTab.entries.associateWith { tab ->
        key(tab) {
            rememberDecoratedNavEntries(
                stacks.getValue(tab),
                listOf(rememberSaveableStateHolderNavEntryDecorator()),
                provider,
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
                    modifier = Modifier.fillMaxSize(),
                    onBack = tabs::back,
                )
            }
        }
    }
}

private val FIRST_PAUSE = 2.seconds
private val LONGEST_PAUSE = 60.seconds
