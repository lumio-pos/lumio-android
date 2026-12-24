package com.app.lumio.owner.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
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
import com.app.lumio.owner.feature.signin.ui.WelcomeScreen
import com.app.lumio.owner.shared.connection.Connection
import kotlinx.serialization.Serializable

@Serializable
data object Welcome : NavKey

@Serializable
data object SignIn : NavKey

@Serializable
data object Dashboard : NavKey

/**
 * Shows the signed-out or the signed-in part of the app, and nothing until the device has read what it
 * has stored. Each part has its own back stack and [viewModels], which end with the part.
 */
@Composable
fun OwnerNavigation(session: SessionRepository, connection: Connection, viewModels: PartViewModels) {
    val signedIn = session.signedIn.collectAsState(initial = null).value
    val parts = rememberSaveableStateHolder()
    if (signedIn != null) {
        parts.SaveableStateProvider(signedIn) {
            if (signedIn) SignedInPart(session, viewModels) else SignedOutPart(session, connection, viewModels)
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
private fun SignedOutPart(session: SessionRepository, connection: Connection, viewModels: PartViewModels) {
    // The form says why the session ended, so it opens at once. One call for both cases, because
    // `endedByApi` turns false during a sign-in and a second call would start another stack.
    val backStack = rememberNavBackStack(
        *if (session.endedByApi) arrayOf<NavKey>(Welcome, SignIn) else arrayOf<NavKey>(Welcome),
    )
    val focus = LocalFocusManager.current
    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize().testTag("signed-out"),
        onBack = {
            backStack.remove(SignIn)
            // A focused field that gets a new view model while it fades out would open the keyboard over Welcome.
            focus.clearFocus()
            // At once and not when the form has faded out, because the user can open it again before that.
            // The form has the only view model of this part.
            viewModels.end(signedIn = false)
        },
        entryProvider = entryProvider {
            entry<Welcome> {
                val online by connection.online.collectAsState(initial = remember { connection.isOnline() })
                WelcomeScreen(
                    online = online,
                    // A second tap before the form shows must not open it twice.
                    onSignIn = { if (backStack.last() == Welcome) backStack.add(SignIn) },
                )
            }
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
