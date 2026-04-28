package com.forge.bridge.data.remote.api.routes

import com.forge.bridge.data.local.ProviderDao
import com.forge.bridge.data.local.VaultManager
import com.forge.bridge.data.local.entities.ProviderEntity
import com.forge.bridge.data.remote.providers.ProviderRegistry
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class AddProviderDto(
    val id: String,
    val name: String,
    val providerType: String,
    val tier: String = "API",
    val apiKey: String? = null,
    val defaultModel: String? = null
)

@Serializable
data class ProviderResponseDto(
    val id: String,
    val name: String,
    val type: String,
    val tier: String,
    val status: String,
    val models: List<String>,
    val features: List<String>
)

@Singleton
class providerRoutes @Inject constructor(
    private val registry: ProviderRegistry,
    private val providerDao: ProviderDao,
    private val vaultManager: VaultManager
) {
    fun register(route: Route) {
        route.route("/providers") {
            get {
                val providers = registry.getAll().map {
                    ProviderResponseDto(
                        id = it.providerId,
                        name = it.providerName,
                        type = it.providerId.split("-")[0],
                        tier = "API",
                        status = if (it.isAuthenticated()) "connected" else "disconnected",
                        models = it.availableModels,
                        features = it.features
                    )
                }
                call.respond(mapOf("providers" to providers))
            }

            post {
                val dto = call.receive<AddProviderDto>()

                dto.apiKey?.let { key ->
                    vaultManager.storeApiKey(dto.id, key)
                }

                providerDao.insert(
                    ProviderEntity(
                        id = dto.id,
                        name = dto.name,
                        providerType = dto.providerType,
                        tier = dto.tier,
                        status = "disconnected",
                        defaultModel = dto.defaultModel
                    )
                )

                call.respond(mapOf("success" to true, "id" to dto.id))
            }

            delete("/{id}") {
                val id = call.parameters["id"] ?: return@delete call.respond(mapOf("error" to "Missing id"))
                vaultManager.clearProvider(id)
                providerDao.getById(id)?.let { providerDao.delete(it) }
                call.respond(mapOf("success" to true))
            }
        }
    }
}
