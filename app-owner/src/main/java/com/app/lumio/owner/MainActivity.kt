package com.app.lumio.owner

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.app.lumio.designsystem.LumioColors
import com.app.lumio.designsystem.LumioTheme
import com.app.lumio.owner.feature.signin.domain.AccessRepository
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import com.app.lumio.owner.navigation.OwnerNavigation
import com.app.lumio.owner.navigation.OwnerPages
import com.app.lumio.owner.navigation.PartViewModels
import com.app.lumio.owner.shared.connection.Connection
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import javax.inject.Provider

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var session: SessionRepository

    @Inject
    lateinit var access: AccessRepository

    @Inject
    lateinit var connection: Connection

    @Inject
    lateinit var pages: Provider<OwnerPages>

    private val viewModels: PartViewModels by viewModels()

    /**
     * The texts are Indonesian only. Without this Android takes them for the language of the phone, and
     * TalkBack, the texts of Android itself and the layout direction follow that one. TalkBack hears of the
     * language from Android 14 on. Before that its voice stays that of the phone.
     */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        // Everything that is not set here, such as the font size, stays that of the phone.
        applyOverrideConfiguration(Configuration().apply { setLocale(Locale.forLanguageTag("id-ID")) })
    }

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
            LumioTheme {
                // The tags as resource ids let uiautomator see which screen shows.
                Box(Modifier.fillMaxSize().background(LumioColors.bgApp).semantics { testTagsAsResourceId = true }) {
                    OwnerNavigation(session, access, connection, viewModels, pages = { pages.get().all })
                }
            }
        }
    }
}
