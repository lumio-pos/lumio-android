package com.app.lumio.owner.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

@Serializable
data object SignIn : NavKey

@Serializable
data object Dashboard : NavKey

/**
 * Shows the signed-out or the signed-in part of the app, and nothing while [signedIn] is null. Each
 * part has its own back stack, which ends with the part.
 */
@Composable
fun OwnerNavigation(signedIn: Boolean?) {
    val parts = rememberSaveableStateHolder()
    if (signedIn != null) {
        parts.SaveableStateProvider(signedIn) {
            if (signedIn) SignedInPart() else SignedOutPart()
        }
        // Android can restore the screens of a session that ended while the app was not running.
        // They must not come back for the next user.
        SideEffect { parts.removeState(!signedIn) }
    }
}

@Composable
private fun SignedOutPart() {
    NavDisplay(
        backStack = rememberNavBackStack(SignIn),
        modifier = Modifier.fillMaxSize().testTag("signed-out"),
        entryProvider = entryProvider { entry<SignIn> {} },
    )
}

@Composable
private fun SignedInPart() {
    NavDisplay(
        backStack = rememberNavBackStack(Dashboard),
        modifier = Modifier.fillMaxSize().testTag("signed-in"),
        entryProvider = entryProvider { entry<Dashboard> {} },
    )
}
