package com.app.lumio.owner

import com.app.lumio.owner.shared.connection.Connection
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakeConnection : Connection {
    override val online = MutableStateFlow(true)

    override fun isOnline() = online.value
}
