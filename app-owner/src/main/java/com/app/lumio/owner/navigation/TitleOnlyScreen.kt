package com.app.lumio.owner.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.app.lumio.designsystem.TopBar

/** The root of a tab whose content is not part of the app yet. */
@Composable
fun TitleOnlyScreen(title: String) {
    Box(Modifier.fillMaxSize()) { TopBar(title) }
}
