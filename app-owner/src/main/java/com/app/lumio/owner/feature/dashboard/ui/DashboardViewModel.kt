package com.app.lumio.owner.feature.dashboard.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.lumio.owner.feature.signin.domain.SessionRepository
import kotlinx.coroutines.launch

class DashboardViewModel(private val session: SessionRepository) : ViewModel() {
    fun signOut() {
        viewModelScope.launch { session.signOut() }
    }
}
