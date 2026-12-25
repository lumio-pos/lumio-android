package com.app.lumio.owner.feature.alert.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.alert.domain.NotificationAccess
import com.app.lumio.owner.feature.alert.domain.NotificationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val access: NotificationAccess,
    scope: CoroutineScope = MainScope(),
) : ViewModel(scope) {
    /** Null until the phone has answered. */
    var state by mutableStateOf<NotificationState?>(null)
        private set

    private var reading: Job? = null

    fun refresh(rationale: Boolean) {
        // A late old answer would replace the new one.
        reading?.cancel()
        reading = viewModelScope.launch { state = access.state(rationale) }
    }
}
