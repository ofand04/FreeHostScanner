package com.ofand04.freehostscanner.vpn

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader

object WireGuardController {
    @Volatile
    private var backend: GoBackend? = null

    @Volatile
    private var connected = false

    private val tunnel = object : Tunnel {
        override fun getName(): String = "freehostscanner"
        override fun onStateChange(newState: Tunnel.State) {
            connected = newState == Tunnel.State.UP
        }
    }

    @Synchronized
    fun connect(context: Context, configText: String) {
        val parsed = Config.parse(BufferedReader(StringReader(configText)))
        val engine = backend ?: GoBackend(context.applicationContext).also { backend = it }
        engine.setState(tunnel, Tunnel.State.UP, parsed)
        connected = engine.getState(tunnel) == Tunnel.State.UP
    }

    @Synchronized
    fun disconnect(context: Context) {
        val engine = backend ?: return
        engine.setState(tunnel, Tunnel.State.DOWN, null)
        connected = false
    }

    fun isConnected(): Boolean = connected
}
