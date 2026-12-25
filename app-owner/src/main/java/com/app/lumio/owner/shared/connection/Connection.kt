package com.app.lumio.owner.shared.connection

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

/**
 * Whether the phone is on a network. A network without internet counts as online, because a wrong
 * "offline" would lock the owner out, while a request that fails says so itself.
 */
interface Connection {
    /** Starts with the state of the moment and follows it for as long as someone collects. */
    val online: Flow<Boolean>

    /** The state of the moment, for the first frame of a screen. */
    fun isOnline(): Boolean
}

class DeviceConnection(context: Context) : Connection {
    private val manager = context.getSystemService(ConnectivityManager::class.java)

    override val online = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }
        // The callbacks and this block share the main thread, so the first value cannot overtake a newer one.
        manager.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
        // Without a network no callback comes at the start.
        send(isOnline())
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged().flowOn(Dispatchers.Main)

    override fun isOnline() = manager.activeNetwork != null
}

@Composable
fun Connection.collectIsOnline(): State<Boolean> = online.collectAsState(initial = remember { isOnline() })
