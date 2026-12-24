package com.app.lumio.owner.navigation

import androidx.lifecycle.ViewModel
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test

class PartViewModelsTest {
    private val viewModels = PartViewModels()

    @Test
    fun `a view model stays as long as its part`() {
        val signedOut = viewModels.get(signedIn = false) { Screen() }
        val signedIn = viewModels.get(signedIn = true) { Screen() }

        viewModels.end(signedIn = false)

        assertNotSame(signedOut, viewModels.get(signedIn = false) { Screen() })
        assertSame(signedIn, viewModels.get(signedIn = true) { Screen() })
    }

    private class Screen : ViewModel()
}
