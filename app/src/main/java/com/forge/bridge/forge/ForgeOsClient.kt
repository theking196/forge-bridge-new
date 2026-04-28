package com.forge.bridge.forge

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.forge.bridge.IForgeBridge
import com.forge.bridge.MessageParcel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Forge OS Client - Example of how Forge OS system apps connect to Bridge.
 *
 * Usage:
 * ```kotlin
 * val client = ForgeOsClient(context)
 * client.connect()
 * val providers = client.getProviders()
 * val response = client.generate("openai-api", "gpt-4o", messages)
 * client.disconnect()
 * ```
 */
class ForgeOsClient(private val context: Context) {

    private var bridge: IForgeBridge? = null
    private var isConnected = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            bridge = IForgeBridge.Stub.asInterface(service)
            isConnected = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            bridge = null
            isConnected = false
        }
    }

    fun connect(): Boolean {
        val intent = Intent("com.forge.bridge.IForgeBridge").apply {
            setPackage("com.forge.bridge")
        }
        return context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    fun disconnect() {
        if (isConnected) {
            context.unbindService(serviceConnection)
            isConnected = false
        }
    }

    fun getProviders(): List<com.forge.bridge.ProviderInfoParcel> {
        return bridge?.getProviders() ?: emptyList()
    }

    fun generate(providerId: String, model: String, messages: List<Pair<String, String>>): com.forge.bridge.StreamResponseParcel? {
        val parcels = messages.map {
            MessageParcel().apply {
                role = it.first
                content = it.second
            }
        }.toMutableList()
        return bridge?.generate(providerId, model, parcels)
    }

    fun isBridgeRunning(): Boolean {
        return bridge?.getServerStatus() == "running"
    }
}
