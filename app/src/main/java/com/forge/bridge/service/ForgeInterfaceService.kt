package com.forge.bridge.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.forge.bridge.data.remote.api.BridgeServer
import com.forge.bridge.data.remote.providers.GenerateRequest
import com.forge.bridge.data.remote.providers.Message
import com.forge.bridge.data.remote.providers.ProviderRegistry
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Forge Interface Service - AIDL binder for Forge OS system apps.
 *
 * This service exposes Forge Bridge functionality via Android Binder IPC,
 * allowing Forge OS system apps to communicate directly without HTTP.
 *
 * Permission: com.forge.bridge.permission.BIND_BRIDGE (signature-level)
 */
@AndroidEntryPoint
class ForgeInterfaceService : Service() {

    @Inject lateinit var server: BridgeServer
    @Inject lateinit var registry: ProviderRegistry

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val binder = object : com.forge.bridge.IForgeBridge.Stub() {

        override fun getProviders(): MutableList<com.forge.bridge.ProviderInfoParcel> {
            return registry.getAll().map { adapter ->
                val parcel = com.forge.bridge.ProviderInfoParcel()
                parcel.id = adapter.providerId
                parcel.name = adapter.providerName
                parcel.status = if (runCatching { adapter.isAuthenticated() }.getOrDefault(false)) "connected" else "disconnected"
                parcel.models = adapter.availableModels.toMutableList()
                parcel.features = adapter.features.toMutableList()
                parcel
            }.toMutableList()
        }

        override fun generate(
            providerId: String,
            model: String,
            messages: MutableList<com.forge.bridge.MessageParcel>
        ): com.forge.bridge.StreamResponseParcel {
            val parcel = com.forge.bridge.StreamResponseParcel()
            val adapter = registry.get(providerId)

            if (adapter == null) {
                parcel.type = "error"
                parcel.chunk = "Provider not found: $providerId"
                return parcel
            }

            if (!runCatching { adapter.isAuthenticated() }.getOrDefault(false)) {
                parcel.type = "error"
                parcel.chunk = "Provider not authenticated: $providerId"
                return parcel
            }

            return try {
                val request = GenerateRequest(
                    model = model,
                    messages = messages.map { Message(role = it.role, content = it.content) },
                    stream = false // AIDL is synchronous, use HTTP for streaming
                )

                // Collect all chunks synchronously (blocking call)
                val chunks = runCatching {
                    kotlinx.coroutines.runBlocking {
                        adapter.generate(request).first { it.type == "finish" }
                    }
                }.getOrNull()

                if (chunks != null) {
                    parcel.type = "finish"
                    parcel.chunk = chunks.chunk
                    parcel.provider = chunks.provider
                    parcel.model = chunks.model
                    parcel.finishReason = chunks.finishReason
                    parcel.inputTokens = chunks.usage?.input ?: 0
                    parcel.outputTokens = chunks.usage?.output ?: 0
                } else {
                    parcel.type = "error"
                    parcel.chunk = "No response from provider"
                }
                parcel
            } catch (e: Exception) {
                parcel.type = "error"
                parcel.chunk = e.message ?: "Unknown error"
                parcel
            }
        }

        override fun connectProvider(providerId: String) {
            // Trigger auth flow via notification or broadcast
            serviceScope.launch {
                // TODO: Show notification to user to authenticate
            }
        }

        override fun disconnectProvider(providerId: String) {
            // Clear tokens for provider
            // TODO: Implement via VaultManager
        }

        override fun getServerStatus(): String {
            return if (server.isRunning()) "running" else "stopped"
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder
}
