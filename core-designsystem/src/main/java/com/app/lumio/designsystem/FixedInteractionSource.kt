package com.app.lumio.designsystem

import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import kotlinx.coroutines.flow.flowOf

/** Holds a component in one state for its preview, because nothing touches or focuses a preview. */
internal class FixedInteractionSource(interaction: Interaction) : MutableInteractionSource {
    override val interactions = flowOf(interaction)
    override suspend fun emit(interaction: Interaction) = Unit
    override fun tryEmit(interaction: Interaction) = true
}
