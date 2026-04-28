package com.forge.bridge.data.remote.api.routes

import com.forge.bridge.data.remote.providers.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class GenerateRequestDto(
    val provider: String,
    val model: String,
    val messages: List<MessageDto>,
    val stream: Boolean = true,
    val systemPrompt: String? = null,
    val temperature: Double? = 0.7
)

@Serializable
data class MessageDto(
    val role: String,
    val content: String
)

@Serializable
data class ChunkDto(
    val type: String,
    val chunk: String = "",
    val provider: String = "",
    val model: String = "",
    val finishReason: String? = null,
    val usage: UsageDto? = null
)

@Serializable
data class UsageDto(
    val input: Int = 0,
    val output: Int = 0
)

@Singleton
class generateRoutes @Inject constructor(
    private val registry: ProviderRegistry
) {
    fun register(route: Route) {
        route.post("/generate") {
            val dto = call.receive<GenerateRequestDto>()
            val adapter = registry.get(dto.provider)
                ?: return@post call.respond(mapOf("error" to "Provider not found: ${dto.provider}"))

            if (!adapter.isAuthenticated()) {
                return@post call.respond(mapOf("error" to "Provider not authenticated: ${dto.provider}"))
            }

            val request = GenerateRequest(
                model = dto.model,
                messages = dto.messages.map { Message(it.role, it.content) },
                stream = dto.stream,
                systemPrompt = dto.systemPrompt,
                temperature = dto.temperature
            )

            if (dto.stream) {
                call.response.headers.append("Content-Type", "text/event-stream")
                call.respondTextWriter(contentType = io.ktor.http.ContentType.Text.EventStream) {
                    adapter.generate(request).collect { chunk ->
                        val response = ChunkDto(
                            type = chunk.type,
                            chunk = chunk.chunk,
                            provider = chunk.provider,
                            model = chunk.model,
                            finishReason = chunk.finishReason,
                            usage = chunk.usage?.let { UsageDto(it.input, it.output) }
                        )
                        write("data: ")
                        write(kotlinx.serialization.json.Json.encodeToString(ChunkDto.serializer(), response))
                        write("\n\n")
                        flush()
                    }
                }
            } else {
                val chunks = adapter.generate(request).toList()
                val fullText = chunks.filter { it.type == "content" }.joinToString("") { it.chunk }
                val finish = chunks.find { it.type == "finish" }
                call.respond(ChunkDto(
                    type = "finish",
                    chunk = fullText,
                    provider = finish?.provider ?: dto.provider,
                    model = finish?.model ?: dto.model,
                    finishReason = finish?.finishReason,
                    usage = finish?.usage?.let { UsageDto(it.input, it.output) }
                ))
            }
        }
    }
}
