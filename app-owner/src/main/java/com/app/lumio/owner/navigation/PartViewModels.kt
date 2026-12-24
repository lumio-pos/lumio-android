package com.app.lumio.owner.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

/**
 * The view models of the signed-out and the signed-in part. They outlive a rotation and end with their
 * part, so that the next user finds nothing of the last one.
 */
class PartViewModels : ViewModel() {
    // Observable, so that a screen that still shows when its view model ends takes a new one.
    private val stores = listOf(false, true).associateWith { mutableStateOf(ViewModelStore()) }

    /** Returns the one the part has, or the one that [create] makes. */
    inline fun <reified T : ViewModel> get(signedIn: Boolean, crossinline create: () -> T): T {
        val factory = viewModelFactory { initializer { create() } }
        return ViewModelProvider.create(store(signedIn), factory)[T::class]
    }

    fun store(signedIn: Boolean) = stores.getValue(signedIn).value

    fun end(signedIn: Boolean) {
        store(signedIn).clear()
        stores.getValue(signedIn).value = ViewModelStore()
    }

    override fun onCleared() = stores.values.forEach { it.value.clear() }
}
