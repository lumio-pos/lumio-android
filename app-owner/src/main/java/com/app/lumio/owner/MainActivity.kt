package com.app.lumio.owner

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.network.LumioApi
import com.app.lumio.owner.navigation.OwnerNavigation
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var api: LumioApi

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is light in every phone mode, and the default styles follow the dark mode of the
        // phone. The navigation bar is not `light`, because that would take away the contrast scrim
        // behind three-button navigation.
        val scrim = LumioColors.bgApp.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(scrim, scrim) { false },
        )
        setContent {
            val signedIn by api.signedIn.collectAsState(initial = null)
            MaterialTheme {
                // The tags as resource ids let uiautomator see which screen shows.
                Box(Modifier.fillMaxSize().background(LumioColors.bgApp).semantics { testTagsAsResourceId = true }) {
                    OwnerNavigation(signedIn)
                }
            }
        }
    }
}
