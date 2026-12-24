package com.app.lumio.owner.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.app.lumio.owner.feature.dashboard.ui.DashboardScreen
import com.app.lumio.owner.feature.dashboard.ui.DashboardViewModel
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.feature.signin.ui.SignInScreen
import com.app.lumio.owner.feature.signin.ui.SignInViewModel
import kotlinx.serialization.Serializable

@Serializable
data object SignIn : NavKey

@Serializable
data object Dashboard : NavKey

/**
 * Shows the signed-out or the signed-in part of the app, and nothing until the device has read what it
 * has stored. Each part has its own back stack and [viewModels], which end with the part.
 */
@Composable
fun OwnerNavigation(session: SessionRepository, viewModels: PartViewModels) {
    val signedIn = session.signedIn.collectAsState(initial = null).value
    val parts = rememberSaveableStateHolder()
    if (signedIn != null) {
        parts.SaveableStateProvider(signedIn) {
            if (signedIn) SignedInPart(session, viewModels) else SignedOutPart(session, viewModels)
        }
        SideEffect {
            // Android can restore the screens of a session that ended while the app was not running.
            // They must not come back for the next user.
            parts.removeState(!signedIn)
            viewModels.end(!signedIn)
        }
    }
}

@Composable
private fun SignedOutPart(session: SessionRepository, viewModels: PartViewModels) {
    NavDisplay(
        backStack = rememberNavBackStack(SignIn),
        modifier = Modifier.fillMaxSize().testTag("signed-out"),
        entryProvider = entryProvider {
            entry<SignIn> { SignInScreen(viewModels.get(signedIn = false) { SignInViewModel(session) }) }
        },
    )
}

@Composable
private fun SignedInPart(session: SessionRepository, viewModels: PartViewModels) {
    NavDisplay(
        backStack = rememberNavBackStack(Dashboard),
        modifier = Modifier.fillMaxSize().testTag("signed-in"),
        entryProvider = entryProvider {
            entry<Dashboard> { DashboardScreen(viewModels.get(signedIn = true) { DashboardViewModel(session) }) }
        },
    )
}
